package com.example.ui.components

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppExportConfig
import com.example.data.model.ProjectAsset
import com.example.data.model.ProjectType
import com.example.data.model.formatByteSize
import com.example.domain.security.BiometricAuthHelper
import com.example.domain.security.BiometricStatus
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeneratedAppSettingsSheet(
    projectName: String,
    appConfig: AppExportConfig,
    assets: List<ProjectAsset>,
    isRtl: Boolean,
    onDismiss: () -> Unit,
    onUpdateConfig: (AppExportConfig) -> Unit,
    onOpenPdfAsset: (ProjectAsset) -> Unit,
    onOpenPdfInWebOffice: (ProjectAsset) -> Unit,
    onSharePdfAsset: (ProjectAsset) -> Unit,
    onDeleteAsset: (String) -> Unit,
    onImportPdfClick: () -> Unit,
    onConvertProjectHtmlToPdf: (saveToAssets: Boolean) -> Unit,
    onCreateCustomPdf: (title: String, body: String, saveToAssets: Boolean) -> Unit,
    onOpenFullExportConfig: () -> Unit,
    onNotifyMessage: (String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val strings = LocalStrings.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activity = remember(context) { BiometricAuthHelper.findFragmentActivity(context) }
    val capability = remember(context) { BiometricAuthHelper.checkBiometricCapability(context) }

    var newPageRoute by remember { mutableStateOf("") }
    var showCreatePdfDialog by remember { mutableStateOf(false) }
    var customPdfTitle by remember { mutableStateOf(projectName.ifBlank { "Document" }) }
    var customPdfBody by remember { mutableStateOf("") }

    val pdfAssets = remember(assets) {
        assets.filter {
            it.path.endsWith(".pdf", ignoreCase = true) ||
                it.mimeType.equals("application/pdf", ignoreCase = true)
        }
    }
    val htmlAssetPages = remember(assets) {
        assets.filter { it.path.endsWith(".html", ignoreCase = true) }
            .map { it.path.substringAfterLast('/') }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("generated_app_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "إعدادات التطبيق والموقع المُولّد" else "Generated App & Site Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = projectName.ifBlank { appConfig.appName },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // 1. Project Type & Identity
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isRtl) "نوع المشروع وهوية الإصدار" else "Project Classification & Identity",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = appConfig.projectType == ProjectType.APP,
                            onClick = { onUpdateConfig(appConfig.copy(projectType = ProjectType.APP)) },
                            leadingIcon = { Icon(Icons.Rounded.Android, null, Modifier.size(16.dp)) },
                            label = { Text(if (isRtl) "تطبيق أندرويد" else "Android App", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("project_type_app_chip"),
                        )
                        FilterChip(
                            selected = appConfig.projectType == ProjectType.WEBSITE,
                            onClick = { onUpdateConfig(appConfig.copy(projectType = ProjectType.WEBSITE)) },
                            leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(16.dp)) },
                            label = { Text(if (isRtl) "موقع ويب" else "Website", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("project_type_site_chip"),
                        )
                    }
                    OutlinedTextField(
                        value = appConfig.appName,
                        onValueChange = { onUpdateConfig(appConfig.copy(appName = it)) },
                        label = { Text(if (isRtl) "اسم التطبيق / الموقع" else "App / Site Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = appConfig.packageName,
                        onValueChange = { onUpdateConfig(appConfig.copy(packageName = it.trim())) },
                        label = { Text("Package ID (com.example.app)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 2. Per-Project Biometric / Fingerprint Lock (ONLY inside Generated App)
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (appConfig.biometricLockEnabled) ext.accent.copy(alpha = 0.65f) else ext.cardBorder,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("generated_biometric_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Fingerprint, null, tint = ext.accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isRtl) "قفل البصمة للتطبيق المُولّد" else "Generated App Biometric Lock",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isRtl) "يعمل داخل APK ومشروع Android المصدّر فقط — لا يقفل WebForge"
                                    else "Runs inside exported APK / Android app only — never locks WebForge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = appConfig.biometricLockEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateConfig(
                                    appConfig.copy(
                                        webToApp = appConfig.webToApp.copy(biometricLockEnabled = enabled),
                                    ),
                                )
                            },
                            modifier = Modifier.testTag("generated_biometric_switch"),
                        )
                    }

                    AnimatedVisibility(visible = appConfig.biometricLockEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider(color = ext.cardBorder)
                            Text(
                                text = if (isRtl) "متى يُطلب التحقق بالبصمة؟" else "Biometric Trigger Scope",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = appConfig.biometricTriggerMode != "pages",
                                    onClick = {
                                        onUpdateConfig(
                                            appConfig.copy(
                                                webToApp = appConfig.webToApp.copy(biometricTriggerMode = "launch"),
                                            ),
                                        )
                                    },
                                    label = { Text(if (isRtl) "عند فتح التطبيق" else "On App Launch", maxLines = 1) },
                                    modifier = Modifier.weight(1f).testTag("bio_mode_launch_chip"),
                                )
                                FilterChip(
                                    selected = appConfig.biometricTriggerMode == "pages",
                                    onClick = {
                                        onUpdateConfig(
                                            appConfig.copy(
                                                webToApp = appConfig.webToApp.copy(biometricTriggerMode = "pages"),
                                            ),
                                        )
                                    },
                                    label = { Text(if (isRtl) "صفحات محمية" else "Protected Pages", maxLines = 1) },
                                    modifier = Modifier.weight(1f).testTag("bio_mode_pages_chip"),
                                )
                            }

                            if (appConfig.biometricTriggerMode == "pages") {
                                Text(
                                    text = if (isRtl) "الصفحات أو المسارات المحمية (مثال: admin.html أو #wallet):"
                                    else "Protected pages or hash routes (e.g. admin.html, #wallet):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val quickSuggestions = (listOf("#admin", "#wallet", "#profile") + htmlAssetPages)
                                    .distinct()
                                    .filterNot { it in appConfig.biometricProtectedPages }
                                if (quickSuggestions.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        quickSuggestions.take(6).forEach { suggestion ->
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    onUpdateConfig(
                                                        appConfig.copy(
                                                            webToApp = appConfig.webToApp.copy(
                                                                biometricProtectedPages = appConfig.biometricProtectedPages + suggestion,
                                                            ),
                                                        ),
                                                    )
                                                },
                                                label = { Text("+ $suggestion", maxLines = 1) },
                                            )
                                        }
                                    }
                                }
                                if (appConfig.biometricProtectedPages.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        appConfig.biometricProtectedPages.forEach { page ->
                                            InputChip(
                                                selected = true,
                                                onClick = {
                                                    onUpdateConfig(
                                                        appConfig.copy(
                                                            webToApp = appConfig.webToApp.copy(
                                                                biometricProtectedPages = appConfig.biometricProtectedPages - page,
                                                            ),
                                                        ),
                                                    )
                                                },
                                                label = { Text(page, maxLines = 1) },
                                                trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) },
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = newPageRoute,
                                        onValueChange = { newPageRoute = it },
                                        placeholder = { Text("#admin or dashboard.html") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        enabled = newPageRoute.trim().isNotEmpty(),
                                        onClick = {
                                            val clean = newPageRoute.trim()
                                            if (clean !in appConfig.biometricProtectedPages) {
                                                onUpdateConfig(
                                                    appConfig.copy(
                                                        webToApp = appConfig.webToApp.copy(
                                                            biometricProtectedPages = appConfig.biometricProtectedPages + clean,
                                                        ),
                                                    ),
                                                )
                                            }
                                            newPageRoute = ""
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = appConfig.appLockTitle,
                                onValueChange = {
                                    onUpdateConfig(
                                        appConfig.copy(webToApp = appConfig.webToApp.copy(appLockTitle = it)),
                                    )
                                },
                                label = { Text(if (isRtl) "عنوان شاشة البصمة" else "Biometric Prompt Title") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = appConfig.biometricBackupPin,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(8)
                                    onUpdateConfig(
                                        appConfig.copy(webToApp = appConfig.webToApp.copy(biometricBackupPin = digits)),
                                    )
                                },
                                label = { Text(if (isRtl) "رمز PIN احتياطي للتطبيق (4-8 أرقام)" else "Generated App Backup PIN (4-8 digits)") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (isRtl) "السماح بقفل شاشة الهاتف كبديل" else "Allow device screen lock fallback",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = appConfig.biometricAllowDeviceCredential,
                                    onCheckedChange = { allow ->
                                        onUpdateConfig(
                                            appConfig.copy(webToApp = appConfig.webToApp.copy(biometricAllowDeviceCredential = allow)),
                                        )
                                    },
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    if (activity == null) {
                                        onNotifyMessage(if (isRtl) "تعذر العثور على النشاط الحالي" else "No activity available")
                                        return@OutlinedButton
                                    }
                                    if (capability.status == BiometricStatus.NONE_ENROLLED) {
                                        BiometricAuthHelper.openBiometricEnrollSettings(context)
                                        return@OutlinedButton
                                    }
                                    BiometricAuthHelper.launchBiometricPrompt(
                                        activity = activity,
                                        title = appConfig.appLockTitle.ifBlank { appConfig.appName },
                                        subtitle = if (isRtl) "معاينة حية لبصمة التطبيق المُولّد" else "Live preview of generated app biometric prompt",
                                        negativeButtonText = if (isRtl) "إلغاء" else "Cancel",
                                        allowDeviceCredentialOnly = appConfig.biometricAllowDeviceCredential && capability.hasDeviceCredential,
                                        onSuccess = {
                                            onNotifyMessage(if (isRtl) "تم التحقق من البصمة بنجاح ✓" else "Biometric verified ✓")
                                        },
                                        onError = { _, msg ->
                                            onNotifyMessage(msg)
                                        },
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("test_generated_biometric_btn"),
                            ) {
                                Icon(Icons.Rounded.Fingerprint, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (capability.status == BiometricStatus.NONE_ENROLLED) {
                                        if (isRtl) "إعداد بصمة في الجهاز أولاً" else "Enroll Device Biometric"
                                    } else {
                                        if (isRtl) "اختبار نافذة البصمة الآن" else "Test Biometric Prompt Now"
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 3. Per-Project Web Office PDF Suite
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (appConfig.webOfficePdfEnabled) ext.success.copy(alpha = 0.65f) else ext.cardBorder,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("generated_weboffice_pdf_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PictureAsPdf, null, tint = ext.success, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isRtl) "أدوات PDF — Web Office للمشروع" else "Project Web Office PDF Suite",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isRtl) "عرض، تحويل، طباعة، مشاركة وحفظ PDF داخل هذا المشروع والتطبيق المصدّر"
                                    else "View, convert, print, share & save PDF inside this project and exported app",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = appConfig.webOfficePdfEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateConfig(
                                    appConfig.copy(
                                        webToApp = appConfig.webToApp.copy(
                                            webOfficePdfEnabled = enabled,
                                            printPdfEnabled = enabled,
                                        ),
                                    ),
                                )
                            },
                            modifier = Modifier.testTag("generated_pdf_suite_switch"),
                        )
                    }

                    AnimatedVisibility(visible = appConfig.webOfficePdfEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = ext.cardBorder)
                            PdfOptionSwitch(
                                label = if (isRtl) "عرض وفتح ملفات PDF" else "View & Open PDF Files",
                                checked = appConfig.pdfAllowView,
                                onCheckedChange = {
                                    onUpdateConfig(appConfig.copy(webToApp = appConfig.webToApp.copy(pdfAllowView = it)))
                                },
                            )
                            PdfOptionSwitch(
                                label = if (isRtl) "تكبير وتنقل بين الصفحات" else "Page Navigation & Zoom",
                                checked = appConfig.pdfAllowZoomNav,
                                onCheckedChange = {
                                    onUpdateConfig(appConfig.copy(webToApp = appConfig.webToApp.copy(pdfAllowZoomNav = it)))
                                },
                            )
                            PdfOptionSwitch(
                                label = if (isRtl) "تحويل صفحات HTML والمستندات إلى PDF" else "Convert HTML & Docs to PDF",
                                checked = appConfig.pdfAllowConvert,
                                onCheckedChange = {
                                    onUpdateConfig(appConfig.copy(webToApp = appConfig.webToApp.copy(pdfAllowConvert = it)))
                                },
                            )
                            PdfOptionSwitch(
                                label = if (isRtl) "مشاركة ملفات PDF" else "Share PDF Files",
                                checked = appConfig.pdfAllowShare,
                                onCheckedChange = {
                                    onUpdateConfig(appConfig.copy(webToApp = appConfig.webToApp.copy(pdfAllowShare = it)))
                                },
                            )
                            PdfOptionSwitch(
                                label = if (isRtl) "تنزيل وحفظ نسخة محلية" else "Download & Save PDF Copy",
                                checked = appConfig.pdfAllowDownload,
                                onCheckedChange = {
                                    onUpdateConfig(appConfig.copy(webToApp = appConfig.webToApp.copy(pdfAllowDownload = it)))
                                },
                            )

                            Text(
                                text = strings.pdfViewerModeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val normalizedPdfMode = when (appConfig.pdfDefaultViewerMode.lowercase()) {
                                "internal" -> "internal"
                                "system", "ask" -> "ask"
                                else -> "external"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "external" to strings.pdfModeExternalLabel,
                                    "internal" to strings.pdfModeInternalLabel,
                                    "ask" to strings.pdfModeAskLabel,
                                ).forEach { (key, lbl) ->
                                    FilterChip(
                                        selected = normalizedPdfMode == key,
                                        onClick = {
                                            onUpdateConfig(
                                                appConfig.copy(
                                                    webToApp = appConfig.webToApp.copy(pdfDefaultViewerMode = key),
                                                ),
                                            )
                                        },
                                        label = { Text(lbl, maxLines = 1) },
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ext.cardBorder)
                    // Real HTML/Text-to-PDF conversion tools for this project
                    Text(
                        text = if (isRtl) "محول Web Office إلى PDF ومكتبة المستندات (${pdfAssets.size})"
                        else "Web Office PDF Converter & Project Docs (${pdfAssets.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.accent,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onConvertProjectHtmlToPdf(true) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("convert_project_html_to_pdf_btn"),
                        ) {
                            Icon(Icons.Rounded.Print, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRtl) "تحويل الصفحة لـ PDF" else "HTML → PDF",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = { onConvertProjectHtmlToPdf(false) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Download, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRtl) "تنزيل PDF" else "Save PDF",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showCreatePdfDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Description, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRtl) "إنشاء مستند PDF" else "New Text PDF",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onImportPdfClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.UploadFile, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRtl) "استيراد PDF" else "Import PDF",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (pdfAssets.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pdfAssets.forEach { pdf ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Icon(Icons.Rounded.PictureAsPdf, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = pdf.path.substringAfterLast('/'),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = formatByteSize(pdf.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            TextButton(onClick = { onOpenPdfAsset(pdf) }) {
                                                Text(if (isRtl) "عرض" else "View", maxLines = 1)
                                            }
                                            TextButton(onClick = { onOpenPdfInWebOffice(pdf) }) {
                                                Icon(Icons.Rounded.OpenInNew, null, Modifier.size(14.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text("Web Office", maxLines = 1)
                                            }
                                            IconButton(onClick = { onSharePdfAsset(pdf) }) {
                                                Icon(Icons.Rounded.Share, contentDescription = "Share PDF", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { onDeleteAsset(pdf.path) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete PDF", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            GradientButton(
                text = if (isRtl) "إعدادات التصدير المتقدمة والبناء (APK / ZIP)" else "Advanced Build & APK / ZIP Export",
                icon = Icons.Rounded.RocketLaunch,
                onClick = {
                    onDismiss()
                    onOpenFullExportConfig()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "open_full_export_from_generated_settings_btn",
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showCreatePdfDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePdfDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isRtl) "إنشاء مستند PDF عبر Web Office" else "Create PDF via Web Office",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customPdfTitle,
                        onValueChange = { customPdfTitle = it },
                        label = { Text(if (isRtl) "عنوان المستند" else "Document Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = customPdfBody,
                        onValueChange = { customPdfBody = it },
                        label = { Text(if (isRtl) "محتوى المستند (يدعم العربية والعناوين #)" else "Content (supports headings #)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = customPdfTitle.isNotBlank() && customPdfBody.isNotBlank(),
                    onClick = {
                        showCreatePdfDialog = false
                        onCreateCustomPdf(customPdfTitle.trim(), customPdfBody, true)
                    },
                ) {
                    Text(if (isRtl) "إنشاء وحفظ بالمشروع" else "Create & Add to Project", fontWeight = FontWeight.Bold, color = ext.accent)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = customPdfTitle.isNotBlank() && customPdfBody.isNotBlank(),
                    onClick = {
                        showCreatePdfDialog = false
                        onCreateCustomPdf(customPdfTitle.trim(), customPdfBody, false)
                    },
                ) {
                    Text(if (isRtl) "حفظ كملف" else "Save File")
                }
            },
        )
    }
}

@Composable
private fun PdfOptionSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
