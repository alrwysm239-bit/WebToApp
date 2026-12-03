package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiConfig
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.DiffLine
import com.example.data.model.DiffType
import com.example.data.model.EditorTheme
import com.example.data.model.ProjectSnapshot
import com.example.data.model.ProjectSort
import com.example.data.model.ProjectSummary
import com.example.data.model.ThemeMode
import com.example.data.model.formatByteSize
import com.example.domain.pdf.ExternalPdfOpener
import com.example.domain.security.BiometricAuthHelper
import com.example.domain.security.BiometricErrorKind
import com.example.domain.security.BiometricStatus
import com.example.ui.WebForgeUiState
import com.example.ui.components.AdminControlPanelDialog
import com.example.ui.components.ColorPickerDialog
import com.example.ui.components.GlowingFrameCard
import com.example.ui.components.GradientButton
import com.example.ui.components.OutlinedGlowButton
import com.example.ui.components.ProjectThumbnailImage
import com.example.ui.components.SetBackupPinDialog
import com.example.ui.components.VerifyPinBeforeChangeDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WebForgeAccentPresets
import com.example.ui.theme.accessibleOnColor
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsSettingsScreen(
    state: WebForgeUiState,
    savedProjects: List<ProjectSummary>,
    historySnapshots: List<ProjectSnapshot>,
    pendingOfflineCount: Int,
    cachedOfflineCount: Int,
    onOpenOfflineHistory: (tabIndex: Int) -> Unit,
    onSaveProjectNow: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onReopenProject: (Long) -> Unit,
    onToggleFavorite: (Long, Boolean) -> Unit,
    onDuplicateProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onRestoreSnapshot: (Long) -> Unit,
    onExportBackup: (saveToDevice: Boolean) -> Unit,
    onExportBackupZip: (saveToDevice: Boolean) -> Unit = onExportBackup,
    onImportBackup: () -> Unit,
    onOpenDevicePdf: () -> Unit = {},
    onShareProjectZip: (Long) -> Unit = {},
    onCopyProjectShareLink: (Long) -> Unit = {},
    onLoadSnapshotDiff: suspend (Long) -> Pair<String, List<DiffLine>>? = { null },
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentPresetChange: (Int) -> Unit,
    onCustomAccentChange: (Long?) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAppFontScaleChange: (Float) -> Unit,
    onEditorFontSizeChange: (Int) -> Unit,
    onEditorThemeChange: (EditorTheme) -> Unit,
    onAutoSaveChange: (Boolean) -> Unit,
    onOfflineModeChange: (Boolean) -> Unit,
    onDefaultPdfViewerChange: (String?) -> Unit = {},
    onSetBiometricLockEnabled: (Boolean) -> Unit = {},
    onSetLockOnBackground: (Boolean) -> Unit = {},
    onSetInactivityLockMinutes: (Int) -> Unit = {},
    onSetAllowDeviceCredential: (Boolean) -> Unit = {},
    onSaveBackupPin: (String) -> Unit = {},
    onRemoveBackupPin: () -> Unit = {},
    onVerifyBackupPinOnly: (String) -> Boolean = { false },
    onBiometricPromptActiveChanged: (Boolean) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onOpenDeviceSecuritySettings: () -> Unit = {},
    onClearTokens: () -> Unit,
    onClearAllData: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onNotifyMessage: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val context = LocalContext.current
    val isRtl = state.settings.language.isRtl
    val coroutineScope = rememberCoroutineScope()
    val formatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }

    var searchQuery by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(ProjectSort.RECENT) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var shareTargetProject by remember { mutableStateOf<ProjectSummary?>(null) }
    var snapshotDiffData by remember { mutableStateOf<Triple<Long, String, List<DiffLine>>?>(null) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var enableLockAfterPinSetup by remember { mutableStateOf(false) }
    var pendingPinVerificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun authenticateBeforeSecurityAction(
        subtitleAr: String,
        subtitleEn: String,
        onAuthorized: () -> Unit,
    ) {
        val capability = BiometricAuthHelper.checkBiometricCapability(context)
        val activity = BiometricAuthHelper.findFragmentActivity(context)
        if (activity != null && capability.canAuthenticateWithBiometrics) {
            onBiometricPromptActiveChanged(true)
            val launched = BiometricAuthHelper.launchBiometricPrompt(
                activity = activity,
                title = if (isRtl) "تأكيد الهوية" else "Verify Identity",
                subtitle = if (isRtl) subtitleAr else subtitleEn,
                negativeButtonText = if (state.settings.hasBackupPin) {
                    if (isRtl) "استخدام رمز PIN" else "Use PIN"
                } else {
                    if (isRtl) "إلغاء" else "Cancel"
                },
                allowDeviceCredentialOnly = false,
                onSuccess = {
                    onBiometricPromptActiveChanged(false)
                    onAuthorized()
                },
                onFailedAttempt = {},
                onError = { kind, err ->
                    onBiometricPromptActiveChanged(false)
                    if (kind == BiometricErrorKind.NEGATIVE_BUTTON && state.settings.hasBackupPin) {
                        pendingPinVerificationAction = onAuthorized
                    } else if (kind != BiometricErrorKind.USER_CANCELED && kind != BiometricErrorKind.NEGATIVE_BUTTON) {
                        onNotifyMessage(err.ifBlank { if (isRtl) "فشل التحقق" else "Verification failed" })
                    }
                },
            )
            if (!launched) onBiometricPromptActiveChanged(false)
        } else if (activity != null && capability.hasDeviceCredential && state.settings.allowDeviceCredentialFallback) {
            onBiometricPromptActiveChanged(true)
            val launched = BiometricAuthHelper.launchBiometricPrompt(
                activity = activity,
                title = if (isRtl) "تأكيد الهوية" else "Verify Identity",
                subtitle = if (isRtl) subtitleAr else subtitleEn,
                negativeButtonText = "",
                allowDeviceCredentialOnly = true,
                onSuccess = {
                    onBiometricPromptActiveChanged(false)
                    onAuthorized()
                },
                onError = { kind, err ->
                    onBiometricPromptActiveChanged(false)
                    if (kind != BiometricErrorKind.USER_CANCELED) {
                        if (state.settings.hasBackupPin) {
                            pendingPinVerificationAction = onAuthorized
                        } else {
                            onNotifyMessage(err)
                        }
                    }
                },
            )
            if (!launched) onBiometricPromptActiveChanged(false)
        } else if (state.settings.hasBackupPin) {
            pendingPinVerificationAction = onAuthorized
        } else {
            onAuthorized()
        }
    }

    fun handleBiometricLockToggle(desiredEnabled: Boolean) {
        if (desiredEnabled) {
            val capability = BiometricAuthHelper.checkBiometricCapability(context)
            when {
                capability.canAuthenticateWithBiometrics ||
                    (capability.hasDeviceCredential && state.settings.allowDeviceCredentialFallback) -> {
                    authenticateBeforeSecurityAction(
                        subtitleAr = "تحقق من بصمتك لتفعيل قفل التطبيق",
                        subtitleEn = "Verify your identity to enable App Lock",
                        onAuthorized = { onSetBiometricLockEnabled(true) },
                    )
                }
                state.settings.hasBackupPin -> {
                    onSetBiometricLockEnabled(true)
                }
                else -> {
                    enableLockAfterPinSetup = true
                    showSetPinDialog = true
                    onNotifyMessage(
                        if (isRtl) {
                            "لا توجد بصمة مسجلة حالياً — أنشئ رمز PIN احتياطي أو فعّل البصمة من إعدادات الجهاز"
                        } else {
                            "No biometrics enrolled — set a backup PIN or enroll biometrics in Settings"
                        },
                    )
                }
            }
        } else {
            authenticateBeforeSecurityAction(
                subtitleAr = "تحقق من هويتك لتعطيل قفل التطبيق بالبصمة",
                subtitleEn = "Verify your identity to disable Biometric App Lock",
                onAuthorized = { onSetBiometricLockEnabled(false) },
            )
        }
    }

    val displayedProjects = remember(savedProjects, searchQuery, sortBy) {
        val filtered = savedProjects.filter {
            searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)
        }
        when (sortBy) {
            ProjectSort.RECENT -> filtered.sortedByDescending { it.updatedAt }
            ProjectSort.NAME -> filtered.sortedBy { it.name.lowercase() }
            ProjectSort.SIZE -> filtered.sortedByDescending { it.totalSizeBytes }
            ProjectSort.FAVORITES -> filtered.sortedWith(
                compareByDescending<ProjectSummary> { it.isFavorite }.thenByDescending { it.updatedAt },
            )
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
            // Save & Snapshot
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientButton(
                    text = strings.saveProjectNow,
                    icon = Icons.Rounded.Save,
                    onClick = onSaveProjectNow,
                    modifier = Modifier.weight(1f),
                    testTag = "save_project_now_button",
                )
                OutlinedGlowButton(
                    text = strings.saveSnapshot,
                    icon = Icons.Rounded.BookmarkAdd,
                    onClick = onSaveSnapshot,
                    modifier = Modifier.weight(1f),
                    testTag = "save_snapshot_button",
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ZIP & JSON Multi-Project Backup Export / Import
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedGlowButton(
                    text = if (isRtl) "نسخ احتياطي .zip" else "Backup .zip",
                    icon = Icons.Rounded.Download,
                    onClick = { onExportBackupZip(true) },
                    modifier = Modifier.weight(1f),
                    testTag = "backup_export_zip_button",
                )
                OutlinedGlowButton(
                    text = if (isRtl) "نسخة .json" else "Backup .json",
                    icon = Icons.Rounded.Download,
                    onClick = { onExportBackup(true) },
                    modifier = Modifier.weight(1f),
                    testTag = "backup_export_json_button",
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedGlowButton(
                    text = if (isRtl) "استعادة نسخة احتياطية" else "Restore Backup",
                    icon = Icons.Rounded.UploadFile,
                    onClick = onImportBackup,
                    modifier = Modifier.weight(1f),
                    testTag = "backup_import_button",
                )
                OutlinedGlowButton(
                    text = if (isRtl) "فتح ملف PDF" else "Open PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    onClick = onOpenDevicePdf,
                    modifier = Modifier.weight(1f),
                    testTag = "open_device_pdf_button",
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = strings.savedProjectsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text(strings.searchProjectsHint) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = ext.accent,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedBorderColor = ext.accent,
                    unfocusedBorderColor = ext.cardBorder,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input"),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(sortBy == ProjectSort.RECENT, { sortBy = ProjectSort.RECENT }, { Text(strings.sortRecent) })
                FilterChip(sortBy == ProjectSort.NAME, { sortBy = ProjectSort.NAME }, { Text(strings.sortName) })
                FilterChip(sortBy == ProjectSort.SIZE, { sortBy = ProjectSort.SIZE }, { Text(if (isRtl) "الحجم" else "Size") })
                FilterChip(sortBy == ProjectSort.FAVORITES, { sortBy = ProjectSort.FAVORITES }, { Text("${strings.sortFavorites} ★") })
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                state.isProjectsLoading && savedProjects.isEmpty() -> {
                    GlowingFrameCard(modifier = Modifier.fillMaxWidth(), glowing = false) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ext.accent, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.loadingProjectsMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                displayedProjects.isEmpty() -> {
                    GlowingFrameCard(modifier = Modifier.fillMaxWidth(), glowing = false) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, tint = ext.accent, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = strings.noSavedProjects,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    displayedProjects.forEach { project ->
                        val isActive = project.id == state.activeProjectId
                        Surface(
                            onClick = { onReopenProject(project.id) },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) ext.glowBorder else ext.cardBorder),
                            tonalElevation = if (isActive) 3.dp else 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .testTag("project_card_${project.id}"),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                // Top Header Row: Thumbnail + Full Readable Name + Status Badges
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ProjectThumbnailImage(
                                        projectId = project.id,
                                        projectName = project.name,
                                        initialPath = project.thumbnailPath,
                                        updatedAt = project.updatedAt,
                                        modifier = Modifier.size(72.dp, 54.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = project.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (isActive) {
                                                Surface(
                                                    color = ext.success.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(50.dp),
                                                ) {
                                                    Text(
                                                        text = strings.activeProjectBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ext.success,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (project.isFavorite) {
                                                Surface(
                                                    color = ext.warning.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(50.dp),
                                                ) {
                                                    Text(
                                                        text = "★ ${strings.sortFavorites}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ext.warning,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (project.pdfCount > 0) {
                                                Surface(
                                                    color = Color(0xFFF43F5E).copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(50.dp),
                                                ) {
                                                    Text(
                                                        text = "PDF ×${project.pdfCount}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFFFB7185),
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Clean Metadata Row (Date + File Count + Formatted Size)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                    ) {
                                        Text(
                                            text = formatter.format(Date(project.updatedAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                    ) {
                                        Text(
                                            text = "${project.assetCount + 1} ${strings.assetsCountLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ext.accent.copy(alpha = 0.1f),
                                        border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.25f)),
                                    ) {
                                        Text(
                                            text = formatByteSize(project.totalSizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.accent,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = ext.cardBorder,
                                )

                                // Dedicated Action Bar (Open + Share + Favorite + Duplicate + Delete)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Surface(
                                        onClick = { onReopenProject(project.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isActive) ext.success.copy(alpha = 0.16f) else ext.accent.copy(alpha = 0.16f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isActive) ext.success.copy(alpha = 0.45f) else ext.accent.copy(alpha = 0.45f),
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reopen_project_${project.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FolderOpen,
                                                contentDescription = null,
                                                tint = if (isActive) ext.success else ext.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isActive) {
                                                    if (isRtl) "متابعة" else "Continue"
                                                } else {
                                                    strings.reopenProject
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isActive) ext.success else ext.accent,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        IconButton(
                                            onClick = { shareTargetProject = project },
                                            modifier = Modifier.size(48.dp).testTag("share_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.Share, if (isRtl) "مشاركة" else "Share", tint = ext.accent, modifier = Modifier.size(19.dp))
                                        }
                                        IconButton(
                                            onClick = { onToggleFavorite(project.id, project.isFavorite) },
                                            modifier = Modifier.size(48.dp).testTag("favorite_project_${project.id}"),
                                        ) {
                                            Icon(
                                                imageVector = if (project.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = strings.sortFavorites,
                                                tint = if (project.isFavorite) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDuplicateProject(project.id) },
                                            modifier = Modifier.size(48.dp).testTag("duplicate_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, strings.duplicateProject, tint = ext.accent, modifier = Modifier.size(19.dp))
                                        }
                                        IconButton(
                                            onClick = { onDeleteProject(project.id) },
                                            modifier = Modifier.size(48.dp).testTag("delete_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, strings.deleteProject, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (historySnapshots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, tint = ext.softViolet, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.historySnapshots,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                historySnapshots.forEach { snap ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = snap.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${formatter.format(Date(snap.createdAt))} • ${snap.htmlSizeBytes} B",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    coroutineScope.launch {
                                        val loaded = onLoadSnapshotDiff(snap.id)
                                        if (loaded != null) {
                                            snapshotDiffData = Triple(snap.id, loaded.first, loaded.second)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("compare_snapshot_${snap.id}"),
                            ) {
                                Icon(Icons.Rounded.CompareArrows, null, Modifier.size(16.dp), tint = ext.softViolet)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isRtl) "مقارنة" else "Diff", color = ext.softViolet)
                            }
                            TextButton(onClick = { onRestoreSnapshot(snap.id) }) {
                                Icon(Icons.Rounded.Restore, null, Modifier.size(16.dp), tint = ext.accent)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.reopenProject, color = ext.accent)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Biometric App Lock & Security Card
            val bioCapability = remember(context, state.settings.biometricLockEnabled, state.settings.hasBackupPin) {
                BiometricAuthHelper.checkBiometricCapability(context)
            }
            val lockEnabled = state.settings.biometricLockEnabled
            GlowingFrameCard(
                modifier = Modifier.fillMaxWidth().testTag("biometric_settings_card"),
                glowing = lockEnabled,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFF5B3DF5).copy(alpha = if (lockEnabled) 0.35f else 0.18f),
                                                ext.accent.copy(alpha = if (lockEnabled) 0.25f else 0.12f),
                                            ),
                                        ),
                                    )
                                    .border(
                                        1.dp,
                                        if (lockEnabled) Color(0xFF9B7BFF) else ext.cardBorder,
                                        CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = if (isRtl) "قفل التطبيق بالبصمة" else "Biometric App Lock",
                                    tint = if (lockEnabled) Color(0xFF9B7BFF) else ext.accent,
                                    modifier = Modifier.size(25.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isRtl) "قفل التطبيق بالبصمة" else "Biometric App Lock",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = when {
                                        lockEnabled -> if (isRtl) "الحماية مفعّلة — يتطلب البصمة عند الفتح" else "Active — identity required on open"
                                        bioCapability.canAuthenticateWithBiometrics -> if (isRtl) "يدعم بصمة الإصبع والوجه" else "Fingerprint & Face unlock ready"
                                        bioCapability.status == BiometricStatus.NONE_ENROLLED -> if (isRtl) "لم تُسجّل بصمة في الجهاز بعد" else "No biometric enrolled in device"
                                        else -> if (isRtl) "حماية عبر رمز PIN الاحتياطي أو قفل الجهاز" else "Backup PIN / device lock supported"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (lockEnabled) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Switch(
                            checked = lockEnabled,
                            onCheckedChange = { handleBiometricLockToggle(it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF5B3DF5)),
                            modifier = Modifier.testTag("biometric_lock_switch"),
                        )
                    }

                    // Prominent Fingerprint Button in Settings
                    GradientButton(
                        text = if (lockEnabled) {
                            if (isRtl) "قفل التطبيق الآن بالبصمة" else "Lock App Now with Biometrics"
                        } else {
                            if (isRtl) "تفعيل قفل التطبيق بالبصمة" else "Enable Biometric App Lock"
                        },
                        icon = Icons.Rounded.Fingerprint,
                        onClick = {
                            if (lockEnabled) {
                                onLockAppNow()
                            } else {
                                handleBiometricLockToggle(true)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "biometric_settings_action_button",
                    )

                    if (!bioCapability.canAuthenticateWithBiometrics) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.warning.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = when (bioCapability.status) {
                                        BiometricStatus.NONE_ENROLLED -> if (isRtl) "لا توجد بصمة مسجلة على الجهاز." else "No fingerprint or face enrolled yet."
                                        BiometricStatus.NO_HARDWARE, BiometricStatus.UNSUPPORTED -> if (isRtl) "الجهاز لا يحتوي مستشعراً حيوياً، يمكنك استخدام رمز PIN." else "No biometric sensor; you can use Backup PIN."
                                        else -> if (isRtl) "المستشعر الحيوي غير متاح حالياً." else "Biometric sensor unavailable right now."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                if (bioCapability.status == BiometricStatus.NONE_ENROLLED) {
                                    TextButton(
                                        onClick = onOpenDeviceSecuritySettings,
                                        modifier = Modifier.testTag("open_biometric_enroll_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Settings, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "الإعداد" else "Enroll", color = ext.accent)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ext.cardBorder)

                    // Security Sub-Options: Lock on Exit
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, null, tint = ext.softViolet, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRtl) "القفل عند الخروج من التطبيق" else "Auto-Lock on App Exit",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = if (isRtl) "يطلب البصمة فور إغلاق التطبيق أو الانتقال لتطبيق آخر" else "Requires unlock when leaving or reopening the app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.settings.lockOnBackground,
                            onCheckedChange = { next ->
                                if (lockEnabled) {
                                    authenticateBeforeSecurityAction(
                                        subtitleAr = "تحقق لتعديل خيار القفل عند الخروج",
                                        subtitleEn = "Verify identity to change exit lock option",
                                        onAuthorized = { onSetLockOnBackground(next) },
                                    )
                                } else {
                                    onSetLockOnBackground(next)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.accent),
                            modifier = Modifier.testTag("lock_on_background_switch"),
                        )
                    }

                    // Auto-Lock Inactivity Timeout
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isRtl) "القفل التلقائي بعد فترة عدم الاستخدام" else "Auto-Lock After Inactivity",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val timeoutOptions = listOf(
                                1 to (if (isRtl) "1 دقيقة" else "1 min"),
                                5 to (if (isRtl) "5 دقائق" else "5 min"),
                                15 to (if (isRtl) "15 دقيقة" else "15 min"),
                                0 to (if (isRtl) "معطّل" else "Off"),
                            )
                            timeoutOptions.forEach { (mins, label) ->
                                FilterChip(
                                    selected = state.settings.inactivityLockMinutes == mins,
                                    onClick = {
                                        if (lockEnabled && state.settings.inactivityLockMinutes != mins) {
                                            authenticateBeforeSecurityAction(
                                                subtitleAr = "تحقق لتغيير مهلة القفل التلقائي",
                                                subtitleEn = "Verify identity to change inactivity timeout",
                                                onAuthorized = { onSetInactivityLockMinutes(mins) },
                                            )
                                        } else {
                                            onSetInactivityLockMinutes(mins)
                                        }
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("inactivity_lock_${mins}_chip"),
                                )
                            }
                        }
                    }

                    // Device Credential Fallback Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Security, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRtl) "السماح بقفل شاشة الجهاز كبديل" else "Allow Device Screen Lock Fallback",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = if (isRtl) "يسمح بفتح التطبيق برمز أو نمط الجهاز عند الحاجة" else "Use system PIN/Pattern if biometric sensor fails",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.settings.allowDeviceCredentialFallback,
                            onCheckedChange = { next ->
                                if (lockEnabled) {
                                    authenticateBeforeSecurityAction(
                                        subtitleAr = "تحقق لتعديل خيار قفل الجهاز البديل",
                                        subtitleEn = "Verify identity to update fallback setting",
                                        onAuthorized = { onSetAllowDeviceCredential(next) },
                                    )
                                } else {
                                    onSetAllowDeviceCredential(next)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.accent),
                            modifier = Modifier.testTag("allow_device_credential_switch"),
                        )
                    }

                    // Optional Backup PIN Setup / Change Button
                    OutlinedGlowButton(
                        text = if (state.settings.hasBackupPin) {
                            if (isRtl) "تغيير / إدارة رمز PIN الاحتياطي (مفعّل ✓)" else "Manage Backup PIN (Configured ✓)"
                        } else {
                            if (isRtl) "إعداد رمز PIN احتياطي اختياري" else "Set Optional Backup PIN"
                        },
                        icon = Icons.Rounded.Password,
                        onClick = {
                            if (lockEnabled) {
                                authenticateBeforeSecurityAction(
                                    subtitleAr = "تحقق قبل تعديل رمز PIN الاحتياطي",
                                    subtitleEn = "Verify identity before changing Backup PIN",
                                    onAuthorized = {
                                        enableLockAfterPinSetup = false
                                        showSetPinDialog = true
                                    },
                                )
                            } else {
                                enableLockAfterPinSetup = false
                                showSetPinDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "manage_backup_pin_button",
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            GlowingFrameCard(modifier = Modifier.fillMaxWidth(), glowing = false) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Admin-Managed Gemini AI Proxy & Offline AI Cache Entry
                    val aiEnabled = GeminiConfig.isAiEnabled(context)
                    val activeProxy = GeminiConfig.resolveProxyUrl(context)
                    val activeModel = GeminiConfig.resolveModel(context)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.adminPanelTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$activeModel • ${activeProxy.removePrefix("https://")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (aiEnabled) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedGlowButton(
                        text = strings.adminPanelTitle,
                        icon = Icons.Rounded.Shield,
                        onClick = { showAdminPanel = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_admin_panel_button",
                    )

                    Spacer(Modifier.height(8.dp))
                    OutlinedGlowButton(
                        text = "${strings.openOfflineCacheBtn} ($pendingOfflineCount / $cachedOfflineCount)",
                        icon = Icons.Rounded.History,
                        onClick = { onOpenOfflineHistory(if (pendingOfflineCount > 0) 0 else 1) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_offline_cache_button",
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // All 13 Languages
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Language, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.languageSetting,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = state.settings.language == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.displayLabel) },
                                modifier = Modifier.testTag("lang_${lang.code}_chip"),
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // App Theme Mode (Light / Dark / AMOLED Black / System)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, null, tint = ext.softViolet, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.themeSetting,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(state.settings.themeMode == ThemeMode.DARK, { onThemeModeChange(ThemeMode.DARK) }, { Text(strings.darkTheme) }, modifier = Modifier.testTag("theme_dark_chip"))
                        FilterChip(state.settings.themeMode == ThemeMode.AMOLED, { onThemeModeChange(ThemeMode.AMOLED) }, { Text(strings.amoledTheme) }, modifier = Modifier.testTag("theme_amoled_chip"))
                        FilterChip(state.settings.themeMode == ThemeMode.LIGHT, { onThemeModeChange(ThemeMode.LIGHT) }, { Text(strings.lightTheme) }, modifier = Modifier.testTag("theme_light_chip"))
                        FilterChip(state.settings.themeMode == ThemeMode.SYSTEM, { onThemeModeChange(ThemeMode.SYSTEM) }, { Text(strings.systemTheme) }, modifier = Modifier.testTag("theme_system_chip"))
                    }

                    Spacer(Modifier.height(12.dp))

                    // Accent Presets (8 Colors + Custom Color Picker)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ColorLens, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.accentColorSetting,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WebForgeAccentPresets.forEach { preset ->
                            val isSelected = !state.settings.useDynamicColor &&
                                state.settings.customAccentArgb == null &&
                                state.settings.accentPresetIndex == preset.id
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(preset.primary)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else ext.cardBorder,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        if (state.settings.useDynamicColor) onDynamicColorChange(false)
                                        onAccentPresetChange(preset.id)
                                    }
                                    .testTag("accent_preset_${preset.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = strings.accentColorSetting,
                                        tint = accessibleOnColor(preset.primary),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        FilterChip(
                            selected = !state.settings.useDynamicColor && state.settings.customAccentArgb != null,
                            onClick = { showColorPicker = true },
                            leadingIcon = { Icon(Icons.Rounded.ColorLens, null, Modifier.size(16.dp)) },
                            label = { Text(strings.customColorBtn) },
                            modifier = Modifier.testTag("open_color_picker_btn"),
                        )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = strings.dynamicColorSetting,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(strings.dynamicColorSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = state.settings.useDynamicColor,
                                onCheckedChange = onDynamicColorChange,
                                colors = SwitchDefaults.colors(checkedTrackColor = ext.accent),
                                modifier = Modifier.testTag("dynamic_color_switch"),
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // App Typography Scale (85%..200%)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FormatSize, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.fontScaleSetting} (${(state.settings.appFontScale * 100).roundToInt()}%)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = strings.fontScaleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = state.settings.appFontScale,
                        onValueChange = { onAppFontScaleChange((it * 20).roundToInt() / 20f) },
                        valueRange = 0.85f..2.0f,
                        modifier = Modifier.testTag("app_font_scale_slider"),
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // Editor Theme + Font Size
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TextFields, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.navEditor} (${state.settings.editorFontSize}sp)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = state.settings.editorFontSize.toFloat(),
                        onValueChange = { onEditorFontSizeChange(it.roundToInt()) },
                        valueRange = 10f..20f,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EditorTheme.entries.forEach { et ->
                            FilterChip(
                                selected = state.settings.editorTheme == et,
                                onClick = { onEditorThemeChange(et) },
                                label = { Text(et.label) },
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // Auto-Save
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = strings.autoSaveSetting,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(strings.autoSaveSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.autoSave,
                            onCheckedChange = onAutoSaveChange,
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.success),
                            modifier = Modifier.testTag("autosave_switch"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // Offline Mode
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CloudOff, null, tint = ext.warning, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = strings.offlineModeSetting,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(strings.offlineModeSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.offlineMode,
                            onCheckedChange = onOfflineModeChange,
                            colors = SwitchDefaults.colors(checkedTrackColor = ext.warning),
                            modifier = Modifier.testTag("offline_mode_switch"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    // Default PDF Viewer Preference (Internal vs WPS Office / Installed Apps)
                    val installedPdfApps = remember(context) { ExternalPdfOpener.queryInstalledPdfApps(context) }
                    val currentPdfPkg = state.settings.defaultPdfViewerPackage
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRtl) "عارض ملفات PDF الافتراضي" else "Default PDF Viewer",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = currentPdfPkg == null || currentPdfPkg == "internal",
                            onClick = { onDefaultPdfViewerChange("internal") },
                            label = { Text(if (isRtl) "عارض التطبيق الداخلي" else "Internal Reader") },
                            modifier = Modifier.testTag("default_pdf_internal_chip"),
                        )
                        installedPdfApps.forEach { app ->
                            FilterChip(
                                selected = currentPdfPkg == app.packageName,
                                onClick = { onDefaultPdfViewerChange(app.packageName) },
                                label = { Text(app.appName) },
                                modifier = Modifier.testTag("default_pdf_${app.packageName}"),
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    TextButton(onClick = onClearTokens) {
                        Text(strings.clearTokens, color = ext.warning)
                    }
                    TextButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.clearAllData, color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = onReopenOnboarding) {
                        Icon(Icons.Rounded.Info, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${strings.appName} v2.0", color = ext.accent)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Developer Attribution & Telegram Channels Card
            GlowingFrameCard(modifier = Modifier.fillMaxWidth(), glowing = false) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.subscribeChannelsLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = strings.attributionRightsText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.accent,
                    )
                    GradientButton(
                        text = strings.contactDeveloperLabel,
                        icon = Icons.AutoMirrored.Rounded.Send,
                        onClick = { onOpenUrl("https://t.me/Hamodi9005") },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "developer_telegram_contact_button",
                    )
                    OutlinedGlowButton(
                        text = "Apk Plus (@qweqwe2019bot2bot)",
                        icon = Icons.AutoMirrored.Rounded.Send,
                        onClick = { onOpenUrl("https://t.me/qweqwe2019bot2bot") },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "channel_apk_plus_button",
                    )
                    OutlinedGlowButton(
                        text = "@Abu2Saleh",
                        icon = Icons.AutoMirrored.Rounded.Send,
                        onClick = { onOpenUrl("https://t.me/Abu2Saleh") },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "channel_abu2saleh_button",
                    )
                    OutlinedGlowButton(
                        text = "@pixels_x_mods_apk",
                        icon = Icons.AutoMirrored.Rounded.Send,
                        onClick = { onOpenUrl("https://t.me/pixels_x_mods_apk") },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "channel_pixels_mods_button",
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showColorPicker) {
        val currentColor = state.settings.customAccentArgb?.let { Color(it.toInt()) }
            ?: WebForgeAccentPresets.getOrElse(state.settings.accentPresetIndex) { WebForgeAccentPresets.first() }.primary
        ColorPickerDialog(
            initialColor = currentColor,
            onDismiss = { showColorPicker = false },
            onColorSelected = { argb ->
                onDynamicColorChange(false)
                onCustomAccentChange(argb)
                showColorPicker = false
            },
        )
    }

    if (showAdminPanel) {
        AdminControlPanelDialog(
            onDismiss = { showAdminPanel = false },
            onNotifyMessage = onNotifyMessage,
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            modifier = Modifier.imePadding(),
            title = { Text(strings.clearAllData) },
            text = { Text(strings.clearAllData) },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    if (state.settings.biometricLockEnabled) {
                        authenticateBeforeSecurityAction(
                            subtitleAr = "تحقق من هويتك قبل مسح كافة البيانات",
                            subtitleEn = "Verify identity before clearing all data",
                            onAuthorized = onClearAllData,
                        )
                    } else {
                        onClearAllData()
                    }
                }) { Text(strings.deleteProject, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancel) }
            },
        )
    }

    if (showSetPinDialog) {
        SetBackupPinDialog(
            isRtl = isRtl,
            hasExistingPin = state.settings.hasBackupPin,
            onSavePin = { pin ->
                onSaveBackupPin(pin)
                if (enableLockAfterPinSetup) {
                    enableLockAfterPinSetup = false
                    onSetBiometricLockEnabled(true)
                }
            },
            onRemovePin = if (state.settings.hasBackupPin) {
                {
                    val cap = BiometricAuthHelper.checkBiometricCapability(context)
                    if (state.settings.biometricLockEnabled && !cap.canAuthenticateWithBiometrics &&
                        !(cap.hasDeviceCredential && state.settings.allowDeviceCredentialFallback)
                    ) {
                        onSetBiometricLockEnabled(false)
                    }
                    onRemoveBackupPin()
                }
            } else {
                null
            },
            onDismiss = {
                enableLockAfterPinSetup = false
                showSetPinDialog = false
            },
        )
    }

    pendingPinVerificationAction?.let { verifiedAction ->
        VerifyPinBeforeChangeDialog(
            isRtl = isRtl,
            onVerifyPin = onVerifyBackupPinOnly,
            onVerified = verifiedAction,
            onDismiss = { pendingPinVerificationAction = null },
        )
    }

    shareTargetProject?.let { proj ->
        AlertDialog(
            onDismissRequest = { shareTargetProject = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isRtl) "مشاركة المشروع: ${proj.name}" else "Share Project: ${proj.name}",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isRtl) {
                            "صدّر هذا المشروع كملف .zip أو انسخ رابط مشاركة فوري يفتح المشروع مباشرة على أي جهاز فيه WebForge."
                        } else {
                            "Export this project as a portable .zip archive or copy a direct share link to open on another device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GradientButton(
                        text = if (isRtl) "مشاركة / إرسال ملف .zip" else "Share Project (.zip)",
                        icon = Icons.Rounded.Share,
                        onClick = {
                            val id = proj.id
                            shareTargetProject = null
                            onShareProjectZip(id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "share_project_zip_btn",
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "نسخ رابط المشاركة الفوري" else "Copy Direct Share Link",
                        icon = Icons.Rounded.Link,
                        onClick = {
                            val id = proj.id
                            shareTargetProject = null
                            onCopyProjectShareLink(id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "copy_project_link_btn",
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { shareTargetProject = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    snapshotDiffData?.let { (snapId, label, lines) ->
        AlertDialog(
            onDismissRequest = { snapshotDiffData = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isRtl) "مقارنة اللقطة ($label) مع الكود الحالي" else "Diff: Snapshot ($label) vs Current",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val added = lines.count { it.type == DiffType.ADDED }
                    val removed = lines.count { it.type == DiffType.REMOVED }
                    Text(
                        text = if (isRtl) "+$added سطر مضاف • -$removed سطر محذوف" else "+$added added • -$removed removed",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    lines.take(400).forEach { line ->
                        val bgColor = when (line.type) {
                            DiffType.ADDED -> ext.success.copy(alpha = 0.16f)
                            DiffType.REMOVED -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                            DiffType.UNCHANGED -> Color.Transparent
                        }
                        val txtColor = when (line.type) {
                            DiffType.ADDED -> ext.success
                            DiffType.REMOVED -> MaterialTheme.colorScheme.error
                            DiffType.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val prefix = when (line.type) {
                            DiffType.ADDED -> "+ "
                            DiffType.REMOVED -> "- "
                            DiffType.UNCHANGED -> "  "
                        }
                        Text(
                            text = "$prefix${line.text}",
                            style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, color = txtColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bgColor)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        snapshotDiffData = null
                        onRestoreSnapshot(snapId)
                    },
                    modifier = Modifier.testTag("diff_restore_snapshot_btn"),
                ) {
                    Text(if (isRtl) "استعادة هذه اللقطة" else "Restore Snapshot", color = ext.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { snapshotDiffData = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}
