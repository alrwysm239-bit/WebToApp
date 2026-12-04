package com.example.domain.ads

enum class WebAdProvider(val key: String, val labelAr: String, val labelEn: String) {
    ADSENSE("adsense", "Google AdSense", "Google AdSense"),
    ADSTERRA("adsterra", "Adsterra", "Adsterra"),
    MONETAG("monetag", "Monetag", "Monetag"),
    CUSTOM("custom", "كود HTML/JS مخصص", "Custom HTML/JS");

    companion object {
        fun fromKey(key: String?): WebAdProvider =
            entries.firstOrNull { it.key == key } ?: ADSENSE
    }
}

data class GlobalMonetizationConfig(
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
    val useTestAds: Boolean = true,
    val interstitialCooldownSec: Int = 120,
    val interstitialActionThreshold: Int = 3,
    val webAdsEnabled: Boolean = false,
    val webAdProvider: WebAdProvider = WebAdProvider.ADSENSE,
    val webAdCode: String = "",
)

object GoogleTestAdIds {
    const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val BANNER = "ca-app-pub-3940256099942544/6300978111"
    const val INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val REWARDED = "ca-app-pub-3940256099942544/5224354917"
    const val NATIVE = "ca-app-pub-3940256099942544/2247696110"
    const val APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
}

enum class AdIdValidationStatus {
    EMPTY,
    VALID,
    WRONG_SEPARATOR_USE_TILDE,
    WRONG_SEPARATOR_USE_SLASH,
    INVALID_PREFIX,
    INVALID_LENGTH,
}

data class AdIdValidationResult(
    val status: AdIdValidationStatus,
    val isValid: Boolean,
    val messageAr: String,
    val messageEn: String,
)

object AdMobValidator {
    private val APP_ID_REGEX = Regex("""^ca-app-pub-\d{16}~\d{10}$""")
    private val UNIT_ID_REGEX = Regex("""^ca-app-pub-\d{16}/\d{10}$""")

    fun validateAppId(raw: String): AdIdValidationResult {
        val clean = raw.trim()
        if (clean.isEmpty()) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.EMPTY,
                isValid = false,
                messageAr = "فارغ — أدخل معرف التطبيق (ca-app-pub-16digits~10digits)",
                messageEn = "Empty — enter App ID (ca-app-pub-16digits~10digits)",
            )
        }
        if (APP_ID_REGEX.matches(clean)) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.VALID,
                isValid = true,
                messageAr = if (clean == GoogleTestAdIds.APP_ID) "صالح (معرف اختبار Google الرسمي)" else "صيغة معرف التطبيق صحيحة ✓",
                messageEn = if (clean == GoogleTestAdIds.APP_ID) "Valid (Google Official Test App ID)" else "Valid App ID format ✓",
            )
        }
        if (!clean.startsWith("ca-app-pub-")) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.INVALID_PREFIX,
                isValid = false,
                messageAr = "يجب أن يبدأ بـ ca-app-pub-",
                messageEn = "Must start with ca-app-pub-",
            )
        }
        if (clean.contains("/") && !clean.contains("~")) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.WRONG_SEPARATOR_USE_TILDE,
                isValid = false,
                messageAr = "معرف التطبيق يستخدم (~) وليس (/). مثلاً: ca-app-pub-...~...",
                messageEn = "App ID must use (~), not (/). Example: ca-app-pub-...~...",
            )
        }
        return AdIdValidationResult(
            status = AdIdValidationStatus.INVALID_LENGTH,
            isValid = false,
            messageAr = "الصيغة غير مكتملة — المتوقع 16 رقماً ثم ~ ثم 10 أرقام",
            messageEn = "Invalid length — expected 16 digits + ~ + 10 digits",
        )
    }

    fun validateUnitId(raw: String): AdIdValidationResult {
        val clean = raw.trim()
        if (clean.isEmpty()) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.EMPTY,
                isValid = false,
                messageAr = "فارغ — أدخل معرف الوحدة الإعلانية (ca-app-pub-16digits/10digits)",
                messageEn = "Empty — enter Ad Unit ID (ca-app-pub-16digits/10digits)",
            )
        }
        if (UNIT_ID_REGEX.matches(clean)) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.VALID,
                isValid = true,
                messageAr = if (isOfficialTestId(clean)) "صالح (وحدة اختبار Google الرسمية)" else "صيغة الوحدة الإعلانية صحيحة ✓",
                messageEn = if (isOfficialTestId(clean)) "Valid (Google Official Test Unit)" else "Valid Ad Unit ID format ✓",
            )
        }
        if (!clean.startsWith("ca-app-pub-")) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.INVALID_PREFIX,
                isValid = false,
                messageAr = "يجب أن يبدأ بـ ca-app-pub-",
                messageEn = "Must start with ca-app-pub-",
            )
        }
        if (clean.contains("~") && !clean.contains("/")) {
            return AdIdValidationResult(
                status = AdIdValidationStatus.WRONG_SEPARATOR_USE_SLASH,
                isValid = false,
                messageAr = "معرف الوحدة الإعلانية يستخدم (/) وليس (~). تأكد أنه ليس App ID",
                messageEn = "Ad Unit ID must use (/), not (~). Do not paste App ID here",
            )
        }
        return AdIdValidationResult(
            status = AdIdValidationStatus.INVALID_LENGTH,
            isValid = false,
            messageAr = "الصيغة غير مكتملة — المتوقع 16 رقماً ثم / ثم 10 أرقام",
            messageEn = "Invalid length — expected 16 digits + / + 10 digits",
        )
    }

    fun isOfficialTestId(id: String): Boolean = id.trim() in setOf(
        GoogleTestAdIds.APP_ID,
        GoogleTestAdIds.BANNER,
        GoogleTestAdIds.INTERSTITIAL,
        GoogleTestAdIds.REWARDED,
        GoogleTestAdIds.NATIVE,
        GoogleTestAdIds.APP_OPEN,
    )

    fun resolveEffectiveBannerId(cfg: GlobalMonetizationConfig): String? {
        if (!cfg.adsEnabled || !cfg.admobEnabled || !cfg.bannerEnabled) return null
        if (cfg.useTestAds) return GoogleTestAdIds.BANNER
        val clean = cfg.admobBannerId.trim()
        return clean.takeIf { validateUnitId(it).isValid }
    }

    fun resolveEffectiveInterstitialId(cfg: GlobalMonetizationConfig): String? {
        if (!cfg.adsEnabled || !cfg.admobEnabled || !cfg.interstitialEnabled) return null
        if (cfg.useTestAds) return GoogleTestAdIds.INTERSTITIAL
        val clean = cfg.admobInterstitialId.trim()
        return clean.takeIf { validateUnitId(it).isValid }
    }

    fun resolveEffectiveRewardedId(cfg: GlobalMonetizationConfig): String? {
        if (!cfg.adsEnabled || !cfg.admobEnabled || !cfg.rewardedEnabled) return null
        if (cfg.useTestAds) return GoogleTestAdIds.REWARDED
        val clean = cfg.admobRewardedId.trim()
        return clean.takeIf { validateUnitId(it).isValid }
    }

    fun resolveEffectiveNativeId(cfg: GlobalMonetizationConfig): String? {
        if (!cfg.adsEnabled || !cfg.admobEnabled || !cfg.nativeEnabled) return null
        if (cfg.useTestAds) return GoogleTestAdIds.NATIVE
        val clean = cfg.admobNativeId.trim()
        return clean.takeIf { validateUnitId(it).isValid }
    }

    fun resolveEffectiveAppOpenId(cfg: GlobalMonetizationConfig): String? {
        if (!cfg.adsEnabled || !cfg.admobEnabled || !cfg.appOpenEnabled) return null
        if (cfg.useTestAds) return GoogleTestAdIds.APP_OPEN
        val clean = cfg.admobAppOpenId.trim()
        return clean.takeIf { validateUnitId(it).isValid }
    }
}

