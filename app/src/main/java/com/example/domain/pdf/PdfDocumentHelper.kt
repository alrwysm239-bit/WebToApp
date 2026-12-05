package com.example.domain.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.Inflater

data class PdfSearchMatch(
    val pageIndex: Int,
    val snippet: String,
)

data class PdfPageText(
    val pageIndex: Int,
    val text: String,
)

/**
 * Offline, thread-safe PDF page renderer powered by Android's native [PdfRenderer].
 * Renders one page at a time under a coroutine [Mutex], uses bounded [LruCache] memory caching,
 * and surfaces password-protection ([SecurityException]) explicitly.
 */
class PdfPageRenderer(private val pdfFile: File) : AutoCloseable {
    private val mutex = Mutex()
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(4096, 20480)
    private val cache = object : LruCache<Int, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    var pageCount: Int = 0
        private set

    var openError: String? = null
        private set

    var isPasswordProtected: Boolean = false
        private set

    suspend fun open(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (renderer != null) return@withLock true
            isPasswordProtected = false
            openError = null
            val res = runCatching {
                val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(pfd)
                descriptor = pfd
                renderer = r
                pageCount = r.pageCount
            }
            res.onFailure { err ->
                if (err is SecurityException) {
                    isPasswordProtected = true
                }
                openError = err.localizedMessage ?: "Unsupported or corrupted PDF file"
            }
            res.isSuccess && pageCount > 0
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1280): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val r = renderer ?: return@withLock null
            if (pageIndex !in 0 until r.pageCount) return@withLock null
            cache.get(pageIndex)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }
            val safeWidth = targetWidthPx.coerceIn(480, 1500)
            runCatching {
                r.openPage(pageIndex).use { page ->
                    val pageW = page.width.coerceAtLeast(1)
                    val pageH = page.height.coerceAtLeast(1)
                    val scale = safeWidth.toFloat() / pageW.toFloat()
                    val bmpW = safeWidth
                    val bmpH = (pageH * scale).toInt().coerceIn(200, 2600)
                    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    cache.put(pageIndex, bitmap)
                    bitmap
                }
            }.getOrNull()
        }
    }

    override fun close() {
        cache.evictAll()
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }
}

/**
 * Pure-Kotlin offline PDF text extractor supporting uncompressed and FlateDecode content streams
 * so in-document search works reliably across API 24+ without external native binaries.
 */
object PdfTextExtractor {

