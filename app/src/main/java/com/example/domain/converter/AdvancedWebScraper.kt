package com.example.domain.converter

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.ProjectAsset
import com.example.domain.HtmlToolkit
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONArray

data class RobotsRuleSet(
    val disallowedPrefixes: List<String> = emptyList(),
    val allowedPrefixes: List<String> = emptyList(),
) {
    fun isPathAllowed(rawPath: String): Boolean {
        val path = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
        val longestDisallow = disallowedPrefixes
            .filter { it.isNotBlank() && matchesRule(path, it) }
            .maxOfOrNull { it.length } ?: -1
        if (longestDisallow < 0) return true
        val longestAllow = allowedPrefixes
            .filter { it.isNotBlank() && matchesRule(path, it) }
            .maxOfOrNull { it.length } ?: -1
        return longestAllow >= longestDisallow
    }

    private fun matchesRule(path: String, rule: String): Boolean {
        if (rule == "/") return true
        val cleanRule = rule.substringBefore('*').trim()
        return cleanRule.isNotEmpty() && path.startsWith(cleanRule)
    }

    companion object {
        fun parse(robotsTxt: String): RobotsRuleSet {
            val disallowed = mutableListOf<String>()
            val allowed = mutableListOf<String>()
            var activeForWildcard = false
            robotsTxt.lineSequence().forEach { rawLine ->
                val line = rawLine.substringBefore('#').trim()
                if (line.isBlank()) return@forEach
                val idx = line.indexOf(':')
                if (idx <= 0) return@forEach
                val key = line.substring(0, idx).trim().lowercase(Locale.US)
                val value = line.substring(idx + 1).trim()
                when (key) {
                    "user-agent" -> {
                        activeForWildcard = value == "*"
                    }
                    "disallow" -> if (activeForWildcard && value.isNotBlank()) disallowed += value
                    "allow" -> if (activeForWildcard && value.isNotBlank()) allowed += value
                }
            }
            return RobotsRuleSet(disallowed, allowed)
        }
    }
}

data class AdvancedScrapeResult(
    val suggestedName: String,
    val sourceUrl: String,
    val description: String,
    val entryHtml: String,
    val assets: List<ProjectAsset>,
    val pagesCaptured: Int,
    val totalCapturedBytes: Long,
    val copyrightNotice: String,
)

object AdvancedWebScraper {

    const val MAX_TOTAL_BYTES: Long = 50L * 1024 * 1024 // 50 MB cap
    const val MAX_PAGES_CRAWL: Int = 3
    private const val PAGE_SETTLE_TIMEOUT_MS = 18_000L

    private val CAPTURABLE_ASSET_EXTS = setOf(
        "css", "js", "mjs",
        "png", "jpg", "jpeg", "webp", "gif", "svg", "ico",
        "woff2", "woff", "ttf", "otf",
    )

    private val TEXT_ASSET_EXTS = setOf("css", "js", "mjs", "svg", "json", "txt")

    fun copyrightNotice(isRtl: Boolean): String = if (isRtl) {
        "تنبيه حقوق الملكية: يجب استخدام هذا الاستيراد للمواقع التي تملكها أو تملك ترخيصاً رسمياً بنسخها وتعديلها فقط."
    } else {
        "Copyright Notice: Import and reuse content only for websites you own or hold explicit permission/license to modify."
    }

