package com.example.network

import android.os.SystemClock
import com.example.data.local.RelayProfileEntity
import com.example.data.model.RelayType
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ParsedWireGuardConfig(
    val endpointHost: String,
    val endpointPort: Int,
    val interfaceAddress: String,
    val privateKey: String = "",
    val publicKey: String = "",
    val dnsServers: List<String> = emptyList(),
    val mtu: Int = 1420
)

object RelaySupport {

    fun parseWireGuardConf(rawText: String): ParsedWireGuardConfig? {
        var section = ""
        var endpointHost = ""
        var endpointPort = 51820
        var address = ""
        var privateKey = ""
        var publicKey = ""
        var dnsServers = emptyList<String>()
        var mtu = 1420

        rawText.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore("#").trim()
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.lowercase()
                return@forEach
            }
            if (line.contains("=")) {
                val key = line.substringBefore("=").trim().lowercase()
                val value = line.substringAfter("=").trim()
                when (key) {
                    "endpoint" -> {
                        val lastColon = value.lastIndexOf(':')
                        if (lastColon > 0) {
                            endpointHost = value.substring(0, lastColon).trim('[', ']')
                            endpointPort = value.substring(lastColon + 1).toIntOrNull() ?: 51820
                        } else {
                            endpointHost = value.trim('[', ']')
                        }
                    }
                    "address" -> address = value
                    "privatekey" -> if (section == "[interface]" || privateKey.isBlank()) privateKey = value
                    "publickey" -> if (section == "[peer]" || publicKey.isBlank()) publicKey = value
                    "dns" -> dnsServers = value.split(',').map { it.trim() }.filter { it.isNotBlank() }
                    "mtu" -> mtu = value.toIntOrNull()?.coerceIn(1280, 1500) ?: 1420
                }
            }
        }

        if (endpointHost.isBlank() || privateKey.isBlank() || publicKey.isBlank()) return null
        return ParsedWireGuardConfig(
            endpointHost = endpointHost,
            endpointPort = endpointPort,
            interfaceAddress = address,
            privateKey = privateKey,
            publicKey = publicKey,
            dnsServers = dnsServers,
            mtu = mtu
        )
    }

    suspend fun testRelayLatencyMs(relay: RelayProfileEntity): Int? = withContext(Dispatchers.IO) {
        if (RelayType.fromKey(relay.type) == RelayType.SOCKS5) {
            testSocks5Handshake(
                host = relay.host,
                port = relay.port,
                username = relay.username,
                password = relay.password
            )
        } else {
            probeTcpEndpoint(relay.host, relay.port)
        }
    }

    fun testSocks5Handshake(
        host: String,
        port: Int,
        username: String,
        password: String,
        protectSocket: ((Socket) -> Boolean)? = null
    ): Int? {
        if (host.isBlank() || port <= 0) return null
        val socket = Socket()
        return try {
            protectSocket?.invoke(socket)
            socket.soTimeout = 2500
            val start = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(host, port), 2500)

            val out = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())

            val hasAuth = username.isNotBlank()
            if (hasAuth) {
                out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                out.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            out.flush()

            val ver = input.readByte().toInt() and 0xFF
            val method = input.readByte().toInt() and 0xFF
            if (ver != 0x05 || method == 0xFF) return null

            if (method == 0x02) {
                val uBytes = username.toByteArray(Charsets.UTF_8)
                val pBytes = password.toByteArray(Charsets.UTF_8)
                val auth = ByteArray(3 + uBytes.size + pBytes.size)
                auth[0] = 0x01
                auth[1] = uBytes.size.toByte()
                System.arraycopy(uBytes, 0, auth, 2, uBytes.size)
                auth[2 + uBytes.size] = pBytes.size.toByte()
                System.arraycopy(pBytes, 0, auth, 3 + uBytes.size, pBytes.size)
                out.write(auth)
                out.flush()

                val authVer = input.readByte().toInt() and 0xFF
                val authStatus = input.readByte().toInt() and 0xFF
                if (authVer != 0x01 || authStatus != 0x00) return null
            }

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

    fun resolveDnsOverSocks5Tcp(
        relayHost: String,
        relayPort: Int,
        username: String,
        password: String,
        dnsTargetIp: String,
        dnsQuery: ByteArray,
        protectSocket: ((Socket) -> Boolean)? = null
    ): ByteArray? {
        val socket = Socket()
        return try {
            protectSocket?.invoke(socket)
            socket.soTimeout = 3500
            socket.connect(InetSocketAddress(relayHost, relayPort), 3500)
            val out = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())

            if (username.isNotBlank()) {
                out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                out.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            out.flush()

            val ver = input.readByte().toInt() and 0xFF
            val method = input.readByte().toInt() and 0xFF
            if (ver != 0x05 || method == 0xFF) return null

            if (method == 0x02) {
                val uBytes = username.toByteArray(Charsets.UTF_8)
                val pBytes = password.toByteArray(Charsets.UTF_8)
                out.writeByte(0x01)
                out.writeByte(uBytes.size)
                out.write(uBytes)
                out.writeByte(pBytes.size)
                out.write(pBytes)
                out.flush()
                if (input.readByte().toInt() != 0x01 || input.readByte().toInt() != 0x00) {
                    return null
                }
            }

            // CONNECT to dnsTargetIp:53
            val ipParts = java.net.InetAddress.getByName(dnsTargetIp).address
            if (ipParts.size != 4) return null
            out.writeByte(0x05)
            out.writeByte(0x01) // CONNECT
            out.writeByte(0x00)
            out.writeByte(0x01) // IPv4
            out.write(ipParts)
            out.writeShort(53)
            out.flush()

            val repVer = input.readByte().toInt() and 0xFF
            val repStatus = input.readByte().toInt() and 0xFF
            input.readByte() // RSV
            val atyp = input.readByte().toInt() and 0xFF
            when (atyp) {
                0x01 -> {
                    val skip = ByteArray(4); input.readFully(skip)
                }
                0x04 -> {
                    val skip = ByteArray(16); input.readFully(skip)
                }
                0x03 -> {
                    val len = input.readByte().toInt() and 0xFF
                    val skip = ByteArray(len); input.readFully(skip)
                }
            }
            input.readShort() // port
            if (repVer != 0x05 || repStatus != 0x00) return null

            // Send DNS-over-TCP (2-byte length prefix + query)
            out.writeShort(dnsQuery.size)
            out.write(dnsQuery)
            out.flush()

            val respLen = input.readUnsignedShort()
            if (respLen <= 0 || respLen > 65535) return null
            val resp = ByteArray(respLen)
            input.readFully(resp)
            resp
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun probeTcpEndpoint(host: String, port: Int): Int? {
        if (host.isBlank() || port <= 0) return null
        val socket = Socket()
        return try {
            val start = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(host, port), 2000)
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
