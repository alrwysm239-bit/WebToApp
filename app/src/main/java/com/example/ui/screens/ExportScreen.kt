package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppExportConfig
import com.example.data.model.HostingProvider
import com.example.data.model.formatByteSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.data.model.formatByteSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.domain.ExportReadinessReport
import com.example.domain.ReadinessFixType
import com.example.domain.ReadinessStatus
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.WebAdProvider
import com.example.ui.WebForgeUiState
import com.example.ui.components.AndroidConfigSheet
import com.example.ui.components.AppShellPreviewDialog
import com.example.ui.components.ExportOptionCard
import com.example.ui.components.FreeStorePublishGuideDialog
import com.example.ui.components.FreeWebBuilderPortalDialog
import com.example.ui.components.GradientButton
import com.example.ui.components.HostingDeploySheet
import com.example.ui.components.IosDesktopSheet
import com.example.ui.components.MintCtaBrush
import com.example.ui.components.PwaSheet
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.StorePackDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WebForgeAccent
import com.example.ui.theme.WebForgePrimary
import com.example.ui.theme.WebForgeSoftViolet
import com.example.ui.theme.WebForgeSuccess
import com.example.ui.theme.WebForgeWarning

@Composable
fun ExportScreen(
    state: WebForgeUiState,
    autoOpenFreeDeploy: Boolean = false,
    onConsumeAutoOpenFreeDeploy: () -> Unit = {},
    autoOpenApkBuilder: Boolean = false,
    onConsumeAutoOpenApkBuilder: () -> Unit = {},
    autoOpenIosBuilder: Boolean = false,
    onConsumeAutoOpenIosBuilder: () -> Unit = {},
    onPublishFreeNow: () -> Unit = {},
    onExportWebsiteZip: (includePwa: Boolean, saveToDevice: Boolean) -> Unit,
    onExportSingleHtml: (saveToDevice: Boolean) -> Unit,
    onBuildDirectApk: (saveToDevice: Boolean) -> Unit,
    onExportAndroidZip: (saveToDevice: Boolean) -> Unit,
    onExportKeystoreGuide: (saveToDevice: Boolean) -> Unit,
    onExportIosIpa: (saveToDevice: Boolean) -> Unit,
    onExportIosWebClip: (saveToDevice: Boolean) -> Unit,
    onExportIosZip: (saveToDevice: Boolean) -> Unit,
    onExportElectronZip: (saveToDevice: Boolean) -> Unit,
    onExportStorePack: (includeAiDescriptions: Boolean, saveToDevice: Boolean) -> Unit,
    onExportQrPng: (url: String, saveToDevice: Boolean) -> Unit,
    onInjectPwa: () -> Unit,
    onDeploy: (HostingProvider, token: String, primaryParam: String, secondaryParam: String, saveToken: Boolean) -> Unit,
    onResetDeployState: () -> Unit,
    onUpdateAppConfig: ((AppExportConfig) -> AppExportConfig) -> Unit,
    onUpdateSiteName: (String) -> Unit = {},
    onAutoDetectIdentity: () -> Unit = {},
    onSuggestIdentityWithAi: () -> Unit = {},
    onGenerateAiIcon: () -> Unit = {},
    onOpenAiIdentityStudio: () -> Unit = {},
    onCheckSubdomains: (List<String>) -> Unit = {},
    onPickCustomIcon: () -> Unit,
    onResetDefaultIcon: () -> Unit,
    onFixReadiness: (ReadinessFixType) -> Unit = {},
    onFixAllReadiness: () -> Unit = {},
    onPickKeystoreFile: () -> Unit = {},
    onGenerateNewJks: (alias: String, cn: String, org: String, country: String, years: Int, storePass: String, keyPass: String) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleCustomSigning: (Boolean) -> Unit = {},
    onClearCustomKeystore: () -> Unit = {},
    onExportCustomJks: (saveToDevice: Boolean) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onInjectWebAdIntoProject: (WebAdProvider, String) -> Unit = { _, _ -> },
    onSyncGlobalAds: () -> Unit = {},
    onSaveAdsToGlobal: () -> Unit = {},
    onExplainBuildError: (String) -> Unit = {},
    onClearBuildError: () -> Unit = {},
    onOpenGeneratedAppSettings: () -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onCopiedFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current

    var showWebsiteSheet by remember { mutableStateOf(false) }
    var selectedDeployProvider by remember { mutableStateOf(HostingProvider.FREE_INSTANT) }
    var showAndroidSheet by remember { mutableStateOf(false) }
    var showIosDesktopSheet by remember { mutableStateOf(false) }
    var showPwaSheet by remember { mutableStateOf(false) }
    var showStorePackDialog by remember { mutableStateOf(false) }
    var showFreeStoreGuide by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showAppShellPreview by remember { mutableStateOf(false) }
    var showFreeWebBuilderPortal by remember { mutableStateOf(false) }
    var qrUrlOverride by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(autoOpenFreeDeploy) {
        if (autoOpenFreeDeploy) {
            selectedDeployProvider = HostingProvider.FREE_INSTANT
            showWebsiteSheet = true
            onConsumeAutoOpenFreeDeploy()
            onPublishFreeNow()
        }
    }

    androidx.compose.runtime.LaunchedEffect(autoOpenApkBuilder) {
        if (autoOpenApkBuilder) {
            showAndroidSheet = true
            onConsumeAutoOpenApkBuilder()
        }
    }

    androidx.compose.runtime.LaunchedEffect(autoOpenIosBuilder) {
        if (autoOpenIosBuilder) {
            showIosDesktopSheet = true
            onConsumeAutoOpenIosBuilder()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            Text(
                text = strings.exportTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            )

            if (!state.publishedUrl.isNullOrBlank()) {
                val isRtl = state.settings.language.isRtl
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.success.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.deploySuccessTitle, style = MaterialTheme.typography.labelSmall, color = ext.success, fontWeight = FontWeight.Bold)
                                Text(
                                    text = state.publishedUrl,
                                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 12.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(state.publishedUrl))
                                onCopiedFeedback()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, strings.copyUrl, tint = ext.success, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val encoded = java.net.URLEncoder.encode(state.publishedUrl, "UTF-8")
                                onOpenUrl("https://www.pwabuilder.com/reportcard?site=$encoded")
                            },
                        ) {
                            Icon(Icons.Rounded.Android, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                            androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
                            Text(
                                text = if (isRtl) "بناء APK مجاني عبر PWABuilder" else "Build Free APK via PWABuilder",
                                color = ext.accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val readiness = remember(
                state.projectName,
                state.htmlContent,
                state.assets,
                state.appConfig,
                state.keystoreInfo,
            ) {
                state.readinessReport()
            }
            ExportReadinessCard(
                report = readiness,
                isRtl = state.settings.language.isRtl,
                onFixItem = { fixType ->
                    if (fixType == ReadinessFixType.OPEN_ICON_PICKER) {
                        onPickCustomIcon()
                    } else {
                        onFixReadiness(fixType)
                    }
                },
                onFixAll = onFixAllReadiness,
            )

            Spacer(modifier = Modifier.height(10.dp))

            val isRtlExport = state.settings.language.isRtl
            ExportOptionCard(
                title = if (isRtlExport) "إعدادات التطبيق المُولّد (البصمة • PDF)" else "Generated App Settings (Biometric • PDF)",
                subtitle = if (isRtlExport) {
                    "قفل البصمة داخل التطبيق • قارئ WebOffice PDF • سجل الإصدارات (${state.appConfig.buildHistory.size})"
                } else {
                    "App Biometric Lock • WebOffice PDF Reader • Build History (${state.appConfig.buildHistory.size})"
                },
                badgeColor = WebForgeSoftViolet,
                icon = Icons.Rounded.Tune,
                testTag = "export_generated_settings_btn",
                onClick = onOpenGeneratedAppSettings,
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )

            var showBuildHistory by remember { mutableStateOf(false) }
            if (state.appConfig.buildHistory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = { showBuildHistory = !showBuildHistory },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth().testTag("export_build_history_card"),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.History, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (isRtlExport) "سجل البناء والإصدارات (${state.appConfig.buildHistory.size})" else "Build History (${state.appConfig.buildHistory.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Icon(
                                imageVector = if (showBuildHistory) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AnimatedVisibility(visible = showBuildHistory) {
                            val fmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.appConfig.buildHistory.reversed().take(10).forEach { rec ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${rec.format} • v${rec.versionName} (${rec.versionCode})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "${fmt.format(Date(rec.timestamp))} • ${formatByteSize(rec.sizeBytes)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (!rec.errorMessage.isNullOrBlank()) {
                                                    Text(
                                                        text = rec.errorMessage,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (rec.success) ext.success.copy(alpha = 0.16f) else MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                            ) {
                                                Text(
                                                    text = if (rec.success) (if (isRtlExport) "ناجح" else "OK") else (if (isRtlExport) "فشل" else "ERR"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (rec.success) ext.success else MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            ExportOptionCard(
                title = strings.freePublishTitle,
                subtitle = strings.freePublishSubtitle,
                badgeColor = WebForgeSuccess,
                icon = Icons.Rounded.Public,
                testTag = "export_free_publish_card",
                onClick = {
                    selectedDeployProvider = HostingProvider.FREE_INSTANT
                    showWebsiteSheet = true
                    onPublishFreeNow()
                },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.websiteCardTitle,
                subtitle = strings.websiteCardSubtitle,
                badgeColor = WebForgePrimary,
                icon = Icons.Rounded.Language,
                testTag = "export_website_card",
                onClick = {
                    selectedDeployProvider = HostingProvider.FREE_INSTANT
                    showWebsiteSheet = true
                },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.singleHtmlTitle,
                subtitle = strings.singleHtmlSubtitle,
                badgeColor = WebForgeWarning,
                icon = Icons.Rounded.Code,
                testTag = "export_single_html_card",
                onClick = { onExportSingleHtml(true) },
                trailing = { Icon(Icons.Rounded.Download, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.androidApkCardTitle,
                subtitle = strings.androidApkCardSubtitle,
                badgeColor = WebForgeSuccess,
                icon = Icons.Rounded.Android,
                testTag = "export_android_card",
                onClick = { showAndroidSheet = true },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.iosDesktopTitle,
                subtitle = strings.iosDesktopSubtitle,
                badgeColor = WebForgeAccent,
                icon = Icons.Rounded.PhoneIphone,
                testTag = "export_ios_desktop_card",
                onClick = { showIosDesktopSheet = true },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.freeWebBuilderTitle,
                subtitle = strings.freeWebBuilderSubtitle,
                badgeColor = WebForgePrimary,
                icon = Icons.Rounded.Public,
                testTag = "export_free_web_builder_card",
                onClick = { showFreeWebBuilderPortal = true },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.pwaCardTitle,
                subtitle = strings.pwaCardSubtitle,
                badgeColor = WebForgeAccent,
                icon = Icons.Rounded.InstallMobile,
                testTag = "export_pwa_card",
                onClick = { showPwaSheet = true },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.storePackTitle,
                subtitle = strings.storePackSubtitle,
                badgeColor = WebForgeSoftViolet,
                icon = Icons.Rounded.Storefront,
                testTag = "export_store_pack_card",
                onClick = { showStorePackDialog = true },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.freeStorePublishBtn,
                subtitle = "Google Play (.aab) • App Store (.ipa) • Free WebClip/AltStore",
                badgeColor = WebForgeSuccess,
                icon = Icons.Rounded.Storefront,
                testTag = "export_free_store_guide_card",
                onClick = { showFreeStoreGuide = true },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
            Spacer(modifier = Modifier.height(10.dp))

            ExportOptionCard(
                title = strings.qrCardTitle,
                subtitle = strings.qrCardSubtitle,
                badgeColor = WebForgeSoftViolet,
                icon = Icons.Rounded.QrCode2,
                testTag = "export_qr_card",
                onClick = {
                    qrUrlOverride = state.previewDisplayUrl
                    showQrDialog = true
                },
                trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )

            Spacer(modifier = Modifier.height(18.dp))

            GradientButton(
                text = strings.downloadBundle,
                icon = Icons.Rounded.Download,
                brush = MintCtaBrush,
                contentColor = Color(0xFF0C0A20),
                testTag = "download_bundle_button",
                onClick = { onExportWebsiteZip(true, true) },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(22.dp))
        }
    }

    if (showWebsiteSheet) {
        HostingDeploySheet(
            projectName = state.projectName,
            customDomain = state.appConfig.customDomain,
            savedTokens = state.settings.savedTokens,
            deployState = state.deployState,
            isOffline = state.isEffectiveOffline,
            isRtl = state.settings.language.isRtl,
            initialProvider = selectedDeployProvider,
            isGeneratingIdentity = state.isGeneratingIdentity,
            aiIdentitySuggestion = state.aiIdentitySuggestion,
            subdomainChecks = state.subdomainChecks,
            isCheckingSubdomains = state.isCheckingSubdomains,
            onCheckSubdomains = onCheckSubdomains,
            onSiteNameChange = onUpdateSiteName,
            onCustomDomainChange = { dom -> onUpdateAppConfig { it.copy(customDomain = dom) } },
            onAutoDetectIdentity = onAutoDetectIdentity,
            onSuggestIdentityWithAi = onSuggestIdentityWithAi,
            onOpenAiIdentityStudio = {
                showWebsiteSheet = false
                onOpenAiIdentityStudio()
            },
            onDismiss = {
                onResetDeployState()
                showWebsiteSheet = false
            },
            onDeploy = onDeploy,
            onCopyUrl = { url ->
                clipboard.setText(AnnotatedString(url))
                onCopiedFeedback()
            },
            onOpenUrl = onOpenUrl,
            onShowQr = { url ->
                qrUrlOverride = url
                showWebsiteSheet = false
                showQrDialog = true
            },
            onExportZip = { saveToDevice -> onExportWebsiteZip(false, saveToDevice) },
        )
    }

    if (showAndroidSheet) {
        AndroidConfigSheet(
            config = state.appConfig,
            publishedUrl = state.publishedUrl,
            isBuildingApk = state.isBuildingApk,
            isOffline = state.isEffectiveOffline,
            isGeneratingIdentity = state.isGeneratingIdentity,
            isGeneratingAiIcon = state.isGeneratingAiIcon,
            aiIdentitySuggestion = state.aiIdentitySuggestion,
            keystoreInfo = state.keystoreInfo,
            isRtl = state.settings.language.isRtl,
            buildStatusMessage = state.buildStatusMessage,
            lastBuildError = state.lastBuildError,
            isExplainingBuildError = state.isExplainingBuildError,
            globalMonetization = state.settings.monetization,
            onConfigChange = onUpdateAppConfig,
            onAutoDetectIdentity = onAutoDetectIdentity,
            onSuggestIdentityWithAi = onSuggestIdentityWithAi,
            onGenerateAiIcon = onGenerateAiIcon,
            onPickCustomIcon = onPickCustomIcon,
            onResetDefaultIcon = onResetDefaultIcon,
            onPickKeystoreFile = onPickKeystoreFile,
            onGenerateNewJks = onGenerateNewJks,
            onToggleCustomSigning = onToggleCustomSigning,
            onClearCustomKeystore = onClearCustomKeystore,
            onExportCustomJks = onExportCustomJks,
            onCopiedFeedback = onCopiedFeedback,
            onStatusMessage = onStatusMessage,
            onInjectWebAdIntoProject = onInjectWebAdIntoProject,
            onSyncGlobalAds = onSyncGlobalAds,
            onSaveAdsToGlobal = onSaveAdsToGlobal,
            onExplainBuildError = onExplainBuildError,
            onClearBuildError = onClearBuildError,
            onBuildDirectApk = onBuildDirectApk,
            onExportAndroidProject = onExportAndroidZip,
            onExportKeystoreGuide = onExportKeystoreGuide,
            onPreviewAppShell = {
                showAndroidSheet = false
                showAppShellPreview = true
            },
            onOpenStoreGuide = {
                showAndroidSheet = false
                showFreeStoreGuide = true
            },
            onDismiss = { showAndroidSheet = false },
        )
    }

    if (showIosDesktopSheet) {
        IosDesktopSheet(
            config = state.appConfig,
            publishedUrl = state.publishedUrl,
            isRtl = state.settings.language.isRtl,
            onConfigChange = onUpdateAppConfig,
            onExportIosIpa = onExportIosIpa,
            onExportIosWebClip = onExportIosWebClip,
            onExportIosZip = onExportIosZip,
            onExportElectronZip = onExportElectronZip,
            onOpenStoreGuide = {
                showIosDesktopSheet = false
                showFreeStoreGuide = true
            },
            onDismiss = { showIosDesktopSheet = false },
        )
    }

    if (showPwaSheet) {
        PwaSheet(
            projectName = state.projectName,
            config = state.appConfig,
            onInjectPwa = onInjectPwa,
            onExportPwaZip = { saveToDevice -> onExportWebsiteZip(true, saveToDevice) },
            onDismiss = { showPwaSheet = false },
        )
    }

    if (showStorePackDialog) {
        StorePackDialog(
            isGenerating = state.isGeneratingStorePack,
            isOffline = state.isEffectiveOffline,
            isRtl = state.settings.language.isRtl,
            onExportStorePack = onExportStorePack,
            onDismiss = { showStorePackDialog = false },
        )
    }

    if (showFreeStoreGuide) {
        FreeStorePublishGuideDialog(
            isRtl = state.settings.language.isRtl,
            onExportAabProject = {
                showFreeStoreGuide = false
                onExportAndroidZip(true)
            },
            onExportStorePack = {
                showFreeStoreGuide = false
                showStorePackDialog = true
            },
            onExportIosIpa = {
                showFreeStoreGuide = false
                onExportIosIpa(true)
            },
            onExportIosXcodeZip = {
                showFreeStoreGuide = false
                onExportIosZip(true)
            },
            onDismiss = { showFreeStoreGuide = false },
        )
    }

    if (showQrDialog) {
        QrCodeDialog(
            initialUrl = qrUrlOverride ?: state.previewDisplayUrl,
            onCopyUrl = { url ->
                clipboard.setText(AnnotatedString(url))
                onCopiedFeedback()
            },
            onExportQr = onExportQrPng,
            onDismiss = { showQrDialog = false },
        )
    }

    if (showAppShellPreview) {
        AppShellPreviewDialog(
            html = state.effectiveEntryHtml,
            assets = state.assets,
            config = state.appConfig,
            onDismiss = { showAppShellPreview = false },
        )
    }

    if (showFreeWebBuilderPortal) {
        FreeWebBuilderPortalDialog(
            publishedUrl = state.publishedUrl,
            isRtl = state.settings.language.isRtl,
            isOffline = state.isEffectiveOffline,
            onPublishFreeFirst = {
                showFreeWebBuilderPortal = false
                selectedDeployProvider = HostingProvider.FREE_INSTANT
                showWebsiteSheet = true
                onPublishFreeNow()
            },
            onCopyUrl = { url ->
                clipboard.setText(AnnotatedString(url))
                onCopiedFeedback()
            },
            onOpenExternal = onOpenUrl,
            onDismiss = { showFreeWebBuilderPortal = false },
        )
    }
}

@Composable
private fun ExportReadinessCard(
    report: ExportReadinessReport,
    isRtl: Boolean,
    onFixItem: (ReadinessFixType) -> Unit,
    onFixAll: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    var expanded by remember { mutableStateOf(report.failCount > 0 || report.warnCount > 0) }
    val fixableCount = report.items.count {
        it.fixType != ReadinessFixType.NONE && it.fixType != ReadinessFixType.OPEN_ICON_PICKER
    }
    val statusBorder = when {
        report.failCount > 0 -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        report.warnCount > 0 -> ext.warning.copy(alpha = 0.45f)
        else -> ext.success.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusBorder),
        modifier = Modifier.fillMaxWidth().testTag("export_readiness_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (report.failCount == 0) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (report.failCount > 0) MaterialTheme.colorScheme.error else if (report.warnCount > 0) ext.warning else ext.success,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isRtl) "فحص جاهزية التصدير (${report.passCount}/${report.items.size})"
                            else "Pre-Export Readiness (${report.passCount}/${report.items.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val kb = (report.bundleBytes / 1024).coerceAtLeast(1)
                        Text(
                            text = if (isRtl) "ممتاز ${report.passCount} • تنبيه ${report.warnCount} • خطأ ${report.failCount} • $kb KB (${report.assetCount} ملفات)"
                            else "${report.passCount} Pass • ${report.warnCount} Warn • ${report.failCount} Fail • $kb KB (${report.assetCount} files)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = ext.accent,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (fixableCount > 0) {
                        TextButton(
                            onClick = onFixAll,
                            modifier = Modifier.testTag("readiness_fix_all_btn"),
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(16.dp), tint = ext.accent)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isRtl) "إصلاح الكل تلقائياً ($fixableCount)" else "Fix All Automatically ($fixableCount)",
                                color = ext.accent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    report.items.forEach { item ->
                        val tint = when (item.status) {
                            ReadinessStatus.PASS -> ext.success
                            ReadinessStatus.WARN -> ext.warning
                            ReadinessStatus.FAIL -> MaterialTheme.colorScheme.error
                        }
                        val icon = when (item.status) {
                            ReadinessStatus.PASS -> Icons.Rounded.CheckCircle
                            ReadinessStatus.WARN -> Icons.Rounded.WarningAmber
                            ReadinessStatus.FAIL -> Icons.Rounded.ErrorOutline
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isRtl) item.titleAr else item.titleEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isRtl) item.detailAr else item.detailEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (item.fixType != ReadinessFixType.NONE) {
                                TextButton(
                                    onClick = { onFixItem(item.fixType) },
                                    modifier = Modifier.testTag("readiness_fix_${item.id}"),
                                ) {
                                    Text(
                                        text = if (item.fixType == ReadinessFixType.OPEN_ICON_PICKER) {
                                            if (isRtl) "اختيار" else "Pick"
                                        } else {
                                            if (isRtl) "إصلاح" else "Fix"
                                        },
                                        color = ext.accent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