    suspend fun scrapeWithWebView(
        context: Context,
        rawUrl: String,
        maxPages: Int = MAX_PAGES_CRAWL,
        isRtl: Boolean,
        onProgress: (String) -> Unit = {},
    ): Result<AdvancedScrapeResult> {
        return try {
            val startUrl = AppLinkConverter.normalizeUrl(rawUrl)
            val startUri = URI(startUrl)
            val origin = "${startUri.scheme ?: "https"}://${startUri.authority ?: ""}"
            val baseHost = startUri.host?.lowercase(Locale.US).orEmpty()
            val safeMaxPages = maxPages.coerceIn(1, MAX_PAGES_CRAWL)

            onProgress(if (isRtl) "فحص قواعد robots.txt..." else "Checking robots.txt rules...")
            val robots = withContext(Dispatchers.IO) { fetchRobotsRules(origin) }
            val startPath = (startUri.rawPath ?: "/").ifBlank { "/" }
            if (!robots.isPathAllowed(startPath)) {
                return Result.failure(
                    LinkAnalysisException(
                        message = if (isRtl) {
                            "يمنع ملف robots.txt الخاص بالموقع التحليل الآلي لهذا المسار ($startPath)."
                        } else {
                            "Target site's robots.txt disallows automated scraping of path ($startPath)."
                        },
                        technicalDetails = "Blocked by $origin/robots.txt for path $startPath",
                    ),
                )
            }

            val totalBudgetBytes = AtomicLong(0L)
            val urlToRelPath = ConcurrentHashMap<String, String>()
            val capturedAssetBytes = ConcurrentHashMap<String, ByteArray>()
            val capturedAssetMimes = ConcurrentHashMap<String, String>()

            val queue = ArrayDeque<String>()
            val visited = linkedSetOf<String>()
            val capturedPages = mutableListOf<CapturedPageDom>()
            queue += startUrl

            while (queue.isNotEmpty() && capturedPages.size < safeMaxPages && totalBudgetBytes.get() < MAX_TOTAL_BYTES) {
                val pageUrl = queue.removeFirst().substringBefore('#')
                if (pageUrl in visited) continue
                val pageUri = runCatching { URI(pageUrl) }.getOrNull() ?: continue
                val pagePath = (pageUri.rawPath ?: "/").ifBlank { "/" }
                if (!robots.isPathAllowed(pagePath)) continue
                visited += pageUrl

                val idx = capturedPages.size + 1
                onProgress(
                    if (isRtl) "جاري التحليل المتقدم (صفحة $idx / $safeMaxPages)..."
                    else "Advanced WebView render ($idx / $safeMaxPages)...",
                )

                val pageDom = renderPageOffscreen(
                    context = context,
                    targetUrl = pageUrl,
                    urlToRelPath = urlToRelPath,
                    capturedAssetBytes = capturedAssetBytes,
                    capturedAssetMimes = capturedAssetMimes,
                    totalBudgetBytes = totalBudgetBytes,
                )
                if (pageDom != null && pageDom.outerHtml.isNotBlank()) {
                    capturedPages += pageDom
                    val htmlSize = pageDom.outerHtml.toByteArray(Charsets.UTF_8).size.toLong()
                    totalBudgetBytes.addAndGet(htmlSize)

                    if (capturedPages.size < safeMaxPages) {
                        for (link in pageDom.internalLinks) {
                            val abs = resolveUrl(origin, pageUrl, link).substringBefore('#')
                            val absUri = runCatching { URI(abs) }.getOrNull() ?: continue
                            val host = absUri.host?.lowercase(Locale.US).orEmpty()
                            val p = (absUri.rawPath ?: "/").ifBlank { "/" }
                            val lower = abs.lowercase(Locale.US)
                            if (host == baseHost &&
                                (abs.startsWith("http://", true) || abs.startsWith("https://", true)) &&
                                abs !in visited &&
                                abs !in queue &&
                                !lower.endsWith(".pdf") && !lower.endsWith(".zip") && !lower.endsWith(".apk") &&
                                robots.isPathAllowed(p)
                            ) {
                                queue += abs
                                if (visited.size + queue.size >= safeMaxPages + 2) break
                            }
                        }
                    }
                }
            }

            if (capturedPages.isEmpty()) {
                return Result.failure(
                    LinkAnalysisException(
                        message = if (isRtl) {
                            "تعذر التقاط محتوى DOM بعد تشغيل JavaScript — تحقق من الرابط أو أعد المحاولة."
                        } else {
                            "Failed to capture rendered DOM from target URL."
                        },
                        technicalDetails = "Empty WebView DOM capture for $startUrl",
                    ),
                )
            }

            // Build local asset list & map crawled pages to relative paths
            val pagePathMap = LinkedHashMap<String, String>()
            capturedPages.forEachIndexed { idx, p ->
                val rel = if (idx == 0) "index.html" else "pages/page_${idx + 1}.html"
                pagePathMap[p.url] = rel
            }

            val assets = mutableListOf<ProjectAsset>()
            val headerComment = "<!-- Imported via WebForge Studio | ${copyrightNotice(isRtl)} -->\n"

            capturedAssetBytes.entries.forEach { (relPath, rawBytes) ->
                val ext = relPath.substringAfterLast('.', "").lowercase(Locale.US)
                val mime = capturedAssetMimes[relPath] ?: mimeForExt(ext)
                if (ext in TEXT_ASSET_EXTS) {
                    var txt = rawBytes.toString(Charsets.UTF_8)
                    if (ext == "css") {
                        txt = rewriteCssAssetUrls(txt, urlToRelPath)
                    }
                    assets += ProjectAsset(
                        path = relPath,
                        mimeType = mime,
                        textContent = txt,
                        sizeBytes = txt.toByteArray(Charsets.UTF_8).size,
                    )
                } else {
                    assets += ProjectAsset(
                        path = relPath,
                        mimeType = mime,
                        base64Content = Base64.encodeToString(rawBytes, Base64.NO_WRAP),
                        sizeBytes = rawBytes.size,
                    )
                }
            }

            var entryHtml = ""
            capturedPages.forEachIndexed { idx, p ->
                val rel = pagePathMap.getValue(p.url)
                val prefixToRoot = if (idx == 0) "" else "../"
                val rewritten = headerComment + rewriteHtmlReferences(
                    html = p.outerHtml,
                    origin = origin,
                    pageUrl = p.url,
                    urlToRelPath = urlToRelPath,
                    pagePathMap = pagePathMap,
                    prefixToRoot = prefixToRoot,
                )
                if (idx == 0) {
                    entryHtml = rewritten
                } else {
                    assets += ProjectAsset(
                        path = rel,
                        mimeType = "text/html",
                        textContent = rewritten,
                        sizeBytes = rewritten.toByteArray(Charsets.UTF_8).size,
                    )
                }
            }

            val first = capturedPages.first()
            val cleanTitle = first.title.ifBlank {
                HtmlToolkit.extractTitle(entryHtml) ?: baseHost.ifBlank { "Web Site" }
            }.take(80)
            val desc = first.description.ifBlank {
                if (isRtl) "موقع مستورد عبر التحليل المتقدم (WebView + موارد أوفلاين)"
                else "Site captured via Advanced WebView Analysis (offline-ready assets)"
            }

            Result.success(
                AdvancedScrapeResult(
                    suggestedName = cleanTitle,
                    sourceUrl = first.url,
                    description = desc,
                    entryHtml = entryHtml,
                    assets = assets.distinctBy { it.path.lowercase(Locale.US) },
                    pagesCaptured = capturedPages.size,
                    totalCapturedBytes = totalBudgetBytes.get().coerceAtMost(MAX_TOTAL_BYTES),
                    copyrightNotice = copyrightNotice(isRtl),
                ),
            )
        } catch (t: Throwable) {
            Result.failure(AppLinkConverter.classifyNetworkThrowable(t, rawUrl.trim(), isRtl))
        }
    }

