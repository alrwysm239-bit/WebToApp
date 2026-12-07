package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.model.AppLanguage
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

@Immutable
class WebForgeStrings(
    private val values: Map<String, String> = emptyMap(),
) {
    val appName: String get() = values["appName"] ?: "WebForge"
    val appSubtitle: String get() = values["appSubtitle"] ?: "HTML → Website + App Studio"
    val navHome: String get() = values["navHome"] ?: "Home"
    val navEditor: String get() = values["navEditor"] ?: "Editor"
    val navPreview: String get() = values["navPreview"] ?: "Preview"
    val navExport: String get() = values["navExport"] ?: "Export"
    val navProjects: String get() = values["navProjects"] ?: "Projects"
    val newProject: String get() = values["newProject"] ?: "New Project"
    val myProjects: String get() = values["myProjects"] ?: "My Projects"
    val templatesTitle: String get() = values["templatesTitle"] ?: "Templates (20+)"
    val toolsHubTitle: String get() = values["toolsHubTitle"] ?: "WebForge Tools"
    val aiStudioTitle: String get() = values["aiStudioTitle"] ?: "Gemini AI Studio"
    val projectNameLabel: String get() = values["projectNameLabel"] ?: "Project Name"
    val pasteHtmlCode: String get() = values["pasteHtmlCode"] ?: "Paste HTML"
    val uploadHtmlOrZip: String get() = values["uploadHtmlOrZip"] ?: "Upload .html / .zip"
    val importFromUrl: String get() = values["importFromUrl"] ?: "Import URL"
    val importFromGithub: String get() = values["importFromGithub"] ?: "Import GitHub Repo"
    val convertAndPreview: String get() = values["convertAndPreview"] ?: "Convert ▶"
    val publishWebsite: String get() = values["publishWebsite"] ?: "Publish Website"
    val downloadBundle: String get() = values["downloadBundle"] ?: "Download Bundle"
    val livePreview: String get() = values["livePreview"] ?: "Live Preview"
    val exportTitle: String get() = values["exportTitle"] ?: "Export & Publish"
    val phone: String get() = values["phone"] ?: "Phone"
    val tablet: String get() = values["tablet"] ?: "Tablet"
    val pc: String get() = values["pc"] ?: "PC"
    val rotateScreen: String get() = values["rotateScreen"] ?: "Rotate"
    val fullscreen: String get() = values["fullscreen"] ?: "Fullscreen"
    val splitView: String get() = values["splitView"] ?: "Split"
    val websiteCardTitle: String get() = values["websiteCardTitle"] ?: "Website (ZIP / Deploy)"
    val websiteCardSubtitle: String get() = values["websiteCardSubtitle"] ?: "GitHub Pages • Netlify • Vercel • Cloudflare • Firebase"
    val singleHtmlTitle: String get() = values["singleHtmlTitle"] ?: "Single Self-Contained HTML"
    val singleHtmlSubtitle: String get() = values["singleHtmlSubtitle"] ?: "Inline CSS, JS & Base64 images in one .html file"
    val androidApkCardTitle: String get() = values["androidApkCardTitle"] ?: "Direct Android APK Builder"
    val androidApkCardSubtitle: String get() = values["androidApkCardSubtitle"] ?: "Build signed APK inside app (No GitHub, No Keys, Free)"
    val iosDesktopTitle: String get() = values["iosDesktopTitle"] ?: "iOS App & Desktop Studio"
    val iosDesktopSubtitle: String get() = values["iosDesktopSubtitle"] ?: "Direct iOS profile (.mobileconfig) + Xcode Swift + Electron"
    val pwaCardTitle: String get() = values["pwaCardTitle"] ?: "Progressive Web App (PWA)"
    val pwaCardSubtitle: String get() = values["pwaCardSubtitle"] ?: "Manifest + Service Worker + All Icon Sizes"
    val storePackTitle: String get() = values["storePackTitle"] ?: "Store Publishing Pack"
    val storePackSubtitle: String get() = values["storePackSubtitle"] ?: "512 Icon • Feature Graphic • Policies • AI Descriptions"
    val qrCardTitle: String get() = values["qrCardTitle"] ?: "QR Code & Link"
    val qrCardSubtitle: String get() = values["qrCardSubtitle"] ?: "Share & open on mobile instantly"
    val toolsTitle: String get() = values["toolsTitle"] ?: "Code Tools"
    val toolFormat: String get() = values["toolFormat"] ?: "Format"
    val toolMinify: String get() = values["toolMinify"] ?: "Minify"
    val toolFixLinks: String get() = values["toolFixLinks"] ?: "Fix Links"
    val toolAutoSeo: String get() = values["toolAutoSeo"] ?: "SEO & Icon"
    val toolEmmet: String get() = values["toolEmmet"] ?: "Emmet ⚡"
    val toolLint: String get() = values["toolLint"] ?: "Lint Errors"
    val copyCode: String get() = values["copyCode"] ?: "Copy"
    val clearCode: String get() = values["clearCode"] ?: "Clear"
    val starterTemplate: String get() = values["starterTemplate"] ?: "Starter"
    val linesCount: String get() = values["linesCount"] ?: "lines"
    val bytesSavedMsg: String get() = values["bytesSavedMsg"] ?: "Minified code, saved %d%% size"
    val linksFixedMsg: String get() = values["linksFixedMsg"] ?: "Checked and normalized %d relative links"
    val seoAddedMsg: String get() = values["seoAddedMsg"] ?: "Added viewport, SEO, Open Graph & favicon tags"
    val formattedMsg: String get() = values["formattedMsg"] ?: "Code formatted and cleaned"
    val pastedMsg: String get() = values["pastedMsg"] ?: "Code pasted from clipboard"
    val clipboardEmptyMsg: String get() = values["clipboardEmptyMsg"] ?: "Clipboard is empty"
    val reloadPreview: String get() = values["reloadPreview"] ?: "Reload"
    val consoleTitle: String get() = values["consoleTitle"] ?: "JS Console"
    val noConsoleLogs: String get() = values["noConsoleLogs"] ?: "No console logs or errors"
    val directHostingDeploy: String get() = values["directHostingDeploy"] ?: "Direct Hosting Deploy & ZIP Export"
    val deployNow: String get() = values["deployNow"] ?: "Deploy Now"
    val deploying: String get() = values["deploying"] ?: "Deploying…"
    val copyUrl: String get() = values["copyUrl"] ?: "Copy Link"
    val openUrl: String get() = values["openUrl"] ?: "Open"
    val shareZip: String get() = values["shareZip"] ?: "Share ZIP"
    val saveZipToDevice: String get() = values["saveZipToDevice"] ?: "Save to Device"
    val androidConfigTitle: String get() = values["androidConfigTitle"] ?: "Direct Android APK Studio"
    val appDisplayNameLabel: String get() = values["appDisplayNameLabel"] ?: "App Name"
    val packageNameLabel: String get() = values["packageNameLabel"] ?: "Package ID"
    val screenColorLabel: String get() = values["screenColorLabel"] ?: "Splash & Status Color"
    val orientationLabel: String get() = values["orientationLabel"] ?: "Orientation"
    val orientationAuto: String get() = values["orientationAuto"] ?: "Auto"
    val orientationPortrait: String get() = values["orientationPortrait"] ?: "Portrait"
    val orientationLandscape: String get() = values["orientationLandscape"] ?: "Landscape"
    val appIconLabel: String get() = values["appIconLabel"] ?: "App Icon"
    val defaultWebForgeIcon: String get() = values["defaultWebForgeIcon"] ?: "Default WebForge Icon"
    val chooseCustomIcon: String get() = values["chooseCustomIcon"] ?: "Custom Icon"
    val resetDefaultIcon: String get() = values["resetDefaultIcon"] ?: "Reset Default"
    val exportAndroidProjectZip: String get() = values["exportAndroidProjectZip"] ?: "Export Android Source Project (.zip)"
    val previewAppShell: String get() = values["previewAppShell"] ?: "Preview App Shell"
    val pwaConfigTitle: String get() = values["pwaConfigTitle"] ?: "Progressive Web App (PWA)"
    val pwaSubtitleDetail: String get() = values["pwaSubtitleDetail"] ?: "Generates manifest, offline Service Worker & all icon sizes."
    val exportPwaZip: String get() = values["exportPwaZip"] ?: "Export PWA Bundle (.zip)"
    val injectPwaIntoHtml: String get() = values["injectPwaIntoHtml"] ?: "Inject PWA into HTML"
    val qrCodeTitle: String get() = values["qrCodeTitle"] ?: "Share via QR Code"
    val qrTargetUrlLabel: String get() = values["qrTargetUrlLabel"] ?: "Target URL"
    val shareQrPng: String get() = values["shareQrPng"] ?: "Share QR"
    val saveQrPng: String get() = values["saveQrPng"] ?: "Save PNG"
    val savedProjectsTitle: String get() = values["savedProjectsTitle"] ?: "Saved Local Projects"
    val noSavedProjects: String get() = values["noSavedProjects"] ?: "No saved projects yet."
    val saveProjectNow: String get() = values["saveProjectNow"] ?: "Save Project"
    val saveSnapshot: String get() = values["saveSnapshot"] ?: "Save Snapshot"
    val reopenProject: String get() = values["reopenProject"] ?: "Open"
    val duplicateProject: String get() = values["duplicateProject"] ?: "Duplicate"
    val deleteProject: String get() = values["deleteProject"] ?: "Delete"
    val historySnapshots: String get() = values["historySnapshots"] ?: "Version History"
    val settingsTitle: String get() = values["settingsTitle"] ?: "Settings"
    val languageSetting: String get() = values["languageSetting"] ?: "Language"
    val themeSetting: String get() = values["themeSetting"] ?: "Theme"
    val darkTheme: String get() = values["darkTheme"] ?: "Dark"
    val lightTheme: String get() = values["lightTheme"] ?: "Light"
    val amoledTheme: String get() = values["amoledTheme"] ?: "AMOLED Black"
    val systemTheme: String get() = values["systemTheme"] ?: "System"
    val autoSaveSetting: String get() = values["autoSaveSetting"] ?: "Auto-Save"
    val autoSaveSubtitle: String get() = values["autoSaveSubtitle"] ?: "Automatically save changes locally"
    val offlineModeSetting: String get() = values["offlineModeSetting"] ?: "Offline Mode"
    val offlineModeSubtitle: String get() = values["offlineModeSubtitle"] ?: "Work locally offline"
    val statusOnline: String get() = values["statusOnline"] ?: "Online"
    val statusOffline: String get() = values["statusOffline"] ?: "Offline"
    val offlineDeployBlocked: String get() = values["offlineDeployBlocked"] ?: "Cloud deploy is unavailable in Offline Mode."
    val tokenLabel: String get() = values["tokenLabel"] ?: "Access Token"
    val deploySuccessTitle: String get() = values["deploySuccessTitle"] ?: "Website Published!"
    val close: String get() = values["close"] ?: "Close"
    val cancel: String get() = values["cancel"] ?: "Cancel"
    val save: String get() = values["save"] ?: "Save"
    val savedSuccess: String get() = values["savedSuccess"] ?: "Saved locally"
    val exportedSuccess: String get() = values["exportedSuccess"] ?: "Exported successfully"
    val copiedSuccess: String get() = values["copiedSuccess"] ?: "Copied to clipboard"
    val activeProjectBadge: String get() = values["activeProjectBadge"] ?: "Active"
    val assetsCountLabel: String get() = values["assetsCountLabel"] ?: "files"
    val splashPreviewLabel: String get() = values["splashPreviewLabel"] ?: "Splash Screen Preview"
    val onboardingSkip: String get() = values["onboardingSkip"] ?: "Skip"
    val onboardingNext: String get() = values["onboardingNext"] ?: "Next"
    val onboardingStart: String get() = values["onboardingStart"] ?: "Start Building"
    val fileManagerTitle: String get() = values["fileManagerTitle"] ?: "Project File Manager"
    val searchPlaceholder: String get() = values["searchPlaceholder"] ?: "Search in code…"
    val replacePlaceholder: String get() = values["replacePlaceholder"] ?: "Replace with…"
    val auditTitle: String get() = values["auditTitle"] ?: "Comprehensive Site Audit"
    val runAudit: String get() = values["runAudit"] ?: "Run Audit"
    val aiGenerateHint: String get() = values["aiGenerateHint"] ?: "Describe the site or edit you want…"
    val aiApplyDiff: String get() = values["aiApplyDiff"] ?: "Apply Changes"
    val aiDiscardDiff: String get() = values["aiDiscardDiff"] ?: "Discard"
    val backupExport: String get() = values["backupExport"] ?: "Export Full Backup"
    val backupImport: String get() = values["backupImport"] ?: "Import Backup"
    val clearTokens: String get() = values["clearTokens"] ?: "Clear Saved Tokens"
    val clearAllData: String get() = values["clearAllData"] ?: "Clear All Projects & Data"
    val freePublishTitle: String get() = values["freePublishTitle"] ?: "Publish Free Website (No Token)"
    val freePublishSubtitle: String get() = values["freePublishSubtitle"] ?: "Instant live HTTPS link & QR from your HTML with zero signup"
    val freePublishButton: String get() = values["freePublishButton"] ?: "Create Live Site Free (No Token)"
    val freePublishNoTokenNote: String get() = values["freePublishNoTokenNote"] ?: "100% free instant web hosting with no account or token required."
    val pasteInBoxTitle: String get() = values["pasteInBoxTitle"] ?: "Paste or Type HTML Code"
    val buildDirectApkBtn: String get() = values["buildDirectApkBtn"] ?: "Build & Save APK Directly (Free, No Token)"
    val buildingApkMsg: String get() = values["buildingApkMsg"] ?: "Building & signing APK on-device…"
    val shareApkBtn: String get() = values["shareApkBtn"] ?: "Share APK"
    val apkBuiltSuccessMsg: String get() = values["apkBuiltSuccessMsg"] ?: "Signed APK built successfully! Ready to install."
    val sourceModeLabel: String get() = values["sourceModeLabel"] ?: "App Source"
    val sourceHtmlMode: String get() = values["sourceHtmlMode"] ?: "HTML Code & Files"
    val sourceUrlMode: String get() = values["sourceUrlMode"] ?: "Website URL"
    val sourceUrlInputLabel: String get() = values["sourceUrlInputLabel"] ?: "Website URL (https://…)"
    val splashSectionTitle: String get() = values["splashSectionTitle"] ?: "Splash Screen & App Controls"
    val splashEnabledLabel: String get() = values["splashEnabledLabel"] ?: "Enable Launch Splash Screen"
    val splashTitleLabel: String get() = values["splashTitleLabel"] ?: "Splash Title"
    val splashSubtitleLabel: String get() = values["splashSubtitleLabel"] ?: "Splash Subtitle"
    val splashBgColorLabel: String get() = values["splashBgColorLabel"] ?: "Splash Background Color"
    val splashDurationLabel: String get() = values["splashDurationLabel"] ?: "Splash Duration"
    val enableZoomLabel: String get() = values["enableZoomLabel"] ?: "Enable Pinch Zoom"
    val desktopModeLabel: String get() = values["desktopModeLabel"] ?: "Desktop Browser Mode"
    val showProgressBarLabel: String get() = values["showProgressBarLabel"] ?: "Show Top Loading Bar"
    val showFloatingBarLabel: String get() = values["showFloatingBarLabel"] ?: "Floating Controls"
    val openExternalLinksLabel: String get() = values["openExternalLinksLabel"] ?: "Open External Links in Browser"
    val iosDirectProfileBtn: String get() = values["iosDirectProfileBtn"] ?: "Direct iOS App (.mobileconfig, No Xcode)"
    val iosDirectProfileNote: String get() = values["iosDirectProfileNote"] ?: "Installable directly on iPhone/iPad without Xcode or tokens."
    val homeBuildApkTitle: String get() = values["homeBuildApkTitle"] ?: "Build Android APK Directly"
    val homeBuildApkSubtitle: String get() = values["homeBuildApkSubtitle"] ?: "No GitHub, no keys, no token — from HTML code or Website URL"
    val homeBuildIosTitle: String get() = values["homeBuildIosTitle"] ?: "Create iPhone iOS App"
    val homeBuildIosSubtitle: String get() = values["homeBuildIosSubtitle"] ?: "Direct iOS app profile or Xcode project from HTML or URL"
    val freeWebBuilderTitle: String get() = values["freeWebBuilderTitle"] ?: "Free Online App Builder Websites"
    val freeWebBuilderSubtitle: String get() = values["freeWebBuilderSubtitle"] ?: "Convert HTML code/files or URLs to Android & iOS via free portals"
    val openWebBuilderBtn: String get() = values["openWebBuilderBtn"] ?: "Open Free Builder Portal"
    val exportAabProjectBtn: String get() = values["exportAabProjectBtn"] ?: "Export Play Store (.aab + .apk Cloud Build)"
    val exportIosIpaBtn: String get() = values["exportIosIpaBtn"] ?: "Build & Export iOS (.ipa) Package"
    val appLockSectionTitle: String get() = values["appLockSectionTitle"] ?: "App Launch Password Lock"
    val appLockEnabledLabel: String get() = values["appLockEnabledLabel"] ?: "Require Password on App Launch"
    val appLockPasswordLabel: String get() = values["appLockPasswordLabel"] ?: "Unlock Password / PIN"
    val appLockTitleLabel: String get() = values["appLockTitleLabel"] ?: "Lock Screen Title (Optional)"
    val adsSectionTitle: String get() = values["adsSectionTitle"] ?: "Ads & Monetization"
    val adsEnabledLabel: String get() = values["adsEnabledLabel"] ?: "Enable In-App Ads"
    val bottomNavBarLabel: String get() = values["bottomNavBarLabel"] ?: "Bottom Navigation Bar (WebToApp)"
    val blockAdsTrackersLabel: String get() = values["blockAdsTrackersLabel"] ?: "Built-in Ad & Tracker Blocker"
    val preventScreenshotsLabel: String get() = values["preventScreenshotsLabel"] ?: "Prevent Screenshots (FLAG_SECURE)"
    val exitDialogLabel: String get() = values["exitDialogLabel"] ?: "Confirm Exit Alert Dialog"
    val freeStorePublishBtn: String get() = values["freeStorePublishBtn"] ?: "Free Google Play & App Store Publish Guide"
    val wrapLinesLabel: String get() = values["wrapLinesLabel"] ?: "Wrap"
    val crashReportTitle: String get() = values["crashReportTitle"] ?: "Error Report"
    val crashReportSubtitle: String get() = values["crashReportSubtitle"] ?: "The app encountered an unexpected error in the previous session."
    val crashCopiedMsg: String get() = values["crashCopiedMsg"] ?: "Error trace copied to clipboard ✓"
    val restartAppAction: String get() = values["restartAppAction"] ?: "Restart App"
    val offlineBannerTitle: String get() = values["offlineBannerTitle"] ?: "Offline Mode Active"
    val offlineBannerSubtitle: String get() = values["offlineBannerSubtitle"] ?: "Editor, Preview, Templates & APK work offline."
    val offlineAiDisabledMsg: String get() = values["offlineAiDisabledMsg"] ?: "Internet required for live AI. Queue request or browse last 20 cached responses."
    val queueForOnlineBtn: String get() = values["queueForOnlineBtn"] ?: "Queue for Auto-Send"
    val requestQueuedMsg: String get() = values["requestQueuedMsg"] ?: "Queued! Will run automatically when internet returns."
    val openOfflineCacheBtn: String get() = values["openOfflineCacheBtn"] ?: "AI Cache & Queue"
    val offlineHistoryTitle: String get() = values["offlineHistoryTitle"] ?: "Offline AI Cache & Queue"
    val queuedRequestsTab: String get() = values["queuedRequestsTab"] ?: "Pending Queue"
    val cachedResponsesTab: String get() = values["cachedResponsesTab"] ?: "Last 20 Responses"
    val noQueuedRequests: String get() = values["noQueuedRequests"] ?: "No pending AI requests in queue."
    val noCachedResponses: String get() = values["noCachedResponses"] ?: "No cached AI responses saved yet."
    val syncNowBtn: String get() = values["syncNowBtn"] ?: "Sync Now"
    val clearCacheBtn: String get() = values["clearCacheBtn"] ?: "Clear Cache"
    val statusPending: String get() = values["statusPending"] ?: "Pending"
    val statusRunning: String get() = values["statusRunning"] ?: "Running"
    val statusFailed: String get() = values["statusFailed"] ?: "Failed"
    val applyAction: String get() = values["applyAction"] ?: "Apply"
    val cancelAction: String get() = values["cancelAction"] ?: "Cancel"
    val accentColorSetting: String get() = values["accentColorSetting"] ?: "Accent Color"
    val customColorBtn: String get() = values["customColorBtn"] ?: "Custom"
    val customColorPickerTitle: String get() = values["customColorPickerTitle"] ?: "Custom Accent Color"
    val dynamicColorSetting: String get() = values["dynamicColorSetting"] ?: "Dynamic Color (Material You)"
    val dynamicColorSubtitle: String get() = values["dynamicColorSubtitle"] ?: "Match system wallpaper palette (Android 12+)"
    val fontScaleSetting: String get() = values["fontScaleSetting"] ?: "App Text Scale"
    val fontScaleSubtitle: String get() = values["fontScaleSubtitle"] ?: "Scale interface typography from 85% up to 200%"
    val wcagContrastLabel: String get() = values["wcagContrastLabel"] ?: "WCAG Contrast"
    val colorHueLabel: String get() = values["colorHueLabel"] ?: "Hue"
    val colorSaturationLabel: String get() = values["colorSaturationLabel"] ?: "Saturation"
    val colorBrightnessLabel: String get() = values["colorBrightnessLabel"] ?: "Brightness"
    val colorHexLabel: String get() = values["colorHexLabel"] ?: "HEX Color (#RRGGBB)"
    val adminPanelTitle: String get() = values["adminPanelTitle"] ?: "Admin Control Panel"
    val adminPanelSubtitle: String get() = values["adminPanelSubtitle"] ?: "Configure proxy URL, AI model & cloud settings"
    val aiModelLabel: String get() = values["aiModelLabel"] ?: "Gemini AI Model"
    val adminGoogleSignIn: String get() = values["adminGoogleSignIn"] ?: "Sign in with Google"
    val adminChecking: String get() = values["adminChecking"] ?: "Verifying admin access…"
    val adminUnauthorized: String get() = values["adminUnauthorized"] ?: "This Google account is not authorized for admin controls."
    val adminSignOut: String get() = values["adminSignOut"] ?: "Sign Out"
    val adminEnterPassword: String get() = values["adminEnterPassword"] ?: "Enter Control Panel Password"
    val adminCreatePassword: String get() = values["adminCreatePassword"] ?: "Create Control Panel Password"
    val adminPasswordLabel: String get() = values["adminPasswordLabel"] ?: "Password"
    val adminConfirmPasswordLabel: String get() = values["adminConfirmPasswordLabel"] ?: "Confirm Password"
    val adminUnlockBtn: String get() = values["adminUnlockBtn"] ?: "Unlock Panel"
    val adminCreateUnlockBtn: String get() = values["adminCreateUnlockBtn"] ?: "Save Password & Unlock"
    val adminAiEnableTitle: String get() = values["adminAiEnableTitle"] ?: "Enable AI Service"
    val adminAiEnableSubtitle: String get() = values["adminAiEnableSubtitle"] ?: "Toggle AI features for all app users"
    val adminProxyUrlTitle: String get() = values["adminProxyUrlTitle"] ?: "Proxy Server URL"
    val adminProxyUrlHint: String get() = values["adminProxyUrlHint"] ?: "Custom HTTPS URL (optional — overrides default)"
    val testConnectionBtn: String get() = values["testConnectionBtn"] ?: "Test Connection"
    val testingConnectionBtn: String get() = values["testingConnectionBtn"] ?: "Testing Connection…"
    val saveAdminSettingsBtn: String get() = values["saveAdminSettingsBtn"] ?: "Save & Sync Admin Settings"
    val savingAdminSettingsBtn: String get() = values["savingAdminSettingsBtn"] ?: "Saving & Syncing…"
    val resetDefaultBtn: String get() = values["resetDefaultBtn"] ?: "Reset Default"
    val aiBuildAppTitle: String get() = values["aiBuildAppTitle"] ?: "Build Website / App with AI"
    val aiChatTitle: String get() = values["aiChatTitle"] ?: "Gemini Chat & Vision Fix"
    val aiIdentityTitle: String get() = values["aiIdentityTitle"] ?: "Brand, Package & AI Icon"
    val aiFixBugs: String get() = values["aiFixBugs"] ?: "Fix Bugs"
    val aiResponsive: String get() = values["aiResponsive"] ?: "Responsive"
    val aiArabicRtl: String get() = values["aiArabicRtl"] ?: "Arabic RTL"
    val aiDarkMode: String get() = values["aiDarkMode"] ?: "Dark Mode"
    val aiBottomNav: String get() = values["aiBottomNav"] ?: "Bottom Nav"
    val aiSeoSpeed: String get() = values["aiSeoSpeed"] ?: "SEO & Speed"
    val aiWorkingMsg: String get() = values["aiWorkingMsg"] ?: "Gemini is generating…"
    val retryAction: String get() = values["retryAction"] ?: "Retry"
    val applyAndPreviewBtn: String get() = values["applyAndPreviewBtn"] ?: "Apply & Live Preview ▶"
    val applyAndBuildApkBtn: String get() = values["applyAndBuildApkBtn"] ?: "Apply & Build Android APK"
    val aiSuggestNamesBtn: String get() = values["aiSuggestNamesBtn"] ?: "Suggest Name & Domain"
    val aiAutoDetectBtn: String get() = values["aiAutoDetectBtn"] ?: "Auto-Detect"
    val aiGenerateIconBtn: String get() = values["aiGenerateIconBtn"] ?: "Generate AI Icon"
    val appOrSiteNameLabel: String get() = values["appOrSiteNameLabel"] ?: "App / Website Name"
    val freeDomainOrUrlLabel: String get() = values["freeDomainOrUrlLabel"] ?: "Free Domain / Site URL"
    val saveIdentityNowBtn: String get() = values["saveIdentityNowBtn"] ?: "Save Name, Package & Domain ✓"
    val fullCustomizeAiBtn: String get() = values["fullCustomizeAiBtn"] ?: "Full Website Customization with AI ✨"
    val attributionRightsText: String get() = values["attributionRightsText"] ?: "All rights reserved to Apk Plus Telegram Channel"
    val contactDeveloperLabel: String get() = values["contactDeveloperLabel"] ?: "Developer: @Hamodi9005"
    val subscribeChannelsLabel: String get() = values["subscribeChannelsLabel"] ?: "Official Telegram Channels"
    val searchProjectsHint: String get() = values["searchProjectsHint"] ?: "Search projects…"
    val sortRecent: String get() = values["sortRecent"] ?: "Recent"
    val sortName: String get() = values["sortName"] ?: "Name"
    val sortFavorites: String get() = values["sortFavorites"] ?: "Favorites"
    val loadingProjectsMsg: String get() = values["loadingProjectsMsg"] ?: "Loading your projects…"
    val previewQuickHint: String get() = values["previewQuickHint"] ?: "Instant live device test"
    val fullscreenModeLabel: String get() = values["fullscreenModeLabel"] ?: "Fullscreen Immersive Mode"
    val pullToRefreshLabel: String get() = values["pullToRefreshLabel"] ?: "Pull to Refresh"
    val keepScreenOnLabel: String get() = values["keepScreenOnLabel"] ?: "Keep Screen On"
    val backBehaviorLabel: String get() = values["backBehaviorLabel"] ?: "Back Button Behavior"
    val androidPermissionsLabel: String get() = values["androidPermissionsLabel"] ?: "Android Permissions"
    val advancedOptionsLabel: String get() = values["advancedOptionsLabel"] ?: "Advanced Options"
    val onboardingSlide1Title: String get() = values["onboardingSlide1Title"] ?: "Turn HTML into Websites & Apps"
    val onboardingSlide1Desc: String get() = values["onboardingSlide1Desc"] ?: "Paste code, open ZIP archives, or import from GitHub & live URLs."
    val onboardingSlide2Title: String get() = values["onboardingSlide2Title"] ?: "AI Studio + 20 Offline Templates"
    val onboardingSlide2Desc: String get() = values["onboardingSlide2Desc"] ?: "Generate full apps, inspect screenshots, or build 100% offline anytime."
    val onboardingSlide3Title: String get() = values["onboardingSlide3Title"] ?: "Live Device Preview & Console"
    val onboardingSlide3Desc: String get() = values["onboardingSlide3Desc"] ?: "Test in Phone, Tablet, and Desktop frames with real-time JS console inspection."
    val onboardingSlide4Title: String get() = values["onboardingSlide4Title"] ?: "Export APK, iOS, PWA & Deploy"
    val onboardingSlide4Desc: String get() = values["onboardingSlide4Desc"] ?: "Build signed APKs on-device, export iOS/PWA packs, or deploy live sites with QR codes."
    val currentlyOpenBadge: String get() = values["currentlyOpenBadge"] ?: "Currently Open"
    val continueProject: String get() = values["continueProject"] ?: "Continue"
    val renameProject: String get() = values["renameProject"] ?: "Rename"
    val shareProject: String get() = values["shareProject"] ?: "Share"
    val deleteProjectConfirmTitle: String get() = values["deleteProjectConfirmTitle"] ?: "Delete Project"
    val deleteProjectConfirmBody: String get() = values["deleteProjectConfirmBody"] ?: "Move this project to Trash? You can undo immediately."
    val undoAction: String get() = values["undoAction"] ?: "Undo"
    val projectMovedToTrash: String get() = values["projectMovedToTrash"] ?: "Project moved to Trash"
    val selectedCountLabel: String get() = values["selectedCountLabel"] ?: "selected"
    val listViewLabel: String get() = values["listViewLabel"] ?: "List"
    val gridViewLabel: String get() = values["gridViewLabel"] ?: "Grid"
    val favoritesFilterLabel: String get() = values["favoritesFilterLabel"] ?: "Favorites"
    val allFilterLabel: String get() = values["allFilterLabel"] ?: "All"
    val websitesFilterLabel: String get() = values["websitesFilterLabel"] ?: "Websites"
    val appsFilterLabel: String get() = values["appsFilterLabel"] ?: "Apps"
    val sortSizeLabel: String get() = values["sortSizeLabel"] ?: "Size"
    val pdfViewerModeLabel: String get() = values["pdfViewerModeLabel"] ?: "PDF Opening Mode"
    val pdfModeExternalLabel: String get() = values["pdfModeExternalLabel"] ?: "External Viewer (WPS / Default)"
    val pdfModeInternalLabel: String get() = values["pdfModeInternalLabel"] ?: "Built-in App Viewer"
    val pdfModeAskLabel: String get() = values["pdfModeAskLabel"] ?: "Ask Every Time"
    val recentPdfsTitle: String get() = values["recentPdfsTitle"] ?: "Recent PDF Files"
    val openPdfLabel: String get() = values["openPdfLabel"] ?: "Open PDF"
    val embedPdfInProject: String get() = values["embedPdfInProject"] ?: "Embed PDF in Project"
    val pdfPasswordProtectedError: String get() = values["pdfPasswordProtectedError"] ?: "This PDF is password-protected and cannot be opened."
    val pdfEmbeddedMsg: String get() = values["pdfEmbeddedMsg"] ?: "PDF added and embedded into project."
    val importFromAppTitle: String get() = values["importFromAppTitle"] ?: "Import from App"
    val importFromAppSubtitle: String get() = values["importFromAppSubtitle"] ?: "APK / XAPK • Installed App • Direct/Store URL • Website"
    val legalAttestationText: String get() = values["legalAttestationText"] ?: "I confirm this app is mine, licensed to me, or open source"
    val sourceApkFileTab: String get() = values["sourceApkFileTab"] ?: "APK/XAPK File"
    val sourceInstalledAppTab: String get() = values["sourceInstalledAppTab"] ?: "Installed App"
    val sourceDirectUrlTab: String get() = values["sourceDirectUrlTab"] ?: "Direct APK / GitHub"
    val sourceStoreLinkTab: String get() = values["sourceStoreLinkTab"] ?: "Store Link"
    val sourceMultiPageWebTab: String get() = values["sourceMultiPageWebTab"] ?: "Full Website"
    val pickApkBundleBtn: String get() = values["pickApkBundleBtn"] ?: "Pick (.apk / .xapk / .apks / .apkm)"
    val downloadAndInspectBtn: String get() = values["downloadAndInspectBtn"] ?: "Download & Inspect"
    val importSiteFromTwaBtn: String get() = values["importSiteFromTwaBtn"] ?: "Import Website Directly"
    val recoverWebForgeProjectBtn: String get() = values["recoverWebForgeProjectBtn"] ?: "Recover My Project"
    val installedAppsOemNote: String get() = values["installedAppsOemNote"] ?: "Some devices restrict third-party app visibility; use the file picker if needed."
    val aiScreenshotDisclaimer: String get() = values["aiScreenshotDisclaimer"] ?: "AI UI rebuild is a visual approximation and does not extract native source code."
    val crawlDepthLabel: String get() = values["crawlDepthLabel"] ?: "Crawl Depth"
    val stripTrackersLabel: String get() = values["stripTrackersLabel"] ?: "Strip Trackers & Ads"
    val commandPaletteTitle: String get() = values["commandPaletteTitle"] ?: "Command Palette"
    val commandPaletteHint: String get() = values["commandPaletteHint"] ?: "Search tools, actions, templates, or files…"
    val lanPreviewTitle: String get() = values["lanPreviewTitle"] ?: "Local Wi-Fi Live Preview"
    val startServerBtn: String get() = values["startServerBtn"] ?: "Start Server"
    val stopServerBtn: String get() = values["stopServerBtn"] ?: "Stop Server"
    val splitSingleHtmlBtn: String get() = values["splitSingleHtmlBtn"] ?: "Split HTML to Files"
    val localizeFontsBtn: String get() = values["localizeFontsBtn"] ?: "Localize Fonts/CSS"
    val optimizeSvgBtn: String get() = values["optimizeSvgBtn"] ?: "Optimize SVG"
    val securityScanTitle: String get() = values["securityScanTitle"] ?: "Secrets & External Scripts Scan"
    val githubTwoWaySyncTitle: String get() = values["githubTwoWaySyncTitle"] ?: "GitHub Two-Way Sync"
    val githubPullBtn: String get() = values["githubPullBtn"] ?: "Pull from Repo"
    val githubPushBtn: String get() = values["githubPushBtn"] ?: "Push to Repo"
    val previewBeforeExportTitle: String get() = values["previewBeforeExportTitle"] ?: "Preview Export Output"
    val autoFixOfflineCdnBtn: String get() = values["autoFixOfflineCdnBtn"] ?: "Auto-Fix Offline CDN Links"
    val connStatusOnlineHint: String get() = values["connStatusOnlineHint"] ?: "Network status: Connected"
    val connStatusOfflineHint: String get() = values["connStatusOfflineHint"] ?: "Hint: Device appears offline — tapping Analyze will still attempt the live connection"
    val connStatusUnknownHint: String get() = values["connStatusUnknownHint"] ?: "Network status: Unknown (requests remain enabled)"
    val urlMustStartHttp: String get() = values["urlMustStartHttp"] ?: "URL must start with http:// or https:// and include a valid host"
    val copyErrorDetailsBtn: String get() = values["copyErrorDetailsBtn"] ?: "Copy Error Details"
    val advancedWebAnalysisLabel: String get() = values["advancedWebAnalysisLabel"] ?: "Advanced Analysis (WebView + JS)"
    val advancedWebAnalysisDesc: String get() = values["advancedWebAnalysisDesc"] ?: "Loads JS-rendered pages (React/Vue/SPA), checks robots.txt, and captures CSS/images/fonts locally (Max 50 MB, 3 pages)."
    val crawlPagesLimitLabel: String get() = values["crawlPagesLimitLabel"] ?: "Crawl Pages"
    val copyrightNoticeLabel: String get() = values["copyrightNoticeLabel"] ?: "Copyright Notice"
    val ownershipRequiredTitle: String get() = values["ownershipRequiredTitle"] ?: "Ownership Declaration & Conversion Scope"
    val ownershipConfirmCheckbox: String get() = values["ownershipConfirmCheckbox"] ?: "I confirm this app or site is mine, licensed to me, or open source"
    val ownershipMyApp: String get() = values["ownershipMyApp"] ?: "My App"
    val ownershipLicensed: String get() = values["ownershipLicensed"] ?: "Licensed"
    val ownershipOpenSource: String get() = values["ownershipOpenSource"] ?: "Open Source"
    val ownershipMustConfirmHint: String get() = values["ownershipMustConfirmHint"] ?: "Confirm the ownership declaration above before importing or converting."
    val tierDisclosureNotice: String get() = values["tierDisclosureNotice"] ?: "Only visible UI and static resources are converted. App logic, compiled code, and backend servers are never converted or replicated."
    val installedAppsTitle: String get() = values["installedAppsTitle"] ?: "Installed App"
    val searchInstalledAppsHint: String get() = values["searchInstalledAppsHint"] ?: "Search by app name or package ID…"
    val noInstalledAppsFound: String get() = values["noInstalledAppsFound"] ?: "No matching installed apps found — try the APK file picker."
    val loadInstalledAppsBtn: String get() = values["loadInstalledAppsBtn"] ?: "Refresh Apps"
    val attachScreenshotsMultiBtn: String get() = values["attachScreenshotsMultiBtn"] ?: "Attach Screenshots (up to 5)"
    val tier3GenerateApproximateBtn: String get() = values["tier3GenerateApproximateBtn"] ?: "Generate Approximate HTML via AI"
    val tier3ApproxBadge: String get() = values["tier3ApproxBadge"] ?: "Approximate Visual Recreation Only"
    val metricScreens: String get() = values["metricScreens"] ?: "Screens"
    val metricXmlLayouts: String get() = values["metricXmlLayouts"] ?: "XML Layouts"
    val metricStrings: String get() = values["metricStrings"] ?: "Strings"
    val metricImagesSvg: String get() = values["metricImagesSvg"] ?: "Images / SVG / Fonts"
    val metricPermissions: String get() = values["metricPermissions"] ?: "Permissions"
    val metricFramework: String get() = values["metricFramework"] ?: "Framework"
    val metricTier: String get() = values["metricTier"] ?: "Accuracy Tier"

    override fun equals(other: Any?): Boolean =
        this === other || (other is WebForgeStrings && values == other.values)

    override fun hashCode(): Int = values.hashCode()
}

