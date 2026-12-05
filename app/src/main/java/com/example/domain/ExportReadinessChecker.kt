package com.example.domain

import com.example.data.model.AppExportConfig
import com.example.data.model.AppSourceMode
import com.example.data.model.ProjectAsset
import com.example.domain.apk.CustomKeystoreManager

enum class ReadinessStatus {
    PASS,
    WARN,
    FAIL,
}

enum class ReadinessFixType {
    FIX_APP_NAME,
    FIX_PACKAGE_NAME,
    OPEN_ICON_PICKER,
    FIX_VERSION,
    FIX_VIEWPORT_SEO,
    FIX_HTTPS,
    FIX_OFFLINE_CDN,
    NONE,
}

data class ReadinessItem(
    val id: String,
    val status: ReadinessStatus,
    val titleAr: String,
    val titleEn: String,
    val detailAr: String,
    val detailEn: String,
    val fixType: ReadinessFixType = ReadinessFixType.NONE,
)

data class ExportReadinessReport(
    val items: List<ReadinessItem>,
    val passCount: Int,
    val warnCount: Int,
    val failCount: Int,
    val bundleBytes: Int,
    val assetCount: Int,
    val isReadyForStore: Boolean,
)

object ExportReadinessChecker {

    private val placeholderNames = setOf(
        "",
        "مشروع جديد",
        "موقعي الجديد",
        "موقعي التفاعلي",
        "new project",
        "my interactive site",
        "my web app",
        "webforge",
        "webforge app",
    )

