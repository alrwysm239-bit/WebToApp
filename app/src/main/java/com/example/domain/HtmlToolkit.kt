package com.example.domain

import java.util.Locale

data class MinifyResult(
    val code: String,
    val originalBytes: Int,
    val minifiedBytes: Int,
) {
    val savedPercent: Int
        get() = if (originalBytes <= 0) 0
        else (((originalBytes - minifiedBytes).coerceAtLeast(0) * 100.0) / originalBytes).toInt()
}

data class SiteIdentityMetadata(
    val detectedName: String,
    val description: String,
    val themeColorHex: String,
    val canonicalUrl: String,
    val suggestedPackageName: String,
    val suggestedDomainSlug: String,
    val freeDomains: List<String>,
    val iconHref: String = "",
    val lang: String = "",
    val dir: String = "",
    val existingPackageName: String? = null,
)

object HtmlToolkit {

    private val voidTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )

    internal val JAVA_RESERVED_KEYWORDS = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
        "class", "const", "continue", "default", "do", "double", "else", "enum",
        "extends", "final", "finally", "float", "for", "goto", "if", "implements",
        "import", "instanceof", "int", "interface", "long", "native", "new",
        "package", "private", "protected", "public", "return", "short", "static",
        "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
        "transient", "try", "void", "volatile", "while", "true", "false", "null",
        "var", "record", "sealed", "yield", "permits", "non-sealed", "open", "module"
    )

    private val arabicTranslitMap = mapOf(
        'ا' to "a", 'أ' to "a", 'إ' to "i", 'آ' to "aa", 'ء' to "", 'ؤ' to "o", 'ئ' to "e",
        'ب' to "b", 'ت' to "t", 'ث' to "th", 'ج' to "j", 'ح' to "h", 'خ' to "kh",
        'د' to "d", 'ذ' to "dh", 'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "sh",
        'ص' to "s", 'ض' to "d", 'ط' to "t", 'ظ' to "z", 'ع' to "a", 'غ' to "gh",
        'ف' to "f", 'ق' to "q", 'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n",
        'ه' to "h", 'ة' to "a", 'و' to "w", 'ي' to "y", 'ى' to "a",
        '٠' to "0", '١' to "1", '٢' to "2", '٣' to "3", '٤' to "4",
        '٥' to "5", '٦' to "6", '٧' to "7", '٨' to "8", '٩' to "9",
    )

    fun transliterateArabicToLatin(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            val mapped = arabicTranslitMap[ch]
            when {
                mapped != null -> sb.append(mapped)
                ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Extracts app/website name in strict priority order:
     * 1) manifest.json / manifest.webmanifest (name / short_name)
     * 2) <meta name="application-name">
     * 3) <meta property="og:site_name">
     * 4) <title>
     * 5) first <h1>
     * 6) filename (stripped of extension)
     */
    fun extractNameByPriority(
        html: String,
        assets: List<com.example.data.model.ProjectAsset> = emptyList(),
        fileName: String? = null,
    ): String? {
        val manifestAsset = assets.firstOrNull { asset ->
            val p = asset.path.lowercase(Locale.US)
            (p == "manifest.json" || p.endsWith("/manifest.json") ||
                p == "manifest.webmanifest" || p.endsWith("/manifest.webmanifest")) &&
                !asset.textContent.isNullOrBlank()
        }
        if (manifestAsset?.textContent != null) {
            val manifestText = manifestAsset.textContent
            val parsedName = runCatching {
                val obj = org.json.JSONObject(manifestText)
                obj.optString("name").trim().ifBlank { obj.optString("short_name").trim() }
            }.getOrElse {
                val n = Regex(""""name"\s*:\s*"([^"]+)"""").find(manifestText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                n.ifBlank {
                    Regex(""""short_name"\s*:\s*"([^"]+)"""").find(manifestText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                }
            }
            if (parsedName.isNotBlank()) return parsedName.take(60)
        }

        val sample = if (html.length > 32_000) html.substring(0, 32_000) else html

        extractMetaContent(sample, "application-name")?.let { return it.take(60) }
        extractMetaContent(sample, "og:site_name")?.let { return it.take(60) }

        val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(sample)
        val rawTitle = titleMatch?.groupValues?.getOrNull(1)?.let(::decodeHtmlEntities)
            ?.replace(Regex("""\s+"""), " ")?.trim()
        if (!rawTitle.isNullOrBlank()) return rawTitle.take(60)

        val h1Match = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(sample)
        val rawH1 = h1Match?.groupValues?.getOrNull(1)
            ?.replace(Regex("""<[^>]+>"""), " ")
            ?.let(::decodeHtmlEntities)
            ?.replace(Regex("""\s+"""), " ")?.trim()
        if (!rawH1.isNullOrBlank()) return rawH1.take(60)

        val cleanFileName = fileName?.substringAfterLast('/')?.substringBeforeLast('.')
            ?.replace('_', ' ')?.replace('-', ' ')?.trim()
        return cleanFileName?.take(60)?.takeIf { it.isNotBlank() }
    }

    fun extractTitle(html: String): String? = extractNameByPriority(html = html)

    /**
     * Reads an existing package/applicationId from imported AndroidManifest.xml, build.gradle(.kts),
     * or capacitor.config.(json|ts|js) if present.
     */
    fun extractExistingPackageName(
        assets: List<com.example.data.model.ProjectAsset>,
        fallbackHtml: String = "",
    ): String? {
        for (asset in assets) {
            val content = asset.textContent ?: continue
            val lowerPath = asset.path.lowercase(Locale.US)
            if (lowerPath.endsWith("androidmanifest.xml")) {
                Regex("""\bpackage\s*=\s*["']([a-zA-Z_][a-zA-Z0-9_.]*)["']""")
                    .find(content)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.contains('.') }
                    ?.let { return normalizePackageName(it) }
            }
            if (lowerPath.endsWith("build.gradle") || lowerPath.endsWith("build.gradle.kts")) {
                Regex("""applicationId\s*(?:=|\s)\s*["']([a-zA-Z_][a-zA-Z0-9_.]*)["']""")
                    .find(content)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.contains('.') }
                    ?.let { return normalizePackageName(it) }
                Regex("""namespace\s*(?:=|\s)\s*["']([a-zA-Z_][a-zA-Z0-9_.]*)["']""")
                    .find(content)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.contains('.') }
                    ?.let { return normalizePackageName(it) }
            }
            if (lowerPath.contains("capacitor.config")) {
                Regex("""appId["']?\s*[:=]\s*["']([a-zA-Z_][a-zA-Z0-9_.]*)["']""")
                    .find(content)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.contains('.') }
                    ?.let { return normalizePackageName(it) }
            }
        }
        if (fallbackHtml.contains("applicationId", ignoreCase = true) || fallbackHtml.contains("appId")) {
            Regex("""(?:applicationId|appId)["']?\s*[:=]\s*["']([a-zA-Z_][a-zA-Z0-9_.]*)["']""")
                .find(fallbackHtml)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.contains('.') }
                ?.let { return normalizePackageName(it) }
        }
        return null
    }

    fun buildTenFreeDomains(slug: String): List<String> {
        val clean = slug.ifBlank { "webforge-site" }.take(32).trimEnd('-')
        return listOf(
            "$clean.pages.dev",
            "$clean-app.pages.dev",
            "$clean.netlify.app",
            "$clean-site.netlify.app",
            "$clean.vercel.app",
            "$clean-web.vercel.app",
            "$clean.web.app",
            "$clean-live.web.app",
            "$clean.github.io",
            "webforge-$clean.github.io",
        )
    }

    fun extractSiteMetadata(
        html: String,
        fallbackName: String = "WebForge App",
        assets: List<com.example.data.model.ProjectAsset> = emptyList(),
        fileName: String? = null,
    ): SiteIdentityMetadata {
        val sample = if (html.length > 32_000) html.substring(0, 32_000) else html
        val detectedName = extractNameByPriority(sample, assets, fileName)
            ?.replace(Regex("""\s*[—|\-•]\s*WebForge\s*$""", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: fallbackName.ifBlank { "WebForge App" }

        val manifestJson = assets.firstOrNull {
            val p = it.path.lowercase(Locale.US)
            (p == "manifest.json" || p.endsWith("/manifest.json") ||
                p == "manifest.webmanifest" || p.endsWith("/manifest.webmanifest")) &&
                !it.textContent.isNullOrBlank()
        }?.textContent?.let { raw -> runCatching { org.json.JSONObject(raw) }.getOrNull() }

        val desc = extractMetaContent(sample, "description")
            ?: extractMetaContent(sample, "og:description")
            ?: manifestJson?.optString("description")?.trim()?.takeIf { it.isNotBlank() }
            ?: "Built with WebForge Studio"

        val themeColor = extractMetaContent(sample, "theme-color")
            ?.takeIf { Regex("""^#[0-9a-fA-F]{6}$""").matches(it.trim()) }
            ?.trim()
            ?: manifestJson?.optString("theme_color")?.trim()
                ?.takeIf { Regex("""^#[0-9a-fA-F]{6}$""").matches(it) }
            ?: "#5B3DF5"

        val iconHref = extractLinkHrefByRel(sample, "icon")
            ?: extractLinkHrefByRel(sample, "shortcut icon")
            ?: extractLinkHrefByRel(sample, "apple-touch-icon")
            ?: extractMetaContent(sample, "og:image")
            ?: ""

        val htmlTagMatch = Regex("""<html\b([^>]*)>""", RegexOption.IGNORE_CASE).find(sample)?.groupValues?.getOrNull(1).orEmpty()
        val lang = Regex("""\blang\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(htmlTagMatch)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val dir = Regex("""\bdir\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(htmlTagMatch)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val canonical = extractLinkHrefByRel(sample, "canonical")
            ?: extractMetaContent(sample, "og:url")
            ?: ""

        val existingPkg = extractExistingPackageName(assets, sample)
        val slug = slugify(detectedName)
        val pkg = existingPkg ?: generateAutoPackageName(appName = detectedName, developerSegment = "webforge", addRandomSuffix = false)
        val domains = buildTenFreeDomains(slug)

        return SiteIdentityMetadata(
            detectedName = detectedName,
            description = desc.take(180),
            themeColorHex = themeColor,
            canonicalUrl = canonical,
            suggestedPackageName = pkg,
            suggestedDomainSlug = slug,
            freeDomains = domains,
            iconHref = iconHref,
            lang = lang,
            dir = dir,
            existingPackageName = existingPkg,
        )
    }

    private fun extractLinkHrefByRel(sample: String, relValue: String): String? {
        val escaped = Regex.escape(relValue)
        val p1 = Regex(
            """<link[^>]*\brel\s*=\s*["'](?:[^"']*\s)?$escaped(?:\s[^"']*)?["'][^>]*\bhref\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        ).find(sample)?.groupValues?.getOrNull(1)
        val p2 = Regex(
            """<link[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*\brel\s*=\s*["'](?:[^"']*\s)?$escaped(?:\s[^"']*)?["']""",
            RegexOption.IGNORE_CASE,
        ).find(sample)?.groupValues?.getOrNull(1)
        return (p1 ?: p2)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun extractMetaContent(sample: String, nameOrProp: String): String? {
        val p1 = Regex(
            """<meta[^>]*\b(?:name|property)\s*=\s*["']${Regex.escape(nameOrProp)}["'][^>]*\bcontent\s*=\s*["']([^"']*)["']""",
            RegexOption.IGNORE_CASE,
        ).find(sample)?.groupValues?.getOrNull(1)
        val p2 = Regex(
            """<meta[^>]*\bcontent\s*=\s*["']([^"']*)["'][^>]*\b(?:name|property)\s*=\s*["']${Regex.escape(nameOrProp)}["']""",
            RegexOption.IGNORE_CASE,
        ).find(sample)?.groupValues?.getOrNull(1)
        return (p1 ?: p2)?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun generateAutoPackageName(
        appName: String,
        developerSegment: String = "webforge",
        addRandomSuffix: Boolean = false,
    ): String {
        val devSeg = toSafePackageSegment(developerSegment.ifBlank { "webforge" }, fallback = "webforge")
        val appSeg = toSafePackageSegment(appName.ifBlank { "myapp" }, fallback = "myapp")
        val suffix = if (addRandomSuffix) {
            val pool = "abcdefghjkmnpqrstuvwxyz23456789"
            buildString { repeat(3) { append(pool.random()) } }
        } else ""
        val combinedApp = sanitizeReservedSegment((appSeg + suffix).take(26), "myapp")
        return "com.$devSeg.$combinedApp"
    }

    fun validatePackageName(raw: String, isRtl: Boolean): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            return if (isRtl) "معرّف الحزمة (Package Name) مطلوب." else "Package name is required."
        }
        val parts = trimmed.split('.')
        if (parts.size < 2) {
            return if (isRtl) "يجب أن يحتوي معرّف الحزمة على قسمين على الأقل (مثال: com.dev.app)." else "Package name must have at least 2 segments (e.g. com.dev.app)."
        }
        for (seg in parts) {
            if (seg.isEmpty()) {
                return if (isRtl) "يحتوي معرّف الحزمة على نقطة مكررة أو فراغ غير صالح." else "Package name cannot contain empty segments or consecutive dots."
            }
            if (!seg[0].isLowerCase() || seg[0] !in 'a'..'z') {
                return if (isRtl) "كل جزء يجب أن يبدأ بحرف إنجليزي صغير (a-z): \"$seg\"" else "Each segment must start with a lowercase letter (a-z): \"$seg\""
            }
            if (seg.any { it !in 'a'..'z' && it !in '0'..'9' && it != '_' }) {
                return if (isRtl) "مسموح فقط بالأحرف الإنجليزية الصغيرة والأرقام في \"$seg\"." else "Only lowercase a-z, 0-9 and _ allowed in \"$seg\"."
            }
            if (seg in JAVA_RESERVED_KEYWORDS) {
                return if (isRtl) "الكلمة \"$seg\" محجوزة في Java ولا تصلح كاسم حزمة." else "\"$seg\" is a reserved Java keyword."
            }
        }
        return null
    }

    fun normalizePackageName(raw: String): String {
        val parts = transliterateArabicToLatin(raw)
            .lowercase(Locale.US)
            .split('.')
            .map { seg -> toSafePackageSegment(seg, fallback = "app") }
            .filter { it.isNotBlank() }
        return when {
            parts.size >= 3 -> parts.take(4).joinToString(".")
            parts.size == 2 -> "com.${parts[0]}.${parts[1]}"
            parts.size == 1 -> "com.webforge.${parts[0]}"
            else -> "com.webforge.myapp"
        }
    }

    private fun sanitizeReservedSegment(seg: String, fallback: String): String {
        var clean = seg.ifBlank { fallback }
        if (clean.first() !in 'a'..'z') clean = "a$clean"
        if (clean in JAVA_RESERVED_KEYWORDS) clean = "${clean}app"
        return clean
    }

    fun applySiteIdentityToHtml(
        rawHtml: String,
        siteTitle: String?,
        siteUrlOrDomain: String? = null,
        themeColorHex: String? = null,
    ): String = applyFullWebsiteSettingsToHtml(
        rawHtml = rawHtml,
        title = siteTitle,
        siteUrlOrDomain = siteUrlOrDomain,
        themeColorHex = themeColorHex,
    )

    fun applyFullWebsiteSettingsToHtml(
        rawHtml: String,
        title: String? = null,
        siteUrlOrDomain: String? = null,
        description: String? = null,
        shareImageUrl: String? = null,
        lang: String? = null,
        dir: String? = null,
        faviconHref: String? = null,
        themeColorHex: String? = null,
    ): String {
        var html = rawHtml
        val cleanLang = lang?.trim()?.takeIf { it.isNotBlank() }
        val cleanDir = dir?.trim()?.takeIf { it.equals("rtl", true) || it.equals("ltr", true) || it.equals("auto", true) }
        if (cleanLang != null || cleanDir != null) {
            val htmlOpenRegex = Regex("""<html\b([^>]*)>""", RegexOption.IGNORE_CASE)
            val m = htmlOpenRegex.find(html)
            if (m != null) {
                var attrs = m.groupValues[1]
                if (cleanLang != null) {
                    val langAttrRegex = Regex("""\blang\s*=\s*["'][^"']*["']""", RegexOption.IGNORE_CASE)
                    attrs = if (langAttrRegex.containsMatchIn(attrs)) {
                        langAttrRegex.replaceFirst(attrs, """lang="${escapeHtmlAttr(cleanLang)}"""")
                    } else {
                        """$attrs lang="${escapeHtmlAttr(cleanLang)}""""
                    }
                }
                if (cleanDir != null) {
                    val dirAttrRegex = Regex("""\bdir\s*=\s*["'][^"']*["']""", RegexOption.IGNORE_CASE)
                    attrs = if (dirAttrRegex.containsMatchIn(attrs)) {
                        dirAttrRegex.replaceFirst(attrs, """dir="${escapeHtmlAttr(cleanDir.lowercase(Locale.US))}"""")
                    } else {
                        """$attrs dir="${escapeHtmlAttr(cleanDir.lowercase(Locale.US))}""""
                    }
                }
                html = html.replaceRange(m.range, "<html${attrs}>")
            }
        }

        val cleanTitle = title?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle != null) {
            val escaped = escapeHtmlAttr(cleanTitle)
            val titleRegex = Regex("""<title[^>]*>[\s\S]*?</title>""", RegexOption.IGNORE_CASE)
            html = if (titleRegex.containsMatchIn(html)) {
                titleRegex.replaceFirst(html, "<title>$escaped</title>")
            } else {
                injectIntoHead(html, "  <title>$escaped</title>")
            }
            html = upsertMetaTag(html, attrKey = "property", attrValue = "og:title", content = escaped)
            html = upsertMetaTag(html, attrKey = "name", attrValue = "application-name", content = escaped)
        }

        val cleanDesc = description?.trim()?.takeIf { it.isNotBlank() }
        if (cleanDesc != null) {
            val escaped = escapeHtmlAttr(cleanDesc)
            html = upsertMetaTag(html, attrKey = "name", attrValue = "description", content = escaped)
            html = upsertMetaTag(html, attrKey = "property", attrValue = "og:description", content = escaped)
        }

        val cleanDomain = siteUrlOrDomain?.trim()?.takeIf { it.isNotBlank() }?.let { dom ->
            if (dom.startsWith("http://", true) || dom.startsWith("https://", true)) dom else "https://$dom"
        }
        if (cleanDomain != null) {
            val escapedUrl = escapeHtmlAttr(cleanDomain)
            val canonicalRegex = Regex("""(<link[^>]*\brel\s*=\s*["']canonical["'][^>]*\bhref\s*=\s*["'])[^"']*(['"])""", RegexOption.IGNORE_CASE)
            html = if (canonicalRegex.containsMatchIn(html)) {
                canonicalRegex.replaceFirst(html, "$1$escapedUrl$2")
            } else {
                injectIntoHead(html, """  <link rel="canonical" href="$escapedUrl">""")
            }
            html = upsertMetaTag(html, attrKey = "property", attrValue = "og:url", content = escapedUrl)
        }

        val cleanShareImg = shareImageUrl?.trim()?.takeIf { it.isNotBlank() }
        if (cleanShareImg != null) {
            html = upsertMetaTag(html, attrKey = "property", attrValue = "og:image", content = escapeHtmlAttr(cleanShareImg))
        }

        val cleanFavicon = faviconHref?.trim()?.takeIf { it.isNotBlank() }
        if (cleanFavicon != null) {
            val escapedFav = escapeHtmlAttr(cleanFavicon)
            val favRegex = Regex("""(<link[^>]*\brel\s*=\s*["'](?:shortcut\s+)?icon["'][^>]*\bhref\s*=\s*["'])[^"']*(['"])""", RegexOption.IGNORE_CASE)
            html = if (favRegex.containsMatchIn(html)) {
                favRegex.replaceFirst(html, "$1$escapedFav$2")
            } else {
                injectIntoHead(html, """  <link rel="icon" href="$escapedFav">""")
            }
        }

        val cleanColor = themeColorHex?.trim()?.takeIf { Regex("""^#[0-9a-fA-F]{6}$""").matches(it) }
        if (cleanColor != null) {
            html = upsertMetaTag(html, attrKey = "name", attrValue = "theme-color", content = cleanColor)
        }
        return html
    }

    private fun upsertMetaTag(html: String, attrKey: String, attrValue: String, content: String): String {
        val escapedAttrVal = Regex.escape(attrValue)
        val regex = Regex(
            """(<meta[^>]*\b$attrKey\s*=\s*["']$escapedAttrVal["'][^>]*\bcontent\s*=\s*["'])[^"']*(['"])""",
            RegexOption.IGNORE_CASE,
        )
        return if (regex.containsMatchIn(html)) {
            regex.replaceFirst(html, "$1$content$2")
        } else {
            injectIntoHead(html, """  <meta $attrKey="$attrValue" content="$content">""")
        }
    }

    private fun injectIntoHead(html: String, tagLine: String): String {
        val closeHead = Regex("""</head>""", RegexOption.IGNORE_CASE).find(html)
        return if (closeHead != null) {
            html.replaceRange(closeHead.range, "$tagLine\n${closeHead.value}")
        } else {
            val openHead = Regex("""<head[^>]*>""", RegexOption.IGNORE_CASE).find(html)
            if (openHead != null) {
                html.replaceRange(openHead.range, "${openHead.value}\n$tagLine")
            } else {
                "$tagLine\n$html"
            }
        }
    }

    fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var out = Regex("""&#x([0-9a-fA-F]+);""").replace(input) { m ->
            val cp = m.groupValues[1].toIntOrNull(16) ?: return@replace m.value
            runCatching { String(Character.toChars(cp)) }.getOrDefault(m.value)
        }
        out = Regex("""&#(\d+);""").replace(out) { m ->
            val cp = m.groupValues[1].toIntOrNull() ?: return@replace m.value
            runCatching { String(Character.toChars(cp)) }.getOrDefault(m.value)
        }
        return out
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
    }

    fun slugify(input: String): String {
        val transliterated = transliterateArabicToLatin(input)
        val cleaned = transliterated.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return cleaned.take(40).trimEnd('-').ifEmpty { "webforge-site" }
    }

    fun safeFileName(input: String): String {
        val cleaned = input.trim()
            .replace(Regex("""[/\\:*?"<>|\u0000-\u001F]+"""), " ")
            .replace(Regex("""\s+"""), "-")
            .trim('-', '.')
        return cleaned.take(64).ifEmpty { "webforge-app" }
    }

    fun toSafePackageSegment(input: String, fallback: String = "app"): String {
        val transliterated = transliterateArabicToLatin(input)
        val cleaned = transliterated.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]"), "")
            .take(24)
        val base = when {
            cleaned.isEmpty() -> fallback
            cleaned.first().isDigit() -> "a$cleaned"
            else -> cleaned
        }
        return sanitizeReservedSegment(base, fallback)
    }

    fun formatHtml(rawHtml: String): String {
        val trimmed = rawHtml.trim()
        if (trimmed.isEmpty()) return ""

        val tokenRegex = Regex(
            """(<!--[\s\S]*?-->|<!DOCTYPE[^>]*>|<script\b[^>]*>[\s\S]*?</script>|<style\b[^>]*>[\s\S]*?</style>|<pre\b[^>]*>[\s\S]*?</pre>|</?[a-zA-Z][^>]*>)""",
            RegexOption.IGNORE_CASE,
        )

        val output = StringBuilder()
        var indent = 0
        var lastIndex = 0

        fun appendIndented(line: String, level: Int) {
            if (line.isBlank()) return
            repeat(level.coerceAtLeast(0)) { output.append("  ") }
            output.append(line.trim()).append('\n')
        }

        for (match in tokenRegex.findAll(trimmed)) {
            val textBetween = trimmed.substring(lastIndex, match.range.first)
            if (textBetween.isNotBlank()) {
                val collapsed = textBetween.replace(Regex("""\s+"""), " ").trim()
                appendIndented(collapsed, indent)
            }

            val token = match.value.trim()
            val lower = token.lowercase(Locale.US)

            when {
                lower.startsWith("<!") || lower.startsWith("<?") -> {
                    appendIndented(token, indent)
                }
                lower.startsWith("</") -> {
                    indent = (indent - 1).coerceAtLeast(0)
                    appendIndented(token, indent)
                }
                lower.startsWith("<script") || lower.startsWith("<style") || lower.startsWith("<pre") -> {
                    appendIndented(token, indent)
                }
                else -> {
                    val tagName = Regex("""^<\s*([a-zA-Z0-9:-]+)""").find(lower)?.groupValues?.get(1) ?: ""
                    val isSelfClosing = token.endsWith("/>") || tagName in voidTags
                    appendIndented(token, indent)
                    if (!isSelfClosing) {
                        indent++
                    }
                }
            }
            lastIndex = match.range.last + 1
        }

        if (lastIndex < trimmed.length) {
            val tail = trimmed.substring(lastIndex).replace(Regex("""\s+"""), " ").trim()
            if (tail.isNotEmpty()) appendIndented(tail, indent)
        }

        return output.toString().trimEnd()
    }

    fun minifyHtml(rawHtml: String): MinifyResult {
        val originalBytes = rawHtml.toByteArray(Charsets.UTF_8).size
        if (rawHtml.isBlank()) return MinifyResult("", originalBytes, 0)

        var result = rawHtml
        // Preserve <pre> and <textarea> blocks using placeholders
        val preserved = mutableListOf<String>()
        result = Regex("""<(pre|textarea)\b[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE).replace(result) { m ->
            preserved.add(m.value)
            "__WF_PRESERVE_${preserved.lastIndex}__"
        }

        // Minify inline <style> blocks
        result = Regex("""(<style\b[^>]*>)([\s\S]*?)(</style>)""", RegexOption.IGNORE_CASE).replace(result) { m ->
            "${m.groupValues[1]}${minifyCss(m.groupValues[2])}${m.groupValues[3]}"
        }

        // Minify inline <script> blocks (without src)
        result = Regex("""(<script\b(?![^>]*\bsrc=)[^>]*>)([\s\S]*?)(</script>)""", RegexOption.IGNORE_CASE).replace(result) { m ->
            "${m.groupValues[1]}${minifyJs(m.groupValues[2])}${m.groupValues[3]}"
        }

        // Strip HTML comments (keep conditional comments)
        result = Regex("""<!--(?!\[if)[\s\S]*?-->""").replace(result, "")
        // Collapse inter-tag whitespace
        result = Regex(""">\s+<""").replace(result, "><")
        // Collapse consecutive spaces/newlines
        result = Regex("""\s{2,}""").replace(result, " ").trim()

        // Restore preserved blocks
        preserved.forEachIndexed { idx, block ->
            result = result.replace("__WF_PRESERVE_${idx}__", block)
        }

        val minifiedBytes = result.toByteArray(Charsets.UTF_8).size
        return MinifyResult(result, originalBytes, minifiedBytes)
    }

    fun minifyCss(rawCss: String): String {
        return rawCss
            .replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""\s+"""), " ")
            .replace(Regex("""\s*([{}:;,>+~])\s*"""), "$1")
            .replace(";}", "}")
            .trim()
    }

    fun minifyJs(rawJs: String): String {
        val lines = rawJs.lines().map { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("//")) "" else trimmed
        }.filter { it.isNotEmpty() }
        return lines.joinToString("\n")
            .replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .trim()
    }

    fun fixRelativeLinks(rawHtml: String, assetPaths: List<String>): Pair<String, Int> {
        var fixCount = 0
        val normalizedAssetMap = assetPaths.associateBy { it.lowercase(Locale.US).trimStart('/') }

        val attrRegex = Regex("""(\b(?:href|src|action|poster)\s*=\s*)(["'])([^"']+)\2""", RegexOption.IGNORE_CASE)
        var updated = attrRegex.replace(rawHtml) { match ->
            val prefix = match.groupValues[1]
            val quote = match.groupValues[2]
            val url = match.groupValues[3].trim()

            if (url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true) ||
                url.startsWith("data:", ignoreCase = true) ||
                url.startsWith("mailto:", ignoreCase = true) ||
                url.startsWith("tel:", ignoreCase = true) ||
                url.startsWith("#") ||
                url.startsWith("javascript:", ignoreCase = true)
            ) {
                match.value
            } else {
                var clean = url
                    .replace("\\", "/")
                    .removePrefix("./")
                    .trimStart('/')
                while (clean.startsWith("../")) {
                    clean = clean.removePrefix("../")
                }
                val matchedAsset = normalizedAssetMap[clean.lowercase(Locale.US)]
                    ?: assetPaths.firstOrNull { it.endsWith("/$clean", ignoreCase = true) }
                    ?: clean
                if (matchedAsset != url) {
                    fixCount++
                }
                "$prefix$quote$matchedAsset$quote"
            }
        }

        val cssUrlRegex = Regex("""url\(\s*(["']?)([^)"']+)\1\s*\)""", RegexOption.IGNORE_CASE)
        updated = cssUrlRegex.replace(updated) { match ->
            val quote = match.groupValues[1]
            val url = match.groupValues[2].trim()
            if (url.startsWith("http") || url.startsWith("data:") || url.startsWith("#")) {
                match.value
            } else {
                val clean = url.replace("\\", "/").removePrefix("./").trimStart('/')
                val matched = normalizedAssetMap[clean.lowercase(Locale.US)] ?: clean
                if (matched != url) fixCount++
                "url($quote$matched$quote)"
            }
        }

        return updated to fixCount
    }

    fun injectViewportSeoAndIcon(
        rawHtml: String,
        title: String,
        description: String,
        themeColorHex: String,
        hasFavicon: Boolean = true,
    ): String {
        var html = rawHtml.trim()
        val firstScriptIdx = Regex("""<script\b""", RegexOption.IGNORE_CASE).find(html)?.range?.first ?: html.length
        val preamble = html.substring(0, firstScriptIdx)

        if (!preamble.contains("<!doctype", ignoreCase = true)) {
            html = "<!DOCTYPE html>\n$html"
        }
        val curScriptIdx = Regex("""<script\b""", RegexOption.IGNORE_CASE).find(html)?.range?.first ?: html.length
        val curPreamble = html.substring(0, curScriptIdx)
        if (!curPreamble.contains("<html", ignoreCase = true)) {
            html = "<!DOCTYPE html>\n<html lang=\"ar\" dir=\"rtl\">\n<head>\n</head>\n<body>\n$rawHtml\n</body>\n</html>"
        } else if (!curPreamble.contains("<head", ignoreCase = true)) {
            html = Regex("""(<html[^>]*>)""", RegexOption.IGNORE_CASE)
                .replaceFirst(html, "$1\n<head>\n</head>")
        }

        val headSectionMatch = Regex("""<head[^>]*>([\s\S]*?)</head>""", RegexOption.IGNORE_CASE).find(html)
        val headerScope = headSectionMatch?.value ?: html.take(4096)

        val tagsToInject = buildString {
            if (!headerScope.contains("charset", ignoreCase = true)) {
                appendLine("  <meta charset=\"UTF-8\">")
            }
            if (!headerScope.contains("name=\"viewport\"", ignoreCase = true) &&
                !headerScope.contains("name='viewport'", ignoreCase = true)
            ) {
                appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, viewport-fit=cover\">")
            }
            if (!headerScope.contains("<title", ignoreCase = true)) {
                appendLine("  <title>${escapeHtmlAttr(title)}</title>")
            }
            if (!headerScope.contains("name=\"description\"", ignoreCase = true)) {
                appendLine("  <meta name=\"description\" content=\"${escapeHtmlAttr(description)}\">")
            }
            if (!headerScope.contains("property=\"og:title\"", ignoreCase = true)) {
                appendLine("  <meta property=\"og:title\" content=\"${escapeHtmlAttr(title)}\">")
            }
            if (!headerScope.contains("property=\"og:description\"", ignoreCase = true)) {
                appendLine("  <meta property=\"og:description\" content=\"${escapeHtmlAttr(description)}\">")
            }
            if (!headerScope.contains("name=\"theme-color\"", ignoreCase = true)) {
                appendLine("  <meta name=\"theme-color\" content=\"${escapeHtmlAttr(themeColorHex)}\">")
            }
            if (hasFavicon && !headerScope.contains("rel=\"icon\"", ignoreCase = true)) {
                appendLine("  <link rel=\"icon\" type=\"image/png\" href=\"favicon.png\">")
            }
        }

        if (tagsToInject.isBlank()) return html

        val headSearchLimit = Regex("""<script\b""", RegexOption.IGNORE_CASE).find(html)?.range?.first ?: html.length
        val headMatch = Regex("""<head[^>]*>""", RegexOption.IGNORE_CASE).find(html.substring(0, headSearchLimit))
        return if (headMatch != null) {
            html.replaceRange(headMatch.range, "${headMatch.value}\n$tagsToInject")
        } else {
            "$tagsToInject\n$html"
        }
    }

    fun injectPwaLinks(rawHtml: String): String {
        var html = rawHtml
        val headAdditions = StringBuilder()
        if (!html.contains("manifest.webmanifest", ignoreCase = true) &&
            !html.contains("manifest.json", ignoreCase = true)
        ) {
            headAdditions.appendLine("""  <link rel="manifest" href="manifest.webmanifest">""")
            headAdditions.appendLine("""  <link rel="apple-touch-icon" href="icon-192.png">""")
        }
        if (!html.contains("serviceWorker.register", ignoreCase = true)) {
            headAdditions.appendLine(
                """  <script>if('serviceWorker'in navigator){window.addEventListener('load',function(){navigator.serviceWorker.register('./sw.js').catch(function(){});});}</script>""",
            )
        }
        if (headAdditions.isNotEmpty()) {
            val closeHead = Regex("""</head>""", RegexOption.IGNORE_CASE).find(html)
            html = if (closeHead != null) {
                html.replaceRange(closeHead.range, "${headAdditions.toString().trimEnd()}\n${closeHead.value}")
            } else {
                "${headAdditions.toString().trimEnd()}\n$html"
            }
        }
        return html
    }

    fun escapeHtml(value: String): String = escapeHtmlAttr(value)

    fun escapeHtml(value: String): String = escapeHtmlAttr(value)

    private fun escapeHtmlAttr(value: String): String =
        value.replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    fun defaultStarterHtml(isArabic: Boolean): String {
        return if (isArabic) {
            """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>موقعي التفاعلي — WebForge</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: system-ui, -apple-system, sans-serif;
      background: linear-gradient(160deg, #0C0A20 0%, #1C1840 100%);
      color: #F4F6FF;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .card {
      width: 100%;
      max-width: 440px;
      background: rgba(28, 24, 64, 0.92);
      border: 1.5px solid #5B3DF5;
      border-radius: 24px;
      padding: 28px;
      box-shadow: 0 20px 50px rgba(91, 61, 245, 0.25);
      text-align: center;
    }
    .badge {
      display: inline-block;
      padding: 6px 14px;
      border-radius: 999px;
      background: rgba(0, 198, 255, 0.16);
      color: #00C6FF;
      font-size: 13px;
      font-weight: 700;
      margin-bottom: 14px;
    }
    h1 { font-size: 24px; margin-bottom: 10px; }
    p { color: #A8AED8; font-size: 14px; line-height: 1.7; margin-bottom: 22px; }
    .btn {
      width: 100%;
      border: none;
      border-radius: 14px;
      padding: 14px 20px;
      font-size: 15px;
      font-weight: 700;
      color: #fff;
      cursor: pointer;
      background: linear-gradient(90deg, #5B3DF5, #00C6FF);
      transition: transform 0.15s ease;
    }
    .btn:active { transform: scale(0.97); }
    .counter {
      margin-top: 16px;
      color: #34E0A1;
      font-weight: 700;
      font-size: 15px;
    }
  </style>
</head>
<body>
  <main class="card">
    <span class="badge">✨ مبني بواسطة WebForge</span>
    <h1>أهلاً بك في موقعك الجديد</h1>
    <p>عدّل هذا الكود أو الصق صفحتك، ثم عاينها مباشرة وصدّرها كموقع أو تطبيق أندرويد و PWA.</p>
    <button class="btn" onclick="increment()">جرّب التفاعل الفوري ⚡</button>
    <div id="count" class="counter">عدد النقرات: 0</div>
  </main>
  <script>
    let clicks = 0;
    function increment() {
      clicks++;
      document.getElementById('count').textContent = 'عدد النقرات: ' + clicks;
      console.log('Button clicked:', clicks);
    }
  </script>
</body>
</html>"""
        } else {
            """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>My Interactive Site — WebForge</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: system-ui, -apple-system, sans-serif;
      background: linear-gradient(160deg, #0C0A20 0%, #1C1840 100%);
      color: #F4F6FF;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .card {
      width: 100%;
      max-width: 440px;
      background: rgba(28, 24, 64, 0.92);
      border: 1.5px solid #5B3DF5;
      border-radius: 24px;
      padding: 28px;
      box-shadow: 0 20px 50px rgba(91, 61, 245, 0.25);
      text-align: center;
    }
    .badge {
      display: inline-block;
      padding: 6px 14px;
      border-radius: 999px;
      background: rgba(0, 198, 255, 0.16);
      color: #00C6FF;
      font-size: 13px;
      font-weight: 700;
      margin-bottom: 14px;
    }
    h1 { font-size: 24px; margin-bottom: 10px; }
    p { color: #A8AED8; font-size: 14px; line-height: 1.7; margin-bottom: 22px; }
    .btn {
      width: 100%;
      border: none;
      border-radius: 14px;
      padding: 14px 20px;
      font-size: 15px;
      font-weight: 700;
      color: #fff;
      cursor: pointer;
      background: linear-gradient(90deg, #5B3DF5, #00C6FF);
    }
    .counter {
      margin-top: 16px;
      color: #34E0A1;
      font-weight: 700;
      font-size: 15px;
    }
  </style>
</head>
<body>
  <main class="card">
    <span class="badge">✨ Built with WebForge</span>
    <h1>Welcome to Your Web App</h1>
    <p>Edit this HTML, preview across devices, and export as a Website, PWA, or Android WebView App.</p>
    <button class="btn" onclick="increment()">Test Live Interaction ⚡</button>
    <div id="count" class="counter">Clicks: 0</div>
  </main>
  <script>
    let clicks = 0;
    function increment() {
      clicks++;
      document.getElementById('count').textContent = 'Clicks: ' + clicks;
      console.log('Button clicked:', clicks);
    }
  </script>
</body>
</html>"""
        }
    }
}
