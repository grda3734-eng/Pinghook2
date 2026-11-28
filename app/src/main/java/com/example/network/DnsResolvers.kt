package com.example.network

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ProtectedSocketFactory(
    private val protectFn: (Socket) -> Boolean
) : SocketFactory() {
    private val delegate = getDefault()

    override fun createSocket(): Socket = delegate.createSocket().also { protectFn(it) }

    override fun createSocket(host: String?, port: Int): Socket =
        delegate.createSocket(host, port).also { protectFn(it) }

    override fun createSocket(
        host: String?,
        port: Int,
        localHost: InetAddress?,
        localPort: Int
    ): Socket = delegate.createSocket(host, port, localHost, localPort).also { protectFn(it) }

    override fun createSocket(host: InetAddress?, port: Int): Socket =
        delegate.createSocket(host, port).also { protectFn(it) }

    override fun createSocket(
        address: InetAddress?,
        port: Int,
        localAddress: InetAddress?,
        localPort: Int
    ): Socket = delegate.createSocket(address, port, localAddress, localPort).also { protectFn(it) }
}

class EncryptedDnsResolver(
    private val protectSocket: (Socket) -> Boolean,
    private val protectDatagram: (DatagramSocket) -> Boolean,
    private val timeoutMs: Long = 4000L
) {
    private val dnsMessageMediaType = "application/dns-message".toMediaType()

    private val okHttpClient = OkHttpClient.Builder()
        .socketFactory(ProtectedSocketFactory(protectSocket))
        .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun resetConnections() {
        try {
            okHttpClient.connectionPool.evictAll()
        } catch (_: Exception) {
        }
    }

    fun resolveViaDoH(dohUrl: String, query: ByteArray): ByteArray? {
        if (dohUrl.isBlank()) return null
        val request = Request.Builder()
            .url(dohUrl)
            .header("Accept", "application/dns-message")
            .post(query.toRequestBody(dnsMessageMediaType))
            .build()

        return try {
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.bytes()
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun resolveViaDoT(dotHost: String, fallbackIp: String, query: ByteArray): ByteArray? {
        val targetHost = dotHost.ifBlank { fallbackIp }
        if (targetHost.isBlank()) return null

        val timeoutInt = timeoutMs.toInt().coerceAtLeast(1000)
        var sslSocket: SSLSocket? = null
        return try {
            val baseFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val rawSocket = Socket()
            protectSocket(rawSocket)
            rawSocket.soTimeout = timeoutInt
            rawSocket.connect(java.net.InetSocketAddress(targetHost, 853), timeoutInt)

            sslSocket = baseFactory.createSocket(rawSocket, targetHost, 853, true) as SSLSocket
            sslSocket.soTimeout = timeoutInt
            sslSocket.startHandshake()

            val out = sslSocket.outputStream
            val len = query.size
            val framed = ByteArray(2 + len)
            framed[0] = ((len ushr 8) and 0xFF).toByte()
            framed[1] = (len and 0xFF).toByte()
            System.arraycopy(query, 0, framed, 2, len)
            out.write(framed)
            out.flush()

            val input = sslSocket.inputStream
            val header = ByteArray(2)
            var readHeader = 0
            while (readHeader < 2) {
                val r = input.read(header, readHeader, 2 - readHeader)
                if (r < 0) return null
                readHeader += r
            }
            val respLen = ((header[0].toInt() and 0xFF) shl 8) or (header[1].toInt() and 0xFF)
            if (respLen <= 0 || respLen > 65535) return null

            val resp = ByteArray(respLen)
            var readBody = 0
            while (readBody < respLen) {
                val r = input.read(resp, readBody, respLen - readBody)
                if (r < 0) return null
                readBody += r
            }
            resp
        } catch (_: Exception) {
            null
        } finally {
            try {
                sslSocket?.close()
            } catch (_: Exception) {
            }
        }
    }

    fun resolveViaUdpFallback(dnsIp: String, query: ByteArray): ByteArray? {
        if (dnsIp.isBlank()) return null
        val timeoutInt = timeoutMs.toInt().coerceAtLeast(1000)
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            protectDatagram(socket)
            socket.soTimeout = timeoutInt
            val addr = InetAddress.getByName(dnsIp)
            socket.send(DatagramPacket(query, query.size, addr, 53))
            val buffer = ByteArray(4096)
            val reply = DatagramPacket(buffer, buffer.size)
            socket.receive(reply)
            buffer.copyOf(reply.length)
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }
}
