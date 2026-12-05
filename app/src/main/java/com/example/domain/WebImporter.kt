package com.example.domain

import android.content.Context
import android.util.Base64
import com.example.data.model.ProjectAsset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

object WebImporter {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val textExtensions = setOf("html", "htm", "css", "js", "mjs", "json", "svg", "txt", "xml")
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    data class UrlAnalysisResult(
        val finalUrl: String,
        val title: String,
        val description: String,
        val themePaletteHexes: List<String>,
        val navLinksCount: Int,
        val stylesheetCount: Int,
        val imported: ImportedProjectResult,
    )

    data class GitHubSyncPullResult(
        val owner: String,
        val repo: String,
        val branch: String,
        val imported: ImportedProjectResult,
        val pulledCount: Int,
    )

    suspend fun analyzeAndImportFromUrl(rawUrl: String): UrlAnalysisResult = withContext(Dispatchers.IO) {
        val base = importFromUrl(rawUrl)
        val url = normalizeHttpUrl(rawUrl)
        val origin = runCatching {
            val u = URI(url)
            "${u.scheme ?: "https"}://${u.authority ?: ""}"
        }.getOrDefault("")

        val html = base.entryHtml
        val description = Regex("""<meta[^>]+name=["']description["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1).orEmpty()

        val cssUrls = Regex("""<link[^>]+rel=["'][^"']*stylesheet[^"']*["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() && !it.startsWith("data:", true) }
            .map { href -> resolveRelativeUrl(origin, url, href) }
            .distinct()
            .take(3)
            .toList()

        val cssBuilder = StringBuilder()
        var loadedCssCount = 0
        cssUrls.forEach { cssUrl ->
            runCatching {
                val req = Request.Builder().url(cssUrl).header("User-Agent", "WebForge-Studio/2.0").get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val txt = resp.body?.string().orEmpty()
                        if (txt.isNotBlank() && txt.length <= 250_000) {
                            cssBuilder.append("/* Source: ").append(cssUrl).append(" */\n")
                            cssBuilder.append(txt).append("\n\n")
                            loadedCssCount++
                        }
                    }
                }
            }
        }

        val combinedForColors = html.take(60_000) + "\n" + cssBuilder.toString().take(40_000)
        val hexes = Regex("""#[0-9a-fA-F]{6}\b""")
            .findAll(combinedForColors)
            .map { it.value.uppercase(Locale.US) }
            .distinct()
            .take(6)
            .toList()
        val navCount = Regex("""<a\s+[^>]*href=""", RegexOption.IGNORE_CASE).findAll(html).count()

        val extraAssets = buildList {
            if (cssBuilder.isNotBlank()) {
                val cssStr = cssBuilder.toString()
                add(
                    ProjectAsset(
                        path = "styles/imported_site.css",
                        mimeType = "text/css",
                        textContent = cssStr,
                        sizeBytes = cssStr.toByteArray(Charsets.UTF_8).size,
                    ),
                )
            }
        }
        UrlAnalysisResult(
            finalUrl = url,
            title = base.suggestedName,
            description = description,
            themePaletteHexes = hexes,
            navLinksCount = navCount,
            stylesheetCount = loadedCssCount,
            imported = base.copy(assets = extraAssets),
        )
    }

    suspend fun importFromUrl(rawUrl: String): ImportedProjectResult = withContext(Dispatchers.IO) {
        val url = normalizeHttpUrl(rawUrl)
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "WebForge-Studio/2.0")
            .get()
            .build()

