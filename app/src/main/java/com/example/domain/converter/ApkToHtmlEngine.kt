package com.example.domain.converter

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.example.data.model.ProjectAsset
import com.example.domain.HtmlToolkit
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

enum class AppImportTier(
    val level: Int,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
) {
    TIER_1_WEB(
        level = 1,
        titleAr = "المستوى 1: تطبيق ويب (دقة كاملة)",
        titleEn = "Tier 1: Web App (Full Accuracy)",
        subtitleAr = "تم اكتشاف ملفات ويب مدمجة (HTML/CSS/JS) — يتم استخراج الهيكل الحقيقي للملفات.",
        subtitleEn = "Bundled web assets (HTML/CSS/JS) detected — extracts authentic file structure.",
    ),
    TIER_2_NATIVE_XML(
        level = 2,
        titleAr = "المستوى 2: إعادة بناء من الموارد والـ XML",
        titleEn = "Tier 2: Resource & XML UI Reconstruction",
        subtitleAr = "تمت قراءة resources.arsc وتخطيطات XML والرسوم المتجهة لبناء صفحات متجاوبة دون تنفيذ الكود.",
        subtitleEn = "Reconstructed from resources.arsc, XML layouts & vector drawables without executing code.",
    ),
    TIER_3_AI_SCREENSHOTS(
        level = 3,
        titleAr = "المستوى 3: تقريب بالذكاء الاصطناعي (لقطات الشاشة)",
        titleEn = "Tier 3: AI Approximate via Screenshots",
        subtitleAr = "التطبيق مبني بـ Compose أو Flutter أو Unity بدون XML — أرفق لقطات شاشة لتوليد واجهة HTML تقريبية.",
        subtitleEn = "Compose / Flutter / Unity app without XML layouts — attach screenshots for AI UI approximation.",
    ),
}

enum class ApkErrorKind {
    CORRUPT_ARCHIVE,
    SPLIT_APK_UNSUPPORTED,
    PROTECTED_APP,
    FILE_TOO_LARGE,
}

