package com.example.domain

import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class FormatValidationResult(
    val isValid: Boolean,
    val output: String,
    val message: String,
)

data class RegexTestResult(
    val isValid: Boolean,
    val matches: List<String>,
    val error: String? = null,
)

data class HttpToolResult(
    val isSuccess: Boolean,
    val statusCode: Int,
    val elapsedMs: Long,
    val headersSummary: String,
    val body: String,
    val error: String? = null,
)

object DeveloperToolbox {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun formatAndValidate(code: String, language: String): FormatValidationResult {
        return when (language.lowercase(Locale.US)) {
            "json" -> {
                val trimmed = code.trim()
                if (trimmed.isEmpty()) return FormatValidationResult(true, "", "Empty JSON")
                runCatching {
                    val formatted = if (trimmed.startsWith("[")) {
                        JSONArray(trimmed).toString(2)
                    } else {
                        JSONObject(trimmed).toString(2)
                    }
                    FormatValidationResult(true, formatted, "Valid JSON ✓")
                }.getOrElse { err ->
                    FormatValidationResult(false, code, err.localizedMessage ?: "Invalid JSON")
                }
            }
            "css" -> {
                val formatted = code
                    .replace(Regex("""\s*\{\s*"""), " {\n  ")
                    .replace(Regex(""";\s*"""), ";\n  ")
                    .replace(Regex("""\s*\}\s*"""), "\n}\n\n")
                    .replace("  \n}", "}")
                    .trim()
                FormatValidationResult(true, formatted, "CSS formatted ✓")
            }
            "js", "ts" -> {
                val formatted = code
                    .replace(Regex("""\s*\{\s*"""), " {\n  ")
                    .replace(Regex(""";\s*"""), ";\n")
                    .replace(Regex("""\s*\}\s*"""), "\n}\n")
                    .trim()
                FormatValidationResult(true, formatted, "Script formatted ✓")
            }
            "xml", "svg" -> {
                val clean = code.replace(Regex(""">\s+<"""), ">\n<").trim()
                val opens = Regex("""<([a-zA-Z_][a-zA-Z0-9_:-]*)(?:\s[^>]*)?(?<!/)>""").findAll(clean)
                    .filter { !it.groupValues[1].startsWith("?") && !it.groupValues[1].startsWith("!") }
                    .count()
                val closes = Regex("""</([a-zA-Z_][a-zA-Z0-9_:-]*)\s*>""").findAll(clean).count()
                if (opens == closes) {
                    FormatValidationResult(true, clean, "Valid XML/SVG ✓")
                } else {
                    FormatValidationResult(false, clean, "Tag mismatch (open=$opens, close=$closes)")
                }
            }
            else -> {
                FormatValidationResult(true, HtmlToolkit.formatHtml(code), "HTML formatted ✓")
            }
        }
    }

    fun minifyCode(code: String, language: String): String = when (language.lowercase(Locale.US)) {
        "css" -> HtmlToolkit.minifyCss(code)
        "js", "ts" -> HtmlToolkit.minifyJs(code)
        "json" -> runCatching {
            val t = code.trim()
            if (t.startsWith("[")) JSONArray(t).toString() else JSONObject(t).toString()
        }.getOrDefault(code)
        "xml", "svg" -> optimizeSvg(code)
        else -> HtmlToolkit.minifyHtml(code).code
    }

    fun base64Encode(text: String): String =
        Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    fun base64Decode(b64: String): Result<String> = runCatching {
        Base64.decode(b64.trim(), Base64.DEFAULT).toString(Charsets.UTF_8)
    }

    fun urlEncode(text: String): String = URLEncoder.encode(text, "UTF-8")

    fun urlDecode(text: String): Result<String> = runCatching {
        URLDecoder.decode(text, "UTF-8")
    }

    fun computeHashes(input: String): Map<String, String> {
        val bytes = input.toByteArray(Charsets.UTF_8)
        return linkedMapOf(
            "MD5" to digestHex("MD5", bytes),
            "SHA-1" to digestHex("SHA-1", bytes),
            "SHA-256" to digestHex("SHA-256", bytes),
            "SHA-512" to digestHex("SHA-512", bytes),
        )
    }

    private fun digestHex(alg: String, data: ByteArray): String =
        MessageDigest.getInstance(alg).digest(data).joinToString("") { "%02x".format(it) }

