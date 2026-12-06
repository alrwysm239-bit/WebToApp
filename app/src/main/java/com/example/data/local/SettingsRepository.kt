package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiAssistantSettings
import com.example.data.model.AiResponseLength
import com.example.data.model.AppLanguage
import com.example.data.model.EditorTheme
import com.example.data.model.HostingProvider
import com.example.data.model.RecentPdfItem
import com.example.data.model.ThemeMode
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.WebAdProvider
import com.example.domain.security.PinSecurityHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.webForgeDataStore by preferencesDataStore(name = "webforge_settings")

data class SavedTokens(
    val githubToken: String = "",
    val githubOwner: String = "",
    val netlifyToken: String = "",
    val vercelToken: String = "",
    val cloudflareToken: String = "",
    val cloudflareAccountId: String = "",
    val firebaseToken: String = "",
    val firebaseSiteId: String = "",
)

data class UserSettings(
    val language: AppLanguage = AppLanguage.fromSystemLocale(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPresetIndex: Int = 0,
    val customAccentArgb: Long? = null,
    val useDynamicColor: Boolean = false,
    val appFontScale: Float = 1.0f,
    val autoSave: Boolean = true,
    val offlineMode: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val editorFontSize: Int = 13,
    val editorTheme: EditorTheme = EditorTheme.WEBFORGE_MIDNIGHT,
    val lastProjectId: Long = 0L,
    val savedTokens: SavedTokens = SavedTokens(),
    val aiAssistantSettings: AiAssistantSettings = AiAssistantSettings(),
    val defaultPdfViewerPackage: String? = null,
    val pdfLastPages: Map<String, Int> = emptyMap(),
    val recentPdfs: List<RecentPdfItem> = emptyList(),
    val biometricLockEnabled: Boolean = false,
    val lockOnBackground: Boolean = true,
    val inactivityLockMinutes: Int = 5,
    val allowDeviceCredentialFallback: Boolean = true,
    val backupPinHash: String? = null,
    val backupPinSalt: String? = null,
    val monetization: GlobalMonetizationConfig = GlobalMonetizationConfig(),
    val defaultPackagePrefix: String = "com.webforge",
    val defaultSiteDir: String = "",
    val enabledPlugins: Set<String> = emptySet(),
) {
    val hasBackupPin: Boolean
        get() = !backupPinHash.isNullOrBlank() && !backupPinSalt.isNullOrBlank()
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET_INDEX = intPreferencesKey("accent_preset_index")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val APP_FONT_SCALE = floatPreferencesKey("app_font_scale")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val EDITOR_THEME = stringPreferencesKey("editor_theme")
        val LAST_PROJECT_ID = longPreferencesKey("last_project_id")

        val GITHUB_TOKEN = stringPreferencesKey("tok_github")
        val GITHUB_OWNER = stringPreferencesKey("tok_github_owner")
        val NETLIFY_TOKEN = stringPreferencesKey("tok_netlify")
        val VERCEL_TOKEN = stringPreferencesKey("tok_vercel")
        val CLOUDFLARE_TOKEN = stringPreferencesKey("tok_cf")
        val CLOUDFLARE_ACCOUNT = stringPreferencesKey("tok_cf_acct")
        val FIREBASE_TOKEN = stringPreferencesKey("tok_fb")
        val FIREBASE_SITE = stringPreferencesKey("tok_fb_site")

        val AI_ASSIST_MODEL = stringPreferencesKey("ai_assist_model")
        val AI_ASSIST_TEMPERATURE = floatPreferencesKey("ai_assist_temperature")
        val AI_ASSIST_LENGTH = stringPreferencesKey("ai_assist_length")
        val AI_ASSIST_LANGUAGE = stringPreferencesKey("ai_assist_language")
        val DEFAULT_PDF_VIEWER_PKG = stringPreferencesKey("default_pdf_viewer_pkg")
        val PDF_LAST_PAGES_JSON = stringPreferencesKey("pdf_last_pages_json")
        val RECENT_PDFS_JSON = stringPreferencesKey("recent_pdfs_json")

        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val LOCK_ON_BACKGROUND = booleanPreferencesKey("lock_on_background")
        val INACTIVITY_LOCK_MINUTES = intPreferencesKey("inactivity_lock_minutes")
        val ALLOW_DEVICE_CREDENTIAL_FALLBACK = booleanPreferencesKey("allow_device_credential_fallback")
        val BACKUP_PIN_HASH = stringPreferencesKey("backup_pin_hash")
        val BACKUP_PIN_SALT = stringPreferencesKey("backup_pin_salt")

        val MONETIZATION_JSON = stringPreferencesKey("monetization_config_json")
        val DEFAULT_PACKAGE_PREFIX = stringPreferencesKey("default_package_prefix")
        val DEFAULT_SITE_DIR = stringPreferencesKey("default_site_dir")
        val ENABLED_PLUGINS_JSON = stringPreferencesKey("enabled_plugins_json")
    }

    suspend fun loadSettings(): UserSettings = settingsFlow.first()

    val settingsFlow: Flow<UserSettings> = context.webForgeDataStore.data
        .catch { err ->
            if (err is CancellationException) throw err
            emit(emptyPreferences())
        }
        .map { prefs ->
            runCatching {
                UserSettings(
                    language = AppLanguage.fromCodeOrNull(prefs[Keys.LANGUAGE]) ?: AppLanguage.fromSystemLocale(),
                    themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                    accentPresetIndex = (prefs[Keys.ACCENT_PRESET_INDEX] ?: 0).coerceIn(0, 7),
                    customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB],
                    useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                    appFontScale = (prefs[Keys.APP_FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 2.0f),
                    autoSave = prefs[Keys.AUTO_SAVE] ?: true,
                    offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
                    hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
                    editorFontSize = (prefs[Keys.EDITOR_FONT_SIZE] ?: 13).coerceIn(10, 20),
                    editorTheme = EditorTheme.fromKey(prefs[Keys.EDITOR_THEME]),
                    lastProjectId = prefs[Keys.LAST_PROJECT_ID] ?: 0L,
                    savedTokens = SavedTokens(
                        githubToken = prefs[Keys.GITHUB_TOKEN] ?: "",
                        githubOwner = prefs[Keys.GITHUB_OWNER] ?: "",
                        netlifyToken = prefs[Keys.NETLIFY_TOKEN] ?: "",
                        vercelToken = prefs[Keys.VERCEL_TOKEN] ?: "",
                        cloudflareToken = prefs[Keys.CLOUDFLARE_TOKEN] ?: "",
                        cloudflareAccountId = prefs[Keys.CLOUDFLARE_ACCOUNT] ?: "",
                        firebaseToken = prefs[Keys.FIREBASE_TOKEN] ?: "",
                        firebaseSiteId = prefs[Keys.FIREBASE_SITE] ?: "",
                    ),
                    aiAssistantSettings = AiAssistantSettings(
                        model = prefs[Keys.AI_ASSIST_MODEL] ?: "gemini-3.7-flash",
                        temperature = (prefs[Keys.AI_ASSIST_TEMPERATURE] ?: 0.7f).coerceIn(0f, 1.5f),
                        responseLength = AiResponseLength.fromKey(prefs[Keys.AI_ASSIST_LENGTH]),
                        replyLanguage = prefs[Keys.AI_ASSIST_LANGUAGE] ?: "auto",
                    ),
                    defaultPdfViewerPackage = prefs[Keys.DEFAULT_PDF_VIEWER_PKG]?.takeIf { it.isNotBlank() },
                    pdfLastPages = decodePdfLastPages(prefs[Keys.PDF_LAST_PAGES_JSON]),
                    recentPdfs = decodeRecentPdfs(prefs[Keys.RECENT_PDFS_JSON]),
                    biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
                    lockOnBackground = prefs[Keys.LOCK_ON_BACKGROUND] ?: true,
                    inactivityLockMinutes = (prefs[Keys.INACTIVITY_LOCK_MINUTES] ?: 5).let {
                        if (it in setOf(0, 1, 5, 15)) it else 5
                    },
                    allowDeviceCredentialFallback = prefs[Keys.ALLOW_DEVICE_CREDENTIAL_FALLBACK] ?: true,
                    backupPinHash = prefs[Keys.BACKUP_PIN_HASH]?.takeIf { it.isNotBlank() },
                    backupPinSalt = prefs[Keys.BACKUP_PIN_SALT]?.takeIf { it.isNotBlank() },
                    monetization = decodeMonetization(prefs[Keys.MONETIZATION_JSON]),
                    defaultPackagePrefix = prefs[Keys.DEFAULT_PACKAGE_PREFIX]?.ifBlank { "com.webforge" } ?: "com.webforge",
                    defaultSiteDir = prefs[Keys.DEFAULT_SITE_DIR] ?: "",
                    enabledPlugins = decodeStringSet(prefs[Keys.ENABLED_PLUGINS_JSON]),
                )
            }.getOrDefault(UserSettings())
        }

    private suspend inline fun safeEdit(crossinline block: (MutablePreferences) -> Unit) {
        try {
            context.webForgeDataStore.edit { block(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Keep app functional even if DataStore disk write temporarily fails
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        safeEdit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        safeEdit { it[Keys.THEME_MODE] = themeMode.key }
    }

    suspend fun setAccentPresetIndex(index: Int) {
        safeEdit { prefs ->
            prefs[Keys.ACCENT_PRESET_INDEX] = index.coerceIn(0, 7)
            prefs.remove(Keys.CUSTOM_ACCENT_ARGB)
        }
    }

    suspend fun setCustomAccentArgb(argb: Long?) {
        safeEdit { prefs ->
            if (argb == null) {
                prefs.remove(Keys.CUSTOM_ACCENT_ARGB)
            } else {
                prefs[Keys.CUSTOM_ACCENT_ARGB] = argb
            }
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        safeEdit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAppFontScale(scale: Float) {
        safeEdit { it[Keys.APP_FONT_SCALE] = scale.coerceIn(0.85f, 2.0f) }
    }

    suspend fun setAutoSave(enabled: Boolean) {
        safeEdit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        safeEdit { it[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        safeEdit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setEditorFontSize(size: Int) {
        safeEdit { it[Keys.EDITOR_FONT_SIZE] = size.coerceIn(10, 20) }
    }

    suspend fun setEditorTheme(theme: EditorTheme) {
        safeEdit { it[Keys.EDITOR_THEME] = theme.key }
    }

    suspend fun setLastProjectId(projectId: Long) {
        safeEdit { it[Keys.LAST_PROJECT_ID] = projectId }
    }

    suspend fun setAiAssistantSettings(settings: AiAssistantSettings) {
        safeEdit { prefs ->
            prefs[Keys.AI_ASSIST_MODEL] = settings.model.ifBlank { "gemini-3.7-flash" }
            prefs[Keys.AI_ASSIST_TEMPERATURE] = settings.temperature.coerceIn(0f, 1.5f)
            prefs[Keys.AI_ASSIST_LENGTH] = settings.responseLength.key
            prefs[Keys.AI_ASSIST_LANGUAGE] = settings.replyLanguage.ifBlank { "auto" }
        }
    }

    suspend fun saveProviderCredentials(
        provider: HostingProvider,
        token: String,
        primaryParam: String,
    ) {
        safeEdit { prefs ->
            when (provider) {
                HostingProvider.FREE_INSTANT -> Unit
                HostingProvider.GITHUB_PAGES -> {
                    prefs[Keys.GITHUB_TOKEN] = token
                    if (primaryParam.isNotBlank()) prefs[Keys.GITHUB_OWNER] = primaryParam
                }
                HostingProvider.NETLIFY -> prefs[Keys.NETLIFY_TOKEN] = token
                HostingProvider.VERCEL -> prefs[Keys.VERCEL_TOKEN] = token
                HostingProvider.CLOUDFLARE_PAGES -> {
                    prefs[Keys.CLOUDFLARE_TOKEN] = token
                    if (primaryParam.isNotBlank()) prefs[Keys.CLOUDFLARE_ACCOUNT] = primaryParam
                }
                HostingProvider.FIREBASE_HOSTING -> {
                    prefs[Keys.FIREBASE_TOKEN] = token
                    if (primaryParam.isNotBlank()) prefs[Keys.FIREBASE_SITE] = primaryParam
                }
            }
        }
    }

    suspend fun clearSavedTokens() {
        safeEdit { prefs ->
            prefs.remove(Keys.GITHUB_TOKEN)
            prefs.remove(Keys.GITHUB_OWNER)
            prefs.remove(Keys.NETLIFY_TOKEN)
            prefs.remove(Keys.VERCEL_TOKEN)
            prefs.remove(Keys.CLOUDFLARE_TOKEN)
            prefs.remove(Keys.CLOUDFLARE_ACCOUNT)
            prefs.remove(Keys.FIREBASE_TOKEN)
            prefs.remove(Keys.FIREBASE_SITE)
        }
    }

    suspend fun setDefaultPdfViewerPackage(packageName: String?) {
        safeEdit { prefs ->
            val clean = packageName?.trim().orEmpty()
            if (clean.isEmpty()) {
                prefs.remove(Keys.DEFAULT_PDF_VIEWER_PKG)
            } else {
                prefs[Keys.DEFAULT_PDF_VIEWER_PKG] = clean
            }
        }
    }

    suspend fun setPdfLastPage(pdfKey: String, pageIndex: Int) {
        if (pdfKey.isBlank()) return
        safeEdit { prefs ->
            val map = decodePdfLastPages(prefs[Keys.PDF_LAST_PAGES_JSON]).toMutableMap()
            map[pdfKey] = pageIndex.coerceAtLeast(0)
            // Keep at most 80 recent PDF bookmarks
            val trimmed = if (map.size > 80) {
                map.entries.toList().takeLast(80).associate { it.key to it.value }
            } else {
                map
            }
            val obj = JSONObject()
            trimmed.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.PDF_LAST_PAGES_JSON] = obj.toString()
        }
    }

    suspend fun setBiometricLockConfig(
        enabled: Boolean? = null,
        lockOnBackground: Boolean? = null,
        inactivityMinutes: Int? = null,
        allowDeviceCredential: Boolean? = null,
    ) {
        safeEdit { prefs ->
            if (enabled != null) prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
            if (lockOnBackground != null) prefs[Keys.LOCK_ON_BACKGROUND] = lockOnBackground
            if (inactivityMinutes != null) {
                prefs[Keys.INACTIVITY_LOCK_MINUTES] = if (inactivityMinutes in setOf(0, 1, 5, 15)) {
                    inactivityMinutes
                } else {
                    5
                }
            }
            if (allowDeviceCredential != null) {
                prefs[Keys.ALLOW_DEVICE_CREDENTIAL_FALLBACK] = allowDeviceCredential
            }
        }
    }

    suspend fun setBackupPin(pin: String?) {
        safeEdit { prefs ->
            if (pin.isNullOrBlank()) {
                prefs.remove(Keys.BACKUP_PIN_HASH)
                prefs.remove(Keys.BACKUP_PIN_SALT)
            } else {
                require(PinSecurityHelper.isValidPinFormat(pin)) { "Invalid PIN format" }
                val salt = PinSecurityHelper.generateSaltHex()
                val hash = PinSecurityHelper.hashPin(pin, salt)
                prefs[Keys.BACKUP_PIN_SALT] = salt
                prefs[Keys.BACKUP_PIN_HASH] = hash
            }
        }
    }

    suspend fun setMonetizationConfig(config: GlobalMonetizationConfig) {
        safeEdit { prefs ->
            prefs[Keys.MONETIZATION_JSON] = encodeMonetization(config)
        }
    }

    suspend fun setBuildDefaults(packagePrefix: String, siteDir: String) {
        safeEdit { prefs ->
            prefs[Keys.DEFAULT_PACKAGE_PREFIX] = packagePrefix.trim().ifBlank { "com.webforge" }
            prefs[Keys.DEFAULT_SITE_DIR] = siteDir.trim()
        }
    }

    suspend fun setEnabledPlugins(pluginIds: Set<String>) {
        safeEdit { prefs ->
            val arr = JSONArray()
            pluginIds.forEach { arr.put(it) }
            prefs[Keys.ENABLED_PLUGINS_JSON] = arr.toString()
        }
    }

    private fun encodeMonetization(cfg: GlobalMonetizationConfig): String = JSONObject().apply {
        put("adsEnabled", cfg.adsEnabled)
        put("admobEnabled", cfg.admobEnabled)
        put("admobAppId", cfg.admobAppId)
        put("admobBannerId", cfg.admobBannerId)
        put("admobInterstitialId", cfg.admobInterstitialId)
        put("admobRewardedId", cfg.admobRewardedId)
        put("admobNativeId", cfg.admobNativeId)
        put("admobAppOpenId", cfg.admobAppOpenId)
        put("bannerEnabled", cfg.bannerEnabled)
        put("interstitialEnabled", cfg.interstitialEnabled)
        put("rewardedEnabled", cfg.rewardedEnabled)
        put("nativeEnabled", cfg.nativeEnabled)
        put("appOpenEnabled", cfg.appOpenEnabled)
        put("useTestAds", cfg.useTestAds)
        put("interstitialCooldownSec", cfg.interstitialCooldownSec)
        put("interstitialActionThreshold", cfg.interstitialActionThreshold)
        put("webAdsEnabled", cfg.webAdsEnabled)
        put("webAdProvider", cfg.webAdProvider.key)
        put("webAdCode", cfg.webAdCode)
    }.toString()

    private fun decodeMonetization(raw: String?): GlobalMonetizationConfig {
        if (raw.isNullOrBlank()) return GlobalMonetizationConfig()
        return runCatching {
            val obj = JSONObject(raw)
            GlobalMonetizationConfig(
                adsEnabled = obj.optBoolean("adsEnabled", false),
                admobEnabled = obj.optBoolean("admobEnabled", true),
                admobAppId = obj.optString("admobAppId", ""),
                admobBannerId = obj.optString("admobBannerId", ""),
                admobInterstitialId = obj.optString("admobInterstitialId", ""),
                admobRewardedId = obj.optString("admobRewardedId", ""),
                admobNativeId = obj.optString("admobNativeId", ""),
                admobAppOpenId = obj.optString("admobAppOpenId", ""),
                bannerEnabled = obj.optBoolean("bannerEnabled", true),
                interstitialEnabled = obj.optBoolean("interstitialEnabled", true),
                rewardedEnabled = obj.optBoolean("rewardedEnabled", false),
                nativeEnabled = obj.optBoolean("nativeEnabled", false),
                appOpenEnabled = obj.optBoolean("appOpenEnabled", false),
                useTestAds = obj.optBoolean("useTestAds", true),
                interstitialCooldownSec = obj.optInt("interstitialCooldownSec", 120).coerceIn(30, 900),
                interstitialActionThreshold = obj.optInt("interstitialActionThreshold", 3).coerceIn(1, 20),
                webAdsEnabled = obj.optBoolean("webAdsEnabled", false),
                webAdProvider = WebAdProvider.fromKey(obj.optString("webAdProvider")),
                webAdCode = obj.optString("webAdCode", ""),
            )
        }.getOrDefault(GlobalMonetizationConfig())
    }

    private fun decodeStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun decodePdfLastPages(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optInt(k, 0).coerceAtLeast(0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun recordRecentPdf(item: RecentPdfItem) {
        if (item.uriString.isBlank()) return
        safeEdit { prefs ->
            val existing = decodeRecentPdfs(prefs[Keys.RECENT_PDFS_JSON])
                .filterNot { it.uriString == item.uriString }
            val updated = (listOf(item) + existing).take(15)
            prefs[Keys.RECENT_PDFS_JSON] = encodeRecentPdfs(updated)
        }
    }

    suspend fun clearRecentPdfs() {
        safeEdit { prefs -> prefs.remove(Keys.RECENT_PDFS_JSON) }
    }

    private fun decodeRecentPdfs(raw: String?): List<RecentPdfItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri").trim()
                    val name = obj.optString("name").trim()
                    if (uri.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            RecentPdfItem(
                                uriString = uri,
                                fileName = name,
                                sizeBytes = obj.optInt("size", 0).coerceAtLeast(0),
                                lastOpenedAt = obj.optLong("ts", 0L),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeRecentPdfs(items: List<RecentPdfItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("uri", item.uriString)
                    put("name", item.fileName)
                    put("size", item.sizeBytes)
                    put("ts", item.lastOpenedAt)
                },
            )
        }
        return arr.toString()
    }

    suspend fun clearAll() {
        safeEdit { it.clear() }
    }
}