enum class AdDiagnosticLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR,
}

data class AdDiagnosticEntry(
    val timestampMs: Long = System.currentTimeMillis(),
    val network: String,
    val placement: String,
    val level: AdDiagnosticLevel,
    val code: Int? = null,
    val message: String,
)

object WebAdHtmlInjector {
    private const val MARKER_START = "<!-- WEBFORGE_WEB_AD_START -->"
    private const val MARKER_END = "<!-- WEBFORGE_WEB_AD_END -->"

    fun sampleSnippet(provider: WebAdProvider): String = when (provider) {
        WebAdProvider.ADSENSE -> """
            <script async src="https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client=ca-pub-XXXXXXXXXXXXXXXX" crossorigin="anonymous"></script>
            <ins class="adsbygoogle" style="display:block" data-ad-client="ca-pub-XXXXXXXXXXXXXXXX" data-ad-slot="1234567890" data-ad-format="auto" data-full-width-responsive="true"></ins>
            <script>(adsbygoogle = window.adsbygoogle || []).push({});</script>
        """.trimIndent()
        WebAdProvider.ADSTERRA -> """
            <script type="text/javascript">
            atOptions = { 'key': 'YOUR_ADSTERRA_KEY', 'format': 'iframe', 'height': 50, 'width': 320, 'params': {} };
            </script>
            <script type="text/javascript" src="https://www.topcreativeformat.com/YOUR_ADSTERRA_KEY/invoke.js"></script>
        """.trimIndent()
        WebAdProvider.MONETAG -> """
            <script>(function(d,z,s){s.src='https://'+d+'/400/'+z;try{(document.body||document.documentElement).appendChild(s)}catch(e){}})('alwingulla.com',1234567,document.createElement('script'))</script>
        """.trimIndent()
        WebAdProvider.CUSTOM -> """
            <div id="custom-ad-banner" style="text-align:center;padding:8px;">
              <!-- Insert your HTML/JS Ad Tag -->
            </div>
        """.trimIndent()
    }

    fun isValidWebAdCode(code: String): Boolean {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return false
        return trimmed.contains("<script", ignoreCase = true) ||
            trimmed.contains("<ins", ignoreCase = true) ||
            trimmed.contains("<iframe", ignoreCase = true) ||
            trimmed.contains("<div", ignoreCase = true)
    }

    fun wrapAdContainerHtml(provider: WebAdProvider, code: String): String {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return ""
        return """
            $MARKER_START
            <div data-wf-web-ad="${provider.key}" style="margin:14px auto;padding:8px;max-width:728px;text-align:center;border-radius:12px;">
            $trimmed
            </div>
            $MARKER_END
        """.trimIndent()
    }

    fun injectIntoHtml(html: String, provider: WebAdProvider, code: String): String {
        val stripped = removeInjectedWebAd(html)
        val snippet = wrapAdContainerHtml(provider, code)
        if (snippet.isBlank()) return stripped
        val bodyCloseIdx = stripped.lastIndexOf("</body>", ignoreCase = true)
        return if (bodyCloseIdx >= 0) {
            stripped.substring(0, bodyCloseIdx) + "\n$snippet\n" + stripped.substring(bodyCloseIdx)
        } else {
            stripped + "\n$snippet"
        }
    }

    fun removeInjectedWebAd(html: String): String {
        val regex = Regex("""\s*<!--\s*WEBFORGE_WEB_AD_START\s*-->[\s\S]*?<!--\s*WEBFORGE_WEB_AD_END\s*-->""", RegexOption.IGNORE_CASE)
        return html.replace(regex, "")
    }
}