val FallbackEnglishStrings = WebForgeStrings(emptyMap())

val LocalStrings = staticCompositionLocalOf { FallbackEnglishStrings }

private val rawAssetMapCache = ConcurrentHashMap<String, Map<String, String>>()
private val resolvedStringsCache = ConcurrentHashMap<String, WebForgeStrings>()

private fun normalizeLangCode(language: AppLanguage): String =
    if (language.code == "in") "id" else language.code

private fun loadJsonMapFromAssets(context: Context, code: String): Map<String, String> {
    rawAssetMapCache[code]?.let { return it }
    val appCtx = context.applicationContext ?: context
    val parsed = runCatching {
        appCtx.assets.open("i18n/$code.json").bufferedReader(Charsets.UTF_8).use { reader ->
            val jsonText = reader.readText()
            val obj = JSONObject(jsonText)
            val result = HashMap<String, String>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (v.isNotEmpty()) {
                    result[k] = v
                }
            }
            result.toMap()
        }
    }.getOrDefault(emptyMap())

    if (parsed.isNotEmpty()) {
        rawAssetMapCache[code] = parsed
    }
    return parsed
}

fun localizedContext(context: Context, language: AppLanguage): Context {
    return runCatching {
        val config = Configuration(context.resources.configuration)
        config.setLocale(language.toJavaLocale())
        context.createConfigurationContext(config)
    }.getOrDefault(context)
}

fun stringsFor(context: Context, language: AppLanguage): WebForgeStrings {
    val code = normalizeLangCode(language)
    resolvedStringsCache[code]?.let { return it }

    return try {
        val targetMap = loadJsonMapFromAssets(context, code)
        val enMap = if (code == "en") targetMap else loadJsonMapFromAssets(context, "en")
        val arMap = if (code == "ar") targetMap else loadJsonMapFromAssets(context, "ar")

        if (targetMap.isEmpty() && enMap.isEmpty() && arMap.isEmpty()) {
            return FallbackEnglishStrings
        }

        val merged = HashMap<String, String>(maxOf(targetMap.size, enMap.size, arMap.size))
        for ((k, v) in arMap) {
            if (v.isNotEmpty()) merged[k] = v
        }
        for ((k, v) in enMap) {
            if (v.isNotEmpty()) merged[k] = v
        }
        for ((k, v) in targetMap) {
            if (v.isNotEmpty()) merged[k] = v
        }

        val result = WebForgeStrings(merged)
        resolvedStringsCache[code] = result
        result
    } catch (_: Throwable) {
        FallbackEnglishStrings
    }
}
