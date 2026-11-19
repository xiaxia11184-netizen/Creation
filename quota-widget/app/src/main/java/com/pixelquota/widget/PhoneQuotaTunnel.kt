package com.pixelquota.widget

import android.util.Base64
import java.io.Closeable
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Lets the Linux app-server resolve its HTTPS hosts through Android DNS. TLS stays end to end. */
internal class PhoneQuotaTunnel : Closeable {
    private val token = ByteArray(24).also(SecureRandom()::nextBytes)
        .joinToString("") { "%02x".format(it) }
    private val authorization = "Basic " + Base64.encodeToString(
        "quota:$token".toByteArray(), Base64.NO_WRAP
    )
    private val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0), 8) }
    private val workers = Executors.newCachedThreadPool()
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    private val clients = java.util.concurrent.Semaphore(8)
    val url = "http://quota:$token@127.0.0.1:${server.localPort}"

    init {
        workers.execute {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                if (!clients.tryAcquire()) {
                    client.close()
                    continue
                }
                sockets.add(client)
                if (runCatching { workers.execute { connect(client) } }.isFailure) {
                    sockets.remove(client)
                    clients.release()
                    client.close()
                }
            }
        }
    }

    private fun connect(client: Socket) {
        try {
            client.soTimeout = 5000
            val input = client.getInputStream().buffered()
            val request = line(input).split(' ')
            val host = request.getOrNull(1)?.removeSuffix(":443")
            if (request.size != 3 || request[0] != "CONNECT" ||
                host !in allowedHosts || request[1] != "$host:443"
            ) return

            var authorized = false
            repeat(32) {
                val header = line(input)
                if (header.isEmpty()) {
                    if (authorized) relay(client, input, requireNotNull(host))
                    return
                }
                if (header.substringBefore(':').equals("Proxy-Authorization", ignoreCase = true)) {
                    val value = header.substringAfter(':').trim()
                    authorized = MessageDigest.isEqual(value.toByteArray(), authorization.toByteArray())
                }
            }
        } catch (_: Exception) {
            // The client sees a failed connection and handles it through the app-server RPC.
        } finally {
            sockets.remove(client)
            clients.release()
            client.close()
        }
    }

    private fun relay(client: Socket, input: InputStream, host: String) {
        Socket().use { upstream ->
            sockets.add(upstream)
            try {
                upstream.connect(InetSocketAddress(host, 443), 8000)
                upstream.soTimeout = 45_000
                client.soTimeout = 45_000
                val output = client.getOutputStream()
                output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                output.flush()
                workers.execute {
                    runCatching { input.copyTo(upstream.getOutputStream()) }
                    runCatching { upstream.shutdownOutput() }
                }
                upstream.getInputStream().copyTo(output)
            } finally {
                sockets.remove(upstream)
            }
        }
    }

    private fun line(input: InputStream): String {
        val text = StringBuilder()
        while (text.length < 2048) {
            val byte = input.read()
            if (byte < 0) error("Unexpected end of proxy request")
            if (byte == '\n'.code) return text.toString().removeSuffix("\r")
            text.append(byte.toChar())
        }
        error("Proxy request line too long")
    }

    override fun close() {
        runCatching { server.close() }
        sockets.forEach { runCatching { it.close() } }
        workers.shutdownNow()
    }

    private companion object {
        val allowedHosts = setOf("auth.openai.com", "chatgpt.com", "api.openai.com")
    }
}
