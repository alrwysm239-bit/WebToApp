package com.example.domain.converter

import com.example.domain.HtmlToolkit
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

enum class AppLinkKind(val labelAr: String, val labelEn: String) {
    GOOGLE_PLAY("رابط Google Play", "Google Play Store Link"),
    DIRECT_APK("رابط تحميل APK مباشر", "Direct APK Download Link"),
    PUBLIC_WEB_APP("رابط موقع / تطبيق ويب", "Public Web App URL"),
}

class LinkAnalysisException(
    override val message: String,
    val technicalDetails: String,
    val httpStatusCode: Int? = null,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

data class AppLinkMetadata(
    val originalUrl: String,
    val normalizedUrl: String,
    val kind: AppLinkKind,
    val appName: String,
    val developer: String,
    val packageId: String,
    val category: String,
    val ratingText: String,
    val description: String,
    val iconUrl: String,
    val screenshotUrls: List<String>,
    val requiresLocalApkForCodeInspection: Boolean,
    val noticeBanner: String,
    val rawHtml: String = "",
)

object AppLinkConverter {

    private const val CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun isValidHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host
            !host.isNullOrBlank() && (host.contains('.') || host.equals("localhost", true))
        }.getOrDefault(false)
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "يرجى إدخال رابط يبدأ بـ http:// أو https://" }
        require(
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true),
        ) {
            "يجب أن يبدأ الرابط بـ http:// أو https://"
        }
        return trimmed
    }

    fun classifyUrl(rawUrl: String): AppLinkKind {
        val lower = rawUrl.trim().lowercase(Locale.US)
        return when {
            lower.contains("play.google.com/store/apps") || lower.startsWith("market://") -> AppLinkKind.GOOGLE_PLAY
            lower.endsWith(".apk") || lower.contains(".apk?") -> AppLinkKind.DIRECT_APK
            else -> AppLinkKind.PUBLIC_WEB_APP
        }
    }

    suspend fun fetchAndAnalyzeAppLink(
        rawUrl: String,
        isRtl: Boolean,
    ): Result<AppLinkMetadata> = withContext(Dispatchers.IO) {
        try {
            val normalized = normalizeUrl(rawUrl)
            val kind = classifyUrl(normalized)
            val uri = URI(normalized)
            val packageId = extractQueryParam(uri.rawQuery, "id").orEmpty()

            if (kind == AppLinkKind.DIRECT_APK) {
                val fileName = normalized.substringBefore('?').substringAfterLast('/')
                    .removeSuffix(".apk").ifBlank { "Android App" }
                return@withContext Result.success(
                    AppLinkMetadata(
                        originalUrl = rawUrl,
                        normalizedUrl = normalized,
                        kind = kind,
                        appName = fileName.replace('-', ' ').replace('_', ' '),
                        developer = uri.host ?: "Direct Publisher",
                        packageId = "",
                        category = "Android APK",
                        ratingText = "",
                        description = if (isRtl) {
                            "تم التعرف على رابط APK مباشر. يمكنك توليد صفحة العرض أو فحص ملف .apk محلياً من تبويب APK → HTML."
                        } else {
                            "Direct APK URL detected. Generate a web showcase or inspect the local .apk file in APK → HTML."
                        },
                        iconUrl = "",
                        screenshotUrls = emptyList(),
                        requiresLocalApkForCodeInspection = true,
                        noticeBanner = if (isRtl) {
                            "تُحوَّل بيانات العرض العامة فقط — لفحص موارد أو تخطيطات التطبيق، افتح ملف .apk محلياً في تبويب APK → HTML."
                        } else {
                            "Public listing metadata only — for resources/XML UI reconstruction, pick a local .apk in APK → HTML."
                        },
                    ),
                )
            }

            val req = Request.Builder()
                .url(normalized)
                .header("User-Agent", CHROME_MOBILE_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", if (isRtl) "ar,en-US;q=0.9,en;q=0.8" else "en-US,en;q=0.9")
                .get()
                .build()

            val (finalUrl, html) = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw buildHttpStatusException(resp.code, resp.message, normalized, isRtl)
                }
                val body = resp.body ?: throw LinkAnalysisException(
                    message = if (isRtl) "استجاب الخادم بمحتوى فارغ." else "Server returned an empty response body.",
                    technicalDetails = "HTTP ${resp.code} ${resp.message} (empty body) for $normalized",
                    httpStatusCode = resp.code,
                )
                val raw = body.string()
                if (raw.isBlank()) {
                    throw LinkAnalysisException(
                        message = if (isRtl) "استجاب الخادم بصفحة فارغة." else "Server returned an empty document.",
                        technicalDetails = "HTTP ${resp.code} blank HTML for $normalized",
                        httpStatusCode = resp.code,
                    )
                }
                val resolvedUrl = resp.request.url.toString()
                val capped = if (raw.length > 600_000) raw.substring(0, 600_000) else raw
                resolvedUrl to capped
            }

            Result.success(
                parseHtmlListingMetadata(
                    originalUrl = rawUrl,
                    normalizedUrl = finalUrl,
                    kind = kind,
                    packageId = packageId,
                    html = html,
                    isRtl = isRtl,
                ).copy(rawHtml = html),
            )
        } catch (err: LinkAnalysisException) {
            Result.failure(err)
        } catch (t: Throwable) {
            Result.failure(classifyNetworkThrowable(t, rawUrl.trim(), isRtl))
        }
    }

    fun buildHttpStatusException(
        code: Int,
        reason: String,
        url: String,
        isRtl: Boolean,
    ): LinkAnalysisException {
        val msg = if (isRtl) {
            when (code) {
                403 -> "رفض الخادم الوصول (HTTP 403 Forbidden) — قد يحمي الموقع نفسه من الطلبات المباشرة، جرّب «تحليل متقدم (WebView)»."
                404 -> "الصفحة غير موجودة على الخادم (HTTP 404 Not Found)."
                429 -> "تم إرسال طلبات كثيرة جداً (HTTP 429 Too Many Requests) — انتظر قليلاً ثم أعد المحاولة."
                in 500..599 -> "خطأ داخلي في خادم الموقع المستهدف (HTTP $code)."
                else -> "فشل جلب الصفحة برمز استجابة HTTP $code."
            }
        } else {
            when (code) {
                403 -> "Access denied (HTTP 403 Forbidden) — site blocked direct HTTP request; try Advanced WebView Analysis."
                404 -> "Page not found on server (HTTP 404 Not Found)."
                429 -> "Rate limited by server (HTTP 429 Too Many Requests). Try again shortly."
                in 500..599 -> "Remote server error (HTTP $code)."
                else -> "Request failed with HTTP status $code."
            }
        }
        return LinkAnalysisException(
            message = msg,
            technicalDetails = "HTTP $code ($reason) • URL: $url",
            httpStatusCode = code,
        )
    }

    fun classifyNetworkThrowable(
        t: Throwable,
        url: String,
        isRtl: Boolean,
    ): LinkAnalysisException {
        if (t is LinkAnalysisException) return t
        val root = generateSequence(t) { it.cause }.last()
        val msg = when {
            t is IllegalArgumentException -> t.localizedMessage ?: "رابط غير صالح"
            root is UnknownHostException || t is UnknownHostException ->
                if (isRtl) "فشل العثور على عنوان الخادم (DNS) — تحقق من صحة الرابط أو اتصالك بالإنترنت."
                else "DNS resolution failed (UnknownHostException) — check URL host or network connection."
            root is SSLHandshakeException || root is SSLException || root is CertPathValidatorException || t is SSLException ->
                if (isRtl) "خطأ في شهادة الأمان (SSL/TLS) الخاصة بالموقع."
                else "SSL/TLS certificate verification failed for this host."
            root is SocketTimeoutException || root is InterruptedIOException || t is SocketTimeoutException ->
                if (isRtl) "انتهت مهلة الاتصال بالخادم (Timeout بعد 20 ثانية)."
                else "Connection timed out waiting for server response."
            root is ConnectException || t is ConnectException ->
                if (isRtl) "تعذر الاتصال بالخادم أو تم رفض الاتصال."
                else "Could not connect to server (ConnectException)."
            root is SecurityException || t is SecurityException || (t.message?.contains("CLEARTEXT", true) == true) ->
                if (isRtl) "تم حظر الاتصال أمنياً (استخدم رابطاً آمناً يبدأ بـ https://)."
                else "Connection blocked by security policy (use https:// URL)."
            else ->
                if (isRtl) "تعذر جلب الرابط: ${root.localizedMessage ?: t.javaClass.simpleName}"
                else "Failed to fetch URL: ${root.localizedMessage ?: t.javaClass.simpleName}"
        }
        val details = buildString {
            append(t.javaClass.simpleName)
            if (!t.message.isNullOrBlank()) append(": ").append(t.message)
            if (root !== t && !root.message.isNullOrBlank()) {
                append(" | Cause: ").append(root.javaClass.simpleName).append(": ").append(root.message)
            }
            append(" | URL: ").append(url)
        }
        return LinkAnalysisException(message = msg, technicalDetails = details, cause = t)
    }

    fun parseHtmlListingMetadata(
        originalUrl: String,
        normalizedUrl: String,
        kind: AppLinkKind,
        packageId: String,
        html: String,
        isRtl: Boolean,
    ): AppLinkMetadata {
        val hostFallback = runCatching { URI(normalizedUrl).host }.getOrNull() ?: "App Showcase"
        val rawTitle = extractMetaContent(html, "property", "og:title")
            ?: extractMetaContent(html, "name", "twitter:title")
            ?: Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            ?: packageId.ifBlank { hostFallback }
        val cleanTitle = decodeBasicEntities(rawTitle)
            .replace(" - Apps on Google Play", "", ignoreCase = true)
            .replace(" - تطبيقات على Google Play", "", ignoreCase = true)
            .trim()
            .take(80)
            .ifBlank { "App Showcase" }

        val desc = decodeBasicEntities(
            extractMetaContent(html, "property", "og:description")
                ?: extractMetaContent(html, "name", "description")
                ?: "",
        ).trim().take(360)

        val iconUrl = extractMetaContent(html, "property", "og:image")
            ?: Regex("""<link[^>]*rel=["'](?:apple-touch-icon|icon)[^"']*["'][^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1).orEmpty()

        val screenshots = Regex("""https://play-lh\.googleusercontent\.com/[^\s"'<>]+""")
            .findAll(html)
            .map { it.value }
            .filterNot { it == iconUrl || it.contains("=s64") || it.contains("=w48") }
            .distinct()
            .take(6)
            .toList()

        val developer = Regex("""/store/apps/dev(?:eloper)?\?id=([^"'&<]+)""")
            .find(html)?.groupValues?.get(1)?.let { java.net.URLDecoder.decode(it, "UTF-8") }
            ?: hostFallback

        val rating = Regex("""aria-label=["'][^"']*?(\d\.\d)[^"']*["']""").find(html)?.groupValues?.get(1).orEmpty()
        val isStore = kind == AppLinkKind.GOOGLE_PLAY

        return AppLinkMetadata(
            originalUrl = originalUrl,
            normalizedUrl = normalizedUrl,
            kind = kind,
            appName = cleanTitle,
            developer = developer,
            packageId = packageId,
            category = if (isStore) "Mobile App" else "Web App",
            ratingText = rating,
            description = desc.ifBlank {
                if (isRtl) "صفحة عرض ويب متجاوبة أُنشئت من البيانات الظاهرة للرابط."
                else "Responsive web showcase generated from public link metadata."
            },
            iconUrl = iconUrl,
            screenshotUrls = screenshots,
            requiresLocalApkForCodeInspection = isStore,
            noticeBanner = if (isStore) {
                if (isRtl) "تُحوَّل بيانات العرض العامة لـ Google Play فقط ولا يُستخرج كود التطبيق — لفحص الموارد ارفع ملف .apk محلياً."
                else "Public Google Play listing metadata only — upload a local .apk for UI/resource inspection."
            } else {
                if (isRtl) "تم تحليل الرابط العام وتحويله إلى صفحة HTML قابلة للتعديل (أو استخدم التحليل المتقدم لمواقع React/Vue)."
                else "Public web link analyzed into editable HTML (or run Advanced Analysis for JS/SPA sites)."
            },
        )
    }

    fun buildShowcaseWebsiteHtml(metadata: AppLinkMetadata, isRtl: Boolean): String {
        val lang = if (isRtl) "ar" else "en"
        val dir = if (isRtl) "rtl" else "ltr"
        val name = HtmlToolkit.escapeHtml(metadata.appName)
        val dev = HtmlToolkit.escapeHtml(metadata.developer.ifBlank { "WebForge Publisher" })
        val desc = HtmlToolkit.escapeHtml(metadata.description)
        val link = HtmlToolkit.escapeHtml(metadata.normalizedUrl)
        val iconTag = if (metadata.iconUrl.isNotBlank()) {
            """<img src="${HtmlToolkit.escapeHtml(metadata.iconUrl)}" alt="$name" class="app-icon" />"""
        } else {
            """<div class="app-icon-fallback">${name.take(2).uppercase(Locale.US)}</div>"""
        }
        val galleryHtml = if (metadata.screenshotUrls.isNotEmpty()) {
            metadata.screenshotUrls.joinToString("\n") { url ->
                """<img src="${HtmlToolkit.escapeHtml(url)}" alt="$name screenshot" class="shot" loading="lazy" />"""
            }
        } else {
            """
            <div class="card"><h3>${if (isRtl) "تجربة سريعة" else "Fast Experience"}</h3><p>$desc</p></div>
            <div class="card"><h3>${if (isRtl) "متجاوب بالكامل" else "Fully Responsive"}</h3><p>${if (isRtl) "يعمل بسلاسة على الجوال والكمبيوتر." else "Adapts cleanly across phone, tablet, and desktop."}</p></div>
            """.trimIndent()
        }

        return """
<!DOCTYPE html>
<html lang="$lang" dir="$dir">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <meta name="description" content="$desc" />
  <meta property="og:title" content="$name" />
  <meta property="og:description" content="$desc" />
  <title>$name</title>
  <style>
    :root{--bg:#090817;--surface:#14122D;--border:rgba(165,180,252,.22);--text:#F8FAFC;--muted:#CBD5E1;--primary:#5B3DF5;--accent:#00C6FF;}
    *{box-sizing:border-box}
    body{margin:0;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:var(--bg);color:var(--text);line-height:1.65;}
    .banner{background:rgba(0,198,255,.12);border-bottom:1px solid var(--border);padding:10px 16px;text-align:center;font-size:12.5px;color:#BAE6FD;}
    .wrap{max-width:960px;margin:0 auto;padding:20px 16px 48px;}
    .hero{background:linear-gradient(135deg,#1E1B4B,#312E81);border:1px solid var(--border);border-radius:24px;padding:24px;display:flex;gap:18px;align-items:center;flex-wrap:wrap;}
    .app-icon{width:88px;height:88px;border-radius:20px;object-fit:cover;background:#fff;box-shadow:0 12px 28px rgba(0,0,0,.4);}
    .app-icon-fallback{width:88px;height:88px;border-radius:20px;background:linear-gradient(135deg,var(--primary),var(--accent));display:flex;align-items:center;justify-content:center;font-size:28px;font-weight:800;}
    .cta{display:inline-block;margin-top:12px;padding:11px 22px;border-radius:999px;background:linear-gradient(90deg,var(--primary),var(--accent));color:#fff;text-decoration:none;font-weight:700;}
    .gallery{display:flex;gap:12px;overflow-x:auto;padding:12px 0;}
    .shot{height:240px;border-radius:16px;border:1px solid var(--border);object-fit:cover;}
    .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;margin-top:16px;}
    .card{background:var(--surface);border:1px solid var(--border);border-radius:18px;padding:16px;}
    .spec{display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid rgba(255,255,255,.07);font-size:13.5px;}
  </style>
</head>
<body>
  <div class="banner">${HtmlToolkit.escapeHtml(metadata.noticeBanner)}</div>
  <main class="wrap">
    <section class="hero">
      $iconTag
      <div style="flex:1;min-width:220px;">
        <h1 style="margin:0 0 6px;font-size:26px;">$name</h1>
        <p style="margin:0;color:var(--muted);font-size:14px;">$dev ${if (metadata.ratingText.isNotBlank()) " • ★ ${HtmlToolkit.escapeHtml(metadata.ratingText)}" else ""}</p>
        <p style="margin:10px 0 0;font-size:14px;">$desc</p>
        <a class="cta" href="$link" target="_blank" rel="noopener">${if (isRtl) "فتح رابط التطبيق الأصلي ↗" else "Open Official App Link ↗"}</a>
      </div>
    </section>

    <section style="margin-top:20px;">
      <h2>${if (isRtl) "معاينة وصور التطبيق" else "App Previews & Highlights"}</h2>
      <div class="gallery">
        $galleryHtml
      </div>
    </section>

    <section class="grid">
      <div class="card">
        <h3 style="margin-top:0;">${if (isRtl) "مواصفات التطبيق" else "App Specifications"}</h3>
        <div class="spec"><span>${if (isRtl) "المطور" else "Developer"}</span><strong>$dev</strong></div>
        ${if (metadata.packageId.isNotBlank()) "<div class='spec'><span>Package ID</span><code>${HtmlToolkit.escapeHtml(metadata.packageId)}</code></div>" else ""}
        <div class="spec"><span>${if (isRtl) "التصنيف" else "Category"}</span><strong>${HtmlToolkit.escapeHtml(metadata.category)}</strong></div>
      </div>
      <div class="card">
        <h3 style="margin-top:0;">${if (isRtl) "ملاحظة التخصيص" else "Ready to Customize"}</h3>
        <p style="color:var(--muted);font-size:13.5px;">${if (isRtl) "يمكنك تعديل هذا الموقع في المحرر وتصديره كـ HTML أو PWA أو تطبيق أندرويد APK مباشرة." else "Edit this showcase inside WebForge Editor and export as Single HTML, PWA, or Android APK."}</p>
      </div>
    </section>
  </main>
</body>
</html>
        """.trimIndent()
    }

    private fun extractMetaContent(html: String, attrKey: String, attrVal: String): String? {
        val pattern1 = Regex(
            """<meta[^>]*$attrKey\s*=\s*["']${Regex.escape(attrVal)}["'][^>]*content\s*=\s*["']([^"']*)["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        val pattern2 = Regex(
            """<meta[^>]*content\s*=\s*["']([^"']*)["'][^>]*$attrKey\s*=\s*["']${Regex.escape(attrVal)}["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        return (pattern1.find(html) ?: pattern2.find(html))?.groupValues?.get(1)
    }

    private fun extractQueryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        return rawQuery.split('&').firstOrNull { it.startsWith("$key=") }?.substringAfter('=')
    }

    private fun decodeBasicEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
}