        val html = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} while fetching URL")
            resp.body?.string().orEmpty()
        }
        require(html.isNotBlank()) { "Fetched page was empty." }

        val origin = runCatching {
            val u = URI(url)
            "${u.scheme ?: "https"}://${u.authority ?: ""}/"
        }.getOrDefault(url)
        val withBase = if (!html.contains("<base ", ignoreCase = true) && html.contains("<head", ignoreCase = true)) {
            val headMatch = Regex("""<head[^>]*>""", RegexOption.IGNORE_CASE).find(html)
            if (headMatch != null) {
                html.replaceRange(headMatch.range, "${headMatch.value}\n  <base href=\"$origin\">")
            } else html
        } else html

        val title = HtmlToolkit.extractTitle(withBase) ?: url.substringAfter("://").substringBefore('/')
        ImportedProjectResult(
            suggestedName = title,
            entryHtml = withBase,
            assets = emptyList(),
        )
    }

    suspend fun crawlWebsiteToProject(
        rawUrl: String,
        maxDepth: Int = 1,
        stripTrackers: Boolean = false,
        onProgress: (String) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): Result<ImportedProjectResult> = withContext(Dispatchers.IO) {
        runCatching {
            val startUrl = normalizeHttpUrl(rawUrl)
            val baseUri = URI(startUrl)
            val baseHost = baseUri.host?.lowercase(Locale.US).orEmpty()
            val origin = "${baseUri.scheme ?: "https"}://${baseUri.authority ?: ""}"
            val safeDepth = maxDepth.coerceIn(1, 3)

            val visitedPages = linkedSetOf<String>()
            val queue = ArrayDeque<Pair<String, Int>>()
            queue += startUrl to 0

            var entryHtml = ""
            var suggestedName = ""
            val collectedAssets = linkedMapOf<String, ProjectAsset>()
            var totalBudget = 0
            val maxBudgetBytes = 15 * 1024 * 1024
            var pagesCrawled = 0
            val maxPages = when (safeDepth) {
                1 -> 1
                2 -> 10
                else -> 22
            }

            while (queue.isNotEmpty() && pagesCrawled < maxPages && totalBudget < maxBudgetBytes) {
                if (isCancelled()) error("Crawl cancelled")
                val (pageUrl, depth) = queue.removeFirst()
                val canonical = pageUrl.substringBefore('#')
                if (canonical in visitedPages) continue
                visitedPages += canonical

                onProgress("${pagesCrawled + 1}/$maxPages • ${canonical.substringAfter("://").take(36)}")
                val rawPage = fetchText(canonical) ?: continue
                pagesCrawled++

                var processedHtml = if (stripTrackers) stripTrackersAndAds(rawPage) else rawPage
                if (suggestedName.isBlank()) {
                    suggestedName = HtmlToolkit.extractTitle(processedHtml) ?: baseHost.ifBlank { "Crawled Site" }
                }

                // Localize stylesheets, scripts, and images on the same origin
                processedHtml = localizeTagAssets(
                    html = processedHtml,
                    pageUrl = canonical,
                    origin = origin,
                    baseHost = baseHost,
                    collectedAssets = collectedAssets,
                    remainingBudget = { maxBudgetBytes - totalBudget },
                    onAssetAdded = { totalBudget += it },
                )

                if (pagesCrawled == 1) {
                    entryHtml = processedHtml
                } else {
                    val slugPath = urlToRelativeHtmlPath(canonical, pagesCrawled)
                    val bytesSize = processedHtml.toByteArray(Charsets.UTF_8).size
                    if (totalBudget + bytesSize <= maxBudgetBytes) {
                        collectedAssets[slugPath] = ProjectAsset(
                            path = slugPath,
                            mimeType = "text/html",
                            textContent = processedHtml,
                            sizeBytes = bytesSize,
                        )
                        totalBudget += bytesSize
                    }
                }

                if (depth + 1 < safeDepth) {
                    Regex("""<a\b[^>]*\bhref\s*=\s*["']([^"'#]+)["']""", RegexOption.IGNORE_CASE)
                        .findAll(rawPage)
                        .forEach { m ->
                            val resolved = resolveRelativeUrl(origin, canonical, m.groupValues[1].trim())
                            val linkHost = runCatching { URI(resolved).host?.lowercase(Locale.US) }.getOrNull()
                            val lower = resolved.lowercase(Locale.US)
                            if (linkHost == baseHost &&
                                !lower.endsWith(".pdf") && !lower.endsWith(".zip") &&
                                !lower.endsWith(".png") && !lower.endsWith(".jpg") &&
                                resolved !in visitedPages
                            ) {
                                queue += resolved to (depth + 1)
                            }
                        }
                }
            }

            require(entryHtml.isNotBlank()) { "Unable to fetch HTML from $startUrl" }
            ImportedProjectResult(
                suggestedName = suggestedName.ifBlank { "Imported Site" },
                entryHtml = entryHtml,
                assets = collectedAssets.values.toList(),
            )
        }
    }

    suspend fun downloadApkToTempFile(
        context: Context,
        rawUrl: String,
        maxBytes: Long = 300L * 1024 * 1024,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false },
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val url = normalizeHttpUrl(rawUrl)
            val ext = url.substringBefore('?').substringAfterLast('.', "apk").lowercase(Locale.US)
                .takeIf { it in setOf("apk", "xapk", "apks", "apkm") } ?: "apk"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "WebForge-Studio/2.0")
                .get()
                .build()
            val outFile = File.createTempFile("wf_dl_", ".$ext", context.cacheDir)
            try {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code} while downloading APK")
                    val body = resp.body ?: error("Empty download response")
                    val contentLength = body.contentLength()
                    if (contentLength > maxBytes) {
                        error("Remote file exceeds 300 MB limit")
                    }
                    body.byteStream().use { input ->
                        outFile.outputStream().use { out ->
                            val buf = ByteArray(16 * 1024)
                            var total = 0L
                            var checkedMagic = false
                            while (true) {
                                if (isCancelled()) error("Download cancelled")
                                val read = input.read(buf)
                                if (read <= 0) break
                                if (!checkedMagic) {
                                    checkedMagic = true
                                    if (read < 2 || buf[0] != 0x50.toByte() || buf[1] != 0x4B.toByte()) {
                                        error("Downloaded URL did not return a valid APK/XAPK archive (not PK ZIP)")
                                    }
                                }
                                total += read
                                if (total > maxBytes) {
                                    error("Remote file exceeds 300 MB limit")
                                }
                                out.write(buf, 0, read)
                                onProgress(total, contentLength)
                            }
                        }
                    }
                }
                outFile
            } catch (t: Throwable) {
                runCatching { outFile.delete() }
                throw t
            }
        }
    }

    suspend fun resolveGitHubReleaseApkUrl(
        input: String,
        token: String = "",
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, repo) = parseGitHubOwnerRepo(input)
                ?: error("Enter a valid GitHub repository URL or owner/repo")
            val reqBuilder = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo/releases")
                .header("Accept", "application/vnd.github+json")
            if (token.isNotBlank()) reqBuilder.header("Authorization", "Bearer ${token.trim()}")
            val bodyStr = client.newCall(reqBuilder.get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub releases lookup failed (${resp.code})")
                resp.body?.string().orEmpty()
            }
            val arr = JSONArray(bodyStr)
            for (i in 0 until arr.length()) {
                val rel = arr.optJSONObject(i) ?: continue
                val assets = rel.optJSONArray("assets") ?: continue
                for (j in 0 until assets.length()) {
                    val asset = assets.optJSONObject(j) ?: continue
                    val name = asset.optString("name")
                    val dl = asset.optString("browser_download_url")
                    if (dl.isNotBlank() && (name.endsWith(".apk", true) || name.endsWith(".xapk", true))) {
                        return@runCatching dl to name
                    }
                }
            }
            error("No .apk / .xapk asset found in GitHub Releases for $owner/$repo")
        }
    }

    fun downloadAssetBytes(url: String, maxBytes: Int = 2 * 1024 * 1024): ByteArray? {
        return runCatching {
            val req = Request.Builder().url(normalizeHttpUrl(url)).header("User-Agent", "WebForge-Studio/2.0").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val len = resp.body?.contentLength() ?: -1L
                if (len > maxBytes.toLong()) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                if (bytes.size > maxBytes) null else bytes
            }
        }.getOrNull()
    }

    suspend fun importFromGitHubRepo(
        ownerInput: String,
        repoInput: String,
        branch: String = "main",
        token: String = "",
    ): ImportedProjectResult = withContext(Dispatchers.IO) {
        val owner = ownerInput.trim()
        val repo = repoInput.trim()
        require(owner.isNotEmpty() && repo.isNotEmpty()) { "GitHub owner and repository are required." }

        val cleanBranch = branch.ifBlank { "main" }
        val treeUrl = "https://api.github.com/repos/$owner/$repo/git/trees/$cleanBranch?recursive=1"
        val reqBuilder = Request.Builder()
            .url(treeUrl)
            .header("Accept", "application/vnd.github+json")
        if (token.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${token.trim()}")
        }

        val treeJson = client.newCall(reqBuilder.get().build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("GitHub repo fetch failed (${resp.code}): $body")
            JSONObject(body)
        }

        val treeArray = treeJson.getJSONArray("tree")
        val blobPaths = mutableListOf<String>()
        for (i in 0 until treeArray.length()) {
            val item = treeArray.getJSONObject(i)
            if (item.optString("type") == "blob") {
                val path = item.getString("path")
                val size = item.optInt("size", 0)
                if (size in 1..450_000) {
                    blobPaths.add(path)
                }
            }
        }

        val selectedPaths = blobPaths
            .sortedBy { p ->
                when {
                    p.equals("index.html", true) -> 0
                    p.endsWith(".html", true) -> 1
                    p.endsWith(".css", true) -> 2
                    p.endsWith(".js", true) -> 3
                    else -> 4
                }
            }
            .take(30)

        val assets = mutableListOf<ProjectAsset>()
        for (path in selectedPaths) {
            val rawUrl = "https://raw.githubusercontent.com/$owner/$repo/$cleanBranch/$path"
            val rawReq = Request.Builder().url(rawUrl).apply {
                if (token.isNotBlank()) header("Authorization", "Bearer ${token.trim()}")
            }.get().build()

            val bytes = client.newCall(rawReq).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.bytes() else null
            } ?: continue

            val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
            val mime = guessMime(ext)
            if (ext in textExtensions) {
                assets.add(
                    ProjectAsset(
                        path = path,
                        mimeType = mime,
                        textContent = bytes.toString(Charsets.UTF_8),
                        sizeBytes = bytes.size,
                    ),
                )
            } else {
                assets.add(
                    ProjectAsset(
                        path = path,
                        mimeType = mime,
                        base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                        sizeBytes = bytes.size,
                    ),
                )
            }
        }

        val entry = assets.firstOrNull { it.path.equals("index.html", true) }
            ?: assets.firstOrNull { it.path.endsWith(".html", true) }
        val entryHtml = entry?.textContent ?: HtmlToolkit.defaultStarterHtml(isArabic = false)
        val remaining = if (entry != null) assets.filterNot { it.path == entry.path } else assets

        ImportedProjectResult(
            suggestedName = HtmlToolkit.extractTitle(entryHtml) ?: repo,
            entryHtml = entryHtml,
            assets = remaining,
        )
    }

    suspend fun pullGitHubUpdates(
        owner: String,
        repo: String,
        branch: String,
        token: String,
    ): Result<GitHubSyncPullResult> = runCatching {
        val imported = importFromGitHubRepo(owner, repo, branch, token)
        GitHubSyncPullResult(
            owner = owner.trim(),
            repo = repo.trim(),
            branch = branch.ifBlank { "main" },
            imported = imported,
            pulledCount = imported.assets.size + 1,
        )
    }

    suspend fun pushProjectFilesToGitHub(
        owner: String,
        repo: String,
        branch: String,
        token: String,
        commitMessage: String,
        entryHtml: String,
        assets: List<ProjectAsset>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanBranch = branch.ifBlank { "main" }
            val cleanToken = token.trim()
            require(cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty() && cleanToken.isNotEmpty()) {
                "GitHub owner, repository, and Personal Access Token are required"
            }

            val allFiles = linkedMapOf<String, ByteArray>()
            allFiles["index.html"] = entryHtml.toByteArray(Charsets.UTF_8)
            assets.take(35).forEach { asset ->
                ZipArchiveManager.assetToBytes(asset)?.let { bytes ->
                    allFiles[asset.path.trimStart('/')] = bytes
                }
            }

            var pushed = 0
            for ((path, content) in allFiles) {
                val getReq = Request.Builder()
                    .url("https://api.github.com/repos/$cleanOwner/$cleanRepo/contents/$path?ref=$cleanBranch")
                    .header("Authorization", "Bearer $cleanToken")
                    .header("Accept", "application/vnd.github+json")
                    .get()
                    .build()
                val existingSha = runCatching {
                    client.newCall(getReq).execute().use { resp ->
                        if (resp.isSuccessful) JSONObject(resp.body?.string().orEmpty()).optString("sha").ifBlank { null }
                        else null
                    }
                }.getOrNull()

                val payload = JSONObject().apply {
                    put("message", commitMessage.ifBlank { "Sync $path from WebForge Studio" })
                    put("content", Base64.encodeToString(content, Base64.NO_WRAP))
                    put("branch", cleanBranch)
                    if (existingSha != null) put("sha", existingSha)
                }.toString()

                val putReq = Request.Builder()
                    .url("https://api.github.com/repos/$cleanOwner/$cleanRepo/contents/$path")
                    .header("Authorization", "Bearer $cleanToken")
                    .header("Accept", "application/vnd.github+json")
                    .put(payload.toRequestBody(jsonMediaType))
                    .build()
                client.newCall(putReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Push failed on $path (HTTP ${resp.code})")
                    }
                    pushed++
                }
            }
            pushed
        }
    }

    private fun parseGitHubOwnerRepo(raw: String): Pair<String, String>? {
        val trimmed = raw.trim().removeSuffix("/")
        val regex = Regex("""(?:https?://)?(?:www\.)?github\.com/([^/]+)/([^/?#]+)""", RegexOption.IGNORE_CASE)
        val match = regex.find(trimmed)
        if (match != null) {
            return match.groupValues[1] to match.groupValues[2].removeSuffix(".git")
        }
        val parts = trimmed.split('/')
        if (parts.size == 2 && parts.all { it.isNotBlank() && !it.contains(' ') }) {
            return parts[0] to parts[1]
        }
        return null
    }

    private fun normalizeHttpUrl(raw: String): String {
        val t = raw.trim()
        return if (t.startsWith("http://", true) || t.startsWith("https://", true)) t else "https://$t"
    }

    private fun resolveRelativeUrl(origin: String, pageUrl: String, href: String): String {
        return when {
            href.startsWith("http://", true) || href.startsWith("https://", true) -> href
            href.startsWith("//") -> "https:$href"
            href.startsWith("/") && origin.isNotEmpty() -> "$origin$href"
            else -> runCatching { URI(pageUrl).resolve(href).toString() }.getOrDefault(
                if (origin.isNotEmpty()) "$origin/${href.trimStart('/')}" else href,
            )
        }
    }

    private fun fetchText(url: String): String? = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", "WebForge-Studio/2.0").get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            resp.body?.string()?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun stripTrackersAndAds(html: String): String {
        val trackerDomains = listOf(
            "googletagmanager.com", "google-analytics.com", "googlesyndication.com",
            "doubleclick.net", "connect.facebook.net", "fbevents.js",
            "hotjar.com", "clarity.ms", "tiktok.com/i18n",
        )
        var cleaned = Regex("""<script\b[^>]*src\s*=\s*["']([^"']+)["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
            .replace(html) { m ->
                val src = m.groupValues[1].lowercase(Locale.US)
                if (trackerDomains.any { src.contains(it) }) "" else m.value
            }
        cleaned = Regex("""<script\b[^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            .replace(cleaned) { m ->
                val body = m.groupValues[1].lowercase(Locale.US)
                if (body.contains("gtag(") || body.contains("fbq(") || body.contains("adsbygoogle")) "" else m.value
            }
        return cleaned
    }

    private fun localizeTagAssets(
        html: String,
        pageUrl: String,
        origin: String,
        baseHost: String,
        collectedAssets: MutableMap<String, ProjectAsset>,
        remainingBudget: () -> Int,
        onAssetAdded: (Int) -> Unit,
    ): String {
        var result = html
        // Localize stylesheet href
        result = Regex("""(<link\b[^>]*rel=["'][^"']*stylesheet[^"']*["'][^>]*\bhref=["'])([^"']+)(["'][^>]*>)""", RegexOption.IGNORE_CASE)
            .replace(result) { m ->
                val rawHref = m.groupValues[2]
                if (rawHref.startsWith("data:", true) || rawHref.startsWith("styles/")) return@replace m.value
                val absUrl = resolveRelativeUrl(origin, pageUrl, rawHref)
                val host = runCatching { URI(absUrl).host?.lowercase(Locale.US) }.getOrNull()
                if (host != baseHost && !absUrl.contains("fonts.googleapis.com", true)) return@replace m.value
                val bytes = downloadAssetBytes(absUrl, maxBytes = 400_000) ?: return@replace m.value
                if (bytes.size > remainingBudget()) return@replace m.value
                val path = "styles/${safeFileName(absUrl, "style.css", "css")}"
                collectedAssets[path] = ProjectAsset(
                    path = path,
                    mimeType = "text/css",
                    textContent = bytes.toString(Charsets.UTF_8),
                    sizeBytes = bytes.size,
                )
                onAssetAdded(bytes.size)
                "${m.groupValues[1]}$path${m.groupValues[3]}"
            }

        // Localize same-origin <script src="...">
        result = Regex("""(<script\b[^>]*\bsrc=["'])([^"']+)(["'][^>]*>)""", RegexOption.IGNORE_CASE)
            .replace(result) { m ->
                val rawSrc = m.groupValues[2]
                if (rawSrc.startsWith("data:", true) || rawSrc.startsWith("scripts/")) return@replace m.value
                val absUrl = resolveRelativeUrl(origin, pageUrl, rawSrc)
                val host = runCatching { URI(absUrl).host?.lowercase(Locale.US) }.getOrNull()
                if (host != baseHost) return@replace m.value
                val bytes = downloadAssetBytes(absUrl, maxBytes = 500_000) ?: return@replace m.value
                if (bytes.size > remainingBudget()) return@replace m.value
                val path = "scripts/${safeFileName(absUrl, "app.js", "js")}"
                collectedAssets[path] = ProjectAsset(
                    path = path,
                    mimeType = "application/javascript",
                    textContent = bytes.toString(Charsets.UTF_8),
                    sizeBytes = bytes.size,
                )
                onAssetAdded(bytes.size)
                "${m.groupValues[1]}$path${m.groupValues[3]}"
            }

        // Localize same-origin <img src="..."> (cap 15 images per crawl)
        var imgCount = 0
        result = Regex("""(<img\b[^>]*\bsrc=["'])([^"']+)(["'])""", RegexOption.IGNORE_CASE)
            .replace(result) { m ->
                if (imgCount >= 15) return@replace m.value
                val rawSrc = m.groupValues[2]
                if (rawSrc.startsWith("data:", true) || rawSrc.startsWith("images/")) return@replace m.value
                val absUrl = resolveRelativeUrl(origin, pageUrl, rawSrc)
                val host = runCatching { URI(absUrl).host?.lowercase(Locale.US) }.getOrNull()
                if (host != baseHost) return@replace m.value
                val bytes = downloadAssetBytes(absUrl, maxBytes = 900_000) ?: return@replace m.value
                if (bytes.size > remainingBudget()) return@replace m.value
                val ext = absUrl.substringBefore('?').substringAfterLast('.', "png").lowercase(Locale.US)
                    .takeIf { it in setOf("png", "jpg", "jpeg", "webp", "gif", "svg") } ?: "png"
                val path = "images/${safeFileName(absUrl, "img_${collectedAssets.size}.$ext", ext)}"
                collectedAssets[path] = ProjectAsset(
                    path = path,
                    mimeType = guessMime(ext),
                    base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    sizeBytes = bytes.size,
                )
                onAssetAdded(bytes.size)
                imgCount++
                "${m.groupValues[1]}$path${m.groupValues[3]}"
            }
        return result
    }

    private fun urlToRelativeHtmlPath(url: String, idx: Int): String {
        val raw = runCatching { URI(url).path }.getOrNull().orEmpty().trim('/')
        val slug = raw.replace(Regex("[^a-zA-Z0-9._/-]"), "_")
            .takeIf { it.isNotBlank() } ?: "page_$idx"
        return if (slug.endsWith(".html", true) || slug.endsWith(".htm", true)) slug else "$slug.html"
    }

    private fun safeFileName(url: String, fallback: String, expectedExt: String): String {
        val rawName = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(48)
        if (rawName.isBlank()) return fallback
        return if (rawName.endsWith(".$expectedExt", true)) rawName else "${rawName}_$expectedExt.$expectedExt"
    }

    private fun guessMime(ext: String): String = when (ext) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "ttf" -> "font/ttf"
        else -> "application/octet-stream"
    }
}
