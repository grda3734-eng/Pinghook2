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

        private const val CHANNEL_ID = "pinghook_tunnel_channel"
        private const val NOTIFICATION_ID = 2501
        private const val VIRTUAL_TUN_IP = "10.10.10.1"
        private const val VIRTUAL_DNS_IP = "10.10.10.2"

        private const val FAST_LOCAL_DOH = "https://cloudflare-dns.com/dns-query"
        private const val FAST_LOCAL_DOT = "one.one.one.one"
        private const val FAST_LOCAL_IP = "1.1.1.1"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private var pingMonitorJob: Job? = null
    private var wifiLowLatencyLock: WifiManager.WifiLock? = null
    private val writeMutex = Mutex()
    private val diagnostics = NetworkDiagnostics()

    private lateinit var resolver: EncryptedDnsResolver

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        resolver = EncryptedDnsResolver(
            protectSocket = { socket -> protect(socket) },
            protectDatagram = { datagram -> protect(datagram) }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopTunnelAndSelf()
            return START_NOT_STICKY
        }

        val targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val appName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { "Game" }
        val isolated = intent.getBooleanExtra(EXTRA_ISOLATED, true)
        val splitDns = intent.getBooleanExtra(EXTRA_SPLIT_DNS, true)
        val lowLatencyWifi = intent.getBooleanExtra(EXTRA_LOW_LATENCY_WIFI, true)
        val protocol = DnsProtocol.fromKey(intent.getStringExtra(EXTRA_PROTOCOL))
        val dnsName = intent.getStringExtra(EXTRA_DNS_NAME).orEmpty().ifBlank { "Radar DoH" }
        val dohUrl = intent.getStringExtra(EXTRA_DOH_URL).orEmpty()
        val dotHost = intent.getStringExtra(EXTRA_DOT_HOST).orEmpty()
        val fallbackIp = intent.getStringExtra(EXTRA_FALLBACK_IP).orEmpty().ifBlank { "10.202.10.202" }
        val secondaryIp = intent.getStringExtra(EXTRA_SECONDARY_IP).orEmpty()
        val initialPing = intent.getIntExtra(EXTRA_INITIAL_PING, 42)

        val relayName = intent.getStringExtra(EXTRA_RELAY_NAME)?.takeIf { it.isNotBlank() }
        val relayType = RelayType.fromKey(intent.getStringExtra(EXTRA_RELAY_TYPE))
        val relayHost = intent.getStringExtra(EXTRA_RELAY_HOST).orEmpty()
        val relayPort = intent.getIntExtra(EXTRA_RELAY_PORT, 0)
        val relayUser = intent.getStringExtra(EXTRA_RELAY_USER).orEmpty()
        val relayPass = intent.getStringExtra(EXTRA_RELAY_PASS).orEmpty()

        val initialNotification = buildNotification(
            appName = appName,
            protocol = protocol,
            pingMs = initialPing,
            splitDns = splitDns
        )
        startForegroundCompat(initialNotification)

        startTunnel(
            targetPackage = targetPackage,
            appName = appName,
            isolated = isolated,
            splitDns = splitDns,
            lowLatencyWifi = lowLatencyWifi,
            protocol = protocol,
            dnsName = dnsName,
            dohUrl = dohUrl,
            dotHost = dotHost,
            fallbackIp = fallbackIp,
            secondaryIp = secondaryIp,
            relayName = relayName,
            relayType = relayType,
            relayHost = relayHost,
            relayPort = relayPort,
            relayUser = relayUser,
            relayPass = relayPass,
            initialPing = initialPing
        )

        return START_STICKY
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
        targetPackage: String,
        appName: String,
        isolated: Boolean,
        splitDns: Boolean,
        lowLatencyWifi: Boolean,
        protocol: DnsProtocol,
        dnsName: String,
        dohUrl: String,
        dotHost: String,
        fallbackIp: String,
        secondaryIp: String,
        relayName: String?,
        relayType: RelayType,
        relayHost: String,
        relayPort: Int,
        relayUser: String,
        relayPass: String,
        initialPing: Int
    ) {
        packetLoopJob?.cancel()
        pingMonitorJob?.cancel()
        closeTun()

        val wifiLockHeld = acquireLowLatencyWifiLock(lowLatencyWifi)

        val builder = Builder()
            .setSession("PingHook • $appName")
            .setMtu(1500)
            .addAddress(VIRTUAL_TUN_IP, 32)
            .addRoute(VIRTUAL_DNS_IP, 32)
            .addDnsServer(VIRTUAL_DNS_IP)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        if (isolated && targetPackage.isNotBlank()) {
            try {
                builder.addAllowedApplication(targetPackage)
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
        TunnelStateHolder.updateState(
            this,
            TunnelState.Connected(
                packageName = targetPackage,
                appName = appName,
                protocol = protocol,
                dnsName = dnsName,
                pingMs = initialPing,
                isolated = isolated,
                splitDns = splitDns,
                relayName = relayName,
                lowLatencyWifiActive = wifiLockHeld
            )
        )

        val useSocks5Relay = relayName != null && relayType == RelayType.SOCKS5 && relayHost.isNotBlank() && relayPort > 0

        packetLoopJob = serviceScope.launch {
            runDnsProxyLoop(
                tunFd = established,
                protocol = protocol,
                splitDns = splitDns,
                dohUrl = dohUrl,
                dotHost = dotHost,
                fallbackIp = fallbackIp,
                secondaryIp = secondaryIp,
                useSocks5Relay = useSocks5Relay,
                relayHost = relayHost,
                relayPort = relayPort,
                relayUser = relayUser,
                relayPass = relayPass
            )
        }

        val profile = DnsServerProfile(
            id = "active",
            name = dnsName,
            subtitle = "",
            dohUrl = dohUrl,
            dotHostname = dotHost,
            primaryIp = fallbackIp,
            secondaryIp = secondaryIp.ifBlank { fallbackIp }
        )

        pingMonitorJob = serviceScope.launch {
            while (isActive) {
                val livePing = if (useSocks5Relay) {
                    RelaySupport.testSocks5Handshake(
                        host = relayHost,
                        port = relayPort,
                        username = relayUser,
                        password = relayPass,
                        protectSocket = { socket -> protect(socket) }
                    ) ?: diagnostics.quickProbeMs(profile, protocol == DnsProtocol.DOT)
                    ?: initialPing
                } else {
                    diagnostics.quickProbeMs(
                        profile = profile,
                        preferDotPort = protocol == DnsProtocol.DOT
                    ) ?: initialPing
                }

                TunnelStateHolder.updateState(
                    this@PingHookVpnService,
                    TunnelState.Connected(
                        packageName = targetPackage,
                        appName = appName,
                        protocol = protocol,
                        dnsName = dnsName,
                        pingMs = livePing,
                        isolated = isolated,
                        splitDns = splitDns,
                        relayName = relayName,
                        lowLatencyWifiActive = wifiLockHeld
                    )
                )

                val notifManager = getSystemService(NotificationManager::class.java)
                notifManager?.notify(
                    NOTIFICATION_ID,
                    buildNotification(appName, protocol, livePing, splitDns)
                )

                delay(5000)
            }
        }
    }

    private suspend fun runDnsProxyLoop(
        tunFd: ParcelFileDescriptor,
        protocol: DnsProtocol,
        splitDns: Boolean,
        dohUrl: String,
        dotHost: String,
        fallbackIp: String,
        secondaryIp: String,
        useSocks5Relay: Boolean,
        relayHost: String,
        relayPort: Int,
        relayUser: String,
        relayPass: String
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

            val parsed = DnsPacketCodec.parseIpv4UdpDns(buffer, readLen) ?: continue
            serviceScope.launch {
                val domain = DnsPacketCodec.extractQueryDomain(parsed.dnsPayload)
                val useAntiSanctionPath = !splitDns || SplitDnsRules.isSanctionedOrAuthDomain(domain)

                val targetDoh = if (useAntiSanctionPath) dohUrl else FAST_LOCAL_DOH
                val targetDot = if (useAntiSanctionPath) dotHost else FAST_LOCAL_DOT
                val targetIp = if (useAntiSanctionPath) fallbackIp else FAST_LOCAL_IP
                val altIp = if (useAntiSanctionPath) secondaryIp else "1.0.0.1"

                val dnsReply = (if (useSocks5Relay && useAntiSanctionPath) {
                    RelaySupport.resolveDnsOverSocks5Tcp(
                        relayHost = relayHost,
                        relayPort = relayPort,
                        username = relayUser,
                        password = relayPass,
                        dnsTargetIp = targetIp,
                        dnsQuery = parsed.dnsPayload,
                        protectSocket = { socket -> protect(socket) }
                    )
                } else null) ?: when (protocol) {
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

                val responsePacket = DnsPacketCodec.buildIpv4UdpResponse(parsed, dnsReply)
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
        splitDns: Boolean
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

        val modeLabel = if (splitDns) "${protocol.label} Split" else protocol.label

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
        releaseLowLatencyWifiLock()
        closeTun()
        serviceScope.cancel()
        TunnelStateHolder.updateState(this, TunnelState.Idle)
        super.onDestroy()
    }
}