    fun generateQrSvg(
        content: String,
        fgHex: String = "#0F172A",
        bgHex: String = "#FFFFFF",
        sizePx: Int = 240,
    ): String {
        val payload = content.ifBlank { "https://webforge.app" }
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 33, 33, hints)
        val w = matrix.width
        val h = matrix.height
        val path = StringBuilder()
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (matrix.get(x, y)) {
                    path.append("M${x} ${y}h1v1h-1z")
                }
            }
        }
        return """<svg xmlns="http://www.w3.org/2000/svg" width="$sizePx" height="$sizePx" viewBox="0 0 $w $h" shape-rendering="crispEdges"><rect width="100%" height="100%" fill="$bgHex"/><path fill="$fgHex" d="$path"/></svg>"""
    }

    fun optimizeSvg(svgRaw: String): String {
        return svgRaw
            .replace(Regex("""<!--[\s\S]*?-->"""), "")
            .replace(Regex("""<\?xml[^>]*\?>"""), "")
            .replace(Regex("""\s+(?:xmlns:inkscape|xmlns:sodipodi|inkscape:version|sodipodi:docname)="[^"]*""""), "")
            .replace(Regex(""">\s+<"""), "><")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    fun buildCssGradientAndShadow(
        angleDeg: Int,
        startHex: String,
        endHex: String,
        radiusPx: Int,
        shadowBlurPx: Int,
        shadowAlpha: Float,
    ): String {
        val alphaStr = String.format(Locale.US, "%.2f", shadowAlpha.coerceIn(0f, 1f))
        return """
            .wf-card-fx {
              background: linear-gradient(${angleDeg}deg, $startHex, $endHex);
              border-radius: ${radiusPx}px;
              box-shadow: 0 ${(shadowBlurPx / 3).coerceAtLeast(2)}px ${shadowBlurPx}px rgba(15, 23, 42, $alphaStr);
            }
        """.trimIndent()
    }

    fun testRegex(pattern: String, ignoreCase: Boolean, multiline: Boolean, sample: String): RegexTestResult {
        if (pattern.isEmpty()) return RegexTestResult(true, emptyList())
        return runCatching {
            val opts = buildSet {
                if (ignoreCase) add(RegexOption.IGNORE_CASE)
                if (multiline) add(RegexOption.MULTILINE)
            }
            val rx = Regex(pattern, opts)
            val list = rx.findAll(sample).take(40).mapIndexed { idx, m ->
                "#${idx + 1} [${m.range.first}..${m.range.last + 1}]: ${m.value}"
            }.toList()
            RegexTestResult(true, list)
        }.getOrElse { err ->
            RegexTestResult(false, emptyList(), err.localizedMessage ?: "Invalid Regex")
        }
    }

    fun markdownToHtml(markdown: String): String {
        val lines = markdown.lines()
        val out = StringBuilder()
        var inList = false
        var inCode = false

        fun closeListIfNeeded() {
            if (inList) {
                out.appendLine("</ul>")
                inList = false
            }
        }

        fun inlineFormat(text: String): String {
            var res = HtmlToolkit.escapeHtml(text)
            res = Regex("""`([^`]+)`""").replace(res) { "<code>${it.groupValues[1]}</code>" }
            res = Regex("""\*\*([^*]+)\*\*""").replace(res) { "<strong>${it.groupValues[1]}</strong>" }
            res = Regex("""\*([^*]+)\*""").replace(res) { "<em>${it.groupValues[1]}</em>" }
            res = Regex("""\[([^\]]+)\]\(([^)]+)\)""").replace(res) {
                "<a href=\"${it.groupValues[2]}\">${it.groupValues[1]}</a>"
            }
            return res
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            if (line.startsWith("```")) {
                closeListIfNeeded()
                if (!inCode) {
                    out.appendLine("<pre><code>")
                    inCode = true
                } else {
                    out.appendLine("</code></pre>")
                    inCode = false
                }
                continue
            }
            if (inCode) {
                out.appendLine(HtmlToolkit.escapeHtml(line))
                continue
            }
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> closeListIfNeeded()
                trimmed.startsWith("### ") -> {
                    closeListIfNeeded()
                    out.appendLine("<h3>${inlineFormat(trimmed.drop(4))}</h3>")
                }
                trimmed.startsWith("## ") -> {
                    closeListIfNeeded()
                    out.appendLine("<h2>${inlineFormat(trimmed.drop(3))}</h2>")
                }
                trimmed.startsWith("# ") -> {
                    closeListIfNeeded()
                    out.appendLine("<h1>${inlineFormat(trimmed.drop(2))}</h1>")
                }
                trimmed.startsWith("> ") -> {
                    closeListIfNeeded()
                    out.appendLine("<blockquote>${inlineFormat(trimmed.drop(2))}</blockquote>")
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    if (!inList) {
                        out.appendLine("<ul>")
                        inList = true
                    }
                    out.appendLine("  <li>${inlineFormat(trimmed.drop(2))}</li>")
                }
                else -> {
                    closeListIfNeeded()
                    out.appendLine("<p>${inlineFormat(trimmed)}</p>")
                }
            }
        }
        closeListIfNeeded()
        if (inCode) out.appendLine("</code></pre>")
        return out.toString().trim()
    }

    fun convertPxToRemAndVw(px: Double, baseFontPx: Double = 16.0, viewportWidthPx: Double = 390.0): String {
        val rem = px / baseFontPx.coerceAtLeast(1.0)
        val em = px / baseFontPx.coerceAtLeast(1.0)
        val vw = (px / viewportWidthPx.coerceAtLeast(1.0)) * 100.0
        return String.format(Locale.US, "%.3frem | %.3fem | %.2fvw", rem, em, vw)
    }

    fun formatTimestamp(epochInput: Long): Pair<String, String> {
        val millis = if (epochInput < 10_000_000_000L) epochInput * 1000L else epochInput
        val date = Date(millis)
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(date)
        val local = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(date)
        return iso to local
    }

    fun generateSeoRobotsAndSitemap(
        siteTitle: String,
        description: String,
        baseUrl: String,
        allowCrawling: Boolean,
        extraPaths: List<String>,
    ): Triple<String, String, String> {
        val cleanUrl = baseUrl.trim().trimEnd('/').ifBlank { "https://example.com" }
        val metaTags = """
            <title>${HtmlToolkit.escapeHtml(siteTitle)}</title>
            <meta name="description" content="${HtmlToolkit.escapeHtml(description)}" />
            <meta property="og:type" content="website" />
            <meta property="og:title" content="${HtmlToolkit.escapeHtml(siteTitle)}" />
            <meta property="og:description" content="${HtmlToolkit.escapeHtml(description)}" />
            <meta property="og:url" content="$cleanUrl" />
            <link rel="canonical" href="$cleanUrl" />
        """.trimIndent()

        val robots = if (allowCrawling) {
            "User-agent: *\nAllow: /\nSitemap: $cleanUrl/sitemap.xml\n"
        } else {
            "User-agent: *\nDisallow: /\n"
        }

        val paths = (listOf("") + extraPaths).distinct()
        val urlNodes = paths.joinToString("\n") { p ->
            val loc = if (p.isBlank()) cleanUrl else "$cleanUrl/${p.trimStart('/')}"
            "  <url><loc>${HtmlToolkit.escapeHtml(loc)}</loc></url>"
        }
        val sitemap = """
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
            $urlNodes
            </urlset>
        """.trimIndent()

        return Triple(metaTags, robots, sitemap)
    }

    suspend fun executeHttpRequest(
        method: String,
        rawUrl: String,
        headersText: String,
        bodyText: String,
    ): HttpToolResult = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        val start = System.currentTimeMillis()
        runCatching {
            val headerBuilder = Headers.Builder()
            headersText.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val k = line.substring(0, idx).trim()
                    val v = line.substring(idx + 1).trim()
                    if (k.isNotEmpty()) headerBuilder.add(k, v)
                }
            }
            val upperMethod = method.uppercase(Locale.US)
            val reqBody = if (upperMethod == "GET" || upperMethod == "HEAD") {
                null
            } else {
                val media = "application/json; charset=utf-8".toMediaTypeOrNull()
                bodyText.toRequestBody(media)
            }
            val req = Request.Builder()
                .url(cleanUrl)
                .headers(headerBuilder.build())
                .method(upperMethod, reqBody)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val rawBody = resp.body?.string().orEmpty().take(120_000)
                val prettyBody = runCatching {
                    val t = rawBody.trim()
                    when {
                        t.startsWith("{") -> JSONObject(t).toString(2)
                        t.startsWith("[") -> JSONArray(t).toString(2)
                        else -> rawBody
                    }
                }.getOrDefault(rawBody)

                val hdrSummary = resp.headers.names().take(12).joinToString("\n") { n ->
                    "$n: ${resp.header(n)}"
                }
                HttpToolResult(
                    isSuccess = resp.isSuccessful,
                    statusCode = resp.code,
                    elapsedMs = elapsed,
                    headersSummary = hdrSummary,
                    body = prettyBody,
                )
            }
        }.getOrElse { err ->
            HttpToolResult(
                isSuccess = false,
                statusCode = 0,
                elapsedMs = System.currentTimeMillis() - start,
                headersSummary = "",
                body = "",
                error = err.localizedMessage ?: "Request failed",
            )
        }
    }
}
