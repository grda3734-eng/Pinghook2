package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DnsProtocol
import com.example.data.model.DnsServerProfile
import com.example.data.model.RelayType
import com.example.data.model.TunnelState
import com.example.network.DnsPacketCodec
import com.example.network.EncryptedDnsResolver
import com.example.network.NetworkDiagnostics
import com.example.network.RelaySupport
import com.example.network.SplitDnsRules
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PingHookVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_UPDATE_ROUTE = "com.example.vpn.ACTION_UPDATE_ROUTE"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"

        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_ISOLATED = "extra_isolated"
        const val EXTRA_SPLIT_DNS = "extra_split_dns"
        const val EXTRA_LOW_LATENCY_WIFI = "extra_low_latency_wifi"
        const val EXTRA_PROTOCOL = "extra_protocol"
        const val EXTRA_DNS_NAME = "extra_dns_name"
        const val EXTRA_DOH_URL = "extra_doh_url"
        const val EXTRA_DOT_HOST = "extra_dot_host"
        const val EXTRA_FALLBACK_IP = "extra_fallback_ip"
        const val EXTRA_SECONDARY_IP = "extra_secondary_ip"
        const val EXTRA_INITIAL_PING = "extra_initial_ping"

        const val EXTRA_RELAY_NAME = "extra_relay_name"
        const val EXTRA_RELAY_TYPE = "extra_relay_type"
        const val EXTRA_RELAY_HOST = "extra_relay_host"
        const val EXTRA_RELAY_PORT = "extra_relay_port"
        const val EXTRA_RELAY_USER = "extra_relay_user"
        const val EXTRA_RELAY_PASS = "extra_relay_pass"
        const val EXTRA_RELAY_RAW_CONFIG = "extra_relay_raw_config"

        private const val CHANNEL_ID = "pinghook_tunnel_channel"
        private const val NOTIFICATION_ID = 2501
        private const val VIRTUAL_TUN_IPV4 = "10.10.10.1"
        private const val VIRTUAL_DNS_IPV4 = "10.10.10.2"
        private const val VIRTUAL_TUN_IPV6 = "fd00:10:10:10::1"
        private const val VIRTUAL_DNS_IPV6 = "fd00:10:10:10::2"

        private const val FAST_LOCAL_DOH = "https://cloudflare-dns.com/dns-query"
        private const val FAST_LOCAL_DOT = "one.one.one.one"
        private const val FAST_LOCAL_IP = "1.1.1.1"
        private const val FAST_LOCAL_SECONDARY_IP = "1.0.0.1"
        private const val DNS_CACHE_TTL_MS = 45_000L
        private const val DNS_CACHE_MAX_ENTRIES = 512
    }

    private data class CachedDnsEntry(
        val response: ByteArray,
        val expiresAtElapsedMs: Long
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private var pingMonitorJob: Job? = null
    private var wifiLowLatencyLock: WifiManager.WifiLock? = null
    private val writeMutex = Mutex()
    private val diagnostics = NetworkDiagnostics()
    private val dnsCache = ConcurrentHashMap<String, CachedDnsEntry>()

    private lateinit var resolver: EncryptedDnsResolver
    private lateinit var wireGuardEngine: WireGuardTunnelEngine
    private lateinit var socks5Engine: Socks5TunnelEngine

    @Volatile private var activePackageName: String = ""
    @Volatile private var activeAppName: String = "Game"
    @Volatile private var activeIsolated: Boolean = true
    @Volatile private var activeSplitDns: Boolean = true
    @Volatile private var activeLowLatencyWifi: Boolean = true
    @Volatile private var activeProtocol: DnsProtocol = DnsProtocol.DOH
    @Volatile private var activeDnsName: String = "Radar DoH"
    @Volatile private var activeDohUrl: String = ""
    @Volatile private var activeDotHost: String = ""
    @Volatile private var activeFallbackIp: String = "10.202.10.202"
    @Volatile private var activeSecondaryIp: String = "10.202.10.102"
    @Volatile private var activeRelayName: String? = null
    @Volatile private var activeRelayType: RelayType = RelayType.SOCKS5
    @Volatile private var activeRelayHost: String = ""
    @Volatile private var activeRelayPort: Int = 0
    @Volatile private var activeRelayUser: String = ""
    @Volatile private var activeRelayPass: String = ""
    @Volatile private var activeIpv6Protected: Boolean = true
    @Volatile private var activeFullTrafficRouted: Boolean = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        resolver = EncryptedDnsResolver(
            protectSocket = { socket -> protect(socket) },
            protectDatagram = { datagram -> protect(datagram) }
        )
        wireGuardEngine = WireGuardTunnelEngine(this)
        socks5Engine = Socks5TunnelEngine(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopTunnelAndSelf()
            return START_NOT_STICKY
        }

        if (intent.action == ACTION_UPDATE_ROUTE) {
            handleRouteHotSwap(intent)
            return START_STICKY
        }

        activePackageName = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        activeAppName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { "Game" }
        activeIsolated = intent.getBooleanExtra(EXTRA_ISOLATED, true)
        activeSplitDns = intent.getBooleanExtra(EXTRA_SPLIT_DNS, true)
        activeLowLatencyWifi = intent.getBooleanExtra(EXTRA_LOW_LATENCY_WIFI, true)
        activeProtocol = DnsProtocol.fromKey(intent.getStringExtra(EXTRA_PROTOCOL))
        activeDnsName = intent.getStringExtra(EXTRA_DNS_NAME).orEmpty().ifBlank { "Radar DoH" }
        activeDohUrl = intent.getStringExtra(EXTRA_DOH_URL).orEmpty()
        activeDotHost = intent.getStringExtra(EXTRA_DOT_HOST).orEmpty()
        activeFallbackIp = intent.getStringExtra(EXTRA_FALLBACK_IP).orEmpty().ifBlank { "10.202.10.202" }
        activeSecondaryIp = intent.getStringExtra(EXTRA_SECONDARY_IP).orEmpty()
        val initialPing = intent.getIntExtra(EXTRA_INITIAL_PING, 42)

        activeRelayName = intent.getStringExtra(EXTRA_RELAY_NAME)?.takeIf { it.isNotBlank() }
        activeRelayType = RelayType.fromKey(intent.getStringExtra(EXTRA_RELAY_TYPE))
        activeRelayHost = intent.getStringExtra(EXTRA_RELAY_HOST).orEmpty()
        activeRelayPort = intent.getIntExtra(EXTRA_RELAY_PORT, 0)
        activeRelayUser = intent.getStringExtra(EXTRA_RELAY_USER).orEmpty()
        activeRelayPass = intent.getStringExtra(EXTRA_RELAY_PASS).orEmpty()
        val relayRawConfig = intent.getStringExtra(EXTRA_RELAY_RAW_CONFIG).orEmpty()

        val initialNotification = buildNotification(
            appName = activeAppName,
            protocol = activeProtocol,
            pingMs = initialPing,
            splitDns = activeSplitDns,
            fullTrafficRouted = activeRelayName != null
        )
        startForegroundCompat(initialNotification)

        startTunnel(
            relayRawConfig = relayRawConfig,
            initialPing = initialPing
        )

        return START_STICKY
    }

    private fun handleRouteHotSwap(intent: Intent) {
        if (vpnInterface == null && !wireGuardEngine.isRunning) {
            return
        }
        activeProtocol = DnsProtocol.fromKey(intent.getStringExtra(EXTRA_PROTOCOL))
        activeDnsName = intent.getStringExtra(EXTRA_DNS_NAME).orEmpty().ifBlank { activeDnsName }
        activeDohUrl = intent.getStringExtra(EXTRA_DOH_URL).orEmpty()
        activeDotHost = intent.getStringExtra(EXTRA_DOT_HOST).orEmpty()
        activeFallbackIp = intent.getStringExtra(EXTRA_FALLBACK_IP).orEmpty().ifBlank { activeFallbackIp }
        activeSecondaryIp = intent.getStringExtra(EXTRA_SECONDARY_IP).orEmpty()
        activeLowLatencyWifi = intent.getBooleanExtra(EXTRA_LOW_LATENCY_WIFI, activeLowLatencyWifi)
        val newPing = intent.getIntExtra(EXTRA_INITIAL_PING, 42)

        dnsCache.clear()
        resolver.resetConnections()
        val wifiLockHeld = acquireLowLatencyWifiLock(activeLowLatencyWifi)

        TunnelStateHolder.updateState(
            this,
            TunnelState.Connected(
                packageName = activePackageName,
                appName = activeAppName,
                protocol = activeProtocol,
                dnsName = activeDnsName,
                pingMs = newPing,
                isolated = activeIsolated,
                splitDns = activeSplitDns,
                relayName = activeRelayName,
                lowLatencyWifiActive = wifiLockHeld,
                ipv6Protected = activeIpv6Protected,
                fullTrafficRouted = activeFullTrafficRouted
            )
        )

        val notifManager = getSystemService(NotificationManager::class.java)
        notifManager?.notify(
            NOTIFICATION_ID,
            buildNotification(activeAppName, activeProtocol, newPing, activeSplitDns, activeFullTrafficRouted)
        )
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireLowLatencyWifiLock(enabled: Boolean): Boolean {
        releaseLowLatencyWifiLock()
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return false
            @Suppress("DEPRECATION")
            val lock = wifiManager.createWifiLock(
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY,
                "PingHook:LowLatencyWifi"
            ).apply {
                setReferenceCounted(false)
                acquire()
            }
            wifiLowLatencyLock = lock
            lock.isHeld
        } catch (_: Exception) {
            false
        }
    }

    private fun releaseLowLatencyWifiLock() {
        try {
            if (wifiLowLatencyLock?.isHeld == true) {
                wifiLowLatencyLock?.release()
            }
        } catch (_: Exception) {
        } finally {
            wifiLowLatencyLock = null
        }
    }

    private fun startTunnel(
        relayRawConfig: String,
        initialPing: Int
    ) {
        packetLoopJob?.cancel()
        pingMonitorJob?.cancel()
        socks5Engine.stop()
        wireGuardEngine.stop()
        closeTun()
        dnsCache.clear()
        resolver.resetConnections()

        val wifiLockHeld = acquireLowLatencyWifiLock(activeLowLatencyWifi)

        val isWireGuardRelay = activeRelayName != null &&
            activeRelayType == RelayType.WIREGUARD_CONF &&
            relayRawConfig.isNotBlank()

        if (isWireGuardRelay) {
            val wgResult = wireGuardEngine.start(
                rawConfig = relayRawConfig,
                targetPackage = activePackageName,
                isolated = activeIsolated,
                fallbackDnsPrimary = activeFallbackIp,
                fallbackDnsSecondary = activeSecondaryIp
            )
            if (wgResult.isSuccess) {
                activeIpv6Protected = true
                activeFullTrafficRouted = true
                publishConnectedAndMonitor(initialPing, wifiLockHeld)
                return
            }
            // If WireGuard fails to establish, fall through cleanly to encrypted DNS tunnel
        }

        val isSocks5Relay = activeRelayName != null &&
            activeRelayType == RelayType.SOCKS5 &&
            activeRelayHost.isNotBlank() &&
            activeRelayPort > 0

        val builder = Builder()
            .setSession("PingHook • $activeAppName")
            .setMtu(1500)
            .addAddress(VIRTUAL_TUN_IPV4, 32)

        val ipv6Configured = try {
            builder.addAddress(VIRTUAL_TUN_IPV6, 128)
            true
        } catch (_: Exception) {
            false
        }

        if (isSocks5Relay) {
            builder.addRoute("0.0.0.0", 0)
            builder.addDnsServer(activeFallbackIp)
            if (activeSecondaryIp.isNotBlank() && activeSecondaryIp != activeFallbackIp) {
                runCatching { builder.addDnsServer(activeSecondaryIp) }
            }
            if (ipv6Configured) {
                runCatching {
                    builder.addRoute("::", 0)
                    builder.addDnsServer("2606:4700:4700::1111")
                }
            }
        } else {
            builder.addRoute(VIRTUAL_DNS_IPV4, 32)
            builder.addDnsServer(VIRTUAL_DNS_IPV4)
            if (ipv6Configured) {
                runCatching {
                    builder.addRoute(VIRTUAL_DNS_IPV6, 128)
                    builder.addDnsServer(VIRTUAL_DNS_IPV6)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        if (activeIsolated && activePackageName.isNotBlank()) {
            try {
                builder.addAllowedApplication(activePackageName)
            } catch (_: Exception) {
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (_: Exception) {
                }
            }
        } else {
            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
            }
        }

        val established = try {
            builder.establish()
        } catch (_: Exception) {
            null
        }

        if (established == null) {
            releaseLowLatencyWifiLock()
            TunnelStateHolder.updateState(this, TunnelState.Idle)
            stopSelf()
            return
        }

        vpnInterface = established
        activeIpv6Protected = ipv6Configured

        if (isSocks5Relay) {
            val started = socks5Engine.start(
                tunFd = established.fd,
                socksHost = activeRelayHost,
                socksPort = activeRelayPort,
                username = activeRelayUser,
                password = activeRelayPass,
                mtu = 1500,
                tunIpv4 = VIRTUAL_TUN_IPV4,
                tunIpv6 = VIRTUAL_TUN_IPV6
            )
            if (started) {
                activeFullTrafficRouted = true
                publishConnectedAndMonitor(initialPing, wifiLockHeld)
                return
            } else {
                // Re-establish clean dual-stack DNS-only TUN if native hev-socks5-tunnel couldn't start
                closeTun()
                startDnsOnlyFallbackTun(wifiLockHeld, initialPing, ipv6Configured)
                return
            }
        }

        activeFullTrafficRouted = false
        publishConnectedAndMonitor(initialPing, wifiLockHeld)

        packetLoopJob = serviceScope.launch {
            runDnsProxyLoop(
                tunFd = established,
                useSocks5DnsFallback = false
            )
        }
    }

    private fun startDnsOnlyFallbackTun(
        wifiLockHeld: Boolean,
        initialPing: Int,
        ipv6Configured: Boolean
    ) {
        val builder = Builder()
            .setSession("PingHook • $activeAppName")
            .setMtu(1500)
            .addAddress(VIRTUAL_TUN_IPV4, 32)
            .addRoute(VIRTUAL_DNS_IPV4, 32)
            .addDnsServer(VIRTUAL_DNS_IPV4)

        if (ipv6Configured) {
            runCatching {
                builder.addAddress(VIRTUAL_TUN_IPV6, 128)
                builder.addRoute(VIRTUAL_DNS_IPV6, 128)
                builder.addDnsServer(VIRTUAL_DNS_IPV6)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }
        if (activeIsolated && activePackageName.isNotBlank()) {
            runCatching { builder.addAllowedApplication(activePackageName) }
                .onFailure { runCatching { builder.addDisallowedApplication(packageName) } }
        } else {
            runCatching { builder.addDisallowedApplication(packageName) }
        }

        val tun = runCatching { builder.establish() }.getOrNull()
        if (tun == null) {
            releaseLowLatencyWifiLock()
            TunnelStateHolder.updateState(this, TunnelState.Idle)
            stopSelf()
            return
        }
        vpnInterface = tun
        activeFullTrafficRouted = false
        publishConnectedAndMonitor(initialPing, wifiLockHeld)
        packetLoopJob = serviceScope.launch {
            runDnsProxyLoop(tunFd = tun, useSocks5DnsFallback = activeRelayType == RelayType.SOCKS5)
        }
    }

    private fun publishConnectedAndMonitor(
        initialPing: Int,
        wifiLockHeld: Boolean
    ) {
        TunnelStateHolder.updateState(
            this,
            TunnelState.Connected(
                packageName = activePackageName,
                appName = activeAppName,
                protocol = activeProtocol,
                dnsName = activeDnsName,
                pingMs = initialPing,
                isolated = activeIsolated,
                splitDns = activeSplitDns,
                relayName = activeRelayName,
                lowLatencyWifiActive = wifiLockHeld,
                ipv6Protected = activeIpv6Protected,
                fullTrafficRouted = activeFullTrafficRouted
            )
        )

        pingMonitorJob = serviceScope.launch {
            while (isActive) {
                val profile = DnsServerProfile(
                    id = "active",
                    name = activeDnsName,
                    subtitle = "",
                    dohUrl = activeDohUrl,
                    dotHostname = activeDotHost,
                    primaryIp = activeFallbackIp,
                    secondaryIp = activeSecondaryIp.ifBlank { activeFallbackIp }
                )

                val livePing = when {
                    wireGuardEngine.isRunning -> {
                        wireGuardEngine.measureEndpointRtt(activeRelayHost, activeRelayPort)
                            ?: initialPing
                    }
                    socks5Engine.isRunning -> {
                        RelaySupport.testSocks5Handshake(
                            host = activeRelayHost,
                            port = activeRelayPort,
                            username = activeRelayUser,
                            password = activeRelayPass,
                            protectSocket = { socket -> protect(socket) }
                        ) ?: initialPing
                    }
                    else -> {
                        diagnostics.quickProbeMs(
                            profile = profile,
                            preferDotPort = activeProtocol == DnsProtocol.DOT
                        ) ?: initialPing
                    }
                }

                TunnelStateHolder.updateState(
                    this@PingHookVpnService,
                    TunnelState.Connected(
                        packageName = activePackageName,
                        appName = activeAppName,
                        protocol = activeProtocol,
                        dnsName = activeDnsName,
                        pingMs = livePing,
                        isolated = activeIsolated,
                        splitDns = activeSplitDns,
                        relayName = activeRelayName,
                        lowLatencyWifiActive = wifiLockHeld,
                        ipv6Protected = activeIpv6Protected,
                        fullTrafficRouted = activeFullTrafficRouted
                    )
                )

                val notifManager = getSystemService(NotificationManager::class.java)
                notifManager?.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        appName = activeAppName,
                        protocol = activeProtocol,
                        pingMs = livePing,
                        splitDns = activeSplitDns,
                        fullTrafficRouted = activeFullTrafficRouted
                    )
                )

                delay(5000)
            }
        }
    }

    private suspend fun runDnsProxyLoop(
        tunFd: ParcelFileDescriptor,
        useSocks5DnsFallback: Boolean
    ) {
        val input = FileInputStream(tunFd.fileDescriptor)
        val output = FileOutputStream(tunFd.fileDescriptor)
        val buffer = ByteArray(32767)

        while (serviceScope.isActive) {
            val readLen = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }

            if (readLen <= 0) {
                delay(10)
                continue
            }

            val parsed = DnsPacketCodec.parseUdpDns(buffer, readLen) ?: continue
            serviceScope.launch {
                val domain = DnsPacketCodec.extractQueryDomain(parsed.dnsPayload)
                val cacheKey = DnsPacketCodec.extractQueryCacheKey(parsed.dnsPayload)
                val now = SystemClock.elapsedRealtime()

                if (cacheKey != null) {
                    val cached = dnsCache[cacheKey]
                    if (cached != null && now < cached.expiresAtElapsedMs) {
                        val rewritten = DnsPacketCodec.rewriteTransactionId(cached.response, parsed.dnsPayload)
                        val responsePacket = DnsPacketCodec.buildUdpDnsResponse(parsed, rewritten)
                        writeMutex.withLock {
                            runCatching {
                                output.write(responsePacket)
                                output.flush()
                            }
                        }
                        return@launch
                    }
                }

                val useAntiSanctionPath = !activeSplitDns || SplitDnsRules.isSanctionedOrAuthDomain(domain)
                val targetDoh = if (useAntiSanctionPath) activeDohUrl else FAST_LOCAL_DOH
                val targetDot = if (useAntiSanctionPath) activeDotHost else FAST_LOCAL_DOT
                val targetIp = if (useAntiSanctionPath) activeFallbackIp else FAST_LOCAL_IP
                val altIp = if (useAntiSanctionPath) activeSecondaryIp else FAST_LOCAL_SECONDARY_IP

                val dnsReply = (if (useSocks5DnsFallback && useAntiSanctionPath && activeRelayHost.isNotBlank()) {
                    RelaySupport.resolveDnsOverSocks5Tcp(
                        relayHost = activeRelayHost,
                        relayPort = activeRelayPort,
                        username = activeRelayUser,
                        password = activeRelayPass,
                        dnsTargetIp = targetIp,
                        dnsQuery = parsed.dnsPayload,
                        protectSocket = { socket -> protect(socket) }
                    )
                } else null) ?: when (activeProtocol) {
                    DnsProtocol.DOH -> {
                        resolver.resolveViaDoH(targetDoh, parsed.dnsPayload)
                            ?: resolver.resolveViaDoT(targetDot, targetIp, parsed.dnsPayload)
                            ?: resolver.resolveViaUdpFallback(targetIp, parsed.dnsPayload)
                            ?: altIp.takeIf { it.isNotBlank() && it != targetIp }
                                ?.let { resolver.resolveViaUdpFallback(it, parsed.dnsPayload) }
                    }
                    DnsProtocol.DOT -> {
                        resolver.resolveViaDoT(targetDot, targetIp, parsed.dnsPayload)
                            ?: resolver.resolveViaDoH(targetDoh, parsed.dnsPayload)
                            ?: resolver.resolveViaUdpFallback(targetIp, parsed.dnsPayload)
                            ?: altIp.takeIf { it.isNotBlank() && it != targetIp }
                                ?.let { resolver.resolveViaUdpFallback(it, parsed.dnsPayload) }
                    }
                } ?: return@launch

                if (cacheKey != null) {
                    if (dnsCache.size >= DNS_CACHE_MAX_ENTRIES) {
                        dnsCache.clear()
                    }
                    dnsCache[cacheKey] = CachedDnsEntry(
                        response = dnsReply,
                        expiresAtElapsedMs = SystemClock.elapsedRealtime() + DNS_CACHE_TTL_MS
                    )
                }

                val responsePacket = DnsPacketCodec.buildUdpDnsResponse(parsed, dnsReply)
                writeMutex.withLock {
                    try {
                        output.write(responsePacket)
                        output.flush()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun buildNotification(
        appName: String,
        protocol: DnsProtocol,
        pingMs: Int,
        splitDns: Boolean,
        fullTrafficRouted: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, PingHookVpnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val modeLabel = when {
            fullTrafficRouted && activeRelayName != null -> "${activeRelayType.label} • IPv4/IPv6"
            splitDns -> "${protocol.label} Split • IPv6"
            else -> "${protocol.label} • IPv6"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pinghook)
            .setContentTitle(getString(R.string.notif_title, appName))
            .setContentText(getString(R.string.notif_body, modeLabel, pingMs))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, getString(R.string.stop_tunnel), stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun closeTun() {
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        } finally {
            vpnInterface = null
        }
    }

    private fun stopTunnelAndSelf() {
        packetLoopJob?.cancel()
        pingMonitorJob?.cancel()
        socks5Engine.stop()
        wireGuardEngine.stop()
        dnsCache.clear()
        releaseLowLatencyWifiLock()
        closeTun()
        TunnelStateHolder.updateState(this, TunnelState.Idle)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopTunnelAndSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        packetLoopJob?.cancel()
        pingMonitorJob?.cancel()
        socks5Engine.stop()
        wireGuardEngine.stop()
        dnsCache.clear()
        releaseLowLatencyWifiLock()
        closeTun()
        serviceScope.cancel()
        TunnelStateHolder.updateState(this, TunnelState.Idle)
        super.onDestroy()
    }
}