    fun evaluate(
        projectName: String,
        html: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
        keystoreInfo: CustomKeystoreManager.SavedKeystoreInfo,
    ): ExportReadinessReport {
        val items = mutableListOf<ReadinessItem>()
        val isUrlMode = config.sourceMode == AppSourceMode.URL

        // 1. App Name
        val effectiveName = config.appName.ifBlank { projectName }.trim()
        val hasGoodName = effectiveName.isNotBlank() && effectiveName.lowercase() !in placeholderNames
        items += ReadinessItem(
            id = "app_name",
            status = if (effectiveName.isBlank()) ReadinessStatus.FAIL else if (!hasGoodName) ReadinessStatus.WARN else ReadinessStatus.PASS,
            titleAr = "اسم التطبيق / الموقع",
            titleEn = "App & Website Name",
            detailAr = if (hasGoodName) effectiveName else "يُفضّل اختيار اسم مميز بدل الاسم الافتراضي",
            detailEn = if (hasGoodName) effectiveName else "Set a unique name instead of the starter placeholder",
            fixType = if (hasGoodName) ReadinessFixType.NONE else ReadinessFixType.FIX_APP_NAME,
        )

        // 2. Package Name
        val pkgErr = HtmlToolkit.validatePackageName(config.packageName, isRtl = false)
        items += ReadinessItem(
            id = "package_name",
            status = if (pkgErr == null) ReadinessStatus.PASS else ReadinessStatus.FAIL,
            titleAr = "معرّف الحزمة (Package ID)",
            titleEn = "Android Package ID",
            detailAr = if (pkgErr == null) config.packageName else "صيغة Package غير صالحة (${config.packageName})",
            detailEn = if (pkgErr == null) config.packageName else pkgErr,
            fixType = if (pkgErr == null) ReadinessFixType.NONE else ReadinessFixType.FIX_PACKAGE_NAME,
        )

        // 3. App Icon
        val hasCustomIcon = !config.customIconBase64.isNullOrBlank()
        items += ReadinessItem(
            id = "app_icon",
            status = if (hasCustomIcon) ReadinessStatus.PASS else ReadinessStatus.WARN,
            titleAr = "أيقونة التطبيق المخصصة",
            titleEn = "Custom App Icon",
            detailAr = if (hasCustomIcon) "أيقونة مخصصة جاهزة بجميع المقاسات" else "تُستخدم أيقونة WebForge الافتراضية حالياً",
            detailEn = if (hasCustomIcon) "Custom adaptive/launcher icon set" else "Using default WebForge icon; set a custom icon",
            fixType = if (hasCustomIcon) ReadinessFixType.NONE else ReadinessFixType.OPEN_ICON_PICKER,
        )

        // 4. Version Code & Name
        val validVersion = config.versionCode >= 1 && config.versionName.isNotBlank()
        items += ReadinessItem(
            id = "version",
            status = if (validVersion) ReadinessStatus.PASS else ReadinessStatus.FAIL,
            titleAr = "إصدار التطبيق (${config.versionName} • ${config.versionCode})",
            titleEn = "Version (${config.versionName} • ${config.versionCode})",
            detailAr = if (validVersion) "جاهز للتثبيت والتحديث" else "تأكد من رقم الإصدار Version Code >= 1",
            detailEn = if (validVersion) "Valid versionName & versionCode" else "Version code must be >= 1 with valid versionName",
            fixType = if (validVersion) ReadinessFixType.NONE else ReadinessFixType.FIX_VERSION,
        )

        // 5. Signing Certificate
        items += ReadinessItem(
            id = "signing",
            status = if (keystoreInfo.useCustomSigning && keystoreInfo.hasCustomKeystore) ReadinessStatus.PASS else ReadinessStatus.WARN,
            titleAr = "شهادة التوقيع الرقمي (APK)",
            titleEn = "APK Signing Certificate",
            detailAr = if (keystoreInfo.useCustomSigning && keystoreInfo.hasCustomKeystore) {
                "مفتاحك الخاص: ${keystoreInfo.alias} (${keystoreInfo.sha1.take(17)}…)"
            } else {
                "توقيع مدمج تلقائي — يمكنك إضافة ملف .jks خاص من إعدادات APK"
            },
            detailEn = if (keystoreInfo.useCustomSigning && keystoreInfo.hasCustomKeystore) {
                "Custom .jks active (${keystoreInfo.alias})"
            } else {
                "Built-in signer active — import/create .jks in APK Studio for Play Store updates"
            },
            fixType = ReadinessFixType.NONE,
        )

        // 6. Content / Viewport / HTTPS / Bundle Size
        val totalBytes = html.toByteArray(Charsets.UTF_8).size + assets.sumOf { it.sizeBytes }
        if (isUrlMode) {
            val urlOk = config.sourceUrl.trim().isNotBlank()
            items += ReadinessItem(
                id = "source_url",
                status = if (urlOk) ReadinessStatus.PASS else ReadinessStatus.FAIL,
                titleAr = "رابط الموقع المصدر",
                titleEn = "Target Website URL",
                detailAr = if (urlOk) config.sourceUrl.trim() else "أدخل رابط الموقع في إعدادات APK",
                detailEn = if (urlOk) config.sourceUrl.trim() else "Enter a valid website URL in APK settings",
                fixType = ReadinessFixType.NONE,
            )
        } else {
            val htmlNotEmpty = html.isNotBlank()
            val hasViewport = html.contains("viewport", ignoreCase = true)
            val hasTitle = html.contains("<title", ignoreCase = true)
            items += ReadinessItem(
                id = "seo_viewport",
                status = if (!htmlNotEmpty) ReadinessStatus.FAIL else if (hasViewport && hasTitle) ReadinessStatus.PASS else ReadinessStatus.WARN,
                titleAr = "التجاوب والسيو (Viewport & Title)",
                titleEn = "Mobile Viewport & SEO Meta",
                detailAr = if (!htmlNotEmpty) "ملف HTML فارغ!" else if (hasViewport && hasTitle) "وسوم العرض والعنوان مكتملة" else "ينقص وسم viewport أو <title>",
                detailEn = if (!htmlNotEmpty) "HTML code is empty!" else if (hasViewport && hasTitle) "Responsive viewport & title present" else "Missing viewport or <title> meta tags",
                fixType = if (!htmlNotEmpty || (hasViewport && hasTitle)) ReadinessFixType.NONE else ReadinessFixType.FIX_VIEWPORT_SEO,
            )

            val hasMixedHttp = Regex("""(?:src|href)\s*=\s*["']http://""", RegexOption.IGNORE_CASE).containsMatchIn(html)
            items += ReadinessItem(
                id = "mixed_http",
                status = if (hasMixedHttp) ReadinessStatus.WARN else ReadinessStatus.PASS,
                titleAr = "أمان الروابط (HTTPS)",
                titleEn = "HTTPS Mixed-Content Safety",
                detailAr = if (hasMixedHttp) "توجد روابط http:// قد تُحظر داخل التطبيق" else "لا توجد روابط http:// غير آمنة",
                detailEn = if (hasMixedHttp) "Found insecure http:// references" else "All embedded URLs are HTTPS or local",
                fixType = if (hasMixedHttp) ReadinessFixType.FIX_HTTPS else ReadinessFixType.NONE,
            )

            val hasExternalCdn = Regex("""https?://(?:cdn\.|unpkg\.com|cdnjs\.|fonts\.googleapis\.com)""", RegexOption.IGNORE_CASE).containsMatchIn(html)
            items += ReadinessItem(
                id = "bundle_weight",
                status = when {
                    !htmlNotEmpty -> ReadinessStatus.FAIL
                    totalBytes > 8 * 1024 * 1024 || hasExternalCdn -> ReadinessStatus.WARN
                    else -> ReadinessStatus.PASS
                },
                titleAr = "حجم الحزمة والعمل أوفلاين (${(totalBytes / 1024).coerceAtLeast(1)} KB)",
                titleEn = "Bundle Size & Offline (${(totalBytes / 1024).coerceAtLeast(1)} KB)",
                detailAr = when {
                    hasExternalCdn -> "يستخدم روابط CDN خارجية قد تحتاج إنترنت عند الفتح الأول"
                    totalBytes > 8 * 1024 * 1024 -> "حجم كبير — يُنصح بضغط الصور إلى WebP"
                    else -> "حجم خفيف وسريع التثبيت (${assets.size + 1} ملفات)"
                },
                detailEn = when {
                    hasExternalCdn -> "External CDN scripts detected (needs internet on first load)"
                    totalBytes > 8 * 1024 * 1024 -> "Large payload — consider compressing images to WebP"
                    else -> "Lightweight bundle (${assets.size + 1} files)"
                },
                fixType = if (hasExternalCdn) ReadinessFixType.FIX_OFFLINE_CDN else ReadinessFixType.NONE,
            )
        }

        val passCount = items.count { it.status == ReadinessStatus.PASS }
        val warnCount = items.count { it.status == ReadinessStatus.WARN }
        val failCount = items.count { it.status == ReadinessStatus.FAIL }
        return ExportReadinessReport(
            items = items,
            passCount = passCount,
            warnCount = warnCount,
            failCount = failCount,
            bundleBytes = totalBytes,
            assetCount = assets.size + 1,
            isReadyForStore = failCount == 0,
        )
    }
}
