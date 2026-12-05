package com.example.domain

import com.example.data.model.ProjectAsset
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LanPreviewServer(
    private val contentProvider: () -> Pair<String, List<ProjectAsset>>,
) {
    private val running = AtomicBoolean(false)
    @Volatile
    private var serverSocket: ServerSocket? = null
    private val executor = Executors.newCachedThreadPool()

    @Volatile
    var currentUrl: String? = null
        private set

    val isRunning: Boolean
        get() = running.get()

    @Synchronized
    fun start(): String {
        if (running.get() && currentUrl != null) {
            return currentUrl!!
        }
        stop()

        val socket = openPreferredSocket()
        serverSocket = socket
        running.set(true)

        val ip = resolveDeviceIpv4Address()
        val url = "http://$ip:${socket.localPort}"
        currentUrl = url

        executor.execute {
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    executor.execute { handleClient(client) }
                } catch (_: Throwable) {
                    if (!running.get()) break
                }
            }
        }
        return url
    }

    @Synchronized
    fun stop() {
        running.set(false)
        currentUrl = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun openPreferredSocket(): ServerSocket {
        for (port in 8080..8099) {
            val s = runCatching {
                ServerSocket(port).apply { reuseAddress = true }
            }.getOrNull()
            if (s != null) return s
        }
        return ServerSocket(0).apply { reuseAddress = true }
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            runCatching {
                sock.soTimeout = 5000
                val reader = BufferedReader(InputStreamReader(BufferedInputStream(sock.getInputStream()), Charsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                }

                val parts = requestLine.split(" ")
                val rawTarget = parts.getOrNull(1).orEmpty()
                val rawPath = rawTarget.substringBefore('?').substringBefore('#')
                val decoded = runCatching { URLDecoder.decode(rawPath, "UTF-8") }.getOrDefault(rawPath)
                val cleanPath = decoded.trimStart('/').removePrefix("./")

                val (entryHtml, assets) = contentProvider()
                val out = sock.getOutputStream()

                if (cleanPath.isEmpty() || cleanPath.equals("index.html", ignoreCase = true)) {
                    val body = entryHtml.toByteArray(Charsets.UTF_8)
                    writeHttpResponse(out, 200, "OK", "text/html; charset=utf-8", body)
                    return
                }

                val matched = assets.firstOrNull {
                    it.path.trimStart('/').equals(cleanPath, ignoreCase = true)
                } ?: assets.firstOrNull {
                    it.path.trimStart('/').endsWith("/$cleanPath", ignoreCase = true)
                }

                if (matched != null) {
                    val bytes = ZipArchiveManager.assetToBytes(matched)
                    if (bytes != null) {
                        val contentType = resolveContentType(matched.path, matched.mimeType)
                        writeHttpResponse(out, 200, "OK", contentType, bytes)
                        return
                    }
                }

                val notFound = "404 Not Found: /$cleanPath".toByteArray(Charsets.UTF_8)
                writeHttpResponse(out, 404, "Not Found", "text/plain; charset=utf-8", notFound)
            }
        }
    }

    private fun writeHttpResponse(
        out: java.io.OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
    ) {
        val headers = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun resolveContentType(path: String, fallbackMime: String): String {
        val lower = path.lowercase(Locale.US)
        return when {
            lower.endsWith(".html") || lower.endsWith(".htm") -> "text/html; charset=utf-8"
            lower.endsWith(".css") -> "text/css; charset=utf-8"
            lower.endsWith(".js") || lower.endsWith(".mjs") -> "application/javascript; charset=utf-8"
            lower.endsWith(".json") || lower.endsWith(".webmanifest") -> "application/json; charset=utf-8"
            lower.endsWith(".svg") -> "image/svg+xml"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".woff2") -> "font/woff2"
            lower.endsWith(".woff") -> "font/woff"
            lower.endsWith(".ttf") -> "font/ttf"
            lower.endsWith(".pdf") -> "application/pdf"
            else -> fallbackMime.ifBlank { "application/octet-stream" }
        }
    }

    companion object {
        fun resolveDeviceIpv4Address(): String {
            return runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                val candidates = mutableListOf<Pair<Int, String>>()
                for (iface in ifaces) {
                    if (!iface.isUp || iface.isLoopback) continue
                    val name = iface.name.lowercase(Locale.US)
                    val priority = when {
                        name.startsWith("wlan") || name.startsWith("wifi") -> 0
                        name.startsWith("ap") -> 1
                        name.startsWith("eth") -> 2
                        else -> 3
                    }
                    val addrs = iface.inetAddresses?.toList().orEmpty()
                    for (addr in addrs) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                            val host = addr.hostAddress.orEmpty()
                            if (host.isNotBlank()) candidates.add(priority to host)
                        }
                    }
                }
                candidates.minByOrNull { it.first }?.second ?: "127.0.0.1"
            }.getOrDefault("127.0.0.1")
        }
    }
}
