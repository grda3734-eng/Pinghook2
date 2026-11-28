package com.example.network

import android.os.SystemClock
import com.example.data.model.DnsBenchmarkResult
import com.example.data.model.DnsProtocol
import com.example.data.model.DnsServerProfile
import com.example.data.model.NetworkMetrics
import com.example.data.model.RegionPingResult
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class NetworkDiagnostics {

    private val probeResolver = EncryptedDnsResolver(
        protectSocket = { true },
        protectDatagram = { true }
    )

    suspend fun measureEndpoint(
        profile: DnsServerProfile,
        preferDotPort: Boolean
    ): NetworkMetrics = withContext(Dispatchers.IO) {
        val port = if (preferDotPort && profile.dotHostname.isNotBlank()) 853 else 443
        val host = when {
            preferDotPort && profile.dotHostname.isNotBlank() -> profile.dotHostname
            profile.primaryIp.isNotBlank() -> profile.primaryIp
            else -> extractHostFromUrl(profile.dohUrl)
        }

        val samples = mutableListOf<Int>()
        var failures = 0
        val totalProbes = 5

        repeat(totalProbes) { attempt ->
            val rtt = probeTcp(host, port, timeoutMs = 1500)
                ?: probeTcp(profile.primaryIp.ifBlank { host }, 53, timeoutMs = 1500)
            if (rtt != null) {
                samples.add(rtt.coerceAtLeast(1))
            } else {
                failures++
            }
            if (attempt < totalProbes - 1) {
                delay(50)
            }
        }

        if (samples.isEmpty()) {
            return@withContext NetworkMetrics(
                pingMs = null,
                jitterMs = null,
                packetLossPercent = 100,
                isTesting = false,
                testedEndpoint = host
            )
        }

        val sorted = samples.sorted()
        val medianPing = sorted[sorted.size / 2]
        val jitter = if (samples.size > 1) {
            var diffSum = 0
            for (i in 1 until samples.size) {
                diffSum += abs(samples[i] - samples[i - 1])
            }
            (diffSum.toFloat() / (samples.size - 1)).roundToInt()
        } else {
            0
        }
        val lossPercent = ((failures.toFloat() / totalProbes) * 100f).roundToInt()

        NetworkMetrics(
            pingMs = medianPing,
            jitterMs = jitter,
            packetLossPercent = lossPercent,
            isTesting = false,
            testedEndpoint = host
        )
    }

    suspend fun quickProbeMs(profile: DnsServerProfile, preferDotPort: Boolean): Int? =
        withContext(Dispatchers.IO) {
            val port = if (preferDotPort && profile.dotHostname.isNotBlank()) 853 else 443
            val host = profile.primaryIp.ifBlank { extractHostFromUrl(profile.dohUrl) }
            probeTcp(host, port, 1200) ?: probeTcp(host, 53, 1200)
        }

    suspend fun pickFastestProfile(
        candidates: List<DnsServerProfile>,
        preferDotPort: Boolean,
        gamePackageName: String = ""
    ): DnsServerProfile = coroutineScope {
        val concrete = candidates.filter { it.id != "auto_fastest" }
        if (concrete.isEmpty()) return@coroutineScope candidates.first()

        val testDomain = SplitDnsRules.probeDomainForGame(gamePackageName)
        val dnsQuery = DnsPacketCodec.buildDomainQueryPacket(testDomain)

        val results = concrete.map { profile ->
            async(Dispatchers.IO) {
                val start = SystemClock.elapsedRealtime()
                val reply = if (preferDotPort && profile.dotHostname.isNotBlank()) {
                    probeResolver.resolveViaDoT(profile.dotHostname, profile.primaryIp, dnsQuery)
                } else {
                    probeResolver.resolveViaDoH(profile.dohUrl, dnsQuery)
                }
                val elapsed = (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
                val valid = reply != null && DnsPacketCodec.hasValidNonSinkholeAnswer(reply)
                val fallbackRtt = if (valid) elapsed else (quickProbeMs(profile, preferDotPort) ?: Int.MAX_VALUE)
                Triple(profile, valid, fallbackRtt)
            }
        }.awaitAll()

        results.filter { it.second }.minByOrNull { it.third }?.first
            ?: results.minByOrNull { it.third }?.first
            ?: concrete.first()
    }

    suspend fun raceDnsProfiles(
        profiles: List<DnsServerProfile>,
        protocol: DnsProtocol,
        gamePackageName: String
    ): List<DnsBenchmarkResult> = coroutineScope {
        val domain = SplitDnsRules.probeDomainForGame(gamePackageName)
        val query = DnsPacketCodec.buildDomainQueryPacket(domain)
        val concrete = profiles.filter { it.id != "auto_fastest" }

        concrete.map { profile ->
            async(Dispatchers.IO) {
                val start = SystemClock.elapsedRealtime()
                val reply = if (protocol == DnsProtocol.DOT && profile.dotHostname.isNotBlank()) {
                    probeResolver.resolveViaDoT(profile.dotHostname, profile.primaryIp, query)
                } else if (profile.dohUrl.isNotBlank()) {
                    probeResolver.resolveViaDoH(profile.dohUrl, query)
                } else {
                    probeResolver.resolveViaUdpFallback(profile.primaryIp, query)
                }
                val rtt = (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
                val unblocked = reply != null && DnsPacketCodec.hasValidNonSinkholeAnswer(reply)
                val latency = if (reply != null) rtt else quickProbeMs(profile, protocol == DnsProtocol.DOT)
                DnsBenchmarkResult(
                    profile = profile,
                    latencyMs = latency,
                    unblocked = unblocked
                )
            }
        }.awaitAll().sortedWith(
            compareByDescending<DnsBenchmarkResult> { it.unblocked }
                .thenBy { it.latencyMs ?: Int.MAX_VALUE }
        )
    }

    suspend fun scanRegions(packageName: String): List<RegionPingResult> = coroutineScope {
        val targets = GameRegionRadar.targetsForGame(packageName)
        val raw = targets.map { target ->
            async(Dispatchers.IO) {
                val samples = mutableListOf<Int>()
                repeat(3) {
                    probeTcp(target.host, target.port, 1400)?.let { samples.add(it.coerceAtLeast(1)) }
                }
                val ping = if (samples.isNotEmpty()) samples.sorted()[samples.size / 2] else null
                val jitter = if (samples.size > 1) {
                    var sum = 0
                    for (i in 1 until samples.size) sum += abs(samples[i] - samples[i - 1])
                    (sum.toFloat() / (samples.size - 1)).roundToInt()
                } else if (samples.size == 1) 0 else null

                RegionPingResult(
                    region = target.region,
                    endpointHost = target.host,
                    pingMs = ping,
                    jitterMs = jitter,
                    isBest = false
                )
            }
        }.awaitAll()

        val bestRegion = raw.filter { it.pingMs != null }.minByOrNull { it.pingMs!! }?.region
        raw.map { it.copy(isBest = it.region == bestRegion) }
            .sortedBy { it.pingMs ?: Int.MAX_VALUE }
    }

    private fun probeTcp(host: String, port: Int, timeoutMs: Int): Int? {
        if (host.isBlank()) return null
        val socket = Socket()
        return try {
            val start = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            (SystemClock.elapsedRealtime() - start).toInt()
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun extractHostFromUrl(url: String): String {
        return url.removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
    }
}
