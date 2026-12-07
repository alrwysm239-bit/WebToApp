package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectType
import com.example.domain.converter.ApkConversionMode
import com.example.domain.converter.ApkInspectionResult
import com.example.domain.converter.AppImportTier
import com.example.domain.converter.InstalledAppEntry
import com.example.ui.ApkToHtmlUiState
import com.example.ui.ConnectivityStatus
import com.example.ui.OwnershipKind
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors

@Immutable
data class ConversionApkActions(
    val onPickApkClick: () -> Unit,
    val onLoadInstalledApps: (Boolean) -> Unit,
    val onInspectInstalledApp: (String) -> Unit,
    val onSetOwnership: (Boolean, OwnershipKind) -> Unit,
    val onSelectApkMode: (ApkConversionMode) -> Unit,
    val onPickApkScreenshotsClick: () -> Unit,
    val onRemoveApkScreenshotAt: (Int) -> Unit,
    val onClearApkScreenshots: () -> Unit,
    val onUpdateApkNotes: (String) -> Unit,
    val onRebuildApkUiWithAi: () -> Unit,
    val onApplyApkToEditor: (ProjectType) -> Unit,
    val onApplyApkAndPreview: () -> Unit,
)

@Immutable
data class ConversionLinkActions(
    val onUpdateAppLinkUrl: (String) -> Unit,
    val onToggleAdvancedMode: (Boolean) -> Unit,
    val onSelectCrawlPages: (Int) -> Unit,
    val onAnalyzeAppLink: (String, Boolean) -> Unit,
    val onConvertAppLinkToProject: () -> Unit,
    val onConvertWebsiteUrl: (String, Boolean) -> Unit,
)

@Immutable
data class ConversionPipelineActions(
    val onQuickExportSingleHtml: () -> Unit,
    val onQuickExportZip: () -> Unit,
    val onQuickExportPwa: () -> Unit,
    val onQuickBuildApk: () -> Unit,
    val onQuickPublishSite: () -> Unit,
    val onImportZipClick: () -> Unit,
    val onExportProjectZipClick: () -> Unit,
)

