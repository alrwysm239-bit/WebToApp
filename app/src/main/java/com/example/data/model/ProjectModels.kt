package com.example.data.model

import java.util.Locale

enum class AppLanguage(val code: String, val isRtl: Boolean, val displayLabel: String) {
    AR("ar", true, "العربية (RTL)"),
    EN("en", false, "English"),
    FR("fr", false, "Français"),
    ES("es", false, "Español"),
    TR("tr", false, "Türkçe"),
    UR("ur", true, "اردو (RTL)"),
    FA("fa", true, "فارسی (RTL)"),
    HI("hi", false, "हिन्दी"),
    ID("id", false, "Bahasa Indonesia"),
    RU("ru", false, "Русский"),
    DE("de", false, "Deutsch"),
    PT("pt", false, "Português"),
    ZH("zh", false, "中文");

    fun toJavaLocale(): Locale = when (this) {
        ID -> Locale("in")
        ZH -> Locale.SIMPLIFIED_CHINESE
        else -> Locale(code)
    }

    companion object {
        fun fromCodeOrNull(code: String?): AppLanguage? {
            val clean = code?.trim()?.lowercase(Locale.ROOT) ?: return null
            if (clean == "in") return ID
            return entries.firstOrNull { it.code == clean }
        }

        fun fromSystemLocale(): AppLanguage {
            val sysLang = Locale.getDefault().language.lowercase(Locale.ROOT)
            return fromCodeOrNull(sysLang) ?: EN
        }

        fun fromCode(code: String?): AppLanguage =
            fromCodeOrNull(code) ?: fromSystemLocale()
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    AMOLED("amoled"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class EditorTheme(val key: String, val label: String) {
    WEBFORGE_MIDNIGHT("midnight", "WebForge Midnight"),
    DRACULA_NEON("dracula", "Dracula Neon"),
    CYAN_MATRIX("matrix", "Cyan Matrix"),
    SOLAR_LIGHT("solar", "Solar Light");

    companion object {
        fun fromKey(key: String?): EditorTheme =
            entries.firstOrNull { it.key == key } ?: WEBFORGE_MIDNIGHT
    }
}

enum class DeviceFrame {
    PHONE,
    TABLET,
    PC,
}

enum class AppOrientation(val key: String, val manifestValue: String) {
    AUTO("auto", "unspecified"),
    PORTRAIT("portrait", "portrait"),
    LANDSCAPE("landscape", "landscape");

    companion object {
        fun fromKey(key: String?): AppOrientation =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class BackButtonBehavior(val key: String) {
    WEB_HISTORY("history"),
    CONFIRM_EXIT("confirm");

    companion object {
        fun fromKey(key: String?): BackButtonBehavior =
            entries.firstOrNull { it.key == key } ?: WEB_HISTORY
    }
}

enum class HostingProvider(val key: String, val title: String) {
    FREE_INSTANT("free_instant", "Free Instant (No Token)"),
    GITHUB_PAGES("github_pages", "GitHub Pages"),
    NETLIFY("netlify", "Netlify"),
    VERCEL("vercel", "Vercel"),
    CLOUDFLARE_PAGES("cloudflare_pages", "Cloudflare Pages"),
    FIREBASE_HOSTING("firebase_hosting", "Firebase Hosting");

    companion object {
        fun fromKey(key: String?): HostingProvider? =
            entries.firstOrNull { it.key == key }
    }
}

enum class ProjectSort(val key: String) {
    RECENT("recent"),
    NAME("name"),
    SIZE("size"),
    FAVORITES("favorites"),
}

data class ProjectAsset(
    val path: String,
    val mimeType: String,
    val textContent: String? = null,
    val base64Content: String? = null,
    val sizeBytes: Int = 0,
) {
    val isText: Boolean
        get() = textContent != null
}

enum class AppSourceMode(val key: String) {
    HTML("html"),
    URL("url");

    companion object {
        fun fromKey(key: String?): AppSourceMode =
            entries.firstOrNull { it.key == key } ?: HTML
    }
}

enum class ProjectType(val key: String) {
    WEBSITE("website"),
    APP("app");

    companion object {
        fun fromKey(key: String?): ProjectType =
            entries.firstOrNull { it.key == key } ?: WEBSITE
    }
}

data class BuildVersionRecord(
    val id: String,
    val timestamp: Long,
    val format: String,
    val versionName: String,
    val versionCode: Int,
    val sizeBytes: Int,
    val success: Boolean,
    val errorMessage: String? = null,
)

data class AppAdsConfig(
    val adsEnabled: Boolean = false,
    val admobEnabled: Boolean = true,
    val admobAppId: String = "",
    val admobBannerId: String = "",
    val admobInterstitialId: String = "",
    val admobRewardedId: String = "",
    val admobNativeId: String = "",
    val admobAppOpenId: String = "",
    val bannerEnabled: Boolean = true,
    val interstitialEnabled: Boolean = true,
    val rewardedEnabled: Boolean = false,
    val nativeEnabled: Boolean = false,
    val appOpenEnabled: Boolean = false,
    val useTestAds: Boolean = false,
    val interstitialCooldownSec: Int = 120,
    val webAdsEnabled: Boolean = false,
    val webAdProvider: String = "adsense",
    val customHtmlAdScript: String = "",
    val adPlacementBottomBanner: Boolean = true,
)

data class WebToAppExtrasConfig(
    val appLockEnabled: Boolean = false,
    val appLockPassword: String = "",
    val appLockTitle: String = "",
    val blockAdsTrackers: Boolean = false,
    val preventScreenshots: Boolean = false,
    val bottomNavBarEnabled: Boolean = false,
    val exitDialogEnabled: Boolean = false,
    val deepLinkScheme: String = "",
    val aboutAppText: String = "",
    val biometricLockEnabled: Boolean = false,
    val biometricTriggerMode: String = "launch", // "launch" | "pages"
    val biometricProtectedPages: List<String> = emptyList(),
    val biometricBackupPin: String = "",
    val biometricAllowDeviceCredential: Boolean = true,
    val localNotificationsEnabled: Boolean = false,
    val shareTargetEnabled: Boolean = false,
    val printPdfEnabled: Boolean = false,
    val webOfficePdfEnabled: Boolean = false,
    val pdfAllowConvert: Boolean = true,
    val pdfAllowView: Boolean = true,
    val pdfAllowZoomNav: Boolean = true,
    val pdfAllowShare: Boolean = true,
    val pdfAllowDownload: Boolean = true,
    val pdfNightModeDefault: Boolean = false,
    val pdfDefaultViewerMode: String = "weboffice", // "weboffice" | "internal" | "system"
    val offlinePageCacheEnabled: Boolean = false,
    val customOfflineHtml: String = "",
)

data class AiExtensionUiState(
    val aiIdentitySuggestion: AiIdentitySuggestion? = null,
    val isGeneratingIdentity: Boolean = false,
    val isGeneratingAiIcon: Boolean = false,
    val aiGeneratedIconPreviewBase64: String? = null,
    val aiIconOptions: List<String> = emptyList(),
    val selectedAiIconIndex: Int = 0,
    val aiIconAdaptivePreviewBytes: ByteArray? = null,
    val canUndoWebsiteCustomize: Boolean = false,
    val subdomainChecks: Map<String, SubdomainCheckResult> = emptyMap(),
    val isCheckingSubdomains: Boolean = false,
    val aiCodeReviewResult: AiCodeReviewResult? = null,
    val isRunningAiReview: Boolean = false,
    val generatedMarketingCopy: String? = null,
    val generatedLegalHtml: String? = null,
)

data class AppExportConfig(
    val appName: String = "My Web App",
    val packageName: String = "com.webforge.mywebapp",
    val versionName: String = "1.0.0",
    val versionCode: Int = 1,
    val sourceMode: AppSourceMode = AppSourceMode.HTML,
    val sourceUrl: String = "",
    val themeColorHex: String = "#5B3DF5",
    val statusBarColorHex: String = "#0C0A20",
    val navBarColorHex: String = "#0C0A20",
    val orientation: AppOrientation = AppOrientation.AUTO,
    val fullscreen: Boolean = false,
    val pullToRefresh: Boolean = true,
    val keepScreenOn: Boolean = false,
    val enableZoom: Boolean = false,
    val desktopMode: Boolean = false,
    val showProgressBar: Boolean = true,
    val showFloatingBar: Boolean = false,
    val openExternalLinksInBrowser: Boolean = false,
    val customUserAgent: String = "",
    val splashEnabled: Boolean = true,
    val splashDurationMs: Int = 1600,
    val splashTitle: String = "",
    val splashSubtitle: String = "",
    val splashBgColorHex: String = "#0C0A20",
    val backButtonBehavior: BackButtonBehavior = BackButtonBehavior.WEB_HISTORY,
    val permissions: Set<String> = setOf("INTERNET", "ACCESS_NETWORK_STATE"),
    val customIconBase64: String? = null,
    val seoDescription: String = "Built with WebForge Studio",
    val customDomain: String = "",
    val twaHost: String = "",
    val twaSha256: String = "",
    // Full Website & Identity Properties
    val siteSlug: String = "",
    val shareImageUrl: String = "",
    val siteLang: String = "",
    val siteDir: String = "",
    val faviconUrl: String = "",
    val projectType: ProjectType = ProjectType.WEBSITE,
    val buildHistory: List<BuildVersionRecord> = emptyList(),
    val ads: AppAdsConfig = AppAdsConfig(),
    val webToApp: WebToAppExtrasConfig = WebToAppExtrasConfig(),
) {
    val admobAppId: String get() = ads.admobAppId
    val appLockEnabled: Boolean get() = webToApp.appLockEnabled
    val appLockPassword: String get() = webToApp.appLockPassword
    val appLockTitle: String get() = webToApp.appLockTitle
    val adsEnabled: Boolean get() = ads.adsEnabled
    val admobEnabled: Boolean get() = ads.admobEnabled
    val admobBannerId: String get() = ads.admobBannerId
    val admobInterstitialId: String get() = ads.admobInterstitialId
    val admobRewardedId: String get() = ads.admobRewardedId
    val admobNativeId: String get() = ads.admobNativeId
    val admobAppOpenId: String get() = ads.admobAppOpenId
    val customHtmlAdScript: String get() = ads.customHtmlAdScript
    val adPlacementBottomBanner: Boolean get() = ads.adPlacementBottomBanner
    val blockAdsTrackers: Boolean get() = webToApp.blockAdsTrackers
    val preventScreenshots: Boolean get() = webToApp.preventScreenshots
    val bottomNavBarEnabled: Boolean get() = webToApp.bottomNavBarEnabled
    val exitDialogEnabled: Boolean get() = webToApp.exitDialogEnabled
    val deepLinkScheme: String get() = webToApp.deepLinkScheme
    val aboutAppText: String get() = webToApp.aboutAppText
    val biometricLockEnabled: Boolean get() = webToApp.biometricLockEnabled
    val biometricTriggerMode: String get() = webToApp.biometricTriggerMode
    val biometricProtectedPages: List<String> get() = webToApp.biometricProtectedPages
    val biometricBackupPin: String get() = webToApp.biometricBackupPin
    val biometricAllowDeviceCredential: Boolean get() = webToApp.biometricAllowDeviceCredential
    val localNotificationsEnabled: Boolean get() = webToApp.localNotificationsEnabled
    val shareTargetEnabled: Boolean get() = webToApp.shareTargetEnabled
    val printPdfEnabled: Boolean get() = webToApp.printPdfEnabled
    val webOfficePdfEnabled: Boolean get() = webToApp.webOfficePdfEnabled
    val pdfAllowConvert: Boolean get() = webToApp.pdfAllowConvert
    val pdfAllowView: Boolean get() = webToApp.pdfAllowView
    val pdfAllowZoomNav: Boolean get() = webToApp.pdfAllowZoomNav
    val pdfAllowShare: Boolean get() = webToApp.pdfAllowShare
    val pdfAllowDownload: Boolean get() = webToApp.pdfAllowDownload
    val pdfNightModeDefault: Boolean get() = webToApp.pdfNightModeDefault
    val pdfDefaultViewerMode: String get() = webToApp.pdfDefaultViewerMode
    val offlinePageCacheEnabled: Boolean get() = webToApp.offlinePageCacheEnabled
    val customOfflineHtml: String get() = webToApp.customOfflineHtml
}

data class ConsoleEntry(
    val level: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class RecentPdfItem(
    val uriString: String,
    val fileName: String,
    val sizeBytes: Int = 0,
    val lastOpenedAt: Long = System.currentTimeMillis(),
)

data class ProjectSummary(
    val id: Long,
    val name: String,
    val updatedAt: Long,
    val assetCount: Int,
    val htmlLength: Int,
    val publishedUrl: String?,
    val lastProvider: HostingProvider?,
    val isFavorite: Boolean = false,
    val htmlSizeBytes: Int = htmlLength,
    val thumbnailPath: String? = null,
    val createdAt: Long = updatedAt,
    val totalSizeBytes: Int = htmlSizeBytes,
    val pdfCount: Int = 0,
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val projectType: ProjectType = ProjectType.WEBSITE,
    val lastBuildStatus: String = "NONE",
    val lastBuildFormat: String = "",
    val lastBuildAt: Long = 0L,
)

fun formatByteSize(bytes: Int): String {
    val safe = bytes.coerceAtLeast(0)
    return when {
        safe < 1024 -> "$safe B"
        safe < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", safe / 1024f)
        else -> String.format(Locale.US, "%.1f MB", safe / (1024f * 1024f))
    }
}

fun formatFileCountLabel(count: Int, isRtl: Boolean): String {
    val safe = count.coerceAtLeast(0)
    if (!isRtl) {
        return if (safe == 1) "1 file" else "$safe files"
    }
    return when {
        safe == 1 -> "ملف واحد"
        safe == 2 -> "ملفان"
        safe in 3..10 -> "$safe ملفات"
        else -> "$safe ملف"
    }
}

fun formatRelativeDateLabel(timestampMs: Long, isRtl: Boolean, nowMs: Long = System.currentTimeMillis()): String {
    val diff = (nowMs - timestampMs).coerceAtLeast(0L)
    val minuteMs = 60_000L
    val hourMs = 3_600_000L
    val dayMs = 86_400_000L
    return when {
        diff < minuteMs -> if (isRtl) "الآن" else "Just now"
        diff < hourMs -> {
            val mins = (diff / minuteMs).toInt().coerceAtLeast(1)
            if (isRtl) {
                when {
                    mins == 1 -> "منذ دقيقة"
                    mins == 2 -> "منذ دقيقتين"
                    mins <= 10 -> "منذ $mins دقائق"
                    else -> "منذ $mins دقيقة"
                }
            } else {
                "${mins}m ago"
            }
        }
        diff < dayMs -> {
            val hrs = (diff / hourMs).toInt().coerceAtLeast(1)
            if (isRtl) {
                when {
                    hrs == 1 -> "منذ ساعة"
                    hrs == 2 -> "منذ ساعتين"
                    hrs <= 10 -> "منذ $hrs ساعات"
                    else -> "منذ $hrs ساعة"
                }
            } else {
                "${hrs}h ago"
            }
        }
        diff < 7L * dayMs -> {
            val days = (diff / dayMs).toInt().coerceAtLeast(1)
            if (isRtl) {
                when {
                    days == 1 -> "أمس"
                    days == 2 -> "منذ يومين"
                    else -> "منذ $days أيام"
                }
            } else {
                if (days == 1) "Yesterday" else "${days}d ago"
            }
        }
        else -> {
            val fmt = java.text.SimpleDateFormat("yyyy/MM/dd", Locale.US)
            fmt.format(java.util.Date(timestampMs))
        }
    }
}

enum class ExportKind {
    WEBSITE_ZIP,
    PWA_ZIP,
    SINGLE_HTML,
    DIRECT_APK,
    ANDROID_CAPACITOR_ZIP,
    IOS_IPA,
    IOS_WEBCLIP,
    IOS_XCODE_ZIP,
    ELECTRON_DESKTOP_ZIP,
}

data class PendingExportConfirmation(
    val kind: ExportKind,
    val saveViaSaf: Boolean,
    val projectName: String,
    val formatLabel: String,
    val entryHtmlSizeBytes: Int,
    val entryHtmlPreview80: String,
    val entryHtmlSha256: String,
    val isUrlMode: Boolean = false,
    val sourceUrl: String = "",
    val assetCount: Int = 1,
    val permissionsSummary: String = "",
)

data class ProjectSnapshot(
    val id: Long,
    val projectId: Long,
    val label: String,
    val createdAt: Long,
    val htmlSizeBytes: Int,
)

data class CodeIssue(
    val line: Int,
    val severity: String, // "ERROR" | "WARN"
    val messageAr: String,
    val messageEn: String,
    val fixType: String,
)

data class AuditFinding(
    val category: String, // Performance, SEO, Accessibility, Security, Links
    val passed: Boolean,
    val titleAr: String,
    val titleEn: String,
    val detailAr: String,
    val detailEn: String,
)

data class AuditReport(
    val overallScore: Int,
    val grade: String,
    val performanceScore: Int,
    val seoScore: Int,
    val accessibilityScore: Int,
    val securityScore: Int,
    val linksScore: Int,
    val findings: List<AuditFinding>,
)

data class TemplateItem(
    val id: String,
    val categoryAr: String,
    val categoryEn: String,
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val accentHex: Long,
    val html: String,
)

data class DiffLine(
    val type: DiffType,
    val text: String,
)

enum class DiffType {
    UNCHANGED,
    ADDED,
    REMOVED,
}

enum class AiChatMode {
    AUTO_SMART,
    FREE_GEMINI,
    VISION_FIX,
}

enum class AiIconStyle(val key: String, val labelAr: String, val labelEn: String) {
    GRADIENT("gradient", "تدرج لوني", "Gradient"),
    THREE_D("3d", "ثلاثي الأبعاد", "3D"),
    MINIMAL("minimal", "بسيط Minimal", "Minimal"),
    FLAT("flat", "مسطح Flat", "Flat"),
    NEON("neon", "نيون متوهج", "Neon"),
    GLASS("glass", "زجاجي Glass", "Glass"),
}

enum class AiResponseLength(val key: String, val maxTokens: Int, val labelAr: String, val labelEn: String) {
    SHORT("short", 1400, "مختصر", "Short"),
    MEDIUM("medium", 4096, "متوازن", "Medium"),
    DETAILED("detailed", 8192, "مفصّل", "Detailed");

    companion object {
        fun fromKey(key: String?): AiResponseLength =
            entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

data class AiAssistantSettings(
    val model: String = "gemini-3.7-flash",
    val temperature: Float = 0.7f,
    val responseLength: AiResponseLength = AiResponseLength.MEDIUM,
    val replyLanguage: String = "auto", // "auto" | "ar" | "en"
)

data class PendingVisionAttachment(
    val uriString: String,
    val base64: String,
    val mimeType: String,
)

data class AttachedDocumentPayload(
    val fileName: String,
    val mimeType: String,
    val textSnippet: String?,
    val imageBase64: String? = null,
    val imageMimeType: String? = null,
)

data class IdentityNameItem(
    val name: String,
    val tagline: String = "",
    val oneLineDesc: String = "",
    val isPinned: Boolean = false,
)

data class AiIdentitySuggestion(
    val items: List<IdentityNameItem>,
    val suggestedPackageName: String,
    val suggestedDomainSlug: String,
    val freeDomains: List<String>,
    val tagline: String,
    val themeColorHex: String,
) {
    val appNames: List<String>
        get() = items.map { it.name }

    companion object {
        fun fromNames(
            appNames: List<String>,
            suggestedPackageName: String,
            suggestedDomainSlug: String,
            freeDomains: List<String>,
            tagline: String,
            themeColorHex: String,
        ): AiIdentitySuggestion = AiIdentitySuggestion(
            items = appNames.map { IdentityNameItem(name = it, tagline = tagline, oneLineDesc = tagline) },
            suggestedPackageName = suggestedPackageName,
            suggestedDomainSlug = suggestedDomainSlug,
            freeDomains = freeDomains,
            tagline = tagline,
            themeColorHex = themeColorHex,
        )
    }
}

data class AiFilePatch(
    val path: String,
    val content: String,
)

data class AiChatConversation(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val messageCount: Int = 0,
)

data class AiChatMessage(
    val id: Long = 0L,
    val isUser: Boolean,
    val text: String,
    val proposedCode: String? = null,
    val isApplied: Boolean = false,
    val hasImageAttachment: Boolean = false,
    val attachedImagePreviewBase64: String? = null,
    val attachedFileName: String? = null,
    val filePatches: List<AiFilePatch> = emptyList(),
)

data class SubdomainCheckResult(
    val domain: String,
    val provider: HostingProvider,
    val isAvailable: Boolean?, // true = available, false = taken, null = needs token / unverified
    val statusMessage: String,
)

data class AiCodeReviewResult(
    val score: Int,
    val securitySummary: String,
    val performanceSummary: String,
    val seoSummary: String,
    val accessibilitySummary: String,
    val recommendations: List<String>,
    val proposedFixedHtml: String? = null,
)

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(
        val text: String,
        val proposedCode: String? = null,
        val filePatches: List<AiFilePatch> = emptyList(),
    ) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface DeployState {
    data object Idle : DeployState
    data class InProgress(val stepLabel: String) : DeployState
    data class Success(val url: String, val provider: HostingProvider) : DeployState
    data class Error(val message: String) : DeployState
}
