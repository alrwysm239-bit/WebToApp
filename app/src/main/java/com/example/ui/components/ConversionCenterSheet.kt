package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectType
import com.example.domain.converter.ApkConversionMode
import com.example.ui.ApkToHtmlUiState
import com.example.ui.AppLinkUiState
import com.example.ui.ConversionJobState
import com.example.ui.theme.LocalWebForgeColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConversionCenterSheet(
    initialTab: Int = 0,
    isRtl: Boolean,
    isOffline: Boolean,
    apkState: ApkToHtmlUiState,
    appLinkState: AppLinkUiState,
    conversionJob: ConversionJobState,
    projectName: String,
    onDismiss: () -> Unit,
    onPickApkClick: () -> Unit,
    onSelectApkMode: (ApkConversionMode) -> Unit,
    onPickApkScreenshotClick: () -> Unit,
    onClearApkScreenshot: () -> Unit,
    onUpdateApkNotes: (String) -> Unit,
    onRebuildApkUiWithAi: () -> Unit,
    onApplyApkToEditor: (ProjectType) -> Unit,
    onApplyApkAndPreview: () -> Unit,
    onUpdateAppLinkUrl: (String) -> Unit,
    onAnalyzeAppLink: (String) -> Unit,
    onConvertAppLinkToProject: () -> Unit,
    onConvertWebsiteUrl: (String) -> Unit,
    onQuickExportSingleHtml: () -> Unit,
    onQuickExportZip: () -> Unit,
    onQuickExportPwa: () -> Unit,
    onQuickBuildApk: () -> Unit,
    onQuickPublishSite: () -> Unit,
    onImportZipClick: () -> Unit,
    onExportProjectZipClick: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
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
                        text = if (isRtl) {
                            "APK ↔ HTML • روابط التطبيقات والمواقع • PWA • ZIP"
                        } else {
                            "APK ↔ HTML • App & Web Links • PWA • ZIP Pipelines"
                        },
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
                    label = { Text(if (isRtl) "APK → HTML" else "APK → HTML") },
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
                    // TAB 0: APK -> HTML
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isRtl) "تحويل وفحص ملف APK على الجهاز" else "On-Device APK Inspection & HTML Converter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.accent,
                            )
                            Text(
                                text = if (isRtl) {
                                    "يقرأ التطبيق ملف AndroidManifest.xml والأيقونة والشهادة ويكتشف نوع التطبيق (WebView / Capacitor / Flutter / React Native / Native)، ثم يستخرج أصول الويب المدمجة أو يعيد بناء واجهة ويب متجاوبة نظيفة."
                                } else {
                                    "Safely inspects AndroidManifest.xml, launcher icon, certificates & framework, then extracts bundled web assets or builds a clean responsive UI reconstruction."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Button(
                                onClick = onPickApkClick,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pick_apk_file_button"),
                            ) {
                                Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (apkState.result == null) {
                                        if (isRtl) "اختيار ملف APK من الجهاز" else "Select .apk File from Device"
                                    } else {
                                        if (isRtl) "اختيار ملف APK آخر (${apkState.result.fileName})" else "Pick Another APK (${apkState.result.fileName})"
                                    },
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

                    // Mode Selector Cards
                    Text(
                        text = if (isRtl) "وضع التحويل (Conversion Mode)" else "Conversion Mode",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    ApkConversionMode.entries.forEach { mode ->
                        val selected = apkState.selectedMode == mode
                        Surface(
                            onClick = { onSelectApkMode(mode) },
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
                        // Inspection Report Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, ext.success.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("apk_inspection_report_card"),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            color = ext.accent.copy(alpha = 0.18f),
                                            modifier = Modifier.size(54.dp),
                                        ) {
                                            Icon(Icons.Rounded.Android, res.appName, tint = ext.accent, modifier = Modifier.padding(12.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = res.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${res.packageName} • v${res.versionName} (#${res.versionCode})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${res.framework} • ${res.extractedAssetCount} ${if (isRtl) "أصل مستخرج" else "extracted assets"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.success,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }

                                HorizontalDivider(color = ext.cardBorder)

                                Text(
                                    text = res.reportMarkdown,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                // Optional screenshot & AI rebuild
                                OutlinedTextField(
                                    value = apkState.notes,
                                    onValueChange = onUpdateApkNotes,
                                    label = { Text(if (isRtl) "ملاحظات لتصميم الواجهة (اختياري)" else "UI reconstruction notes (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onPickApkScreenshotClick,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("apk_attach_screenshot_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (apkState.screenshotAttachment != null) {
                                                if (isRtl) "تم إرفاق لقطة شاشة ✓" else "Screenshot attached ✓"
                                            } else {
                                                if (isRtl) "إرفاق لقطة شاشة للواجهة" else "Attach UI Screenshot"
                                            },
                                        )
                                    }
                                    if (apkState.screenshotAttachment != null) {
                                        TextButton(onClick = onClearApkScreenshot) {
                                            Text(if (isRtl) "إزالة الصورة" else "Remove")
                                        }
                                    }
                                    if (!isOffline) {
                                        OutlinedButton(
                                            onClick = onRebuildApkUiWithAi,
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("apk_ai_rebuild_btn"),
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isRtl) "تحسين الواجهة بالذكاء الاصطناعي" else "Enhance UI with AI")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onApplyApkToEditor(ProjectType.WEBSITE) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_open_in_editor_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Code, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isRtl) "فتح في المحرر" else "Open in Editor", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onApplyApkAndPreview,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_preview_btn"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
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
                                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "نسخ HTML" else "Copy HTML", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onCopyText(res.reportMarkdown) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Info, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "نسخ التقرير" else "Copy Report", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: APP LINK -> HTML
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isRtl) "تحويل رابط تطبيق إلى صفحة HTML / موقع" else "Convert App Link to HTML Showcase / Web App",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.accent,
                            )
                            Text(
                                text = if (isRtl) {
                                    "الصق رابط Google Play أو رابط تحميل APK أو رابط تطبيق ويب عام لتحليل البيانات والصور وتحويله إلى مشروع HTML متجاوب قابل للتعديل والتصدير."
                                } else {
                                    "Paste a Google Play link, direct APK URL, or public web app URL to fetch metadata & screenshots and turn it into an editable HTML project."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = appLinkState.urlInput,
                                    onValueChange = onUpdateAppLinkUrl,
                                    label = { Text("https://play.google.com/store/apps/details?id=...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("app_link_url_input"),
                                )
                            }

                            Button(
                                onClick = { onAnalyzeAppLink(appLinkState.urlInput) },
                                enabled = appLinkState.urlInput.isNotBlank() && !isOffline,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("analyze_app_link_btn"),
                            ) {
                                Icon(Icons.Rounded.Language, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isRtl) "تحليل الرابط وتوليد صفحة HTML" else "Analyze Link & Generate HTML")
                            }

                            if (isOffline) {
                                Text(
                                    text = if (isRtl) "يتطلب تحليل الروابط اتصالاً بالإنترنت." else "Internet connection required to fetch public URL metadata.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.warning,
                                )
                            }

                            appLinkState.error?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                                Text(
                                    text = meta.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${if (isRtl) meta.kind.labelAr else meta.kind.labelEn} • ${meta.developer}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.accent,
                                )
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
                                                modifier = Modifier.testTag("switch_to_apk_tab_btn"),
                                            ) {
                                                Text(if (isRtl) "اختيار ملف APK من الجهاز للفحص ←" else "Pick Local .apk for Deep Inspection →")
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = onConvertAppLinkToProject,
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
                                    modifier = Modifier.fillMaxWidth().testTag("conv_website_url_input"),
                                )
                            }
                            OutlinedButton(
                                onClick = { if (websiteUrlDraft.isNotBlank()) onConvertWebsiteUrl(websiteUrlDraft) },
                                enabled = websiteUrlDraft.isNotBlank() && !isOffline,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("conv_website_url_btn"),
                            ) {
                                Text(if (isRtl) "استيراد الموقع كمشروع HTML" else "Import Website as HTML Project")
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
                        PipelineTile(
                            title = if (isRtl) "HTML → APK مباشر" else "HTML → APK",
                            icon = Icons.Rounded.Android,
                            onClick = onQuickBuildApk,
                            testTag = "pipeline_html_to_apk",
                        )
                        PipelineTile(
                            title = if (isRtl) "HTML → تطبيق PWA" else "HTML → PWA",
                            icon = Icons.Rounded.InstallMobile,
                            onClick = onQuickExportPwa,
                            testTag = "pipeline_html_to_pwa",
                        )
                        PipelineTile(
                            title = if (isRtl) "HTML → ملف واحد" else "Single HTML",
                            icon = Icons.Rounded.Html,
                            onClick = onQuickExportSingleHtml,
                            testTag = "pipeline_single_html",
                        )
                        PipelineTile(
                            title = if (isRtl) "المشروع → ZIP" else "Project → ZIP",
                            icon = Icons.Rounded.FolderZip,
                            onClick = onQuickExportZip,
                            testTag = "pipeline_project_to_zip",
                        )
                        PipelineTile(
                            title = if (isRtl) "استيراد ZIP → مشروع" else "ZIP → Project",
                            icon = Icons.Rounded.UploadFile,
                            onClick = onImportZipClick,
                            testTag = "pipeline_zip_to_project",
                        )
                        PipelineTile(
                            title = if (isRtl) "HTML → نشر فوري" else "HTML → Live Site",
                            icon = Icons.Rounded.Public,
                            onClick = onQuickPublishSite,
                            testTag = "pipeline_html_to_publish",
                        )
                        PipelineTile(
                            title = if (isRtl) "نسخ ZIP قابلة للاستعادة" else "Full Project Share ZIP",
                            icon = Icons.Rounded.FolderZip,
                            onClick = onExportProjectZipClick,
                            testTag = "pipeline_share_zip",
                        )
                        PipelineTile(
                            title = if (isRtl) "APK → HTML" else "APK → HTML",
                            icon = Icons.Rounded.SwapHoriz,
                            onClick = { selectedTab = 0 },
                            testTag = "pipeline_apk_to_html",
                        )
                        PipelineTile(
                            title = if (isRtl) "رابط تطبيق → HTML" else "App Link → HTML",
                            icon = Icons.Rounded.Link,
                            onClick = { selectedTab = 1 },
                            testTag = "pipeline_link_to_html",
                        )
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
