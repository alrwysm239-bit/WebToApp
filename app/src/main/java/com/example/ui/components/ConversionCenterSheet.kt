package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.converter.AdvancedWebScraper
import com.example.domain.converter.ApkConversionMode
import com.example.domain.converter.AppLinkConverter
import com.example.ui.ApkToHtmlUiState
import com.example.ui.AppLinkUiState
import com.example.ui.ConnectivityStatus
import com.example.ui.ConversionJobState
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConversionCenterSheet(
    initialTab: Int = 0,
    isRtl: Boolean,
    connectivityStatus: ConnectivityStatus,
    manualOfflineMode: Boolean,
    apkState: ApkToHtmlUiState,
    appLinkState: AppLinkUiState,
    conversionJob: ConversionJobState,
    projectName: String,
    apkActions: ConversionApkActions,
    linkActions: ConversionLinkActions,
    pipelineActions: ConversionPipelineActions,
    onDismiss: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var apkSourceTab by remember { mutableIntStateOf(0) } // 0 = File, 1 = Installed App
    var websiteUrlDraft by remember { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "مركز التحويل الشامل" else "Universal Conversion Center",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.importFromAppSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("close_conversion_center_btn"),
                ) {
                    Icon(Icons.Rounded.Close, if (isRtl) "إغلاق" else "Close")
                }
            }

            // Tab Pills
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.Android, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("APK → HTML") },
                    modifier = Modifier.testTag("conv_tab_apk_to_html"),
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.Link, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "رابط تطبيق → HTML" else "App Link → HTML") },
                    modifier = Modifier.testTag("conv_tab_app_link"),
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.SwapHoriz, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "كل المسارات" else "All Pipelines") },
                    modifier = Modifier.testTag("conv_tab_pipelines"),
                )
            }

            ConnectivityHintBanner(
                connectivityStatus = connectivityStatus,
                manualOfflineMode = manualOfflineMode,
            )

            AnimatedVisibility(visible = conversionJob.isRunning || apkState.isWorking || appLinkState.isWorking) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.accent.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = conversionJob.stageLabel.ifBlank {
                                if (isRtl) "جاري المعالجة..." else "Processing..."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = ext.accent,
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // TAB 0: APK / Installed App -> HTML
                    OwnershipAndDisclosureCard(
                        ownershipConfirmed = apkState.ownershipConfirmed,
                        ownershipKind = apkState.ownershipKind,
                        onSetOwnership = apkActions.onSetOwnership,
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isRtl) "تحويل وفحص تطبيق أندرويد (3 مستويات للدقة)" else "Android App Inspection & HTML Converter (3 Accuracy Tiers)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.accent,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = apkSourceTab == 0,
                                    onClick = { apkSourceTab = 0 },
                                    leadingIcon = { Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.sourceApkFileTab) },
                                    modifier = Modifier.testTag("apk_source_file_tab"),
                                )
                                FilterChip(
                                    selected = apkSourceTab == 1,
                                    onClick = {
                                        apkSourceTab = 1
                                        if (!apkState.installedAppsLoaded) apkActions.onLoadInstalledApps(false)
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Apps, null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.installedAppsTitle) },
                                    modifier = Modifier.testTag("apk_source_installed_tab"),
                                )
                            }

                            if (!apkState.ownershipConfirmed) {
                                Text(
                                    text = strings.ownershipMustConfirmHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.warning,
                                )
                            }

                            if (apkSourceTab == 0) {
                                Button(
                                    onClick = apkActions.onPickApkClick,
                                    enabled = apkState.ownershipConfirmed && !apkState.isWorking,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pick_apk_file_button"),
                                ) {
                                    Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (apkState.result == null) {
                                            strings.pickApkBundleBtn
                                        } else {
                                            "${strings.pickApkBundleBtn} (${apkState.result.fileName})"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                InstalledAppsPickerSection(
                                    isRtl = isRtl,
                                    ownershipConfirmed = apkState.ownershipConfirmed,
                                    installedApps = apkState.installedApps,
                                    isLoading = apkState.isLoadingInstalledApps,
                                    onRefresh = { apkActions.onLoadInstalledApps(true) },
                                    onSelectApp = apkActions.onInspectInstalledApp,
                                )
                            }

                            apkState.error?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isRtl) "وضع التحويل (Conversion Mode)" else "Conversion Mode",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    ApkConversionMode.entries.forEach { mode ->
                        val selected = apkState.selectedMode == mode
                        Surface(
                            onClick = { apkActions.onSelectApkMode(mode) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ext.accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.background,
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) ext.accent else ext.cardBorder),
                            modifier = Modifier.fillMaxWidth().testTag("apk_mode_${mode.key}"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (isRtl) mode.titleAr else mode.titleEn,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) ext.accent else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isRtl) mode.descAr else mode.descEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    apkState.result?.let { res ->
                        ApkInspectionReportSection(
                            res = res,
                            apkState = apkState,
                            isRtl = isRtl,
                            manualOfflineMode = manualOfflineMode,
                            actions = apkActions,
                            onCopyText = onCopyText,
                        )
                    }
                }

                1 -> {
                    // TAB 1: APP LINK -> HTML
                    OwnershipAndDisclosureCard(
                        ownershipConfirmed = apkState.ownershipConfirmed,
                        ownershipKind = apkState.ownershipKind,
                        onSetOwnership = apkActions.onSetOwnership,
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isRtl) "تحويل رابط تطبيق أو موقع إلى صفحة HTML" else "Convert App or Web Link to HTML Project",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.accent,
                            )

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = appLinkState.urlInput,
                                    onValueChange = linkActions.onUpdateAppLinkUrl,
                                    label = { Text("https://play.google.com/store/apps/details?id=...") },
                                    singleLine = true,
                                    isError = appLinkState.urlInput.isNotBlank() && !AppLinkConverter.isValidHttpUrl(appLinkState.urlInput),
                                    modifier = Modifier.fillMaxWidth().testTag("app_link_url_input"),
                                )
                            }

                            if (appLinkState.urlInput.isNotBlank() && !AppLinkConverter.isValidHttpUrl(appLinkState.urlInput)) {
                                Text(
                                    text = strings.urlMustStartHttp,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            // Advanced Analysis (WebView + JS Hydration) Switch
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = strings.advancedWebAnalysisLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = strings.advancedWebAnalysisDesc,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = appLinkState.advancedMode,
                                            onCheckedChange = linkActions.onToggleAdvancedMode,
                                            modifier = Modifier.testTag("app_link_advanced_switch"),
                                        )
                                    }

                                    AnimatedVisibility(visible = appLinkState.advancedMode) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "${strings.crawlPagesLimitLabel}:",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            listOf(1, 2, 3).forEach { count ->
                                                FilterChip(
                                                    selected = appLinkState.crawlMaxPages == count,
                                                    onClick = { linkActions.onSelectCrawlPages(count) },
                                                    label = { Text("$count") },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            CopyrightNoticeStrip(AdvancedWebScraper.copyrightNotice(isRtl))

                            val linkValid = AppLinkConverter.isValidHttpUrl(appLinkState.urlInput)
                            if (!apkState.ownershipConfirmed) {
                                Text(
                                    text = strings.ownershipMustConfirmHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.warning,
                                )
                            }

                            // NEVER disabled for connectivity checks — ONLY when URL is invalid, ownership unchecked, or actively loading
                            Button(
                                onClick = { linkActions.onAnalyzeAppLink(appLinkState.urlInput, appLinkState.advancedMode) },
                                enabled = apkState.ownershipConfirmed && linkValid && !appLinkState.isWorking,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("analyze_app_link_btn"),
                            ) {
                                Icon(Icons.Rounded.Language, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isRtl) "تحليل الرابط وتوليد صفحة HTML" else "Analyze Link & Generate HTML")
                            }

                            appLinkState.error?.let { err ->
                                LinkErrorDiagnosticCard(
                                    error = err,
                                    technicalDetails = appLinkState.errorDetails,
                                    onRetry = { linkActions.onAnalyzeAppLink(appLinkState.urlInput, appLinkState.advancedMode) },
                                    onCopyDetails = onCopyText,
                                )
                            }
                        }
                    }

                    appLinkState.metadata?.let { meta ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, ext.success.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("app_link_result_card"),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(meta.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${if (isRtl) meta.kind.labelAr else meta.kind.labelEn} • ${meta.developer}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.accent,
                                )
                                if (appLinkState.usedAdvancedScrape) {
                                    val sizeKb = (appLinkState.totalCapturedBytes / 1024L).coerceAtLeast(1L)
                                    Text(
                                        text = if (isRtl) {
                                            "التحليل المتقدم: ${appLinkState.pagesCaptured} صفحات • ${appLinkState.scrapedAssets.size} أصول ($sizeKb KB)"
                                        } else {
                                            "Advanced Capture: ${appLinkState.pagesCaptured} pages • ${appLinkState.scrapedAssets.size} assets ($sizeKb KB)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.success,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = meta.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.warning.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = meta.noticeBanner,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (meta.requiresLocalApkForCodeInspection) {
                                            TextButton(
                                                onClick = { selectedTab = 0 },
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("switch_to_apk_tab_btn"),
                                            ) {
                                                Text(if (isRtl) "اختيار ملف APK من الجهاز للفحص ←" else "Pick Local .apk for Deep Inspection →")
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = linkActions.onConvertAppLinkToProject,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apply_app_link_project_btn"),
                                ) {
                                    Icon(Icons.Rounded.Code, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isRtl) "فتح صفحة الموقع في المحرر" else "Open Generated Site in Editor")
                                }
                            }
                        }
                    }
                }

                else -> {
                    // TAB 2: UNIVERSAL CONVERSION PIPELINES
                    OwnershipAndDisclosureCard(
                        ownershipConfirmed = apkState.ownershipConfirmed,
                        ownershipKind = apkState.ownershipKind,
                        onSetOwnership = apkActions.onSetOwnership,
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isRtl) "استيراد موقع ويب مباشرة (Website URL → HTML)" else "Website URL → Editable HTML Project",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = websiteUrlDraft,
                                    onValueChange = { websiteUrlDraft = it },
                                    label = { Text("https://example.com") },
                                    singleLine = true,
                                    isError = websiteUrlDraft.isNotBlank() && !AppLinkConverter.isValidHttpUrl(websiteUrlDraft),
                                    modifier = Modifier.fillMaxWidth().testTag("conv_website_url_input"),
                                )
                            }
                            if (websiteUrlDraft.isNotBlank() && !AppLinkConverter.isValidHttpUrl(websiteUrlDraft)) {
                                Text(
                                    text = strings.urlMustStartHttp,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = strings.advancedWebAnalysisLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Switch(
                                    checked = appLinkState.advancedMode,
                                    onCheckedChange = linkActions.onToggleAdvancedMode,
                                )
                            }
                            val websiteUrlValid = AppLinkConverter.isValidHttpUrl(websiteUrlDraft)
                            if (!apkState.ownershipConfirmed) {
                                Text(
                                    text = strings.ownershipMustConfirmHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.warning,
                                )
                            }
                            // NEVER disabled for offline checks!
                            OutlinedButton(
                                onClick = { linkActions.onConvertWebsiteUrl(websiteUrlDraft, appLinkState.advancedMode) },
                                enabled = apkState.ownershipConfirmed && websiteUrlValid && !conversionJob.isRunning,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("conv_website_url_btn"),
                            ) {
                                Text(if (isRtl) "استيراد الموقع كمشروع HTML" else "Import Website as HTML Project")
                            }

                            appLinkState.error?.let { err ->
                                LinkErrorDiagnosticCard(
                                    error = err,
                                    technicalDetails = appLinkState.errorDetails,
                                    onRetry = { linkActions.onConvertWebsiteUrl(websiteUrlDraft, appLinkState.advancedMode) },
                                    onCopyDetails = onCopyText,
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isRtl) "مسارات التحويل السريعة للمشروع النشط ($projectName)" else "Quick Pipelines for Active Project ($projectName)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PipelineTile(if (isRtl) "HTML → APK مباشر" else "HTML → APK", Icons.Rounded.Android, pipelineActions.onQuickBuildApk, "pipeline_html_to_apk")
                        PipelineTile(if (isRtl) "HTML → تطبيق PWA" else "HTML → PWA", Icons.Rounded.InstallMobile, pipelineActions.onQuickExportPwa, "pipeline_html_to_pwa")
                        PipelineTile(if (isRtl) "HTML → ملف واحد" else "Single HTML", Icons.Rounded.Html, pipelineActions.onQuickExportSingleHtml, "pipeline_single_html")
                        PipelineTile(if (isRtl) "المشروع → ZIP" else "Project → ZIP", Icons.Rounded.FolderZip, pipelineActions.onQuickExportZip, "pipeline_project_to_zip")
                        PipelineTile(if (isRtl) "استيراد ZIP → مشروع" else "ZIP → Project", Icons.Rounded.UploadFile, pipelineActions.onImportZipClick, "pipeline_zip_to_project")
                        PipelineTile(if (isRtl) "HTML → نشر فوري" else "HTML → Live Site", Icons.Rounded.Public, pipelineActions.onQuickPublishSite, "pipeline_html_to_publish")
                        PipelineTile(if (isRtl) "نسخ ZIP قابلة للاستعادة" else "Full Project Share ZIP", Icons.Rounded.FolderZip, pipelineActions.onExportProjectZipClick, "pipeline_share_zip")
                        PipelineTile("APK → HTML", Icons.Rounded.SwapHoriz, { selectedTab = 0 }, "pipeline_apk_to_html")
                        PipelineTile(if (isRtl) "رابط تطبيق → HTML" else "App Link → HTML", Icons.Rounded.Link, { selectedTab = 1 }, "pipeline_link_to_html")
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun PipelineTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    val ext = LocalWebForgeColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.heightIn(min = 48.dp).testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, title, tint = ext.accent, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