class ApkInspectException(
    val kind: ApkErrorKind,
    override val message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

data class InstalledAppEntry(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val sizeMb: Float,
)

enum class ApkConversionMode(
    val key: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
) {
    DIRECT_WEB_EXTRACTION(
        key = "direct_web",
        titleAr = "استخراج أصول الويب المدمجة (المستوى 1)",
        titleEn = "Direct Web Asset Extraction (Tier 1)",
        descAr = "يستخرج ملفات HTML/CSS/JS/الصور الحقيقية من assets/www إن وجدت داخل APK.",
        descEn = "Extracts bundled HTML/CSS/JS/media from assets/www when present inside the APK.",
    ),
    UI_RECREATION(
        key = "ui_recreation",
        titleAr = "إعادة بناء واجهة متجاوبة (UI Rebuild)",
        titleEn = "Responsive UI Rebuild (Tiers 2 & 3)",
        descAr = "يحلل موارد التطبيق (تخطيطات XML وresources.arsc والصور وSVG) لبناء صفحات HTML متجاوبة (المستوى 2)، أو يولّد واجهة تقريبية من لقطات الشاشة عبر Gemini لتطبيقات Compose/Flutter/Unity (المستوى 3) — بدون تنفيذ كود.",
        descEn = "Reconstructs multi-screen HTML/CSS from XML layouts & resources.arsc (Tier 2), or generates approximate HTML from screenshots for Compose/Flutter/Unity apps (Tier 3) — no code execution.",
    ),
    MODERN_REDESIGN(
        key = "modern_redesign",
        titleAr = "إعادة تصميم ويب حديثة مستوحاة من التطبيق",
        titleEn = "Inspired Modern Web Redesign",
        descAr = "يحول هوية التطبيق وموارده المكتشفة إلى واجهة ويب عصرية حديثة جاهزة للتعديل والنشر.",
        descEn = "Transforms the inspected app identity & resources into a modern bento-grid responsive web app.",
    ),
}

data class ParsedApkManifest(
    val packageName: String = "",
    val appName: String = "",
    val versionName: String = "",
    val versionCode: Int = 1,
    val minSdk: Int = 24,
    val targetSdk: Int = 34,
    val permissions: List<String> = emptyList(),
    val activities: List<String> = emptyList(),
    val twaStartUrl: String? = null,
)

data class ApkInspectionResult(
    val fileName: String,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val minSdk: Int,
    val targetSdk: Int,
    val framework: String,
    val permissions: List<String>,
    val activities: List<String>,
    val certificateSummary: String,
    val hasBundledWebAssets: Boolean,
    val extractedAssetCount: Int,
    val iconBase64: String?,
    val totalEntriesCount: Int,
    val totalApkBytes: Int,
    val conversionMode: ApkConversionMode,
    val reportMarkdown: String,
    val entryHtml: String,
    val extractedAssets: List<ProjectAsset>,
    val twaStartUrl: String? = null,
    val isWebForgeExport: Boolean = false,
    val externalDomains: List<String> = emptyList(),
    val importTier: AppImportTier = AppImportTier.TIER_2_NATIVE_XML,
    val screensCount: Int = 0,
    val xmlLayoutsCount: Int = 0,
    val extractedStringsCount: Int = 0,
    val extractedImagesCount: Int = 0,
    val extractedSvgCount: Int = 0,
    val extractedFontsCount: Int = 0,
)

object ApkToHtmlEngine {

    private const val MAX_BUNDLE_STREAM_BYTES = 300L * 1024 * 1024
    private const val MAX_ZIP_ENTRIES = 6000
    private const val MAX_SINGLE_ASSET_BYTES = 3 * 1024 * 1024
    private const val MAX_EXTRACTED_ASSETS_TOTAL_BYTES = 18 * 1024 * 1024
    private const val MAX_EXTRACTED_ASSETS_COUNT = 180
    private const val MAX_ARSC_BYTES = 14 * 1024 * 1024
    private const val MAX_LAYOUT_FILES = 32
    private const val MAX_VECTOR_FILES = 50
    private const val MAX_DRAWABLE_MEDIA_FILES = 24
    private const val MAX_FONT_FILES = 4

    const val DISCLOSURE_NOTICE_AR =
        "تُحوَّل واجهة التطبيق وبياناته الظاهرة فقط، ولا يُحوَّل منطق التطبيق ولا كوده، ولا يمكن تقليد الخلفية أو الخوادم."
    const val DISCLOSURE_NOTICE_EN =
        "Only visible UI and static resources are converted. App logic, compiled code, and backend servers are never converted or replicated."

    private val TEXT_EXTENSIONS = setOf(
        "html", "htm", "css", "js", "mjs", "json", "svg", "txt", "xml", "md", "webmanifest",
    )

    private val ASSET_MEDIA_EXTENSIONS = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "ico", "woff", "woff2", "ttf", "otf",
    )

    private val IGNORED_DOMAINS = setOf(
        "webforge.local",
        "localhost",
        "127.0.0.1",
        "schemas.android.com",
        "www.w3.org",
        "ns.adobe.com",
    )

    fun isSafeZipEntryPath(rawPath: String): Boolean {
        if (rawPath.isBlank()) return false
        if (rawPath.startsWith("/") || rawPath.startsWith("\\")) return false
        val normalized = rawPath.replace('\\', '/')
        if (normalized.contains('\u0000')) return false
        val segments = normalized.split('/')
        if (segments.any { it == ".." }) return false
        return true
    }

    fun inspectAndConvertApk(
        context: Context,
        uri: Uri,
        mode: ApkConversionMode,
        isRtl: Boolean,
    ): Result<ApkInspectionResult> = runCatching {
        val fileName = resolveUriDisplayName(context, uri)
        val ext = fileName.substringAfterLast('.', "apk").lowercase(Locale.US)
            .takeIf { it in setOf("apk", "xapk", "apks", "apkm", "zip") } ?: "apk"
        val tmpFile = File.createTempFile("wf_inspect_", ".$ext", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmpFile.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_BUNDLE_STREAM_BYTES) {
                            throw ApkInspectException(
                                ApkErrorKind.FILE_TOO_LARGE,
                                if (isRtl) "حجم الملف كبير جداً ويتجاوز الحد الآمن للفحص (300 MB)."
                                else "File is too large and exceeds safe inspection limit (300 MB).",
                            )
                        }
                        out.write(buf, 0, read)
                    }
                }
            } ?: throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "تعذر فتح ملف APK المحدد أو أن الملف تالف." else "Unable to open selected APK file.",
            )

            inspectApkFile(
                context = context,
                apkFile = tmpFile,
                fileName = fileName,
                mode = mode,
                isRtl = isRtl,
            ).getOrThrow()
        } finally {
            runCatching { tmpFile.delete() }
        }
    }

    fun loadInstalledUserApps(context: Context): List<InstalledAppEntry> {
        val pm = context.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val myPkg = context.packageName
        return resolveInfos
            .asSequence()
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == myPkg) return@mapNotNull null
                val appInfo = ri.activityInfo?.applicationInfo
                val label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull()
                    ?.ifBlank { pkg } ?: pkg
                val pkgInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                }.getOrNull()
                val path = appInfo?.publicSourceDir ?: appInfo?.sourceDir
                val bytes = path?.let { runCatching { File(it).length() }.getOrDefault(0L) } ?: 0L
                InstalledAppEntry(
                    appName = label,
                    packageName = pkg,
                    versionName = pkgInfo?.versionName ?: "1.0",
                    sizeMb = (bytes / (1024f * 1024f)).coerceAtLeast(0.1f),
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase(Locale.US) }
            .take(120)
            .toList()
    }

    fun inspectInstalledApp(
        context: Context,
        packageName: String,
        mode: ApkConversionMode,
        isRtl: Boolean,
    ): Result<ApkInspectionResult> = runCatching {
        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(
                        (PackageManager.GET_ACTIVITIES or PackageManager.GET_PERMISSIONS or PackageManager.GET_META_DATA).toLong(),
                    ),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(
                    packageName,
                    PackageManager.GET_ACTIVITIES or PackageManager.GET_PERMISSIONS or PackageManager.GET_META_DATA,
                )
            }
        }.getOrElse { err ->
            throw ApkInspectException(
                ApkErrorKind.PROTECTED_APP,
                if (isRtl) "تعذر قراءة بيانات التطبيق المثبت أو أنه محمي."
                else "Unable to read installed app metadata.",
                err,
            )
        }
        val sourcePath = pkgInfo.applicationInfo?.publicSourceDir
            ?: pkgInfo.applicationInfo?.sourceDir
            ?: throw ApkInspectException(
                ApkErrorKind.PROTECTED_APP,
                if (isRtl) "التطبيق محمي أو مقيد الوصول لمسار حزمته."
                else "Installed package source path is restricted/protected.",
            )
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists() || !sourceFile.canRead()) {
            throw ApkInspectException(
                ApkErrorKind.PROTECTED_APP,
                if (isRtl) "التطبيق محمي — يمنع النظام قراءة ملف الحزمة."
                else "Protected app — system restricts reading base APK.",
            )
        }
        val label = pkgInfo.applicationInfo?.let {
            runCatching { pm.getApplicationLabel(it).toString() }.getOrNull()
        }.orEmpty().ifBlank { packageName }
        inspectApkFile(
            context = context,
            apkFile = sourceFile,
            fileName = "${HtmlToolkit.slugify(label)}.apk",
            mode = mode,
            isRtl = isRtl,
            preloadedPackageInfo = pkgInfo,
        ).getOrThrow()
    }

    fun inspectApkFile(
        context: Context?,
        apkFile: File,
        fileName: String,
        mode: ApkConversionMode,
        isRtl: Boolean,
        preloadedPackageInfo: PackageInfo? = null,
    ): Result<ApkInspectionResult> = runCatching {
        verifyZipMagicHeader(apkFile, isRtl)

        var xapkAppName = ""
        var xapkPkgName = ""
        var xapkVersionName = ""
        var xapkVersionCode = 1
        var xapkIconBytes: ByteArray? = null
        val nestedApks = mutableListOf<String>()
        var outerEntriesCount = 0
        val outerWebCandidates = mutableListOf<Pair<String, ByteArray>>()
        var outerBytesBudget = 0

        runCatching {
            ZipFile(apkFile).use { outerZip ->
                val enum = outerZip.entries()
                while (enum.hasMoreElements() && outerEntriesCount < MAX_ZIP_ENTRIES) {
                    val entry = enum.nextElement()
                    outerEntriesCount++
                    val rawName = entry.name
                    if (!isSafeZipEntryPath(rawName)) {
                        throw SecurityException("Unsafe Zip Slip path detected in archive: $rawName")
                    }
                    if (entry.isDirectory) continue
                    val clean = rawName.replace('\\', '/').trimStart('/')
                    val lower = clean.lowercase(Locale.US)
                    when {
                        lower.endsWith(".apk") -> nestedApks += clean
                        lower == "manifest.json" -> {
                            readZipEntryBytes(outerZip, entry, 256 * 1024)?.let { jsonBytes ->
                                runCatching {
                                    val obj = JSONObject(jsonBytes.toString(Charsets.UTF_8))
                                    xapkAppName = obj.optString("name", xapkAppName)
                                    xapkPkgName = obj.optString("package_name", xapkPkgName)
                                    xapkVersionName = obj.optString("version_name", xapkVersionName)
                                    xapkVersionCode = obj.optString("version_code", "1").toIntOrNull() ?: xapkVersionCode
                                }
                            }
                        }
                        lower == "icon.png" || lower == "icon.webp" -> {
                            xapkIconBytes = readZipEntryBytes(outerZip, entry, MAX_SINGLE_ASSET_BYTES)
                        }
                        isExtractableWebAsset(lower) -> {
                            if (outerWebCandidates.size < MAX_EXTRACTED_ASSETS_COUNT &&
                                outerBytesBudget < MAX_EXTRACTED_ASSETS_TOTAL_BYTES
                            ) {
                                val data = readZipEntryBytes(outerZip, entry, MAX_SINGLE_ASSET_BYTES)
                                if (data != null && outerBytesBudget + data.size <= MAX_EXTRACTED_ASSETS_TOTAL_BYTES) {
                                    outerBytesBudget += data.size
                                    outerWebCandidates += clean to data
                                }
                            }
                        }
                    }
                }
            }
        }.onFailure { err ->
            if (err is ApkInspectException || err is SecurityException) throw err
            throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "الملف تالف أو تعذر فك ضغط أرشيف APK/XAPK." else "Corrupted or unreadable APK/XAPK archive.",
                err,
            )
        }

        // If it's a split bundle (.xapk / .apks / .apkm) containing nested APK(s), inspect base.apk
        if (nestedApks.isNotEmpty()) {
            val baseEntryName = nestedApks.firstOrNull {
                val leaf = it.substringAfterLast('/')
                leaf.equals("base.apk", ignoreCase = true) ||
                    (xapkPkgName.isNotBlank() && leaf.equals("$xapkPkgName.apk", ignoreCase = true))
            } ?: nestedApks.firstOrNull { !it.substringAfterLast('/').startsWith("config.", ignoreCase = true) && !it.substringAfterLast('/').startsWith("split_config", ignoreCase = true) }

            if (baseEntryName == null) {
                throw ApkInspectException(
                    ApkErrorKind.SPLIT_APK_UNSUPPORTED,
                    if (isRtl) "ملف APK مقسّم (Split APK) ينقصه الملف الأساسي base.apk — اختر حزمة XAPK/APKS كاملة تحتوي على base.apk."
                    else "Split APK bundle is missing base.apk — please select the complete package containing base.apk.",
                )
            }
            val nestedTemp = File.createTempFile("wf_base_", ".apk", apkFile.parentFile ?: context?.cacheDir)
            try {
                ZipFile(apkFile).use { outerZip ->
                    val targetEntry = outerZip.getEntry(baseEntryName)
                        ?: throw ApkInspectException(
                            ApkErrorKind.SPLIT_APK_UNSUPPORTED,
                            if (isRtl) "ملف APK مقسّم (Split APK) مفقود منه base.apk." else "Missing base APK entry in split bundle.",
                        )
                    outerZip.getInputStream(targetEntry).use { input ->
                        nestedTemp.outputStream().use { out ->
                            val buf = ByteArray(16 * 1024)
                            var total = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > MAX_BUNDLE_STREAM_BYTES) {
                                    throw IllegalArgumentException("Nested APK exceeds size limit")
                                }
                                out.write(buf, 0, read)
                            }
                        }
                    }
                }
                val baseResult = inspectSingleApkFile(
                    context = context,
                    apkFile = nestedTemp,
                    displayFileName = fileName,
                    mode = mode,
                    isRtl = isRtl,
                    extraAssets = outerWebCandidates,
                    fallbackAppName = xapkAppName,
                    fallbackPackageName = xapkPkgName,
                    fallbackVersionName = xapkVersionName,
                    fallbackVersionCode = xapkVersionCode,
                    fallbackIconBytes = xapkIconBytes,
                    bundleSizeBytes = apkFile.length().coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                ).getOrThrow()
                return@runCatching baseResult
            } finally {
                runCatching { nestedTemp.delete() }
            }
        }

        inspectSingleApkFile(
            context = context,
            apkFile = apkFile,
            displayFileName = fileName,
            mode = mode,
            isRtl = isRtl,
            preloadedPackageInfo = preloadedPackageInfo,
        ).getOrThrow()
    }

    fun inspectApkBytes(
        apkBytes: ByteArray,
        fileName: String,
        mode: ApkConversionMode,
        isRtl: Boolean,
    ): Result<ApkInspectionResult> = runCatching {
        if (apkBytes.size < 4 || apkBytes[0] != 0x50.toByte() || apkBytes[1] != 0x4B.toByte()) {
            throw IllegalArgumentException(
                if (isRtl) "الملف المحدد ليس أرشيف APK/ZIP صالحاً."
                else "Selected file is not a valid APK/ZIP archive.",
            )
        }

        var entryCount = 0
        var manifestBytes: ByteArray? = null
        var resourcesArscBytes: ByteArray? = null
        val certEntries = mutableListOf<String>()
        val allEntryNames = mutableListOf<String>()
        var bestIconPath = ""
        var bestIconScore = -1
        var bestIconBytes: ByteArray? = null
        val webAssetCandidates = mutableListOf<Pair<String, ByteArray>>()
        val layoutXmlEntries = mutableListOf<Pair<String, ByteArray>>()
        val vectorXmlEntries = mutableListOf<Pair<String, ByteArray>>()
        val drawableMediaEntries = mutableListOf<Pair<String, ByteArray>>()
        val fontEntries = mutableListOf<Pair<String, ByteArray>>()
        var extractedBytesBudget = 0
        var isWebForgeExport = false

        runCatching {
            ZipInputStream(apkBytes.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) break
                    val rawName = entry.name
                    if (!isSafeZipEntryPath(rawName)) {
                        throw SecurityException("Unsafe Zip Slip path detected in APK: $rawName")
                    }
                    val cleanName = rawName.replace('\\', '/').trimStart('/')
                    if (!entry.isDirectory && cleanName.isNotEmpty()) {
                        allEntryNames += cleanName
                        val lower = cleanName.lowercase(Locale.US)
                        if (lower == "assets/app_config.json") {
                            val cfg = readLimitedEntryBytes(zis, 256 * 1024)
                            val txt = cfg?.toString(Charsets.UTF_8).orEmpty()
                            if (txt.contains("pdfDefaultViewerMode", true) || txt.contains("webforge", true)) {
                                isWebForgeExport = true
                            }
                        } else if (lower.contains("com/webforge/shell/")) {
                            isWebForgeExport = true
                        }
                        when {
                            lower == "androidmanifest.xml" -> manifestBytes = readLimitedEntryBytes(zis, 1024 * 1024)
                            lower == "resources.arsc" -> resourcesArscBytes = readLimitedEntryBytes(zis, MAX_ARSC_BYTES)
                            lower.startsWith("meta-inf/") &&
                                (lower.endsWith(".rsa") || lower.endsWith(".dsa") || lower.endsWith(".ec") || lower.endsWith(".sf")) -> {
                                certEntries += cleanName.substringAfterLast('/')
                            }
                            isLauncherIconPath(lower) -> {
                                val iconBytes = readLimitedEntryBytes(zis, MAX_SINGLE_ASSET_BYTES)
                                val score = scoreIconPath(lower)
                                if (iconBytes != null && score > bestIconScore) {
                                    bestIconScore = score
                                    bestIconPath = cleanName
                                    bestIconBytes = iconBytes
                                }
                            }
                            isLayoutXmlPath(lower) && layoutXmlEntries.size < MAX_LAYOUT_FILES -> {
                                readLimitedEntryBytes(zis, 256 * 1024)?.let { layoutXmlEntries += cleanName to it }
                            }
                            isDrawableXmlPath(lower) && vectorXmlEntries.size < MAX_VECTOR_FILES -> {
                                readLimitedEntryBytes(zis, 128 * 1024)?.let { vectorXmlEntries += cleanName to it }
                            }
                            isDrawableMediaPath(lower) && drawableMediaEntries.size < MAX_DRAWABLE_MEDIA_FILES -> {
                                readLimitedEntryBytes(zis, 512 * 1024)?.let { drawableMediaEntries += cleanName to it }
                            }
                            isFontFilePath(lower) && fontEntries.size < MAX_FONT_FILES -> {
                                readLimitedEntryBytes(zis, 1024 * 1024)?.let { fontEntries += cleanName to it }
                            }
                            isExtractableWebAsset(lower) -> {
                                if (webAssetCandidates.size < MAX_EXTRACTED_ASSETS_COUNT &&
                                    extractedBytesBudget < MAX_EXTRACTED_ASSETS_TOTAL_BYTES
                                ) {
                                    val data = readLimitedEntryBytes(zis, MAX_SINGLE_ASSET_BYTES)
                                    if (data != null && extractedBytesBudget + data.size <= MAX_EXTRACTED_ASSETS_TOTAL_BYTES) {
                                        extractedBytesBudget += data.size
                                        webAssetCandidates += cleanName to data
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }.onFailure { err ->
            if (err is ApkInspectException || err is SecurityException) throw err
            throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "الملف تالف أو مشفّر ولا يمكن قراءة محتويات APK."
                else "APK archive appears corrupted or encrypted.",
                err,
            )
        }

        if (allEntryNames.isEmpty()) {
            throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "أرشيف APK فارغ أو تالف." else "APK archive appears empty or corrupted.",
            )
        }

        val resTable = resourcesArscBytes?.let(AndroidBinaryResParser::parseResourcesArsc) ?: ParsedResourceTable()
        val manifest = manifestBytes?.let { parseManifest(it, resTable) } ?: ParsedApkManifest()
        finalizeInspectionResult(
            fileName = fileName,
            manifest = manifest,
            allEntryNames = allEntryNames,
            certEntries = certEntries,
            bestIconPath = bestIconPath,
            bestIconBytes = bestIconBytes,
            webAssetCandidates = webAssetCandidates,
            resTable = resTable,
            layoutXmlEntries = layoutXmlEntries,
            vectorXmlEntries = vectorXmlEntries,
            drawableMediaEntries = drawableMediaEntries,
            fontEntries = fontEntries,
            entryCount = entryCount,
            totalBytes = apkBytes.size,
            mode = mode,
            isRtl = isRtl,
            isWebForgeExport = isWebForgeExport,
        )
    }

    private fun inspectSingleApkFile(
        context: Context?,
        apkFile: File,
        displayFileName: String,
        mode: ApkConversionMode,
        isRtl: Boolean,
        extraAssets: List<Pair<String, ByteArray>> = emptyList(),
        fallbackAppName: String = "",
        fallbackPackageName: String = "",
        fallbackVersionName: String = "",
        fallbackVersionCode: Int = 1,
        fallbackIconBytes: ByteArray? = null,
        bundleSizeBytes: Int? = null,
        preloadedPackageInfo: PackageInfo? = null,
    ): Result<ApkInspectionResult> = runCatching {
        var entryCount = 0
        var manifestBytes: ByteArray? = null
        var resourcesArscBytes: ByteArray? = null
        val certEntries = mutableListOf<String>()
        val allEntryNames = mutableListOf<String>()
        var bestIconPath = ""
        var bestIconScore = -1
        var bestIconBytes: ByteArray? = fallbackIconBytes
        val webAssetCandidates = mutableListOf<Pair<String, ByteArray>>().apply { addAll(extraAssets) }
        val layoutXmlEntries = mutableListOf<Pair<String, ByteArray>>()
        val vectorXmlEntries = mutableListOf<Pair<String, ByteArray>>()
        val drawableMediaEntries = mutableListOf<Pair<String, ByteArray>>()
        val fontEntries = mutableListOf<Pair<String, ByteArray>>()
        var extractedBytesBudget = extraAssets.sumOf { it.second.size }
        var isWebForgeExport = false

        runCatching {
            ZipFile(apkFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) break
                    val entry = entries.nextElement()
                    val rawName = entry.name
                    if (!isSafeZipEntryPath(rawName)) {
                        throw SecurityException("Unsafe Zip Slip path detected in APK: $rawName")
                    }
                    val cleanName = rawName.replace('\\', '/').trimStart('/')
                    if (entry.isDirectory || cleanName.isEmpty()) continue
                    allEntryNames += cleanName
                    val lower = cleanName.lowercase(Locale.US)
                    if (lower == "assets/app_config.json") {
                        readZipEntryBytes(zip, entry, 256 * 1024)?.let { cfgBytes ->
                            val txt = cfgBytes.toString(Charsets.UTF_8)
                            if (txt.contains("pdfDefaultViewerMode", true) ||
                                txt.contains("webforge", true) ||
                                txt.contains("biometricLockEnabled", true)
                            ) {
                                isWebForgeExport = true
                            }
                        }
                    } else if (lower.contains("com/webforge/shell/") || lower == "classes.dex" && allEntryNames.any { it.equals("assets/app_config.json", true) }) {
                        if (lower.contains("com/webforge/shell/")) isWebForgeExport = true
                    }
                    when {
                        lower == "androidmanifest.xml" -> manifestBytes = readZipEntryBytes(zip, entry, 1024 * 1024)
                        lower == "resources.arsc" -> resourcesArscBytes = readZipEntryBytes(zip, entry, MAX_ARSC_BYTES)
                        lower.startsWith("meta-inf/") &&
                            (lower.endsWith(".rsa") || lower.endsWith(".dsa") || lower.endsWith(".ec") || lower.endsWith(".sf")) -> {
                            certEntries += cleanName.substringAfterLast('/')
                        }
                        isLauncherIconPath(lower) -> {
                            val iconBytes = readZipEntryBytes(zip, entry, MAX_SINGLE_ASSET_BYTES)
                            val score = scoreIconPath(lower)
                            if (iconBytes != null && score > bestIconScore) {
                                bestIconScore = score
                                bestIconPath = cleanName
                                bestIconBytes = iconBytes
                            }
                        }
                        isLayoutXmlPath(lower) && layoutXmlEntries.size < MAX_LAYOUT_FILES -> {
                            readZipEntryBytes(zip, entry, 256 * 1024)?.let { layoutXmlEntries += cleanName to it }
                        }
                        isDrawableXmlPath(lower) && vectorXmlEntries.size < MAX_VECTOR_FILES -> {
                            readZipEntryBytes(zip, entry, 128 * 1024)?.let { vectorXmlEntries += cleanName to it }
                        }
                        isDrawableMediaPath(lower) && drawableMediaEntries.size < MAX_DRAWABLE_MEDIA_FILES -> {
                            readZipEntryBytes(zip, entry, 512 * 1024)?.let { drawableMediaEntries += cleanName to it }
                        }
                        isFontFilePath(lower) && fontEntries.size < MAX_FONT_FILES -> {
                            readZipEntryBytes(zip, entry, 1024 * 1024)?.let { fontEntries += cleanName to it }
                        }
                        isExtractableWebAsset(lower) -> {
                            if (webAssetCandidates.size < MAX_EXTRACTED_ASSETS_COUNT &&
                                extractedBytesBudget < MAX_EXTRACTED_ASSETS_TOTAL_BYTES
                            ) {
                                val data = readZipEntryBytes(zip, entry, MAX_SINGLE_ASSET_BYTES)
                                if (data != null && extractedBytesBudget + data.size <= MAX_EXTRACTED_ASSETS_TOTAL_BYTES) {
                                    extractedBytesBudget += data.size
                                    webAssetCandidates += cleanName to data
                                }
                            }
                        }
                    }
                }
            }
        }.onFailure { err ->
            if (err is ApkInspectException || err is SecurityException) throw err
            throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "الملف تالف أو مشفّر ولا يمكن قراءة أرشيف APK." else "Corrupted or encrypted APK archive.",
                err,
            )
        }

        if (allEntryNames.isEmpty()) {
            throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "أرشيف APK فارغ أو تالف." else "APK archive appears empty or corrupted.",
            )
        }

        // Detect standalone split config APK (no base resources & split-only indicators)
        val hasSplitManifestHint = displayFileName.contains("split_config", ignoreCase = true) ||
            displayFileName.startsWith("config.", ignoreCase = true)
        if (hasSplitManifestHint && resourcesArscBytes == null && layoutXmlEntries.isEmpty() && webAssetCandidates.isEmpty()) {
            throw ApkInspectException(
                ApkErrorKind.SPLIT_APK_UNSUPPORTED,
                if (isRtl) "هذا ملف APK مقسّم (Split Config APK) لا يحتوي على الواجهة أو الموارد الأساسية — اختر base.apk أو حزمة XAPK كاملة."
                else "This is a Split Config APK without base resources — choose base.apk or the full XAPK/APKS bundle.",
            )
        }

        val resTable = resourcesArscBytes?.let(AndroidBinaryResParser::parseResourcesArsc) ?: ParsedResourceTable()
        val axmlManifest = manifestBytes?.let { parseManifest(it, resTable) } ?: ParsedApkManifest()
        var mergedManifest = axmlManifest
        var pmIconBytes: ByteArray? = null

        if (context != null) {
            val pm = context.packageManager
            val pkgInfo = preloadedPackageInfo ?: runCatching {
                val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_PERMISSIONS or PackageManager.GET_META_DATA
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                }
                info?.applicationInfo?.apply {
                    sourceDir = apkFile.absolutePath
                    publicSourceDir = apkFile.absolutePath
                }
                info
            }.getOrNull()

            if (pkgInfo != null) {
                val appInfo = pkgInfo.applicationInfo
                val pmLabel = appInfo?.let { runCatching { it.loadLabel(pm)?.toString() }.getOrNull() }.orEmpty()
                val pmPerms = pkgInfo.requestedPermissions?.map { it.substringAfterLast('.') }?.distinct().orEmpty()
                val pmActs = pkgInfo.activities?.mapNotNull { it.name?.substringAfterLast('.') }?.distinct().orEmpty()
                val metaTwa = appInfo?.metaData?.let { meta ->
                    meta.getString("android.support.customtabs.trusted.DEFAULT_URL")
                        ?: meta.getString("DEFAULT_URL")
                }?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                val codeCompat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode.toInt().coerceAtLeast(1)
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode.coerceAtLeast(1)
                }
                mergedManifest = mergedManifest.copy(
                    packageName = pkgInfo.packageName?.ifBlank { null } ?: mergedManifest.packageName.ifBlank { fallbackPackageName },
                    appName = pmLabel.takeIf { it.isNotBlank() && !it.startsWith("@") }
                        ?: mergedManifest.appName.takeIf { it.isNotBlank() && !it.startsWith("@") }
                        ?: fallbackAppName,
                    versionName = pkgInfo.versionName?.ifBlank { null }
                        ?: mergedManifest.versionName.ifBlank { fallbackVersionName },
                    versionCode = codeCompat.takeIf { it > 0 } ?: mergedManifest.versionCode.coerceAtLeast(fallbackVersionCode),
                    minSdk = appInfo?.minSdkVersion?.takeIf { it > 0 } ?: mergedManifest.minSdk,
                    targetSdk = appInfo?.targetSdkVersion?.takeIf { it > 0 } ?: mergedManifest.targetSdk,
                    permissions = pmPerms.ifEmpty { mergedManifest.permissions },
                    activities = pmActs.ifEmpty { mergedManifest.activities },
                    twaStartUrl = metaTwa ?: mergedManifest.twaStartUrl,
                )
                pmIconBytes = appInfo?.let {
                    runCatching { drawableToPngBytes(it.loadIcon(pm)) }.getOrNull()
                }
            }
        }

        if (mergedManifest.packageName.isBlank() && fallbackPackageName.isNotBlank()) {
            mergedManifest = mergedManifest.copy(packageName = fallbackPackageName)
        }
        if (mergedManifest.appName.isBlank() && fallbackAppName.isNotBlank()) {
            mergedManifest = mergedManifest.copy(appName = fallbackAppName)
        }
        if (mergedManifest.versionName.isBlank() && fallbackVersionName.isNotBlank()) {
            mergedManifest = mergedManifest.copy(versionName = fallbackVersionName)
        }

        val effectiveIconBytes = pmIconBytes ?: bestIconBytes
        val effectiveIconPath = if (pmIconBytes != null) "PackageManager Icon" else bestIconPath
        val finalSize = bundleSizeBytes ?: apkFile.length().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

        finalizeInspectionResult(
            fileName = displayFileName,
            manifest = mergedManifest,
            allEntryNames = allEntryNames,
            certEntries = certEntries,
            bestIconPath = effectiveIconPath,
            bestIconBytes = effectiveIconBytes,
            webAssetCandidates = webAssetCandidates,
            resTable = resTable,
            layoutXmlEntries = layoutXmlEntries,
            vectorXmlEntries = vectorXmlEntries,
            drawableMediaEntries = drawableMediaEntries,
            fontEntries = fontEntries,
            entryCount = entryCount,
            totalBytes = finalSize,
            mode = mode,
            isRtl = isRtl,
            isWebForgeExport = isWebForgeExport,
        )
    }

    private fun finalizeInspectionResult(
        fileName: String,
        manifest: ParsedApkManifest,
        allEntryNames: List<String>,
        certEntries: List<String>,
        bestIconPath: String,
        bestIconBytes: ByteArray?,
        webAssetCandidates: List<Pair<String, ByteArray>>,
        resTable: ParsedResourceTable,
        layoutXmlEntries: List<Pair<String, ByteArray>>,
        vectorXmlEntries: List<Pair<String, ByteArray>>,
        drawableMediaEntries: List<Pair<String, ByteArray>>,
        fontEntries: List<Pair<String, ByteArray>>,
        entryCount: Int,
        totalBytes: Int,
        mode: ApkConversionMode,
        isRtl: Boolean,
        isWebForgeExport: Boolean,
    ): ApkInspectionResult {
        val resolvedAppName = manifest.appName
            .takeIf { it.isNotBlank() && !it.startsWith("@") }
            ?: fileName.substringBeforeLast('.').ifBlank { "Converted App" }
        val resolvedPackage = manifest.packageName.ifBlank {
            resTable.packageName.ifBlank { "com.converted.${HtmlToolkit.toSafePackageSegment(resolvedAppName)}" }
        }
        val resolvedVersion = manifest.versionName.ifBlank { "1.0.0" }
        val normalizedAssets = normalizeExtractedAssets(webAssetCandidates)
        val entryCandidate = findBundledEntryHtmlAsset(normalizedAssets)
        val hasBundledWeb = entryCandidate != null || normalizedAssets.any {
            it.path.endsWith(".html", ignoreCase = true) || it.path.endsWith(".htm", ignoreCase = true)
        }

        val webForgeMarker = isWebForgeExport || normalizedAssets.any { asset ->
            asset.isText && asset.textContent?.contains("WebForgeNative", ignoreCase = true) == true
        }
        val framework = detectFramework(
            entries = allEntryNames,
            twaUrl = manifest.twaStartUrl,
            isWebForgeExport = webForgeMarker,
        )

        val parsedLayouts = layoutXmlEntries.mapNotNull { (path, bytes) ->
            val node = AndroidBinaryResParser.parseXmlDocument(bytes) ?: return@mapNotNull null
            val cleanLayoutName = path.substringAfterLast('/').substringBeforeLast('.')
            cleanLayoutName to node
        }

        // Convert VectorDrawables to .svg assets
        val svgAssets = mutableListOf<ProjectAsset>()
        vectorXmlEntries.forEach { (path, bytes) ->
            val node = AndroidBinaryResParser.parseXmlDocument(bytes) ?: return@forEach
            val svg = AndroidBinaryResParser.vectorDrawableToSvg(node, resTable) ?: return@forEach
            val name = HtmlToolkit.slugify(path.substringAfterLast('/').substringBeforeLast('.')).ifBlank { "icon_${svgAssets.size}" }
            val outPath = "images/svg/$name.svg"
            if (svgAssets.none { it.path == outPath }) {
                svgAssets += ProjectAsset(
                    path = outPath,
                    mimeType = "image/svg+xml",
                    textContent = svg,
                    sizeBytes = svg.toByteArray(Charsets.UTF_8).size,
                )
            }
        }

        // Extract drawable PNG/WebP/JPG assets
        val mediaAssets = mutableListOf<ProjectAsset>()
        drawableMediaEntries.forEach { (path, bytes) ->
            val leaf = path.substringAfterLast('/')
            val ext = leaf.substringAfterLast('.', "png").lowercase(Locale.US)
            val base = HtmlToolkit.slugify(leaf.substringBeforeLast('.')).ifBlank { "img_${mediaAssets.size}" }
            val outPath = "images/res/$base.$ext"
            if (mediaAssets.none { it.path == outPath }) {
                mediaAssets += ProjectAsset(
                    path = outPath,
                    mimeType = mimeForExtension(ext),
                    base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    sizeBytes = bytes.size,
                )
            }
        }

        // Extract custom TTF/OTF fonts
        val fontAssets = fontEntries.mapNotNull { (path, bytes) ->
            val leaf = path.substringAfterLast('/')
            val ext = leaf.substringAfterLast('.', "ttf").lowercase(Locale.US)
            val base = HtmlToolkit.slugify(leaf.substringBeforeLast('.')).ifBlank { "appfont" }
            ProjectAsset(
                path = "fonts/$base.$ext",
                mimeType = mimeForExtension(ext),
                base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                sizeBytes = bytes.size,
            )
        }.distinctBy { it.path }

        // Determine strict 3-tier classification
        val isTier3Framework = framework == "Flutter" || framework == "Unity Engine" ||
            allEntryNames.any { it.contains("compose", ignoreCase = true) }
        val importTier = when {
            hasBundledWeb || !manifest.twaStartUrl.isNullOrBlank() || webForgeMarker -> AppImportTier.TIER_1_WEB
            parsedLayouts.isNotEmpty() || resTable.totalStringsCount > 0 -> AppImportTier.TIER_2_NATIVE_XML
            isTier3Framework || parsedLayouts.isEmpty() -> AppImportTier.TIER_3_AI_SCREENSHOTS
            else -> AppImportTier.TIER_2_NATIVE_XML
        }

        val iconB64 = bestIconBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
        val certSummary = if (certEntries.isEmpty()) {
            if (isRtl) "غير موقع بشهادة V1 (قد يستخدم V2/V3 فقط)" else "No META-INF V1 signature files (may use V2/V3 only)"
        } else {
            certEntries.joinToString(", ")
        }

        val domains = collectExternalDomains(normalizedAssets, manifest.twaStartUrl)

        val effectiveWebAssets = if (entryCandidate != null) {
            normalizedAssets.filterNot { it.path == entryCandidate.path }
        } else {
            normalizedAssets
        }

        val effectiveMode = when (importTier) {
            AppImportTier.TIER_1_WEB -> mode
            AppImportTier.TIER_2_NATIVE_XML -> if (mode == ApkConversionMode.DIRECT_WEB_EXTRACTION) ApkConversionMode.UI_RECREATION else mode
            AppImportTier.TIER_3_AI_SCREENSHOTS -> if (mode == ApkConversionMode.DIRECT_WEB_EXTRACTION) ApkConversionMode.UI_RECREATION else mode
        }

        val reconstructedTier2 = if (importTier == AppImportTier.TIER_2_NATIVE_XML || parsedLayouts.isNotEmpty()) {
            AndroidBinaryResParser.reconstructMultiScreenUi(
                appName = resolvedAppName,
                packageName = resolvedPackage,
                versionName = resolvedVersion,
                versionCode = manifest.versionCode,
                framework = framework,
                permissions = manifest.permissions,
                activities = manifest.activities,
                iconBase64 = iconB64,
                layouts = parsedLayouts,
                resTable = resTable,
                mediaAssetPaths = mediaAssets.map { it.path },
                svgAssetPaths = svgAssets.map { it.path },
                fontAssetPaths = fontAssets.map { it.path },
                isRtl = isRtl,
            )
        } else null

        val tierExtraAssets = buildList {
            if (reconstructedTier2 != null) addAll(reconstructedTier2.assets)
            addAll(svgAssets)
            addAll(mediaAssets)
            addAll(fontAssets)
        }.distinctBy { it.path.lowercase(Locale.US) }

        val mergedAllAssets = (effectiveWebAssets + tierExtraAssets).distinctBy { it.path.lowercase(Locale.US) }

        val totalImages = mediaAssets.size + normalizedAssets.count { it.mimeType.startsWith("image/") }
        val reportMd = buildInspectionReportMarkdown(
            appName = resolvedAppName,
            packageName = resolvedPackage,
            versionName = resolvedVersion,
            versionCode = manifest.versionCode,
            minSdk = manifest.minSdk,
            targetSdk = manifest.targetSdk,
            framework = framework,
            importTier = importTier,
            permissions = manifest.permissions,
            activities = manifest.activities,
            certificateSummary = certSummary,
            hasBundledWeb = hasBundledWeb,
            extractedCount = mergedAllAssets.size,
            screensCount = reconstructedTier2?.screensCount ?: manifest.activities.size,
            xmlLayoutsCount = parsedLayouts.size,
            stringsCount = resTable.totalStringsCount,
            imagesCount = totalImages,
            svgCount = svgAssets.size,
            fontsCount = fontAssets.size,
            iconPath = bestIconPath,
            totalEntries = entryCount,
            totalBytes = totalBytes,
            twaStartUrl = manifest.twaStartUrl,
            externalDomains = domains,
            isRtl = isRtl,
        )

        val generatedHtml = when {
            effectiveMode == ApkConversionMode.DIRECT_WEB_EXTRACTION && !entryCandidate?.textContent.isNullOrBlank() ->
                injectHybridBridgeShimIfNeeded(entryCandidate!!.textContent!!)
            reconstructedTier2 != null && effectiveMode == ApkConversionMode.UI_RECREATION ->
                reconstructedTier2.hubHtml
            else -> buildHtmlForMode(
                mode = effectiveMode,
                appName = resolvedAppName,
                packageName = resolvedPackage,
                versionName = resolvedVersion,
                versionCode = manifest.versionCode,
                framework = framework,
                permissions = manifest.permissions,
                activities = manifest.activities,
                iconBase64 = iconB64,
                bundledEntryHtml = entryCandidate?.textContent,
                extractedAssets = mergedAllAssets,
                twaStartUrl = manifest.twaStartUrl,
                importTier = importTier,
                isRtl = isRtl,
            )
        }

        return ApkInspectionResult(
            fileName = fileName,
            packageName = resolvedPackage,
            appName = resolvedAppName,
            versionName = resolvedVersion,
            versionCode = manifest.versionCode,
            minSdk = manifest.minSdk,
            targetSdk = manifest.targetSdk,
            framework = framework,
            permissions = manifest.permissions,
            activities = manifest.activities,
            certificateSummary = certSummary,
            hasBundledWebAssets = hasBundledWeb,
            extractedAssetCount = mergedAllAssets.size,
            iconBase64 = iconB64,
            totalEntriesCount = entryCount,
            totalApkBytes = totalBytes,
            conversionMode = effectiveMode,
            reportMarkdown = reportMd,
            entryHtml = generatedHtml,
            extractedAssets = mergedAllAssets.take(160),
            twaStartUrl = manifest.twaStartUrl,
            isWebForgeExport = webForgeMarker && hasBundledWeb,
            externalDomains = domains,
            importTier = importTier,
            screensCount = reconstructedTier2?.screensCount ?: manifest.activities.size.coerceAtLeast(1),
            xmlLayoutsCount = parsedLayouts.size,
            extractedStringsCount = resTable.totalStringsCount,
            extractedImagesCount = totalImages,
            extractedSvgCount = svgAssets.size,
            extractedFontsCount = fontAssets.size,
        )
    }

    fun switchConversionMode(
        current: ApkInspectionResult,
        newMode: ApkConversionMode,
        customAiHtml: String? = null,
        isRtl: Boolean,
    ): ApkInspectionResult {
        val bundledEntry = findBundledEntryHtmlAsset(current.extractedAssets)?.textContent
        val nextHtml = if (!customAiHtml.isNullOrBlank()) {
            customAiHtml
        } else {
            buildHtmlForMode(
                mode = newMode,
                appName = current.appName,
                packageName = current.packageName,
                versionName = current.versionName,
                versionCode = current.versionCode,
                framework = current.framework,
                permissions = current.permissions,
                activities = current.activities,
                iconBase64 = current.iconBase64,
                bundledEntryHtml = bundledEntry ?: current.entryHtml.takeIf { current.conversionMode == ApkConversionMode.DIRECT_WEB_EXTRACTION && current.hasBundledWebAssets },
                extractedAssets = current.extractedAssets,
                twaStartUrl = current.twaStartUrl,
                importTier = current.importTier,
                isRtl = isRtl,
            )
        }
        return current.copy(
            conversionMode = newMode,
            entryHtml = nextHtml,
        )
    }

    fun injectHybridBridgeShimIfNeeded(html: String): String {
        val needsCordova = html.contains("cordova", ignoreCase = true)
        val needsCapacitor = html.contains("capacitor", ignoreCase = true)
        if (!needsCordova && !needsCapacitor) return html
        if (html.contains("__wfHybridBridgeInjected")) return html

        val shimScript = """
            <script>
            (function(){
              if(window.__wfHybridBridgeInjected)return;
              window.__wfHybridBridgeInjected=true;
              if(!window.cordova){
                window.cordova={
                  version:'12.0.0-shim',
                  platformId:'android',
                  exec:function(ok,err,svc,act,args){if(typeof ok==='function'){try{ok({});}catch(_){}}},
                  define:function(){},
                  require:function(){return {};}
                };
                document.addEventListener('DOMContentLoaded',function(){
                  setTimeout(function(){document.dispatchEvent(new Event('deviceready'));},60);
                });
              }
              if(!window.Capacitor){
                window.Capacitor={
                  isNativePlatform:function(){return false;},
                  getPlatform:function(){return 'web';},
                  Plugins:{},
                  convertFileSrc:function(u){return u;}
                };
              }
            })();
            </script>
        """.trimIndent()

        val headOpen = Regex("""<head\b[^>]*>""", RegexOption.IGNORE_CASE).find(html)
        return when {
            headOpen != null -> html.replaceRange(headOpen.range, "${headOpen.value}\n$shimScript")
            html.contains("<html", ignoreCase = true) -> "$shimScript\n$html"
            else -> "$shimScript\n$html"
        }
    }

    fun parseManifest(bytes: ByteArray, resTable: ParsedResourceTable = ParsedResourceTable()): ParsedApkManifest {
        if (bytes.size < 8) return ParsedApkManifest()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val firstChunkType = buf.getShort(0).toInt() and 0xFFFF
        if (firstChunkType == 0x0003) {
            return parseBinaryAxml(bytes, resTable)
        }
        val text = runCatching { bytes.toString(Charsets.UTF_8) }.getOrDefault("")
        if (text.contains("<manifest", ignoreCase = true)) {
            return parsePlainTextManifest(text)
        }
        return ParsedApkManifest()
    }

    private fun parsePlainTextManifest(xml: String): ParsedApkManifest {
        val pkg = Regex("""package\s*=\s*["']([^"']+)["']""").find(xml)?.groupValues?.get(1).orEmpty()
        val vName = Regex("""versionName\s*=\s*["']([^"']+)["']""").find(xml)?.groupValues?.get(1).orEmpty()
        val vCode = Regex("""versionCode\s*=\s*["'](\d+)["']""").find(xml)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val minSdk = Regex("""minSdkVersion\s*=\s*["'](\d+)["']""").find(xml)?.groupValues?.get(1)?.toIntOrNull() ?: 24
        val targetSdk = Regex("""targetSdkVersion\s*=\s*["'](\d+)["']""").find(xml)?.groupValues?.get(1)?.toIntOrNull() ?: 34
        val label = Regex("""<application[^>]*label\s*=\s*["']([^"']+)["']""").find(xml)?.groupValues?.get(1).orEmpty()
        val perms = Regex("""<uses-permission[^>]*name\s*=\s*["']([^"']+)["']""")
            .findAll(xml)
            .map { it.groupValues[1].substringAfterLast('.') }
            .distinct()
            .toList()
        val activities = Regex("""<activity[^>]*name\s*=\s*["']([^"']+)["']""")
            .findAll(xml)
            .map { it.groupValues[1].substringAfterLast('.') }
            .distinct()
            .toList()
        val twaUrl = Regex("""DEFAULT_URL["'][^>]*value\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.get(1)
        return ParsedApkManifest(
            packageName = pkg,
            appName = label,
            versionName = vName,
            versionCode = vCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = perms,
            activities = activities,
            twaStartUrl = twaUrl,
        )
    }

    private fun parseBinaryAxml(bytes: ByteArray, resTable: ParsedResourceTable): ParsedApkManifest {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < 16) return ParsedApkManifest()
        val totalSize = buf.getInt(4).coerceAtMost(bytes.size)
        var offset = 8
        var strings = emptyList<String>()
        var resMapIds = IntArray(0)
        var pkg = ""
        var appName = ""
        var vName = ""
        var vCode = 1
        var minSdk = 24
        var targetSdk = 34
        var twaUrl: String? = null
        val permissions = linkedSetOf<String>()
        val activities = linkedSetOf<String>()

        while (offset + 8 <= totalSize) {
            val chunkType = buf.getShort(offset).toInt() and 0xFFFF
            val headerSize = buf.getShort(offset + 2).toInt() and 0xFFFF
            val chunkSize = buf.getInt(offset + 4)
            if (chunkSize < 8 || offset + chunkSize > totalSize) break

            when (chunkType) {
                0x0001 -> strings = parseStringPool(bytes, offset, chunkSize)
                0x0180 -> {
                    val count = ((chunkSize - headerSize) / 4).coerceIn(0, 4096)
                    resMapIds = IntArray(count) { idx -> buf.getInt(offset + headerSize + idx * 4) }
                }
                0x0102 -> {
                    if (offset + headerSize + 20 <= offset + chunkSize) {
                        val nameIdx = buf.getInt(offset + 20)
                        val attrStart = (buf.getShort(offset + 24).toInt() and 0xFFFF)
                        val attrSize = (buf.getShort(offset + 26).toInt() and 0xFFFF).coerceAtLeast(20)
                        val attrCount = (buf.getShort(offset + 28).toInt() and 0xFFFF).coerceIn(0, 128)
                        val tagName = strings.getOrNull(nameIdx).orEmpty()
                        val attrsBase = offset + 16 + attrStart

                        var metaName = ""
                        var metaValue = ""

                        for (i in 0 until attrCount) {
                            val aOff = attrsBase + i * attrSize
                            if (aOff + 20 > offset + chunkSize) break
                            val attrNameIdx = buf.getInt(aOff + 4)
                            val rawValIdx = buf.getInt(aOff + 8)
                            val dataType = buf.get(aOff + 15).toInt() and 0xFF
                            val data = buf.getInt(aOff + 16)
                            val attrResId = if (attrNameIdx in resMapIds.indices) resMapIds[attrNameIdx] else 0
                            val attrName = strings.getOrNull(attrNameIdx).orEmpty().ifBlank {
                                when (attrResId) {
                                    0x01010001 -> "label"
                                    0x01010003 -> "name"
                                    0x0101021b -> "versionCode"
                                    0x0101021c -> "versionName"
                                    0x0101020c -> "minSdkVersion"
                                    0x01010270 -> "targetSdkVersion"
                                    0x01010024 -> "value"
                                    else -> ""
                                }
                            }
                            val strVal = when {
                                rawValIdx >= 0 && rawValIdx < strings.size -> strings[rawValIdx]
                                dataType == 0x03 && data >= 0 && data < strings.size -> strings[data]
                                dataType == 0x01 -> resTable.stringsById[data].orEmpty()
                                else -> ""
                            }
                            when (tagName) {
                                "manifest" -> when (attrName) {
                                    "package" -> if (strVal.isNotBlank()) pkg = strVal
                                    "versionName" -> if (strVal.isNotBlank()) vName = strVal
                                    "versionCode" -> if (data > 0) vCode = data
                                }
                                "uses-sdk" -> when (attrName) {
                                    "minSdkVersion" -> if (data in 1..60) minSdk = data
                                    "targetSdkVersion" -> if (data in 1..60) targetSdk = data
                                }
                                "application" -> if (attrName == "label" && strVal.isNotBlank()) {
                                    appName = strVal
                                }
                                "uses-permission" -> if (attrName == "name" && strVal.isNotBlank()) {
                                    permissions += strVal.substringAfterLast('.')
                                }
                                "activity" -> {
                                    if (attrName == "name" && strVal.isNotBlank()) {
                                        activities += strVal.substringAfterLast('.')
                                    } else if (attrName == "label" && appName.isBlank() && strVal.isNotBlank()) {
                                        appName = strVal
                                    }
                                }
                                "meta-data" -> {
                                    if (attrName == "name" && strVal.isNotBlank()) metaName = strVal
                                    if (attrName == "value" && strVal.isNotBlank()) metaValue = strVal
                                }
                            }
                        }
                        if (tagName == "meta-data" &&
                            metaName.contains("DEFAULT_URL", ignoreCase = true) &&
                            (metaValue.startsWith("http://", true) || metaValue.startsWith("https://", true))
                        ) {
                            twaUrl = metaValue
                        }
                    }
                }
            }
            offset += chunkSize
        }

        return ParsedApkManifest(
            packageName = pkg,
            appName = appName,
            versionName = vName,
            versionCode = vCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = permissions.toList(),
            activities = activities.toList(),
            twaStartUrl = twaUrl,
        )
    }

    private fun parseStringPool(bytes: ByteArray, chunkStart: Int, chunkSize: Int): List<String> {
        if (chunkStart + 28 > bytes.size) return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val stringCount = buf.getInt(chunkStart + 8).coerceIn(0, 20000)
        val flags = buf.getInt(chunkStart + 16)
        val stringsStart = buf.getInt(chunkStart + 20)
        val isUtf8 = (flags and (1 shl 8)) != 0
        val offsetsTableStart = chunkStart + 28
        val dataBase = chunkStart + stringsStart
        if (dataBase >= chunkStart + chunkSize || offsetsTableStart + stringCount * 4 > chunkStart + chunkSize) {
            return emptyList()
        }

        return List(stringCount) { idx ->
            val relOff = buf.getInt(offsetsTableStart + idx * 4)
            val strPos = dataBase + relOff
            if (strPos < dataBase || strPos >= chunkStart + chunkSize) return@List ""
            if (isUtf8) {
                readUtf8PoolString(bytes, strPos, chunkStart + chunkSize)
            } else {
                readUtf16PoolString(bytes, buf, strPos, chunkStart + chunkSize)
            }
        }
    }

    private fun readUtf8PoolString(bytes: ByteArray, start: Int, limit: Int): String {
        var pos = start
        if (pos >= limit) return ""
        val firstCharLen = bytes[pos++].toInt() and 0xFF
        if ((firstCharLen and 0x80) != 0 && pos < limit) pos++
        if (pos >= limit) return ""
        var byteLen = bytes[pos++].toInt() and 0xFF
        if ((byteLen and 0x80) != 0 && pos < limit) {
            byteLen = ((byteLen and 0x7F) shl 8) or (bytes[pos++].toInt() and 0xFF)
        }
        val safeLen = byteLen.coerceIn(0, (limit - pos).coerceAtLeast(0))
        return String(bytes, pos, safeLen, Charsets.UTF_8)
    }

    private fun readUtf16PoolString(bytes: ByteArray, buf: ByteBuffer, start: Int, limit: Int): String {
        if (start + 2 > limit) return ""
        var pos = start
        var charLen = buf.getShort(pos).toInt() and 0xFFFF
        pos += 2
        if ((charLen and 0x8000) != 0 && pos + 2 <= limit) {
            charLen = ((charLen and 0x7FFF) shl 16) or (buf.getShort(pos).toInt() and 0xFFFF)
            pos += 2
        }
        val byteLen = (charLen * 2).coerceIn(0, (limit - pos).coerceAtLeast(0))
        return String(bytes, pos, byteLen, Charsets.UTF_16LE)
    }

    private fun detectFramework(
        entries: List<String>,
        twaUrl: String? = null,
        isWebForgeExport: Boolean = false,
    ): String {
        if (isWebForgeExport) return "WebForge Export"
        if (!twaUrl.isNullOrBlank()) return "Trusted Web Activity (TWA)"
        val hasCapacitor = entries.any { it.contains("capacitor", true) || it.equals("assets/public/index.html", true) }
        val hasCordova = entries.any { it.contains("cordova.js", true) || it.contains("cordova_plugins", true) }
        val hasIonic = entries.any { it.contains("ionic", true) }
        val hasFlutter = entries.any { it.contains("flutter_assets/", true) || it.endsWith("libflutter.so", true) }
        val hasCompose = entries.any { it.contains("compose", true) && (it.contains("androidx", true) || it.contains("META-INF/", true)) }
        val hasReactNative = entries.any { it.equals("assets/index.android.bundle", true) || it.endsWith("libreactnativejni.so", true) }
        val hasUnity = entries.any { it.contains("assets/bin/Data/", true) || it.endsWith("libunity.so", true) }
        val hasXamarin = entries.any {
            it.startsWith("assemblies/", true) || it.endsWith("libmonodroid.so", true)
        }
        val hasWebAssets = entries.any {
            val l = it.lowercase(Locale.US)
            (l.startsWith("assets/www/") || l.startsWith("assets/public/")) && (l.endsWith(".html") || l.endsWith(".htm"))
        }
        val hasXmlLayouts = entries.any { isLayoutXmlPath(it.lowercase(Locale.US)) }
        return when {
            hasIonic && hasCapacitor -> "Ionic + Capacitor"
            hasCapacitor -> "Capacitor Hybrid"
            hasCordova -> "Apache Cordova"
            hasFlutter -> "Flutter"
            hasUnity -> "Unity Engine"
            hasCompose && !hasXmlLayouts -> "Jetpack Compose"
            hasReactNative -> "React Native"
            hasXamarin -> "Xamarin / .NET MAUI"
            hasWebAssets -> "Android WebView / HTML5 Hybrid"
            hasXmlLayouts -> "Native Android (XML Views)"
            else -> "Native Android (DEX)"
        }
    }

    private fun isLayoutXmlPath(lower: String): Boolean =
        lower.startsWith("res/layout") && lower.endsWith(".xml")

    private fun isDrawableXmlPath(lower: String): Boolean =
        lower.startsWith("res/drawable") && lower.endsWith(".xml")

    private fun isDrawableMediaPath(lower: String): Boolean {
        if (!lower.startsWith("res/drawable")) return false
        if (lower.endsWith(".9.png")) return false
        return lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
    }

    private fun isFontFilePath(lower: String): Boolean =
        (lower.startsWith("res/font/") || lower.startsWith("assets/fonts/")) &&
            (lower.endsWith(".ttf") || lower.endsWith(".otf"))

    private fun collectExternalDomains(assets: List<ProjectAsset>, twaStartUrl: String?): List<String> {
        val found = linkedSetOf<String>()
        val urlRegex = Regex("""https?://([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})(?::\d+)?""")
        twaStartUrl?.let { u ->
            urlRegex.find(u)?.groupValues?.getOrNull(1)?.lowercase(Locale.US)?.let { host ->
                if (host !in IGNORED_DOMAINS) found += host
            }
        }
        for (asset in assets) {
            if (!asset.isText || asset.textContent.isNullOrBlank()) continue
            urlRegex.findAll(asset.textContent.take(120_000)).forEach { match ->
                val host = match.groupValues[1].lowercase(Locale.US)
                if (host !in IGNORED_DOMAINS && found.size < 25) {
                    found += host
                }
            }
            if (found.size >= 25) break
        }
        return found.toList()
    }

    private fun isLauncherIconPath(lower: String): Boolean {
        if (!(lower.endsWith(".png") || lower.endsWith(".webp"))) return false
        return (lower.startsWith("res/mipmap") || lower.startsWith("res/drawable")) &&
            (lower.contains("ic_launcher") || lower.contains("app_icon"))
    }

    private fun scoreIconPath(lower: String): Int {
        val density = when {
            lower.contains("xxxhdpi") -> 60
            lower.contains("xxhdpi") -> 50
            lower.contains("xhdpi") -> 40
            lower.contains("hdpi") -> 30
            lower.contains("mdpi") -> 20
            else -> 10
        }
        val roundPenalty = if (lower.contains("foreground") || lower.contains("background")) -5 else 5
        return density + roundPenalty
    }

    private fun isExtractableWebAsset(lower: String): Boolean {
        if (!(lower.startsWith("assets/www/") || lower.startsWith("assets/public/") || lower.startsWith("assets/"))) {
            return false
        }
        if (lower.endsWith("classes.dex") || lower.endsWith(".so") || lower.endsWith(".bin") ||
            lower.endsWith("app_config.json")
        ) {
            return false
        }
        val ext = lower.substringAfterLast('.', "")
        return ext in TEXT_EXTENSIONS || ext in ASSET_MEDIA_EXTENSIONS
    }

    private fun normalizeExtractedAssets(candidates: List<Pair<String, ByteArray>>): List<ProjectAsset> {
        val hasWwwPrefix = candidates.any { it.first.startsWith("assets/www/", true) }
        val hasPublicPrefix = candidates.any { it.first.startsWith("assets/public/", true) }

        return candidates.mapNotNull { (path, bytes) ->
            val relPath = when {
                hasWwwPrefix && path.startsWith("assets/www/", true) -> path.substring("assets/www/".length)
                hasPublicPrefix && path.startsWith("assets/public/", true) -> path.substring("assets/public/".length)
                path.startsWith("assets/", true) -> path.substring("assets/".length)
                else -> path
            }.trimStart('/')
            if (relPath.isBlank()) return@mapNotNull null

            val ext = relPath.substringAfterLast('.', "").lowercase(Locale.US)
            val mime = mimeForExtension(ext)
            if (ext in TEXT_EXTENSIONS) {
                val text = bytes.toString(Charsets.UTF_8)
                ProjectAsset(
                    path = relPath,
                    mimeType = mime,
                    textContent = text,
                    sizeBytes = bytes.size,
                )
            } else {
                ProjectAsset(
                    path = relPath,
                    mimeType = mime,
                    base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    sizeBytes = bytes.size,
                )
            }
        }.distinctBy { it.path.lowercase(Locale.US) }
    }

    private fun findBundledEntryHtmlAsset(assets: List<ProjectAsset>): ProjectAsset? {
        return assets.firstOrNull {
            it.isText && !it.textContent.isNullOrBlank() &&
                (it.path.equals("index.html", true) || it.path.equals("home.html", true))
        } ?: assets.firstOrNull {
            it.isText && !it.textContent.isNullOrBlank() &&
                (it.path.endsWith(".html", true) || it.path.endsWith(".htm", true))
        }
    }

    private fun buildInspectionReportMarkdown(
        appName: String,
        packageName: String,
        versionName: String,
        versionCode: Int,
        minSdk: Int,
        targetSdk: Int,
        framework: String,
        importTier: AppImportTier,
        permissions: List<String>,
        activities: List<String>,
        certificateSummary: String,
        hasBundledWeb: Boolean,
        extractedCount: Int,
        screensCount: Int,
        xmlLayoutsCount: Int,
        stringsCount: Int,
        imagesCount: Int,
        svgCount: Int,
        fontsCount: Int,
        iconPath: String,
        totalEntries: Int,
        totalBytes: Int,
        twaStartUrl: String?,
        externalDomains: List<String>,
        isRtl: Boolean,
    ): String {
        val kb = (totalBytes / 1024).coerceAtLeast(1)
        return if (isRtl) {
            buildString {
                appendLine("# تقرير فحص APK: $appName")
                appendLine("- **المستوى النشط:** **${importTier.titleAr}**")
                appendLine("- **اسم الحزمة (Package):** `$packageName`")
                appendLine("- **الإصدار:** `$versionName` (Code: `$versionCode`)")
                appendLine("- **مستوى SDK:** Min `$minSdk` / Target `$targetSdk`")
                appendLine("- **إطار العمل المكتشف:** **$framework**")
                if (!twaStartUrl.isNullOrBlank()) {
                    appendLine("- **رابط TWA المكتشف:** `$twaStartUrl`")
                }
                appendLine("- **ملفات الأرشيف:** `$totalEntries` ملف ($kb KB)")
                appendLine("- **إحصائيات الموارد:** الشاشات `$screensCount` • تخطيطات XML `$xmlLayoutsCount` • النصوص `$stringsCount` • الصور `$imagesCount` • SVG `$svgCount` • الخطوط `$fontsCount`")
                appendLine("- **الأصول المستخرجة:** `$extractedCount` (${if (hasBundledWeb) "يحتوي على واجهة ويب HTML" else "موارد/واجهات مُعاد بناؤها"})")
                appendLine("- **الأيقونة:** `${iconPath.ifBlank { "غير متوفرة بصيغة PNG/WebP مباشرة" }}`")
                appendLine("- **الشهادة:** $certificateSummary")
                if (activities.isNotEmpty()) {
                    appendLine("- **الشاشات (Activities):** ${activities.take(8).joinToString(", ")}")
                }
                if (permissions.isNotEmpty()) {
                    appendLine("- **الأذونات (${permissions.size}):** ${permissions.take(12).joinToString(", ")}")
                }
                if (externalDomains.isNotEmpty()) {
                    appendLine("- **النطاقات الخارجية (${externalDomains.size}):** ${externalDomains.take(8).joinToString(", ")}")
                }
            }
        } else {
            buildString {
                appendLine("# APK Inspection Report: $appName")
                appendLine("- **Active Tier:** **${importTier.titleEn}**")
                appendLine("- **Package:** `$packageName`")
                appendLine("- **Version:** `$versionName` (Code: `$versionCode`)")
                appendLine("- **SDK Levels:** Min `$minSdk` / Target `$targetSdk`")
                appendLine("- **Detected Framework:** **$framework**")
                if (!twaStartUrl.isNullOrBlank()) {
                    appendLine("- **Detected TWA URL:** `$twaStartUrl`")
                }
                appendLine("- **Archive Size:** `$totalEntries` entries ($kb KB)")
                appendLine("- **Resource Metrics:** Screens `$screensCount` • XML Layouts `$xmlLayoutsCount` • Strings `$stringsCount` • Images `$imagesCount` • SVGs `$svgCount` • Fonts `$fontsCount`")
                appendLine("- **Extracted Assets:** `$extractedCount` (${if (hasBundledWeb) "Bundled HTML Web Assets Found" else "Native / Reconstructed Resources"})")
                appendLine("- **Icon:** `${iconPath.ifBlank { "Not found as plain PNG/WebP" }}`")
                appendLine("- **Certificate:** $certificateSummary")
                if (activities.isNotEmpty()) {
                    appendLine("- **Activities:** ${activities.take(8).joinToString(", ")}")
                }
                if (permissions.isNotEmpty()) {
                    appendLine("- **Permissions (${permissions.size}):** ${permissions.take(12).joinToString(", ")}")
                }
                if (externalDomains.isNotEmpty()) {
                    appendLine("- **External Domains (${externalDomains.size}):** ${externalDomains.take(8).joinToString(", ")}")
                }
            }
        }
    }

    private fun buildHtmlForMode(
        mode: ApkConversionMode,
        appName: String,
        packageName: String,
        versionName: String,
        versionCode: Int,
        framework: String,
        permissions: List<String>,
        activities: List<String>,
        iconBase64: String?,
        bundledEntryHtml: String?,
        extractedAssets: List<ProjectAsset>,
        twaStartUrl: String? = null,
        importTier: AppImportTier = AppImportTier.TIER_2_NATIVE_XML,
        isRtl: Boolean,
    ): String {
        if (mode == ApkConversionMode.DIRECT_WEB_EXTRACTION && !bundledEntryHtml.isNullOrBlank()) {
            return injectHybridBridgeShimIfNeeded(bundledEntryHtml)
        }
        val escapedName = HtmlToolkit.escapeHtml(appName)
        val escapedPkg = HtmlToolkit.escapeHtml(packageName)
        val dir = if (isRtl) "rtl" else "ltr"
        val lang = if (isRtl) "ar" else "en"
        val iconHtml = if (!iconBase64.isNullOrBlank()) {
            """<img src="data:image/png;base64,$iconBase64" alt="$escapedName" class="app-icon" />"""
        } else {
            """<div class="app-icon-fallback">${escapedName.take(2).uppercase(Locale.US)}</div>"""
        }

        val permBadges = if (permissions.isEmpty()) {
            """<span class="chip">${if (isRtl) "لا توجد أذونات خاصة" else "Minimal permissions"}</span>"""
        } else {
            permissions.take(12).joinToString("") { p ->
                """<span class="chip">${HtmlToolkit.escapeHtml(p)}</span>"""
            }
        }
        val screenAssets = extractedAssets.filter { it.path.startsWith("screens/") && it.path.endsWith(".html") }
        val screenItems = if (screenAssets.isNotEmpty()) {
            screenAssets.map { it.path.substringAfterLast('/').removeSuffix(".html") to it.path }
        } else if (activities.isEmpty()) {
            listOf(
                (if (isRtl) "الشاشة الرئيسية" else "Main Dashboard") to "",
                (if (isRtl) "المحتوى" else "Content View") to "",
                (if (isRtl) "الإعدادات" else "Preferences") to "",
            )
        } else {
            activities.take(8).map { it to "" }
        }
        val screensHtml = screenItems.mapIndexed { idx, (screen, href) ->
            val linkHtml = if (href.isNotBlank()) {
                """<p style="margin-top:8px;"><a href="$href" style="color:var(--accent);font-weight:700;text-decoration:none;">${if (isRtl) "فتح الشاشة ←" else "Open Screen →"}</a></p>"""
            } else ""
            """
            <article class="card">
              <div class="badge">0${idx + 1}</div>
              <h3>${HtmlToolkit.escapeHtml(screen)}</h3>
              <p>${if (isRtl) "واجهة مستخرجة/معاد بناؤها بتجاوب كامل للجوال والمتصفح." else "Clean responsive web view recreated from app structure."}</p>
              $linkHtml
            </article>
            """.trimIndent()
        }.joinToString("\n")

        val assetRows = extractedAssets.take(15).joinToString("") { a ->
            """<li><code>${HtmlToolkit.escapeHtml(a.path)}</code> <span>${(a.sizeBytes / 1024).coerceAtLeast(1)} KB</span></li>"""
        }

        val disclosureLine = if (isRtl) DISCLOSURE_NOTICE_AR else DISCLOSURE_NOTICE_EN
        val noticeText = when {
            !twaStartUrl.isNullOrBlank() ->
                if (isRtl) "${importTier.titleAr} • TWA: ${HtmlToolkit.escapeHtml(twaStartUrl)} — $disclosureLine"
                else "${importTier.titleEn} • TWA: ${HtmlToolkit.escapeHtml(twaStartUrl)} — $disclosureLine"
            else ->
                if (isRtl) "${importTier.titleAr} ($framework) — $disclosureLine"
                else "${importTier.titleEn} ($framework) — $disclosureLine"
        }

        val twaCtaHtml = if (!twaStartUrl.isNullOrBlank()) {
            val safeTwa = HtmlToolkit.escapeHtml(twaStartUrl)
            """<p style="margin-top:10px;"><a href="$safeTwa" style="display:inline-block;padding:8px 16px;border-radius:10px;background:#fff;color:#1D1B4B;font-weight:700;text-decoration:none;">${if (isRtl) "فتح الموقع الأصلي ↗" else "Open Linked Site ↗"}</a></p>"""
        } else ""

        val gradientBg = if (mode == ApkConversionMode.MODERN_REDESIGN) {
            "linear-gradient(135deg,#5B3DF5,#00C6FF)"
        } else {
            "linear-gradient(135deg,#1D1B4B,#312E81)"
        }

        return """
<!DOCTYPE html>
<html lang="$lang" dir="$dir">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <meta name="theme-color" content="#5B3DF5" />
  <title>$escapedName</title>
  <style>
    :root{--bg:#0B0A1A;--surface:#161433;--border:rgba(165,180,252,.22);--text:#F8FAFC;--muted:#CBD5E1;--accent:#00C6FF;--primary:#5B3DF5;--ok:#34E0A1;}
    *{box-sizing:border-box}
    body{margin:0;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:var(--bg);color:var(--text);padding-bottom:76px;line-height:1.6;}
    .banner{background:rgba(245,158,11,.15);border-bottom:1px solid rgba(245,158,11,.42);padding:10px 16px;font-size:12.5px;color:#FDE68A;text-align:center;}
    .hero{max-width:960px;margin:18px auto 0;padding:24px;border-radius:24px;background:$gradientBg;display:flex;gap:18px;align-items:center;flex-wrap:wrap;}
    .app-icon{width:76px;height:76px;border-radius:18px;object-fit:cover;background:#fff;box-shadow:0 10px 26px rgba(0,0,0,.35);}
    .app-icon-fallback{width:76px;height:76px;border-radius:18px;background:rgba(255,255,255,.16);display:flex;align-items:center;justify-content:center;font-size:24px;font-weight:800;}
    .container{max-width:960px;margin:16px auto;padding:0 16px;}
    .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;}
    .card{background:var(--surface);border:1px solid var(--border);border-radius:18px;padding:16px;}
    .badge{display:inline-block;padding:3px 10px;border-radius:999px;background:rgba(0,198,255,.15);color:var(--accent);font-size:11px;font-weight:700;margin-bottom:6px;}
    .chip{display:inline-block;margin:3px;padding:4px 10px;border-radius:999px;background:rgba(255,255,255,.07);border:1px solid var(--border);font-size:12px;}
    .tabs{position:fixed;bottom:0;left:0;right:0;background:rgba(15,23,42,.95);backdrop-filter:blur(12px);border-top:1px solid var(--border);display:flex;justify-content:space-around;padding:10px 8px;}
    .tab-btn{background:none;border:0;color:var(--muted);font-weight:700;font-size:13px;padding:8px 14px;border-radius:12px;cursor:pointer;}
    .tab-btn.active{background:rgba(91,61,245,.28);color:#fff;}
    .view{display:none;}.view.active{display:block;}
    ul.asset-list{list-style:none;padding:0;margin:0;display:flex;flex-direction:column;gap:8px;}
    ul.asset-list li{display:flex;justify-content:space-between;background:rgba(255,255,255,.04);padding:8px 12px;border-radius:10px;font-size:13px;}
  </style>
</head>
<body>
  <div class="banner">$noticeText</div>
  <div class="container">
    <header class="hero">
      $iconHtml
      <div style="flex:1;min-width:210px;">
        <h1 style="margin:0 0 4px;font-size:24px;">$escapedName</h1>
        <p style="margin:0;opacity:.9;font-size:13.5px;">$escapedPkg • v${HtmlToolkit.escapeHtml(versionName)} (#$versionCode) • ${HtmlToolkit.escapeHtml(framework)}</p>
        $twaCtaHtml
      </div>
    </header>

    <section id="view-home" class="view active" style="margin-top:16px;">
      <div class="grid">
        $screensHtml
      </div>
    </section>

    <section id="view-perms" class="view" style="margin-top:16px;">
      <div class="card">
        <h2 style="margin-top:0;">${if (isRtl) "الأذونات والقدرات المكتشفة" else "Inspected Permissions & Capabilities"}</h2>
        <div>$permBadges</div>
      </div>
    </section>

    <section id="view-assets" class="view" style="margin-top:16px;">
      <div class="card">
        <h2 style="margin-top:0;">${if (isRtl) "الأصول المستخرجة (${extractedAssets.size})" else "Extracted Assets (${extractedAssets.size})"}</h2>
        ${if (assetRows.isBlank()) "<p style='color:var(--muted)'>${if (isRtl) "تطبيق أصلي بدون مجلد أصول ويب قابل للاستخراج المباشر." else "Native APK without plain web asset bundle."}</p>" else "<ul class='asset-list'>$assetRows</ul>"}
      </div>
    </section>
  </div>

  <nav class="tabs">
    <button class="tab-btn active" onclick="showTab('view-home',this)">${if (isRtl) "الشاشات" else "Screens"}</button>
    <button class="tab-btn" onclick="showTab('view-perms',this)">${if (isRtl) "الأذونات" else "Permissions"}</button>
    <button class="tab-btn" onclick="showTab('view-assets',this)">${if (isRtl) "الأصول" else "Assets"}</button>
  </nav>
  <script>
    function showTab(id, btn){
      document.querySelectorAll('.view').forEach(function(v){v.classList.remove('active');});
      document.querySelectorAll('.tab-btn').forEach(function(b){b.classList.remove('active');});
      var el=document.getElementById(id); if(el)el.classList.add('active');
      if(btn)btn.classList.add('active');
    }
  </script>
</body>
</html>
        """.trimIndent()
    }

    private fun verifyZipMagicHeader(file: File, isRtl: Boolean) {
        val hdr = ByteArray(4)
        val n = FileInputStream(file).use { it.read(hdr) }
        if (n < 2 || hdr[0] != 0x50.toByte() || hdr[1] != 0x4B.toByte()) {
            throw ApkInspectException(
                ApkErrorKind.CORRUPT_ARCHIVE,
                if (isRtl) "الملف تالف أو ليس أرشيف APK/XAPK/ZIP صالحاً."
                else "Selected file is corrupted or not a valid APK/XAPK/ZIP archive.",
            )
        }
    }

    private fun readZipEntryBytes(zip: ZipFile, entry: ZipEntry, maxBytes: Int): ByteArray? {
        if (entry.size > maxBytes.toLong()) return null
        return zip.getInputStream(entry).use { input ->
            readLimitedStreamBytes(input, maxBytes)
        }
    }

    private fun drawableToPngBytes(drawable: Drawable): ByteArray? {
        val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap
        } else {
            val w = drawable.intrinsicWidth.coerceIn(96, 256)
            val h = drawable.intrinsicHeight.coerceIn(96, 256)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { canvasBmp ->
                val canvas = Canvas(canvasBmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
            }
        }
        val scaled = if (bmp.width > 256 || bmp.height > 256) {
            Bitmap.createScaledBitmap(bmp, 192, 192, true)
        } else {
            bmp
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
        return out.toByteArray()
    }

    private fun resolveUriDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "app.apk" } ?: "app.apk"
    }

    private fun readLimitedEntryBytes(zis: ZipInputStream, maxBytes: Int): ByteArray? =
        readLimitedStreamBytes(zis, maxBytes)

    private fun readLimitedStreamBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun mimeForExtension(ext: String): String = when (ext) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "json", "webmanifest" -> "application/json"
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