    fun computePdfKey(fileName: String, bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }
        return "${fileName.substringAfterLast('/')}_$hex"
    }

    fun extractPageTexts(pdfBytes: ByteArray, pageCountHint: Int): List<PdfPageText> {
        if (pdfBytes.isEmpty()) return emptyList()
        val streams = extractContentStreams(pdfBytes)
        if (streams.isEmpty()) return emptyList()

        val totalPages = pageCountHint.coerceAtLeast(1)
        val extracted = streams.mapNotNull { rawStream ->
            val decoded = extractTextOperators(rawStream)
            decoded.takeIf { it.isNotBlank() }
        }
        if (extracted.isEmpty()) return emptyList()

        // Map extracted content streams evenly across pages when 1:1 isn't explicit
        val perPage = Array(totalPages) { StringBuilder() }
        if (extracted.size == totalPages) {
            extracted.forEachIndexed { idx, txt -> perPage[idx].append(txt) }
        } else {
            extracted.forEachIndexed { idx, txt ->
                val pageIdx = ((idx.toLong() * totalPages) / extracted.size.coerceAtLeast(1))
                    .toInt()
                    .coerceIn(0, totalPages - 1)
                if (perPage[pageIdx].isNotEmpty()) perPage[pageIdx].append('\n')
                perPage[pageIdx].append(txt)
            }
        }
        return perPage.mapIndexed { idx, sb -> PdfPageText(idx, sb.toString().trim()) }
    }

    fun search(pages: List<PdfPageText>, query: String): List<PdfSearchMatch> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val qLower = q.lowercase(Locale.ROOT)
        val results = mutableListOf<PdfSearchMatch>()
        pages.forEach { page ->
            val text = page.text
            if (text.isBlank()) return@forEach
            val lower = text.lowercase(Locale.ROOT)
            var idx = lower.indexOf(qLower)
            while (idx >= 0) {
                val start = (idx - 35).coerceAtLeast(0)
                val end = (idx + q.length + 55).coerceAtMost(text.length)
                val snippet = text.substring(start, end).replace('\n', ' ').trim()
                results.add(PdfSearchMatch(page.pageIndex, snippet))
                if (results.size >= 100) return results
                idx = lower.indexOf(qLower, idx + q.length)
            }
        }
        return results
    }

    private fun extractContentStreams(pdfBytes: ByteArray): List<String> {
        val rawLatin = String(pdfBytes, Charsets.ISO_8859_1)
        val out = mutableListOf<String>()
        var cursor = 0
        while (cursor < rawLatin.length) {
            val streamIdx = rawLatin.indexOf("stream", cursor)
            if (streamIdx < 0) break
            // Look back up to 250 chars for stream dictionary
            val dictStart = (streamIdx - 250).coerceAtLeast(0)
            val dictSnippet = rawLatin.substring(dictStart, streamIdx)
            val isFlate = dictSnippet.contains("/FlateDecode")
            var dataStart = streamIdx + 6
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\r') dataStart++
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\n') dataStart++
            val endIdx = rawLatin.indexOf("endstream", dataStart)
            if (endIdx < 0) break
            var dataEnd = endIdx
            if (dataEnd > dataStart && rawLatin[dataEnd - 1] == '\n') dataEnd--
            if (dataEnd > dataStart && rawLatin[dataEnd - 1] == '\r') dataEnd--

            if (dataEnd > dataStart && (dataEnd - dataStart) <= 8 * 1024 * 1024) {
                val slice = pdfBytes.copyOfRange(dataStart, dataEnd)
                val decoded = if (isFlate) inflateQuietly(slice) else slice
                if (decoded != null) {
                    val str = String(decoded, Charsets.ISO_8859_1)
                    if (str.contains("BT") && (str.contains("Tj") || str.contains("TJ"))) {
                        out.add(str)
                    }
                }
            }
            cursor = endIdx + 9
        }
        return out
    }

    private fun inflateQuietly(compressed: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(compressed)
            val baos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 1024) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                baos.write(buf, 0, count)
                guard++
            }
            inflater.end()
            baos.toByteArray()
        }.getOrNull()
    }

    internal fun extractTextOperators(stream: String): String {
        val sb = StringBuilder()
        var i = 0
        val n = stream.length
        while (i < n) {
            when (val ch = stream[i]) {
                '(' -> {
                    val lit = StringBuilder()
                    i++
                    var depth = 1
                    while (i < n && depth > 0) {
                        val c = stream[i]
                        if (c == '\\' && i + 1 < n) {
                            val next = stream[i + 1]
                            when (next) {
                                'n' -> { lit.append('\n'); i += 2 }
                                'r' -> { lit.append(' '); i += 2 }
                                't' -> { lit.append(' '); i += 2 }
                                '\\', '(', ')' -> { lit.append(next); i += 2 }
                                in '0'..'7' -> {
                                    var octEnd = i + 2
                                    while (octEnd < n && octEnd < i + 4 && stream[octEnd] in '0'..'7') octEnd++
                                    val code = stream.substring(i + 1, octEnd).toIntOrNull(8)
                                    if (code != null && code >= 32) lit.append(code.toChar())
                                    i = octEnd
                                }
                                else -> { lit.append(next); i += 2 }
                            }
                        } else if (c == '(') {
                            depth++
                            lit.append(c)
                            i++
                        } else if (c == ')') {
                            depth--
                            if (depth > 0) lit.append(c)
                            i++
                        } else {
                            lit.append(c)
                            i++
                        }
                    }
                    if (lit.isNotEmpty()) sb.append(lit).append(' ')
                }
                '<' -> {
                    if (i + 1 < n && stream[i + 1] == '<') {
                        i += 2
                    } else {
                        val close = stream.indexOf('>', i + 1)
                        if (close > i + 1) {
                            val hex = stream.substring(i + 1, close).replace(Regex("\\s"), "")
                            if (hex.isNotEmpty() && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                                val decodedHex = decodeHexPdfString(hex)
                                if (decodedHex.isNotBlank()) sb.append(decodedHex).append(' ')
                            }
                            i = close + 1
                        } else {
                            i++
                        }
                    }
                }
                else -> i++
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun decodeHexPdfString(hexRaw: String): String {
        val hex = if (hexRaw.length % 2 != 0) "${hexRaw}0" else hexRaw
        val bytes = ByteArray(hex.length / 2) { idx ->
            hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else {
            val printable = bytes.count { it in 32..126 }
            if (printable >= bytes.size / 2) {
                String(bytes, Charsets.ISO_8859_1)
            } else {
                ""
            }
        }
    }
}
