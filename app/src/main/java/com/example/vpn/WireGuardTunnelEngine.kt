package com.example.vpn

import android.content.Context
import android.os.SystemClock
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.config.Interface
import java.io.BufferedReader
import java.io.StringReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

class WireGuardTunnelEngine(context: Context) {

    private val appContext = context.applicationContext
    private val backend: GoBackend by lazy { GoBackend(appContext) }

    @Volatile
    var isRunning: Boolean = false
        private set

    private val tunnel = object : Tunnel {
        override fun getName(): String = "pinghook_wg"

        override fun onStateChange(newState: Tunnel.State) {
            isRunning = (newState == Tunnel.State.UP)
        }
    }

    fun start(
        rawConfig: String,
        targetPackage: String,
        isolated: Boolean,
        fallbackDnsPrimary: String,
        fallbackDnsSecondary: String
    ): Result<Unit> {
        return try {
            stop()
            val parsed = Config.parse(BufferedReader(StringReader(rawConfig)))
            val origInterface = parsed.getInterface()

            val ifaceBuilder = Interface.Builder()
                .parsePrivateKey(origInterface.keyPair.privateKey.toBase64())
                .addAddresses(origInterface.addresses)

            origInterface.listenPort.ifPresent { ifaceBuilder.setListenPort(it) }
            origInterface.mtu.ifPresent { ifaceBuilder.setMtu(it) }

            val configuredDns = origInterface.dnsServers
            if (configuredDns.isNotEmpty()) {
                ifaceBuilder.addDnsServers(configuredDns)
            } else {
                listOf(fallbackDnsPrimary, fallbackDnsSecondary)
                    .filter { it.isNotBlank() }
                    .forEach { ip ->
                        runCatching {
                            ifaceBuilder.addDnsServer(InetAddress.getByName(ip))
                        }
                    }
            }

            if (isolated && targetPackage.isNotBlank()) {
                ifaceBuilder.includeApplication(targetPackage)
            } else {
                ifaceBuilder.excludeApplication(appContext.packageName)
            }

            val rebuiltConfig = Config.Builder()
                .setInterface(ifaceBuilder.build())
                .addPeers(parsed.peers)
                .build()

            backend.setState(tunnel, Tunnel.State.UP, rebuiltConfig)
            isRunning = true
            Result.success(Unit)
        } catch (t: Throwable) {
            isRunning = false
            Result.failure(t)
        }
    }

    fun stop() {
        try {
            if (isRunning || runCatching { backend.getState(tunnel) }.getOrNull() == Tunnel.State.UP) {
                backend.setState(tunnel, Tunnel.State.DOWN, null)
            }
        } catch (_: Exception) {
        } finally {
            isRunning = false
        }
    }

    fun getTotalTransferBytes(): Long {
        return try {
            val stats = backend.getStatistics(tunnel)
            stats.totalRx() + stats.totalTx()
        } catch (_: Exception) {
            0L
        }
    }

    fun measureEndpointRtt(host: String, port: Int): Int? {
        if (host.isBlank() || port <= 0) return null
        val socket = Socket()
        return try {
            val start = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(host, port), 1500)
            (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }
}
