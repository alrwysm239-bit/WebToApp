package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.R
import com.example.data.model.AppExportConfig
import com.example.data.model.BackButtonBehavior
import com.example.data.model.ProjectAsset
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

import android.os.Build
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectHistoryEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class ImportedProjectResult(
    val suggestedName: String,
    val entryHtml: String,
    val assets: List<ProjectAsset>,
    val detectedMetadata: SiteIdentityMetadata = HtmlToolkit.extractSiteMetadata(entryHtml, suggestedName, assets),
)

data class WebPAssetConversion(
    val oldPath: String,
    val newAsset: ProjectAsset,
    val originalBytes: Int,
    val compressedBytes: Int,
)

data class BackupSnapshotData(
    val label: String,
    val htmlContent: String,
    val assetsJson: String,
    val createdAt: Long,
)

data class RestoredZipProject(
    val name: String,
    val htmlContent: String,
    val assets: List<ProjectAsset>,
    val appConfigJson: String,
    val publishedUrl: String? = null,
    val lastProviderKey: String? = null,
    val isFavorite: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val history: List<BackupSnapshotData> = emptyList(),
)

object ZipArchiveManager {

    private val textExtensions = setOf("html", "htm", "css", "js", "mjs", "json", "svg", "txt", "xml", "webmanifest")