    private data class CapturedPageDom(
        val url: String,
        val title: String,
        val description: String,
        val outerHtml: String,
        val internalLinks: List<String>,
    )

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun renderPageOffscreen(
        context: Context,
        targetUrl: String,
        urlToRelPath: ConcurrentHashMap<String, String>,
        capturedAssetBytes: ConcurrentHashMap<String, ByteArray>,
        capturedAssetMimes: ConcurrentHashMap<String, String>,
        totalBudgetBytes: AtomicLong,
    ): CapturedPageDom? = withContext(Dispatchers.Main.immediate) {
        val webView = WebView(context.applicationContext)
        try {
            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                userAgentString =
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            }

            val loadedFinished = withTimeoutOrNull(PAGE_SETTLE_TIMEOUT_MS) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            if (!reqUrl.startsWith("http://", true) && !reqUrl.startsWith("https://", true)) {
                                return null
                            }
                            if (reqUrl.equals(targetUrl, ignoreCase = true) || request.isForMainFrame) {
                                return null
                            }
                            val pathExt = reqUrl.substringBefore('?').substringBefore('#')
                                .substringAfterLast('.', "").lowercase(Locale.US)
                            val acceptHdr = request.requestHeaders["Accept"].orEmpty().lowercase(Locale.US)
                            val shouldCache = pathExt in CAPTURABLE_ASSET_EXTS ||
                                acceptHdr.contains("text/css") ||
                                acceptHdr.contains("javascript") ||
                                acceptHdr.contains("image/") ||
                                acceptHdr.contains("font")
                            if (!shouldCache) return null
                            if (totalBudgetBytes.get() >= MAX_TOTAL_BYTES) return null

                            urlToRelPath[reqUrl]?.let { cachedRel ->
                                val bytes = capturedAssetBytes[cachedRel]
                                val mime = capturedAssetMimes[cachedRel] ?: "application/octet-stream"
                                if (bytes != null) {
                                    return WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(bytes))
                                }
                            }

