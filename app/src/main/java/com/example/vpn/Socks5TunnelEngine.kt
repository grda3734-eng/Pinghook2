package com.example.vpn

import android.content.Context
import org.amnezia.awg.hevtunnel.TProxyService
import java.io.File
import java.net.InetAddress

class Socks5TunnelEngine(private val context: Context) {

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(
        tunFd: Int,
        socksHost: String,
        socksPort: Int,
        username: String,
        password: String,
        mtu: Int = 1500,
        tunIpv4: String = "10.10.10.1",
        tunIpv6: String = "fd00:10:10:10::1"
    ): Boolean {
        return try {
            stop()
            val resolvedIp = runCatching {
                InetAddress.getByName(socksHost).hostAddress
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: socksHost

            val safeUser = username.replace("'", "''")
            val safePass = password.replace("'", "''")
            val authBlock = if (username.isNotBlank()) {
                """
                  username: '$safeUser'
                  password: '$safePass'
                """.trimIndent()
            } else {
                ""
            }

            val yaml = buildString {
                appendLine("tunnel:")
                appendLine("  mtu: $mtu")
                appendLine("  ipv4: $tunIpv4")
                appendLine("  ipv6: '$tunIpv6'")
                appendLine("socks5:")
                appendLine("  port: $socksPort")
                appendLine("  address: '$resolvedIp'")
                appendLine("  udp: 'udp'")
                if (authBlock.isNotEmpty()) {
                    authBlock.lines().forEach { appendLine("  $it") }
                }
                appendLine("misc:")
                appendLine("  task-stack-size: 81920")
                appendLine("  connect-timeout: 5000")
                appendLine("  read-write-timeout: 60000")
                appendLine("  log-level: warn")
            }

            val configFile = File(context.filesDir, "pinghook_socks5.yml")
            configFile.writeText(yaml)

            TProxyService.TProxyStartService(configFile.absolutePath, tunFd)
            isRunning = true
            true
        } catch (_: Throwable) {
            isRunning = false
            false
        }
    }

    fun stop() {
        try {
            if (isRunning) {
                TProxyService.TProxyStopService()
            }
        } catch (_: Throwable) {
        } finally {
            isRunning = false
        }
    }
}