@Composable
internal fun ConnectivityHintBanner(
    connectivityStatus: ConnectivityStatus,
    manualOfflineMode: Boolean,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val (icon, text, tint) = when {
        manualOfflineMode -> Triple(Icons.Rounded.CloudOff, strings.offlineBannerTitle, ext.warning)
        connectivityStatus == ConnectivityStatus.ONLINE -> Triple(Icons.Rounded.CloudDone, strings.connStatusOnlineHint, ext.success)
        connectivityStatus == ConnectivityStatus.OFFLINE -> Triple(Icons.Rounded.CloudOff, strings.connStatusOfflineHint, ext.warning)
        else -> Triple(Icons.Rounded.HelpOutline, strings.connStatusUnknownHint, ext.accent)
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("connectivity_hint_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = text, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OwnershipAndDisclosureCard(
    ownershipConfirmed: Boolean,
    ownershipKind: OwnershipKind,
    onSetOwnership: (Boolean, OwnershipKind) -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val borderTint = if (ownershipConfirmed) ext.success.copy(alpha = 0.45f) else ext.warning.copy(alpha = 0.5f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, borderTint),
        modifier = Modifier.fillMaxWidth().testTag("ownership_declaration_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = strings.ownershipRequiredTitle,
                    tint = if (ownershipConfirmed) ext.success else ext.warning,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = strings.ownershipRequiredTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OwnershipKind.entries.forEach { kind ->
                    val label = when (kind) {
                        OwnershipKind.MY_APP -> strings.ownershipMyApp
                        OwnershipKind.LICENSED -> strings.ownershipLicensed
                        OwnershipKind.OPEN_SOURCE -> strings.ownershipOpenSource
                    }
                    FilterChip(
                        selected = ownershipKind == kind,
                        onClick = { onSetOwnership(ownershipConfirmed, kind) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("ownership_kind_${kind.name.lowercase()}"),
                    )
                }
            }

            Surface(
                onClick = { onSetOwnership(!ownershipConfirmed, ownershipKind) },
                shape = RoundedCornerShape(12.dp),
                color = if (ownershipConfirmed) ext.success.copy(alpha = 0.08f) else ext.warning.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ownership_confirm_checkbox_row"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Checkbox(
                        checked = ownershipConfirmed,
                        onCheckedChange = { checked -> onSetOwnership(checked, ownershipKind) },
                        modifier = Modifier.testTag("ownership_confirm_checkbox"),
                    )
                    Text(
                        text = strings.ownershipConfirmCheckbox,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.accent.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = strings.tierDisclosureNotice, tint = ext.accent, modifier = Modifier.size(15.dp))
                    Text(
                        text = strings.tierDisclosureNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LinkErrorDiagnosticCard(
    error: String,
    technicalDetails: String?,
    onRetry: () -> Unit,
    onCopyDetails: (String) -> Unit,
) {
    val strings = LocalStrings.current
    var showDetails by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("link_error_diagnostic_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = error,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("link_error_retry_btn"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = strings.retryAction, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.retryAction, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val payload = buildString {
                            appendLine(error)
                            if (!technicalDetails.isNullOrBlank()) {
                                appendLine("---")
                                appendLine(technicalDetails)
                            }
                        }
                        onCopyDetails(payload)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("link_error_copy_btn"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyErrorDetailsBtn, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.copyErrorDetailsBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (!technicalDetails.isNullOrBlank()) {
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (showDetails) "▲ Technical Details" else "▼ Technical Details")
                }
                AnimatedVisibility(visible = showDetails) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = technicalDetails,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CopyrightNoticeStrip(noticeText: String) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.warning.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Copyright, contentDescription = strings.copyrightNoticeLabel, tint = ext.warning, modifier = Modifier.size(15.dp))
            Text(
                text = noticeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun InstalledAppsPickerSection(
    isRtl: Boolean,
    ownershipConfirmed: Boolean,
    installedApps: List<InstalledAppEntry>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onSelectApp: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) installedApps.take(40)
        else installedApps.filter {
            it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }.take(40)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = strings.installedAppsOemNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = strings.searchInstalledAppsHint, modifier = Modifier.size(18.dp)) },
                label = { Text(strings.searchInstalledAppsHint) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("installed_apps_search_input"),
            )
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(48.dp).testTag("refresh_installed_apps_btn"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = strings.loadInstalledAppsBtn)
            }
        }

        if (isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(if (isRtl) "جاري تحميل التطبيقات..." else "Loading installed apps...", style = MaterialTheme.typography.bodySmall)
            }
        } else if (filtered.isEmpty()) {
            Text(
                text = strings.noInstalledAppsFound,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filtered.take(12).forEach { app ->
                    Surface(
                        onClick = { if (ownershipConfirmed) onSelectApp(app.packageName) },
                        enabled = ownershipConfirmed,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("installed_app_${app.packageName}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Android, contentDescription = app.appName, tint = ext.accent, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${app.packageName} • v${app.versionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = String.format("%.1f MB", app.sizeMb),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ApkInspectionReportSection(
    res: ApkInspectionResult,
    apkState: ApkToHtmlUiState,
    isRtl: Boolean,
    manualOfflineMode: Boolean,
    actions: ConversionApkActions,
    onCopyText: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val tierTint = when (res.importTier) {
        AppImportTier.TIER_1_WEB -> ext.success
        AppImportTier.TIER_2_NATIVE_XML -> ext.accent
        AppImportTier.TIER_3_AI_SCREENSHOTS -> ext.warning
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, tierTint.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("apk_inspection_report_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val iconBitmap = remember(res.iconBase64) {
                    res.iconBase64?.let { b64 ->
                        runCatching {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                }
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = res.appName,
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)),
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tierTint.copy(alpha = 0.18f),
                        modifier = Modifier.size(54.dp),
                    ) {
                        Icon(Icons.Rounded.Android, res.appName, tint = tierTint, modifier = Modifier.padding(12.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(res.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${res.packageName} • v${res.versionName} (#${res.versionCode})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tierTint.copy(alpha = 0.14f),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = res.importTier.titleEn, tint = tierTint, modifier = Modifier.size(13.dp))
                            Text(
                                text = if (isRtl) res.importTier.titleAr else res.importTier.titleEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = tierTint,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Text(
                text = if (isRtl) res.importTier.subtitleAr else res.importTier.subtitleEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Analysis Report Metrics Grid
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("apk_metrics_grid"),
            ) {
                MetricChip(strings.metricFramework, res.framework)
                MetricChip(strings.metricScreens, res.screensCount.toString())
                MetricChip(strings.metricXmlLayouts, res.xmlLayoutsCount.toString())
                MetricChip(strings.metricStrings, res.extractedStringsCount.toString())
                MetricChip(strings.metricImagesSvg, "${res.extractedImagesCount} / ${res.extractedSvgCount} / ${res.extractedFontsCount}")
                MetricChip(strings.metricPermissions, res.permissions.size.toString())
            }

            HorizontalDivider(color = ext.cardBorder)

            Text(
                text = res.reportMarkdown,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Tier 3 & AI Screenshot UI Section
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = strings.tier3ApproxBadge, tint = ext.warning, modifier = Modifier.size(16.dp))
                        Text(
                            text = strings.tier3ApproxBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = strings.aiScreenshotDisclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = apkState.notes,
                        onValueChange = actions.onUpdateApkNotes,
                        label = { Text(if (isRtl) "ملاحظات لتصميم الواجهة (اختياري)" else "UI reconstruction notes (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (apkState.screenshots.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            apkState.screenshots.forEachIndexed { idx, shot ->
                                val bmp = remember(shot.base64) {
                                    runCatching {
                                        val b = Base64.decode(shot.base64, Base64.DEFAULT)
                                        BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                                    }.getOrNull()
                                }
                                Box(modifier = Modifier.size(64.dp)) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "Screenshot ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                    }
                                    Surface(
                                        onClick = { actions.onRemoveApkScreenshotAt(idx) },
                                        shape = RoundedCornerShape(99.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.align(Alignment.TopEnd).size(22.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove screenshot ${idx + 1}",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = actions.onPickApkScreenshotsClick,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("apk_attach_screenshot_btn"),
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = strings.attachScreenshotsMultiBtn, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${strings.attachScreenshotsMultiBtn} (${apkState.screenshots.size}/5)")
                        }
                        if (apkState.screenshots.isNotEmpty()) {
                            TextButton(
                                onClick = actions.onClearApkScreenshots,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(if (isRtl) "مسح الكل" else "Clear All")
                            }
                        }
                        if (!manualOfflineMode) {
                            Button(
                                onClick = actions.onRebuildApkUiWithAi,
                                enabled = !apkState.isWorking,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("apk_ai_rebuild_btn"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = strings.tier3GenerateApproximateBtn, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.tier3GenerateApproximateBtn)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { actions.onApplyApkToEditor(ProjectType.WEBSITE) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_open_in_editor_btn"),
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRtl) "فتح في المحرر" else "Open in Editor", maxLines = 1)
                }
                OutlinedButton(
                    onClick = actions.onApplyApkAndPreview,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_preview_btn"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRtl) "معاينة حية" else "Live Preview", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onCopyText(res.entryHtml) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRtl) "نسخ HTML" else "Copy HTML", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onCopyText(res.reportMarkdown) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRtl) "نسخ التقرير" else "Copy Report", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String) {
    val ext = LocalWebForgeColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, ext.cardBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