                            return fetchAndStoreAsset(
                                assetUrl = reqUrl,
                                extHint = pathExt,
                                acceptHdr = acceptHdr,
                                urlToRelPath = urlToRelPath,
                                capturedAssetBytes = capturedAssetBytes,
                                capturedAssetMimes = capturedAssetMimes,
                                totalBudgetBytes = totalBudgetBytes,
                            )
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (cont.isActive) cont.resumeWith(Result.success(true))
                        }
                    }
                    webView.loadUrl(targetUrl)
                }
            } ?: false

            if (!loadedFinished) return@withContext null

            // Allow SPAs (React/Vue/Angular) time to hydrate & settle DOM mutations
            delay(1300L)

            val domJs = """
                (function(){
                  var links = Array.prototype.slice.call(document.querySelectorAll('a[href]')).slice(0, 24).map(function(a){ return a.getAttribute('href') || ''; });
                  var metaDesc = document.querySelector('meta[name="description"]');
                  return JSON.stringify({
                    title: document.title || '',
                    desc: metaDesc ? (metaDesc.getAttribute('content') || '') : '',
                    html: document.documentElement ? ('<!DOCTYPE html>\n' + document.documentElement.outerHTML) : '',
                    links: links
                  });
                })();
            """.trimIndent()

            val jsonStr = withTimeoutOrNull(4500L) {
                suspendCancellableCoroutine<String?> { cont ->
                    webView.evaluateJavascript(domJs) { value ->
                        if (cont.isActive) cont.resumeWith(Result.success(value))
                    }
                }
            } ?: return@withContext null

            val unescaped = org.json.JSONTokener(jsonStr).nextValue() as? String ?: return@withContext null
            val obj = org.json.JSONObject(unescaped)
            val linksArr = obj.optJSONArray("links") ?: JSONArray()
            val links = buildList {
                for (i in 0 until linksArr.length()) {
                    linksArr.optString(i).trim().takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
            CapturedPageDom(
                url = webView.url ?: targetUrl,
                title = obj.optString("title", ""),
                description = obj.optString("desc", ""),
                outerHtml = obj.optString("html", ""),
                internalLinks = links,
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.destroy()
            }
        }
    }

    private fun fetchAndStoreAsset(
        assetUrl: String,
        extHint: String,
        acceptHdr: String,
        urlToRelPath: ConcurrentHashMap<String, String>,
        capturedAssetBytes: ConcurrentHashMap<String, ByteArray>,
        capturedAssetMimes: ConcurrentHashMap<String, String>,
        totalBudgetBytes: AtomicLong,
    ): WebResourceResponse? {
        return runCatching {
            val req = Request.Builder().url(assetUrl).get().build()
            AppLinkConverter.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body ?: return@use null
                val contentType = resp.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase(Locale.US)
                val bytes = body.bytes()
                if (bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) return@use null
                if (totalBudgetBytes.get() + bytes.size > MAX_TOTAL_BYTES) return@use null

                val effectiveExt = when {
                    extHint in CAPTURABLE_ASSET_EXTS -> extHint
                    contentType.contains("css") -> "css"
                    contentType.contains("javascript") -> "js"
                    contentType.contains("svg") -> "svg"
                    contentType.contains("png") -> "png"
                    contentType.contains("jpeg") || contentType.contains("jpg") -> "jpg"
                    contentType.contains("webp") -> "webp"
                    contentType.contains("woff2") -> "woff2"
                    contentType.contains("woff") -> "woff"
                    contentType.contains("ttf") -> "ttf"
                    acceptHdr.contains("css") -> "css"
                    acceptHdr.contains("javascript") -> "js"
                    else -> "bin"
                }
                if (effectiveExt == "bin") return@use null

                val folder = when (effectiveExt) {
                    "css" -> "styles"
                    "js", "mjs" -> "scripts"
                    "woff2", "woff", "ttf", "otf" -> "fonts"
                    else -> "images"
                }
                val hashPart = (assetUrl.hashCode() and 0xFFFFFF).toString(16)
                val leafBase = Uri.parse(assetUrl).lastPathSegment
                    ?.substringBeforeLast('.')
                    ?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    ?.take(32)
                    ?.ifBlank { "asset" } ?: "asset"
                val relPath = "$folder/${leafBase}_$hashPart.$effectiveExt"
                val mime = contentType.ifBlank { mimeForExt(effectiveExt) }

                urlToRelPath[assetUrl] = relPath
                capturedAssetBytes[relPath] = bytes
                capturedAssetMimes[relPath] = mime
                totalBudgetBytes.addAndGet(bytes.size.toLong())

                WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(bytes))
            }
        }.getOrNull()
    }

    private fun fetchRobotsRules(origin: String): RobotsRuleSet = runCatching {
        if (origin.isBlank()) return RobotsRuleSet()
        val req = Request.Builder().url("$origin/robots.txt").get().build()
        AppLinkConverter.httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) RobotsRuleSet()
            else RobotsRuleSet.parse(resp.body?.string().orEmpty())
        }
    }.getOrDefault(RobotsRuleSet())

    fun rewriteHtmlReferences(
        html: String,
        origin: String,
        pageUrl: String,
        urlToRelPath: Map<String, String>,
        pagePathMap: Map<String, String>,
        prefixToRoot: String = "",
    ): String {
        var out = html
        // Rewrite src / href / data-src attributes cleanly
        val attrRegex = Regex("""\b(src|href)\s*=\s*["']([^"'#]+)(#[^"']*)?["']""", RegexOption.IGNORE_CASE)
        out = attrRegex.replace(out) { m ->
            val attr = m.groupValues[1]
            val rawTarget = m.groupValues[2].trim()
            val fragment = m.groupValues[3]
            if (rawTarget.startsWith("data:", true) || rawTarget.startsWith("javascript:", true) || rawTarget.startsWith("mailto:", true)) {
                return@replace m.value
            }
            val abs = resolveUrl(origin, pageUrl, rawTarget)
            val mappedPage = pagePathMap[abs]
            val mappedAsset = urlToRelPath[abs]
            val replacement = when {
                mappedPage != null -> "$prefixToRoot$mappedPage$fragment"
                mappedAsset != null -> "$prefixToRoot$mappedAsset$fragment"
                else -> return@replace m.value
            }
            """$attr="$replacement""""
        }
        return out
    }

    fun rewriteCssAssetUrls(css: String, urlToRelPath: Map<String, String>): String {
        return Regex("""url\(["']?([^"')]+)["']?\)""", RegexOption.IGNORE_CASE).replace(css) { m ->
            val raw = m.groupValues[1].trim()
            if (raw.startsWith("data:", true)) return@replace m.value
            val match = urlToRelPath.entries.firstOrNull { (k, _) ->
                k == raw || k.endsWith(raw.removePrefix("..").removePrefix("."))
            }
            if (match != null) "url(\"../${match.value}\")" else m.value
        }
    }

    private fun resolveUrl(origin: String, pageUrl: String, href: String): String = when {
        href.startsWith("http://", true) || href.startsWith("https://", true) -> href
        href.startsWith("//") -> "https:$href"
        href.startsWith("/") && origin.isNotEmpty() -> "$origin$href"
        else -> runCatching { URI(pageUrl).resolve(href).toString() }.getOrDefault(href)
    }

    private fun mimeForExt(ext: String): String = when (ext) {
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "ico" -> "image/x-icon"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        else -> "application/octet-stream"
    }
}