    fun importFromUri(context: Context, uri: Uri): ImportedProjectResult {
        val fileName = resolveDisplayName(context, uri) ?: "imported_project"
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected file")

        val isZip = fileName.endsWith(".zip", ignoreCase = true) ||
            (rawBytes.size >= 4 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte())

        val isPdf = fileName.endsWith(".pdf", ignoreCase = true) ||
            (rawBytes.size >= 5 &&
                rawBytes[0] == 0x25.toByte() &&
                rawBytes[1] == 0x50.toByte() &&
                rawBytes[2] == 0x44.toByte() &&
                rawBytes[3] == 0x46.toByte() &&
                rawBytes[4] == 0x2D.toByte())

        if (isPdf) {
            val cleanFileName = fileName.ifBlank { "document.pdf" }
                .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
            val safePath = "docs/${cleanFileName.replace(Regex("[^A-Za-z0-9._\\-\\u0600-\\u06FF ]"), "_")}"
            val baseName = cleanFileName.substringBeforeLast('.').ifBlank { "PDF Document" }
            val pdfAsset = ProjectAsset(
                path = safePath,
                mimeType = "application/pdf",
                base64Content = Base64.encodeToString(rawBytes, Base64.NO_WRAP),
                sizeBytes = rawBytes.size,
            )
            val wrapperHtml = buildPdfWrapperHtml(title = baseName, pdfPath = safePath, sizeBytes = rawBytes.size)
            val meta = HtmlToolkit.extractSiteMetadata(
                html = wrapperHtml,
                fallbackName = baseName,
                assets = listOf(pdfAsset),
                fileName = cleanFileName,
            )
            return ImportedProjectResult(
                suggestedName = baseName,
                entryHtml = wrapperHtml,
                assets = listOf(pdfAsset),
                detectedMetadata = meta,
            )
        }

        if (!isZip) {
            val htmlText = rawBytes.toString(Charsets.UTF_8)
            val baseName = fileName.substringBeforeLast('.').ifBlank { "Web Project" }
            val meta = HtmlToolkit.extractSiteMetadata(
                html = htmlText,
                fallbackName = baseName,
                assets = emptyList(),
                fileName = fileName,
            )
            return ImportedProjectResult(
                suggestedName = meta.detectedName,
                entryHtml = htmlText,
                assets = emptyList(),
                detectedMetadata = meta,
            )
        }

        val allFiles = mutableListOf<ProjectAsset>()
        ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val safePath = sanitizeZipPath(entry.name)
                    if (safePath != null && !safePath.startsWith("__MACOSX/")) {
                        val bytes = zis.readBytes()
                        val ext = safePath.substringAfterLast('.', "").lowercase(Locale.US)
                        val mime = guessMimeType(ext)
                        if (ext in textExtensions) {
                            allFiles.add(
                                ProjectAsset(
                                    path = safePath,
                                    mimeType = mime,
                                    textContent = bytes.toString(Charsets.UTF_8),
                                    sizeBytes = bytes.size,
                                ),
                            )
                        } else {
                            allFiles.add(
                                ProjectAsset(
                                    path = safePath,
                                    mimeType = mime,
                                    base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                                    sizeBytes = bytes.size,
                                ),
                            )
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val normalizedFiles = stripCommonRootPrefix(allFiles)
        val htmlCandidate = normalizedFiles.firstOrNull { it.path.equals("index.html", ignoreCase = true) }
            ?: normalizedFiles.filter {
                it.path.endsWith(".html", ignoreCase = true) || it.path.endsWith(".htm", ignoreCase = true)
            }.minByOrNull { it.path.count { c -> c == '/' } }

        val entryHtml = htmlCandidate?.textContent
            ?: error("لا يوجد ملف HTML داخل حزمة ZIP المحددة")
        val remainingAssets = if (htmlCandidate != null) {
            normalizedFiles.filterNot { it.path == htmlCandidate.path }
        } else {
            normalizedFiles
        }

        val fallbackBaseName = fileName.substringBeforeLast('.').ifBlank { "Imported Site" }
        val meta = HtmlToolkit.extractSiteMetadata(
            html = entryHtml,
            fallbackName = fallbackBaseName,
            assets = remainingAssets,
            fileName = fileName,
        )

        return ImportedProjectResult(
            suggestedName = meta.detectedName,
            entryHtml = entryHtml,
            assets = remainingAssets,
            detectedMetadata = meta,
        )
    }

    fun readAssetFromUri(context: Context, uri: Uri, folderPrefix: String = ""): ProjectAsset {
        val fileName = resolveDisplayName(context, uri) ?: "asset_${System.currentTimeMillis()}"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read file")
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = guessMimeType(ext)
        val cleanPrefix = folderPrefix.trim().trim('/').let { if (it.isNotEmpty()) "$it/" else "" }
        val finalPath = "$cleanPrefix$fileName"
        return if (ext in textExtensions) {
            ProjectAsset(finalPath, mime, textContent = bytes.toString(Charsets.UTF_8), sizeBytes = bytes.size)
        } else {
            ProjectAsset(finalPath, mime, base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP), sizeBytes = bytes.size)
        }
    }

    fun findUnusedAssetPaths(entryHtml: String, assets: List<ProjectAsset>): Set<String> {
        if (assets.isEmpty()) return emptySet()
        val corpusBuilder = StringBuilder(entryHtml.length + 2048).append(entryHtml)
        assets.forEach { asset ->
            if (asset.isText && !asset.textContent.isNullOrBlank()) {
                corpusBuilder.append('\n').append(asset.textContent)
            }
        }
        val corpusLower = corpusBuilder.toString().lowercase(Locale.US)
        return assets.mapNotNull { asset ->
            val pathLower = asset.path.lowercase(Locale.US).trimStart('/')
            val fileNameOnly = pathLower.substringAfterLast('/')
            val isReferenced = corpusLower.contains(pathLower) ||
                (fileNameOnly.length >= 3 && corpusLower.contains(fileNameOnly))
            if (isReferenced) null else asset.path
        }.toSet()
    }

    fun compressProjectAssetToWebP(
        asset: ProjectAsset,
        quality: Int = 80,
    ): WebPAssetConversion? {
        val b64 = asset.base64Content ?: return null
        val raw = runCatching { java.util.Base64.getDecoder().decode(b64.replace("\\s".toRegex(), "")) }.getOrNull()
            ?: runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
            ?: return null
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bmp.compress(format, quality.coerceIn(15, 100), out)
        bmp.recycle()
        val webpBytes = out.toByteArray()
        val basePath = if (asset.path.contains('.')) asset.path.substringBeforeLast('.') else asset.path
        val newPath = "$basePath.webp"
        val encoded = Base64.encodeToString(webpBytes, Base64.NO_WRAP)
        val updated = ProjectAsset(
            path = newPath,
            mimeType = "image/webp",
            base64Content = encoded,
            sizeBytes = webpBytes.size,
        )
        return WebPAssetConversion(
            oldPath = asset.path,
            newAsset = updated,
            originalBytes = raw.size,
            compressedBytes = webpBytes.size,
        )
    }

    fun rewriteAssetPathReferences(
        entryHtml: String,
        assets: List<ProjectAsset>,
        oldPath: String,
        newPath: String,
    ): Pair<String, List<ProjectAsset>> {
        if (oldPath == newPath) return entryHtml to assets
        val oldBase = oldPath.substringAfterLast('/')
        val newBase = newPath.substringAfterLast('/')
        fun rewriteText(text: String): String {
            var updated = text.replace(oldPath, newPath)
            if (oldBase != oldPath && oldBase.isNotBlank() && !updated.contains(newPath)) {
                updated = updated.replace(oldBase, newBase)
            }
            return updated
        }
        val nextHtml = rewriteText(entryHtml)
        val nextAssets = assets.map { asset ->
            if (asset.isText && asset.textContent != null) {
                val rewritten = rewriteText(asset.textContent)
                if (rewritten != asset.textContent) {
                    asset.copy(textContent = rewritten, sizeBytes = rewritten.toByteArray(Charsets.UTF_8).size)
                } else asset
            } else asset
        }
        return nextHtml to nextAssets
    }

    fun buildMultiProjectBackupZip(
        projects: List<ProjectEntity>,
        historyByProject: Map<Long, List<ProjectHistoryEntity>> = emptyMap(),
        decodeAssetsFn: (String) -> List<ProjectAsset>,
    ): ByteArray {
        val entries = linkedMapOf<String, ByteArray>()
        val manifestProjects = JSONArray()

        projects.forEachIndexed { idx, p ->
            val slug = HtmlToolkit.slugify(p.name).ifBlank { "project" }
            val folder = "projects/${idx + 1}_${slug}_${p.id}"
            entries["$folder/index.html"] = p.htmlContent.toByteArray(Charsets.UTF_8)

            val projectAssets = decodeAssetsFn(p.assetsJson)
            projectAssets.forEach { asset ->
                val data = assetToBytes(asset) ?: return@forEach
                val safeRel = sanitizeZipPath(asset.path) ?: return@forEach
                entries["$folder/assets/$safeRel"] = data
            }

            val histArray = JSONArray()
            historyByProject[p.id].orEmpty().forEach { snap ->
                histArray.put(
                    JSONObject().apply {
                        put("label", snap.label)
                        put("htmlContent", snap.htmlContent)
                        put("assetsJson", snap.assetsJson)
                        put("createdAt", snap.createdAt)
                    },
                )
            }

            manifestProjects.put(
                JSONObject().apply {
                    put("folder", folder)
                    put("name", p.name)
                    put("assetsJson", p.assetsJson)
                    put("appConfigJson", p.appConfigJson)
                    put("publishedUrl", p.publishedUrl ?: "")
                    put("lastProviderKey", p.lastProviderKey ?: "")
                    put("isFavorite", p.isFavorite)
                    put("updatedAt", p.updatedAt)
                    put("history", histArray)
                },
            )
        }

        val manifest = JSONObject().apply {
            put("app", "WebForge")
            put("version", 3)
            put("exportedAt", System.currentTimeMillis())
            put("projects", manifestProjects)
        }.toString(2)

        entries["webforge_backup_manifest.json"] = manifest.toByteArray(Charsets.UTF_8)
        return zipFileMap(entries)
    }

    fun buildSingleProjectShareZip(
        name: String,
        htmlContent: String,
        assets: List<ProjectAsset>,
        assetsJson: String,
        appConfigJson: String,
        publishedUrl: String? = null,
    ): ByteArray {
        val entries = linkedMapOf<String, ByteArray>()
        // 1. Standard web files at root for opening in any browser/editor
        entries["index.html"] = htmlContent.toByteArray(Charsets.UTF_8)
        assets.forEach { asset ->
            val data = assetToBytes(asset) ?: return@forEach
            val safeRel = sanitizeZipPath(asset.path) ?: return@forEach
            entries[safeRel] = data
        }
        // 2. WebForge manifest so importing back into WebForge preserves full config & name
        val manifestProjects = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("folder", "")
                    put("name", name)
                    put("assetsJson", assetsJson)
                    put("appConfigJson", appConfigJson)
                    put("publishedUrl", publishedUrl ?: "")
                    put("lastProviderKey", "")
                    put("isFavorite", false)
                    put("updatedAt", System.currentTimeMillis())
                    put("history", JSONArray())
                },
            )
        }
        entries["webforge_backup_manifest.json"] = JSONObject().apply {
            put("app", "WebForge")
            put("version", 3)
            put("singleProjectShare", true)
            put("exportedAt", System.currentTimeMillis())
            put("projects", manifestProjects)
        }.toString(2).toByteArray(Charsets.UTF_8)
        return zipFileMap(entries)
    }

    fun parseBackupOrProjectZip(zipBytes: ByteArray): List<RestoredZipProject> {
        val allEntries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val safe = sanitizeZipPath(entry.name)
                    if (safe != null && !safe.startsWith("__MACOSX/")) {
                        allEntries[safe] = zis.readBytes()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val manifestBytes = allEntries["webforge_backup_manifest.json"]
        if (manifestBytes != null) {
            val root = JSONObject(manifestBytes.toString(Charsets.UTF_8))
            val arr = root.getJSONArray("projects")
            val result = mutableListOf<RestoredZipProject>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val folder = obj.optString("folder", "").trimEnd('/')
                val htmlBytes = if (folder.isNotEmpty()) {
                    allEntries["$folder/index.html"]
                } else {
                    allEntries["index.html"]
                }
                val htmlContent = htmlBytes?.toString(Charsets.UTF_8) ?: continue

                // Prefer binary/text assets from ZIP folder if present, fallback to assetsJson
                val parsedAssets = mutableListOf<ProjectAsset>()
                val assetPrefix = if (folder.isNotEmpty()) "$folder/assets/" else ""
                allEntries.forEach { (path, bytes) ->
                    if (path == "webforge_backup_manifest.json") return@forEach
                    if (folder.isNotEmpty()) {
                        if (path.startsWith(assetPrefix)) {
                            val rel = path.removePrefix(assetPrefix)
                            parsedAssets += bytesToProjectAsset(rel, bytes)
                        }
                    } else if (!path.equals("index.html", true)) {
                        parsedAssets += bytesToProjectAsset(path, bytes)
                    }
                }

                val histList = mutableListOf<BackupSnapshotData>()
                val histArr = obj.optJSONArray("history")
                if (histArr != null) {
                    for (h in 0 until histArr.length()) {
                        val ho = histArr.getJSONObject(h)
                        histList += BackupSnapshotData(
                            label = ho.optString("label", "Snapshot"),
                            htmlContent = ho.optString("htmlContent", ""),
                            assetsJson = ho.optString("assetsJson", "[]"),
                            createdAt = ho.optLong("createdAt", System.currentTimeMillis()),
                        )
                    }
                }

                result += RestoredZipProject(
                    name = obj.optString("name", "Restored Project"),
                    htmlContent = htmlContent,
                    assets = parsedAssets,
                    appConfigJson = obj.optString("appConfigJson", "{}"),
                    publishedUrl = obj.optString("publishedUrl").takeIf { it.isNotEmpty() },
                    lastProviderKey = obj.optString("lastProviderKey").takeIf { it.isNotEmpty() },
                    isFavorite = obj.optBoolean("isFavorite", false),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    history = histList,
                )
            }
            if (result.isNotEmpty()) return result
        }

        // Fallback: plain website ZIP (contains index.html or *.html)
        val rawAssets = allEntries.map { (path, bytes) -> bytesToProjectAsset(path, bytes) }
        val normalized = stripCommonRootPrefix(rawAssets)
        val entryCandidate = normalized.firstOrNull { it.path.equals("index.html", true) }
            ?: normalized.firstOrNull { it.path.endsWith(".html", true) || it.path.endsWith(".htm", true) }
            ?: error("لا يوجد ملف مشروع أو HTML صالح داخل ملف ZIP")
        val remaining = normalized.filterNot { it.path == entryCandidate.path }
        val meta = HtmlToolkit.extractSiteMetadata(entryCandidate.textContent.orEmpty(), "Imported ZIP", remaining)
        return listOf(
            RestoredZipProject(
                name = meta.detectedName,
                htmlContent = entryCandidate.textContent.orEmpty(),
                assets = remaining,
                appConfigJson = "{}",
            ),
        )
    }

    private fun bytesToProjectAsset(path: String, bytes: ByteArray): ProjectAsset {
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = guessMimeType(ext)
        return if (ext in textExtensions) {
            ProjectAsset(path, mime, textContent = bytes.toString(Charsets.UTF_8), sizeBytes = bytes.size)
        } else {
            val encoded = runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }
                .getOrElse { java.util.Base64.getEncoder().encodeToString(bytes) }
            ProjectAsset(path, mime, base64Content = encoded, sizeBytes = bytes.size)
        }
    }

    fun encodeProjectSharePayload(
        name: String,
        htmlContent: String,
        appConfigJson: String = "{}",
    ): String {
        val json = JSONObject().apply {
            put("v", 1)
            put("name", name)
            put("html", htmlContent)
            put("config", appConfigJson)
        }.toString()
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gz ->
            gz.write(json.toByteArray(Charsets.UTF_8))
        }
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
    }

    fun decodeProjectSharePayload(encodedPayload: String): RestoredZipProject? {
        if (encodedPayload.isBlank()) return null
        return runCatching {
            val compressed = java.util.Base64.getUrlDecoder().decode(encodedPayload.trim())
            val jsonStr = GZIPInputStream(ByteArrayInputStream(compressed)).use { gz ->
                gz.readBytes().toString(Charsets.UTF_8)
            }
            val obj = JSONObject(jsonStr)
            RestoredZipProject(
                name = obj.optString("name", "Shared Project"),
                htmlContent = obj.getString("html"),
                assets = emptyList(),
                appConfigJson = obj.optString("config", "{}"),
            )
        }.getOrNull()
    }

    fun encodeProjectShareUri(
        name: String,
        htmlContent: String,
        appConfigJson: String = "{}",
    ): String {
        val payload = encodeProjectSharePayload(name, htmlContent, appConfigJson)
        return "https://webforge.app/?wf_import=$payload"
    }

    fun decodeProjectShareUri(uri: Uri?): RestoredZipProject? {
        if (uri == null) return null
        val payload = uri.getQueryParameter("wf_import") ?: return null
        return decodeProjectSharePayload(payload)
    }

    fun buildWebsiteZip(
        context: Context,
        projectName: String,
        html: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
        includePwa: Boolean,
    ): ByteArray {
        val entries = buildWebsiteFileMap(context, projectName, html, assets, config, includePwa)
        return zipFileMap(entries)
    }

    fun prepareWebsiteEntryHtml(
        projectName: String,
        html: String,
        config: AppExportConfig,
        includePwa: Boolean,
    ): String {
        require(html.isNotBlank()) { "لا يمكن تصدير موقع فارغ بدون محتوى HTML." }
        val slug = config.siteSlug.trim().ifBlank { HtmlToolkit.slugify(projectName) }
        val domainBase = config.customDomain.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { if (it.startsWith("http")) it.trimEnd('/') else "https://${it.trimEnd('/')}" }
            ?: "https://$slug.web.app"

        var finalHtml = if (!includePwa && html.contains("<html", ignoreCase = true)) {
            html
        } else {
            val normalizedHtml = HtmlToolkit.applyFullWebsiteSettingsToHtml(
                rawHtml = html,
                title = config.appName.ifBlank { projectName },
                siteUrlOrDomain = domainBase,
                description = config.seoDescription,
                shareImageUrl = config.shareImageUrl,
                lang = config.siteLang,
                dir = config.siteDir,
                faviconHref = config.faviconUrl.ifBlank { "favicon.png" },
                themeColorHex = config.themeColorHex,
            )
            HtmlToolkit.injectViewportSeoAndIcon(
                rawHtml = normalizedHtml,
                title = config.appName.ifBlank { projectName },
                description = config.seoDescription,
                themeColorHex = config.themeColorHex,
                hasFavicon = true,
            )
        }
        if (includePwa) {
            finalHtml = HtmlToolkit.injectPwaLinks(finalHtml)
        }
        return finalHtml
    }

    fun buildWebsiteFileMap(
        context: Context,
        projectName: String,
        html: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
        includePwa: Boolean,
    ): LinkedHashMap<String, ByteArray> {
        val files = linkedMapOf<String, ByteArray>()
        val iconSource = resolveIconPngBytes(context, config.customIconBase64)
        val slug = config.siteSlug.trim().ifBlank { HtmlToolkit.slugify(projectName) }
        val domainBase = config.customDomain.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { if (it.startsWith("http")) it.trimEnd('/') else "https://${it.trimEnd('/')}" }
            ?: "https://$slug.web.app"

        val finalHtml = prepareWebsiteEntryHtml(projectName, html, config, includePwa)

        val htmlBytes = finalHtml.toByteArray(Charsets.UTF_8)
        files["index.html"] = htmlBytes
        files["404.html"] = htmlBytes
        files["favicon.png"] = resizePng(iconSource, 64)
        files["robots.txt"] = "User-agent: *\nAllow: /\nSitemap: $domainBase/sitemap.xml\n".toByteArray(Charsets.UTF_8)
        files["sitemap.xml"] = """
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
              <url>
                <loc>$domainBase/</loc>
                <priority>1.0</priority>
              </url>
            </urlset>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        if (config.customDomain.isNotBlank()) {
            val hostOnly = config.customDomain.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
            files["CNAME"] = hostOnly.toByteArray(Charsets.UTF_8)
        }

        if (config.twaHost.isNotBlank() && config.twaSha256.isNotBlank()) {
            val pkg = config.packageName.ifBlank { "com.webforge.app" }
            files[".well-known/assetlinks.json"] = """
                [{
                  "relation": ["delegate_permission/common.handle_all_urls"],
                  "target": {
                    "namespace": "android_app",
                    "package_name": "$pkg",
                    "sha256_cert_fingerprints": ["${config.twaSha256.trim()}"]
                  }
                }]
            """.trimIndent().toByteArray(Charsets.UTF_8)
        }

        assets.forEach { asset ->
            val bytes = assetToBytes(asset)
            if (bytes != null) {
                files[asset.path] = bytes
            }
        }

        if (includePwa) {
            listOf(72, 96, 128, 144, 152, 192, 384, 512).forEach { sz ->
                files["icon-$sz.png"] = resizePng(iconSource, sz)
            }
            files["manifest.webmanifest"] = buildPwaManifest(config, projectName).toByteArray(Charsets.UTF_8)
            val cacheAssets = listOf("./", "./index.html", "./manifest.webmanifest", "./icon-192.png", "./icon-512.png") +
                assets.map { "./${it.path}" }
            files["sw.js"] = buildServiceWorker(projectName, cacheAssets).toByteArray(Charsets.UTF_8)
        }

        files["firebase.json"] = """
            {
              "hosting": {
                "public": ".",
                "ignore": ["firebase.json", "**/.*", "**/node_modules/**"]
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        return files
    }

    fun prepareAndroidCapacitorEntryHtml(
        projectName: String,
        html: String,
        config: AppExportConfig,
    ): String {
        val safeAppName = config.appName.ifBlank { projectName }.trim().ifBlank { "WebForge App" }
        require(html.isNotBlank()) { "لا يمكن تصدير مشروع أندرويد فارغ بدون كود HTML." }
        val themeColor = normalizeHexColor(config.themeColorHex)
        val baseHtml = if (html.contains("<html", ignoreCase = true)) {
            html
        } else {
            HtmlToolkit.injectViewportSeoAndIcon(
                rawHtml = html,
                title = safeAppName,
                description = config.seoDescription,
                themeColorHex = themeColor,
                hasFavicon = true,
            )
        }
        val withAds = if (config.adsEnabled && config.customHtmlAdScript.isNotBlank()) {
            com.example.domain.apk.OnDeviceApkBuilder.injectIosRuntimeShellHtml(baseHtml, safeAppName, config)
        } else {
            baseHtml
        }
        return com.example.domain.apk.OnDeviceApkBuilder.injectGeneratedAppRuntimeBridge(withAds, safeAppName, config)
    }

    fun buildAndroidWebViewProjectZip(
        context: Context,
        projectName: String,
        html: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
    ): ByteArray {
        val safeAppName = config.appName.ifBlank { projectName }.trim()
        val packageName = config.packageName.ifBlank {
            "com.webforge.${HtmlToolkit.toSafePackageSegment(safeAppName)}"
        }
        val packagePath = packageName.replace('.', '/')
        val themeColor = normalizeHexColor(config.themeColorHex)
        val statusColor = normalizeHexColor(config.statusBarColorHex)
        val iconSource = resolveIconPngBytes(context, config.customIconBase64)

        val wwwHtml = prepareAndroidCapacitorEntryHtml(projectName, html, config)

        val files = linkedMapOf<String, ByteArray>()

        // Capacitor metadata + Web assets so developers can use either native Gradle or Capacitor CLI
        files["capacitor.config.json"] = """
            {
              "appId": "$packageName",
              "appName": "${escapeJson(safeAppName)}",
              "webDir": "app/src/main/assets/www",
              "bundledWebRuntime": false,
              "android": {
                "backgroundColor": "$themeColor"
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["settings.gradle.kts"] = """
            pluginManagement {
                repositories { google(); mavenCentral(); gradlePluginPortal() }
            }
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories { google(); mavenCentral() }
            }
            rootProject.name = "${escapeKotlinString(safeAppName)}"
            include(":app")
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["build.gradle.kts"] = """
            plugins {
                id("com.android.application") version "8.7.3" apply false
                id("org.jetbrains.kotlin.android") version "2.0.21" apply false
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["gradle.properties"] = """
            org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
            android.useAndroidX=true
            kotlin.code.style=official
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["gradle/wrapper/gradle-wrapper.properties"] = """
            distributionBase=GRADLE_USER_HOME
            distributionPath=wrapper/dists
            distributionUrl=https\://services.gradle.org/distributions/gradle-8.11.1-bin.zip
            zipStoreBase=GRADLE_USER_HOME
            zipStorePath=wrapper/dists
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val includeAdMob = config.adsEnabled && config.admobEnabled &&
            (config.admobAppId.isNotBlank() || config.admobBannerId.isNotBlank() || config.admobInterstitialId.isNotBlank())
        val admobDepLine = if (includeAdMob) {
            "\n                implementation(\"com.google.android.gms:play-services-ads:23.6.0\")"
        } else ""
        val biometricDepLine = if (config.biometricLockEnabled) {
            "\n                implementation(\"androidx.biometric:biometric:1.1.0\")"
        } else ""

        files["app/build.gradle.kts"] = """
            plugins {
                id("com.android.application")
                id("org.jetbrains.kotlin.android")
            }

            android {
                namespace = "$packageName"
                compileSdk = 35

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = 24
                    targetSdk = 35
                    versionCode = ${config.versionCode}
                    versionName = "${escapeKotlinString(config.versionName)}"
                }

                buildTypes {
                    release {
                        isMinifyEnabled = false
                        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
                    }
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
                kotlinOptions { jvmTarget = "17" }
            }

            dependencies {
                implementation("androidx.core:core-ktx:1.15.0")
                implementation("androidx.appcompat:appcompat:1.7.0")
                implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
                implementation("androidx.webkit:webkit:1.12.1")$admobDepLine$biometricDepLine
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["app/proguard-rules.pro"] = "# WebForge ProGuard\n".toByteArray(Charsets.UTF_8)

        val resolvedPerms = buildSet {
            addAll(config.permissions)
            if (config.biometricLockEnabled) add("USE_BIOMETRIC")
            if (config.localNotificationsEnabled) add("POST_NOTIFICATIONS")
        }
        val permTags = resolvedPerms.joinToString("\n") { p ->
            when (p) {
                "CAMERA" -> """    <uses-permission android:name="android.permission.CAMERA" />"""
                "LOCATION" -> """    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />"""
                "RECORD_AUDIO", "AUDIO", "MICROPHONE" -> """    <uses-permission android:name="android.permission.RECORD_AUDIO" />"""
                "POST_NOTIFICATIONS" -> """    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />"""
                "USE_BIOMETRIC" -> """    <uses-permission android:name="android.permission.USE_BIOMETRIC" />"""
                "VIBRATE" -> """    <uses-permission android:name="android.permission.VIBRATE" />"""
                "ACCESS_NETWORK_STATE" -> """    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />"""
                else -> """    <uses-permission android:name="android.permission.INTERNET" />"""
            }
        }
        val effectiveExportAppId = config.admobAppId.trim().ifBlank {
            if (includeAdMob) com.example.domain.ads.GoogleTestAdIds.APP_ID else ""
        }
        val admobMeta = if (effectiveExportAppId.isNotBlank()) {
            """
                <meta-data
                    android:name="com.google.android.gms.ads.APPLICATION_ID"
                    android:value="${escapeXml(effectiveExportAppId)}" />
            """.trimIndent()
        } else ""
        val deepLinkFilter = if (config.deepLinkScheme.isNotBlank()) {
            """
                <intent-filter>
                    <action android:name="android.intent.action.VIEW" />
                    <category android:name="android.intent.category.DEFAULT" />
                    <category android:name="android.intent.category.BROWSABLE" />
                    <data android:scheme="${escapeXml(config.deepLinkScheme.trim())}" />
                </intent-filter>
            """.trimIndent()
        } else ""

        val orientationAttr = if (config.orientation.manifestValue == "unspecified") "" else
            "\n            android:screenOrientation=\"${config.orientation.manifestValue}\""

        files["app/src/main/AndroidManifest.xml"] = """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
            $permTags

                <application
                    android:allowBackup="true"
                    android:icon="@mipmap/ic_launcher"
                    android:roundIcon="@mipmap/ic_launcher_round"
                    android:label="@string/app_name"
                    android:supportsRtl="true"
                    android:theme="@style/Theme.WebForgeApp">
                    $admobMeta
                    <activity
                        android:name=".MainActivity"
                        android:exported="true"
                        android:configChanges="orientation|screenSize|keyboardHidden"$orientationAttr>
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                        $deepLinkFilter
                    </activity>
                </application>
            </manifest>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["app/src/main/res/values/strings.xml"] = """
            <resources>
                <string name="app_name">${escapeXml(safeAppName)}</string>
            </resources>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["app/src/main/res/values/colors.xml"] = """
            <resources>
                <color name="splash_color">$themeColor</color>
                <color name="status_bar_color">$statusColor</color>
            </resources>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["app/src/main/res/values/themes.xml"] = """
            <resources>
                <style name="Theme.WebForgeApp" parent="Theme.AppCompat.DayNight.NoActionBar">
                    <item name="android:statusBarColor">@color/status_bar_color</item>
                    <item name="android:navigationBarColor">@color/splash_color</item>
                    <item name="android:windowBackground">@color/splash_color</item>
                </style>
            </resources>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val confirmExit = config.backButtonBehavior == BackButtonBehavior.CONFIRM_EXIT || config.exitDialogEnabled
        val launchTargetUrl = if (config.sourceMode == com.example.data.model.AppSourceMode.URL && config.sourceUrl.isNotBlank()) {
            val u = config.sourceUrl.trim()
            if (u.startsWith("http")) u else "https://$u"
        } else {
            "https://appassets.androidplatform.net/assets/www/index.html"
        }

        val resolvedBannerUnit = if (config.ads.useTestAds) com.example.domain.ads.GoogleTestAdIds.BANNER else config.admobBannerId.trim()
        val resolvedInterstitialUnit = if (config.ads.useTestAds) com.example.domain.ads.GoogleTestAdIds.INTERSTITIAL else config.admobInterstitialId.trim()
        val enableBannerSdk = includeAdMob && config.ads.bannerEnabled && config.adPlacementBottomBanner && resolvedBannerUnit.isNotBlank()
        val enableInterstitialSdk = includeAdMob && config.ads.interstitialEnabled && resolvedInterstitialUnit.isNotBlank()
        val admobImports = if (includeAdMob) {
            """
            import android.widget.LinearLayout
            import com.google.android.gms.ads.AdRequest
            import com.google.android.gms.ads.AdSize
            import com.google.android.gms.ads.AdView
            import com.google.android.gms.ads.LoadAdError
            import com.google.android.gms.ads.MobileAds
            import com.google.android.gms.ads.interstitial.InterstitialAd
            import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
            """.trimIndent()
        } else {
            "import android.widget.LinearLayout"
        }

        val enablePdfBridge = config.webOfficePdfEnabled || config.printPdfEnabled
        val enableBiometric = config.biometricLockEnabled
        val enableBottomBar = config.bottomNavBarEnabled || config.aboutAppText.isNotBlank()
        val protectedPagesArr = config.biometricProtectedPages.joinToString(", ") { "\"${escapeKotlinString(it)}\"" }

        if (enablePdfBridge) {
            files["app/src/main/res/xml/file_paths.xml"] = """
                <?xml version="1.0" encoding="utf-8"?>
                <paths>
                    <cache-path name="pdf_cache" path="." />
                    <files-path name="pdf_files" path="." />
                </paths>
            """.trimIndent().toByteArray(Charsets.UTF_8)
        }

        val providerTag = if (enablePdfBridge) {
            """
                    <provider
                        android:name="androidx.core.content.FileProvider"
                        android:authorities="$packageName.fileprovider"
                        android:exported="false"
                        android:grantUriPermissions="true">
                        <meta-data
                            android:name="android.support.FILE_PROVIDER_PATHS"
                            android:resource="@xml/file_paths" />
                    </provider>
            """.trimIndent()
        } else ""

        if (providerTag.isNotEmpty()) {
            val manifestKey = "app/src/main/AndroidManifest.xml"
            val curManifest = files[manifestKey]?.toString(Charsets.UTF_8).orEmpty()
            files[manifestKey] = curManifest.replace("</application>", "$providerTag\n    </application>")
                .toByteArray(Charsets.UTF_8)
        }

        val biometricImports = if (enableBiometric) {
            """
            import androidx.biometric.BiometricManager
            import androidx.biometric.BiometricPrompt
            import androidx.core.content.ContextCompat
            """.trimIndent()
        } else ""

        val pdfImports = if (enablePdfBridge) {
            """
            import android.content.Intent
            import android.net.Uri
            import android.print.PrintAttributes
            import android.print.PrintManager
            import androidx.core.content.FileProvider
            import java.io.File
            """.trimIndent()
        } else ""

        val navImports = if (enableBottomBar) {
            """
            import android.widget.Button
            """.trimIndent()
        } else ""

        files["app/src/main/java/$packagePath/MainActivity.kt"] = """
            package $packageName

            import android.Manifest
            import android.annotation.SuppressLint
            import android.content.pm.PackageManager
            import android.graphics.Color
            import android.os.Build
            import android.os.Bundle
            import android.text.InputType
            import android.view.Gravity
            import android.view.View
            import android.view.WindowManager
            import android.webkit.JavascriptInterface
            import android.webkit.PermissionRequest
            import android.webkit.WebChromeClient
            import android.webkit.WebResourceError
            import android.webkit.WebResourceRequest
            import android.webkit.WebResourceResponse
            import android.webkit.WebSettings
            import android.webkit.WebView
            import android.webkit.WebViewClient
            import android.widget.EditText
            import android.widget.FrameLayout
            import android.widget.ImageView
            import android.widget.Toast
            import androidx.activity.OnBackPressedCallback
            import androidx.appcompat.app.AlertDialog
            import androidx.appcompat.app.AppCompatActivity
            import androidx.core.app.ActivityCompat
            import androidx.core.view.WindowCompat
            import androidx.core.view.WindowInsetsCompat
            import androidx.core.view.WindowInsetsControllerCompat
            import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
            import androidx.webkit.WebViewAssetLoader
            $admobImports
            $biometricImports
            $pdfImports
            $navImports

            class MainActivity : AppCompatActivity() {

                private lateinit var webView: WebView
                private var lastBackPressMs = 0L
                private var sessionBiometricVerified = false
                private val protectedPagePatterns = listOf($protectedPagesArr)
                ${if (enableInterstitialSdk) "private var mInterstitialAd: InterstitialAd? = null\n                private var lastInterstitialMs = 0L" else ""}

                @SuppressLint("SetJavaScriptEnabled")
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)

                    val bgColor = Color.parseColor("$themeColor")
                    val statusColor = Color.parseColor("$statusColor")
                    window.statusBarColor = statusColor

                    if (${config.keepScreenOn}) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    if (${config.preventScreenshots}) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                    if (${config.fullscreen}) {
                        WindowCompat.setDecorFitsSystemWindows(window, false)
                        WindowInsetsControllerCompat(window, window.decorView).apply {
                            hide(WindowInsetsCompat.Type.systemBars())
                            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        }
                    }

                    val root = FrameLayout(this).apply { setBackgroundColor(bgColor) }
                    val contentColumn = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(bgColor)
                    }
                    webView = WebView(this).apply {
                        setBackgroundColor(bgColor)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(${config.enableZoom})
                        settings.builtInZoomControls = ${config.enableZoom}
                        settings.displayZoomControls = false
                        if ("${escapeKotlinString(config.customUserAgent)}".isNotBlank()) {
                            settings.userAgentString = "${escapeKotlinString(config.customUserAgent)}"
                        }
                    }

                    ${if (enableBiometric) """
                    webView.addJavascriptInterface(object {
                        @JavascriptInterface
                        fun requestBiometric(title: String?) {
                            runOnUiThread {
                                showGeneratedBiometricGate(title ?: "${escapeKotlinString(safeAppName)}") {
                                    webView.evaluateJavascript("window.__wfOnBiometricSuccess && window.__wfOnBiometricSuccess();", null)
                                }
                            }
                        }
                    }, "WebForgeSecurity")
                    """.trimIndent() else ""}

                    ${if (enablePdfBridge) """
                    webView.addJavascriptInterface(object {
                        @JavascriptInterface
                        fun printPageToPdf() {
                            runOnUiThread {
                                val pm = getSystemService(PRINT_SERVICE) as PrintManager
                                val adapter = webView.createPrintDocumentAdapter("${escapeKotlinString(safeAppName)}")
                                pm.print("${escapeKotlinString(safeAppName)}", adapter, PrintAttributes.Builder().build())
                            }
                        }

                        @JavascriptInterface
                        fun openPdf(assetPath: String) {
                            runOnUiThread { openBundledPdfInWebOffice(assetPath, shareOnly = false) }
                        }

                        @JavascriptInterface
                        fun sharePdf(assetPath: String) {
                            runOnUiThread { openBundledPdfInWebOffice(assetPath, shareOnly = true) }
                        }

                        @JavascriptInterface
                        fun shareCurrentPage() {
                            runOnUiThread {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "${escapeKotlinString(safeAppName)}")
                                    putExtra(Intent.EXTRA_TEXT, webView.url ?: "")
                                }
                                startActivity(Intent.createChooser(sendIntent, "Share"))
                            }
                        }
                    }, "WebForgePdf")
                    """.trimIndent() else ""}

                    val swipeRefresh = SwipeRefreshLayout(this).apply {
                        isEnabled = ${config.pullToRefresh}
                        setOnRefreshListener { webView.reload() }
                        addView(webView)
                    }
                    contentColumn.addView(swipeRefresh, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

                    ${if (enableBottomBar) """
                    val bottomBar = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setBackgroundColor(statusColor)
                        gravity = Gravity.CENTER
                    }
                    fun barBtn(label: String, action: () -> Unit): Button = Button(this).apply {
                        text = label
                        setTextColor(Color.WHITE)
                        setBackgroundColor(Color.TRANSPARENT)
                        setOnClickListener { action() }
                    }
                    bottomBar.addView(barBtn("◀") { if (webView.canGoBack()) webView.goBack() }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    bottomBar.addView(barBtn("↻") { webView.reload() }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    bottomBar.addView(barBtn("ℹ") {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("${escapeKotlinString(safeAppName)}")
                            .setMessage("${escapeKotlinString(config.aboutAppText.ifBlank { config.seoDescription })}")
                            .setPositiveButton("OK", null)
                            .show()
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    contentColumn.addView(bottomBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                    """.trimIndent() else ""}

                    ${if (includeAdMob) "MobileAds.initialize(this) {}" else ""}
                    ${if (enableBannerSdk) """
                    val adView = AdView(this).apply {
                        adUnitId = "${escapeKotlinString(resolvedBannerUnit)}"
                        setAdSize(AdSize.BANNER)
                        loadAd(AdRequest.Builder().build())
                    }
                    contentColumn.addView(adView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                    """.trimIndent() else ""}
                    ${if (enableInterstitialSdk) """
                    fun loadInterstitial() {
                        InterstitialAd.load(
                            this,
                            "${escapeKotlinString(resolvedInterstitialUnit)}",
                            AdRequest.Builder().build(),
                            object : InterstitialAdLoadCallback() {
                                override fun onAdLoaded(ad: InterstitialAd) { mInterstitialAd = ad }
                                override fun onAdFailedToLoad(err: LoadAdError) { mInterstitialAd = null }
                            },
                        )
                    }
                    loadInterstitial()
                    """.trimIndent() else ""}

                    val splashOverlay = FrameLayout(this).apply {
                        setBackgroundColor(bgColor)
                        val iconView = ImageView(this@MainActivity).apply { setImageResource(R.drawable.app_icon) }
                        val sizePx = (96 * resources.displayMetrics.density).toInt()
                        addView(iconView, FrameLayout.LayoutParams(sizePx, sizePx, Gravity.CENTER))
                    }

                    val assetLoader = WebViewAssetLoader.Builder()
                        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
                        .build()

                    webView.webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: PermissionRequest?) {
                            request?.grant(request.resources)
                        }
                    }
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            assetLoader.shouldInterceptRequest(request.url)

                        ${if (enablePdfBridge) """
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val rawUrl = request?.url?.toString().orEmpty()
                            if (rawUrl.lowercase().endsWith(".pdf")) {
                                val assetRel = rawUrl.substringAfter("/assets/www/", "")
                                if (assetRel.isNotEmpty()) {
                                    openBundledPdfInWebOffice(assetRel, shareOnly = false)
                                    return true
                                }
                            }
                            return false
                        }
                        """.trimIndent() else ""}

                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true && "${escapeKotlinString(config.customOfflineHtml)}".isNotBlank()) {
                                view?.loadDataWithBaseURL(null, "${escapeKotlinString(config.customOfflineHtml)}", "text/html", "UTF-8", null)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            swipeRefresh.isRefreshing = false
                            splashOverlay.animate().alpha(0f).setDuration(260).withEndAction {
                                splashOverlay.visibility = View.GONE
                            }.start()
                            ${if (enableBiometric) """
                            val cur = (url ?: "").lowercase()
                            if ("${escapeKotlinString(config.biometricTriggerMode)}" == "pages" &&
                                protectedPagePatterns.any { p -> p.isNotBlank() && cur.contains(p.lowercase()) }
                            ) {
                                showGeneratedBiometricGate("${escapeKotlinString(config.appLockTitle.ifBlank { safeAppName })}") {}
                            }
                            """.trimIndent() else ""}
                            ${if (enableInterstitialSdk) """
                            val now = System.currentTimeMillis()
                            if (mInterstitialAd != null && now - lastInterstitialMs > ${config.ads.interstitialCooldownSec.coerceIn(30, 900) * 1000L}) {
                                lastInterstitialMs = now
                                mInterstitialAd?.show(this@MainActivity)
                                mInterstitialAd = null
                                loadInterstitial()
                            }
                            """.trimIndent() else ""}
                        }
                    }

                    root.addView(contentColumn)
                    root.addView(splashOverlay)
                    setContentView(root)

                    requestDeclaredRuntimePermissions()

                    if (${config.appLockEnabled && config.appLockPassword.isNotBlank()}) {
                        promptUnlock("${escapeKotlinString(config.appLockPassword)}")
                    }
                    ${if (enableBiometric && config.biometricTriggerMode != "pages") """
                    if (!sessionBiometricVerified) {
                        showGeneratedBiometricGate("${escapeKotlinString(config.appLockTitle.ifBlank { safeAppName })}") {
                            sessionBiometricVerified = true
                        }
                    }
                    """.trimIndent() else ""}

                    webView.loadUrl("${escapeKotlinString(launchTargetUrl)}")

                    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                        override fun handleOnBackPressed() {
                            if (webView.canGoBack()) {
                                webView.goBack()
                            } else if (${config.exitDialogEnabled}) {
                                AlertDialog.Builder(this@MainActivity)
                                    .setTitle("${escapeKotlinString(safeAppName)}")
                                    .setMessage("Exit application?")
                                    .setPositiveButton("Exit") { _, _ -> finish() }
                                    .setNegativeButton("Stay", null)
                                    .show()
                            } else if ($confirmExit) {
                                val now = System.currentTimeMillis()
                                if (now - lastBackPressMs < 2000L) {
                                    isEnabled = false
                                    onBackPressedDispatcher.onBackPressed()
                                } else {
                                    lastBackPressMs = now
                                    Toast.makeText(this@MainActivity, "Press back again to exit", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                isEnabled = false
                                onBackPressedDispatcher.onBackPressed()
                            }
                        }
                    })
                }

                private fun requestDeclaredRuntimePermissions() {
                    val toRequest = mutableListOf<String>()
                    if (${"CAMERA" in resolvedPerms} && ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        toRequest.add(Manifest.permission.CAMERA)
                    }
                    if (${"LOCATION" in resolvedPerms} && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        toRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    if (${"POST_NOTIFICATIONS" in resolvedPerms} && Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (toRequest.isNotEmpty()) {
                        ActivityCompat.requestPermissions(this, toRequest.toTypedArray(), 2026)
                    }
                }

                ${if (enableBiometric) """
                private fun showGeneratedBiometricGate(title: String, onSuccess: () -> Unit) {
                    val executor = ContextCompat.getMainExecutor(this)
                    val prompt = BiometricPrompt(
                        this,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                super.onAuthenticationSucceeded(result)
                                onSuccess()
                            }
                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                super.onAuthenticationError(errorCode, errString)
                                val backupPin = "${escapeKotlinString(config.biometricBackupPin)}"
                                if (backupPin.isNotBlank()) {
                                    promptUnlock(backupPin)
                                }
                            }
                        },
                    )
                    val builder = BiometricPrompt.PromptInfo.Builder()
                        .setTitle(title)
                        .setSubtitle("Verify identity to continue")
                    if (${config.biometricAllowDeviceCredential}) {
                        builder.setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                        )
                    } else {
                        builder.setNegativeButtonText("PIN / Cancel")
                    }
                    runCatching { prompt.authenticate(builder.build()) }
                        .onFailure {
                            val backupPin = "${escapeKotlinString(config.biometricBackupPin)}"
                            if (backupPin.isNotBlank()) promptUnlock(backupPin)
                        }
                }
                """.trimIndent() else ""}

                ${if (enablePdfBridge) """
                private fun openBundledPdfInWebOffice(assetRelPath: String, shareOnly: Boolean) {
                    runCatching {
                        val cleanRel = assetRelPath.trimStart('/').removePrefix("www/")
                        val outFile = File(cacheDir, cleanRel.substringAfterLast('/'))
                        assets.open("www/" + cleanRel).use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        val uri = FileProvider.getUriForFile(this, packageName + ".fileprovider", outFile)
                        if (shareOnly) {
                            val s = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(s, "Share PDF"))
                        } else {
                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(viewIntent, "Open PDF"))
                        }
                    }.onFailure {
                        Toast.makeText(this, "Unable to open PDF", Toast.LENGTH_SHORT).show()
                    }
                }
                """.trimIndent() else ""}

                private fun promptUnlock(expected: String) {
                    val input = EditText(this).apply {
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    }
                    AlertDialog.Builder(this)
                        .setTitle("${escapeKotlinString(safeAppName)}")
                        .setMessage("Enter password to unlock")
                        .setView(input)
                        .setCancelable(false)
                        .setPositiveButton("Unlock") { _, _ ->
                            if (input.text?.toString() != expected) promptUnlock(expected)
                        }
                        .show()
                }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["app/src/main/res/drawable/app_icon.png"] = resizePng(iconSource, 256)
        mapOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192).forEach { (d, sz) ->
            val png = resizePng(iconSource, sz)
            files["app/src/main/res/mipmap-$d/ic_launcher.png"] = png
            files["app/src/main/res/mipmap-$d/ic_launcher_round.png"] = png
        }

        files["app/src/main/assets/www/index.html"] = wwwHtml.toByteArray(Charsets.UTF_8)
        files["app/src/main/assets/www/favicon.png"] = resizePng(iconSource, 64)
        assets.forEach { asset ->
            assetToBytes(asset)?.let { files["app/src/main/assets/www/${asset.path}"] = it }
        }

        // GitHub Actions building BOTH APK and Google Play AAB automatically
        files[".github/workflows/build-apk.yml"] = """
            name: Build Android APK & Play Store AAB
            on:
              push:
                branches: [ main, master ]
              workflow_dispatch:
            jobs:
              build:
                runs-on: ubuntu-latest
                steps:
                  - uses: actions/checkout@v4
                  - uses: actions/setup-java@v4
                    with:
                      distribution: temurin
                      java-version: 17
                  - uses: gradle/actions/setup-gradle@v4
                    with:
                      gradle-version: 8.11.1
                  - run: gradle assembleDebug bundleRelease
                  - uses: actions/upload-artifact@v4
                    with:
                      name: ${HtmlToolkit.slugify(safeAppName)}-apk-and-aab
                      path: |
                        app/build/outputs/apk/debug/*.apk
                        app/build/outputs/bundle/release/*.aab
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["README.md"] = """
            # $safeAppName — Android APK & Google Play AAB Project
            Generated by **WebForge Studio**.
            - Push to GitHub to trigger `.github/workflows/build-apk.yml` for automatic **Google Play `.aab`** + **`.apk`** builds!
            - Ads Config: AdMob App=${config.admobAppId}, Banner=${config.admobBannerId}, Interstitial=${config.admobInterstitialId}, WebAds=${config.ads.webAdProvider}
        """.trimIndent().toByteArray(Charsets.UTF_8)

        return zipFileMap(files)
    }

    fun buildPwaManifest(config: AppExportConfig, projectName: String): String {
        val name = config.appName.ifBlank { projectName }
        val shortName = name.take(12)
        val color = normalizeHexColor(config.themeColorHex)
        val orientation = when (config.orientation.key) {
            "portrait" -> "portrait"
            "landscape" -> "landscape"
            else -> "any"
        }
        val iconsJson = listOf(72, 96, 128, 144, 152, 192, 384, 512).joinToString(",\n                ") { sz ->
            """{"src": "icon-$sz.png", "sizes": "${sz}x${sz}", "type": "image/png", "purpose": "any maskable"}"""
        }
        return """
            {
              "name": "${escapeJson(name)}",
              "short_name": "${escapeJson(shortName)}",
              "description": "${escapeJson(config.seoDescription)}",
              "start_url": "./index.html",
              "display": "standalone",
              "orientation": "$orientation",
              "background_color": "$color",
              "theme_color": "$color",
              "icons": [
                $iconsJson
              ]
            }
        """.trimIndent()
    }

    fun buildServiceWorker(projectName: String, urls: List<String>): String {
        val cacheName = "webforge-${HtmlToolkit.slugify(projectName)}-v1"
        val arrayEntries = urls.distinct().joinToString(",\n  ") { "'$it'" }
        return """
            const CACHE_NAME = '$cacheName';
            const ASSETS = [
              $arrayEntries
            ];

            self.addEventListener('install', (event) => {
              event.waitUntil(caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS)));
              self.skipWaiting();
            });

            self.addEventListener('activate', (event) => {
              event.waitUntil(
                caches.keys().then((keys) =>
                  Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
                )
              );
              self.clients.claim();
            });

            self.addEventListener('fetch', (event) => {
              event.respondWith(
                caches.match(event.request).then((cached) => cached || fetch(event.request))
              );
            });
        """.trimIndent()
    }

    fun resolveIconPngBytes(context: Context, customIconBase64: String?): ByteArray {
        if (!customIconBase64.isNullOrBlank()) {
            val decoded = runCatching { Base64.decode(customIconBase64, Base64.DEFAULT) }.getOrNull()
            if (decoded != null && decoded.isNotEmpty()) {
                val bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                if (bmp != null) {
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    return out.toByteArray()
                }
            }
        }
        val defaultBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.webforge_icon_default)
        val out = ByteArrayOutputStream()
        defaultBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    fun encodeImageUriToBase64Png(context: Context, uri: Uri, maxSize: Int = 512): String? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scaled = Bitmap.createScaledBitmap(original, maxSize, maxSize, true)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun saveTempExportFile(context: Context, fileName: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        return file
    }

    fun assetToBytes(asset: ProjectAsset): ByteArray? = when {
        asset.textContent != null -> asset.textContent.toByteArray(Charsets.UTF_8)
        asset.base64Content != null -> runCatching { Base64.decode(asset.base64Content, Base64.DEFAULT) }.getOrNull()
        else -> null
    }

    fun resizePng(sourcePng: ByteArray, size: Int): ByteArray {
        val bmp = BitmapFactory.decodeByteArray(sourcePng, 0, sourcePng.size) ?: return sourcePng
        val scaled = Bitmap.createScaledBitmap(bmp, size, size, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    fun zipFileMap(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (path, data) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun sanitizeZipPath(rawPath: String): String? {
        val normalized = rawPath.replace("\\", "/").trimStart('/')
        if (normalized.isEmpty() || normalized.contains("..")) return null
        return normalized
    }

    private fun stripCommonRootPrefix(assets: List<ProjectAsset>): List<ProjectAsset> {
        if (assets.isEmpty()) return assets
        val firstSegments = assets.mapNotNull { it.path.substringBefore('/', "").takeIf { _ -> it.path.contains('/') } }
        if (firstSegments.size == assets.size && firstSegments.distinct().size == 1) {
            val prefix = "${firstSegments.first()}/"
            return assets.map { it.copy(path = it.path.removePrefix(prefix)) }
        }
        return assets
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    private fun guessMimeType(ext: String): String = when (ext) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "json", "webmanifest" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "pdf" -> "application/pdf"
        else -> "application/octet-stream"
    }

    private fun buildPdfWrapperHtml(title: String, pdfPath: String, sizeBytes: Int): String {
        val safeTitle = escapeXml(title)
        val safePath = escapeXml(pdfPath)
        val kb = String.format(Locale.US, "%.1f KB", sizeBytes / 1024f)
        return """
            <!DOCTYPE html>
            <html lang="ar" dir="rtl">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$safeTitle</title>
              <style>
                body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0C0A20;color:#F4F6FF;font-family:system-ui,sans-serif;padding:24px}
                .card{max-width:440px;width:100%;background:#171535;border:1px solid #352F72;border-radius:20px;padding:24px;text-align:center;box-shadow:0 16px 40px rgba(0,0,0,.35)}
                .badge{display:inline-block;padding:6px 14px;border-radius:999px;background:rgba(244,63,94,.16);color:#FB7185;font-weight:700;font-size:13px;margin-bottom:12px}
                h1{margin:0 0 8px;font-size:20px}
                p{margin:0 0 18px;color:#B2B8E0;font-size:14px}
                a{display:inline-block;padding:12px 22px;border-radius:12px;background:linear-gradient(135deg,#6C4BF4,#2DD4BF);color:#fff;text-decoration:none;font-weight:700}
              </style>
            </head>
            <body>
              <div class="card">
                <div class="badge">PDF • $kb</div>
                <h1>$safeTitle</h1>
                <p>$safePath</p>
                <a href="$safePath">فتح ملف PDF</a>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun normalizeHexColor(input: String): String {
        val clean = input.trim().let { if (it.startsWith("#")) it else "#$it" }
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(clean)) clean else "#5B3DF5"
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun escapeKotlinString(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"")
}
