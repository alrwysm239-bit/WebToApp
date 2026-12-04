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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestoreFromTrash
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
import com.example.data.model.ProjectType
import com.example.data.model.ThemeMode
import com.example.data.model.formatByteSize
import com.example.domain.ProToolkit
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.WebAdProvider
import com.example.ui.WebForgeUiState
import com.example.ui.components.AdminControlPanelDialog
import com.example.ui.components.ColorPickerDialog
import com.example.ui.components.GlowingFrameCard
import com.example.ui.components.GradientButton
import com.example.ui.components.MonetizationStudioCard
import com.example.ui.components.OutlinedGlowButton
import com.example.ui.components.ProjectThumbnailImage
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WebForgeAccentPresets
import com.example.ui.theme.accessibleOnColor
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Tune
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
    trashedProjects: List<ProjectSummary> = emptyList(),
    historySnapshots: List<ProjectSnapshot>,
    pendingOfflineCount: Int,
    cachedOfflineCount: Int,
    onOpenOfflineHistory: (tabIndex: Int) -> Unit,
    onSaveProjectNow: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onReopenProject: (Long) -> Unit,
    onRenameProject: (Long, String) -> Unit = { _, _ -> },
    onToggleFavorite: (Long, Boolean) -> Unit,
    onDuplicateProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onRestoreTrashedProject: (Long) -> Unit = {},
    onPermanentDeleteProject: (Long) -> Unit = {},
    onEmptyTrash: () -> Unit = {},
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
    onSetMonetizationConfig: (GlobalMonetizationConfig) -> Unit = {},
    onInjectWebAdIntoProject: (WebAdProvider, String) -> Unit = { _, _ -> },
    onSetBuildDefaults: (packagePrefix: String, siteDir: String) -> Unit = { _, _ -> },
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
    onOpenGeneratedAppSettings: (Long) -> Unit = {},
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
    var renameTargetProject by remember { mutableStateOf<ProjectSummary?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteConfirmProject by remember { mutableStateOf<ProjectSummary?>(null) }
    var showTrashSection by remember { mutableStateOf(false) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }
    var permanentDeleteConfirmProject by remember { mutableStateOf<ProjectSummary?>(null) }
    var snapshotDiffData by remember { mutableStateOf<Triple<Long, String, List<DiffLine>>?>(null) }
    var typeFilter by remember { mutableStateOf<ProjectType?>(null) }

    val displayedProjects = remember(savedProjects, searchQuery, sortBy, typeFilter) {
        val filtered = savedProjects.filter { p ->
            (searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true)) &&
                (typeFilter == null || p.projectType == typeFilter)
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
                FilterChip(typeFilter == null, { typeFilter = null }, { Text(if (isRtl) "الكل (${savedProjects.size})" else "All (${savedProjects.size})") })
                FilterChip(typeFilter == ProjectType.APP, { typeFilter = ProjectType.APP }, { Text(if (isRtl) "تطبيقات أندرويد" else "Android Apps") })
                FilterChip(typeFilter == ProjectType.WEBSITE, { typeFilter == ProjectType.WEBSITE }, { Text(if (isRtl) "مواقع ويب" else "Websites") })
            }
            Spacer(Modifier.height(4.dp))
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
                                            if (project.projectType == ProjectType.APP) {
                                                Surface(
                                                    color = ext.accent.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(50.dp),
                                                ) {
                                                    Text(
                                                        text = if (isRtl) "تطبيق أندرويد" else "Android App",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ext.accent,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            } else {
                                                Surface(
                                                    color = ext.softViolet.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(50.dp),
                                                ) {
                                                    Text(
                                                        text = if (isRtl) "موقع ويب" else "Website",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ext.softViolet,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (project.lastBuildStatus != "NONE") {
                                                val ok = project.lastBuildStatus == "SUCCESS"
                                                Surface(
                                                    color = (if (ok) ext.success else MaterialTheme.colorScheme.error).copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(50.dp),
                                                ) {
                                                    Text(
                                                        text = if (ok) {
                                                            if (isRtl) "بناء ناجح ✓ ${project.lastBuildFormat}" else "Built ✓ ${project.lastBuildFormat}"
                                                        } else {
                                                            if (isRtl) "فشل البناء" else "Build Failed"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (ok) ext.success else MaterialTheme.colorScheme.error,
                                                        fontWeight = FontWeight.Bold,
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

                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    onClick = { onOpenGeneratedAppSettings(project.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.softViolet.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, ext.softViolet.copy(alpha = 0.32f)),
                                    modifier = Modifier.fillMaxWidth().testTag("project_generated_settings_${project.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(Icons.Rounded.Tune, null, tint = ext.softViolet, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isRtl) "إعدادات التطبيق المُولّد (البصمة • PDF • الهوية)" else "Generated App Settings (Biometric • PDF • Type)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.softViolet,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
                                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                                    ) {
                                        IconButton(
                                            onClick = {
                                                renameTargetProject = project
                                                renameDraft = project.name
                                            },
                                            modifier = Modifier.size(44.dp).testTag("rename_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.Edit, if (isRtl) "إعادة تسمية" else "Rename", tint = ext.accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { shareTargetProject = project },
                                            modifier = Modifier.size(44.dp).testTag("share_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.Share, if (isRtl) "مشاركة" else "Share", tint = ext.accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onToggleFavorite(project.id, project.isFavorite) },
                                            modifier = Modifier.size(44.dp).testTag("favorite_project_${project.id}"),
                                        ) {
                                            Icon(
                                                imageVector = if (project.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = strings.sortFavorites,
                                                tint = if (project.isFavorite) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDuplicateProject(project.id) },
                                            modifier = Modifier.size(44.dp).testTag("duplicate_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, strings.duplicateProject, tint = ext.accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { deleteConfirmProject = project },
                                            modifier = Modifier.size(44.dp).testTag("delete_project_${project.id}"),
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, strings.deleteProject, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Project Statistics Card
            val stats = remember(savedProjects.size, state.htmlContent, state.assets) {
                ProToolkit.computeProjectStats(savedProjects.size, state.effectiveEntryHtml, state.assets)
            }
            Spacer(modifier = Modifier.height(6.dp))
            GlowingFrameCard(modifier = Modifier.fillMaxWidth().testTag("project_stats_card"), glowing = false) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Analytics, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRtl) "إحصائيات المشروع النشط والمكتبة" else "Workspace & Active Project Statistics",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val chips = listOf(
                            (if (isRtl) "المشاريع: ${stats.totalProjects}" else "Projects: ${stats.totalProjects}"),
                            (if (isRtl) "الملفات: ${stats.activeFilesCount}" else "Files: ${stats.activeFilesCount}"),
                            "HTML: ${formatByteSize(stats.htmlBytes)}",
                            "CSS: ${formatByteSize(stats.cssBytes)}",
                            "JS: ${formatByteSize(stats.jsBytes)}",
                            (if (isRtl) "وسائط: ${formatByteSize(stats.mediaBytes)}" else "Media: ${formatByteSize(stats.mediaBytes)}"),
                            "PDF: ${formatByteSize(stats.pdfBytes)}",
                        )
                        chips.forEach { label ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, ext.cardBorder),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Soft-Deleted Trash / Recycle Bin
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (trashedProjects.isNotEmpty()) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else ext.cardBorder),
                modifier = Modifier.fillMaxWidth().testTag("trash_section_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTrashSection = !showTrashSection },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "سلة المحذوفات (${trashedProjects.size})" else "Trash / Recycle Bin (${trashedProjects.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Icon(
                            imageVector = if (showTrashSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = showTrashSection) {
                        Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (trashedProjects.isEmpty()) {
                                Text(
                                    text = if (isRtl) "سلة المحذوفات فارغة." else "Recycle bin is empty.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = { showEmptyTrashConfirm = true },
                                        modifier = Modifier.testTag("empty_trash_btn"),
                                    ) {
                                        Text(
                                            text = if (isRtl) "تفريغ السلة نهائياً" else "Empty Trash",
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                trashedProjects.forEach { trashed ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        modifier = Modifier.fillMaxWidth().testTag("trashed_project_${trashed.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = trashed.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = formatByteSize(trashed.totalSizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRestoreTrashedProject(trashed.id) },
                                                modifier = Modifier.size(44.dp).testTag("restore_trashed_${trashed.id}"),
                                            ) {
                                                Icon(Icons.Rounded.RestoreFromTrash, if (isRtl) "استعادة" else "Restore", tint = ext.success)
                                            }
                                            IconButton(
                                                onClick = { permanentDeleteConfirmProject = trashed },
                                                modifier = Modifier.size(44.dp).testTag("purge_trashed_${trashed.id}"),
                                            ) {
                                                Icon(Icons.Rounded.DeleteForever, if (isRtl) "حذف نهائي" else "Delete Forever", tint = MaterialTheme.colorScheme.error)
                                            }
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

            // Monetization Studio (AdMob SDK & WebView Ad Networks)
            MonetizationStudioCard(
                config = state.settings.monetization,
                isRtl = isRtl,
                onConfigChange = onSetMonetizationConfig,
                onStatusMessage = onNotifyMessage,
                onInjectWebAdIntoProject = onInjectWebAdIntoProject,
                modifier = Modifier.testTag("settings_monetization_card"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Build Defaults Card (Default Package Prefix & Default Page Direction)
            var pkgPrefixDraft by remember(state.settings.defaultPackagePrefix) {
                mutableStateOf(state.settings.defaultPackagePrefix)
            }
            var siteDirDraft by remember(state.settings.defaultSiteDir) {
                mutableStateOf(state.settings.defaultSiteDir)
            }
            GlowingFrameCard(modifier = Modifier.fillMaxWidth().testTag("build_defaults_card"), glowing = false) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Build, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRtl) "الإعدادات الافتراضية لبناء APK والمشاريع" else "Default Build & Project Preferences",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedTextField(
                        value = pkgPrefixDraft,
                        onValueChange = { pkgPrefixDraft = it.trim() },
                        label = { Text(if (isRtl) "بادئة اسم الحزمة الافتراضية (Package Prefix)" else "Default Package Prefix") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("default_pkg_prefix_input"),
                    )
                    Text(
                        text = if (isRtl) "اتجاه الصفحات الافتراضي" else "Default Page Direction",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = siteDirDraft.isBlank(),
                            onClick = { siteDirDraft = "" },
                            label = { Text(if (isRtl) "تلقائي" else "Auto") },
                        )
                        FilterChip(
                            selected = siteDirDraft == "rtl",
                            onClick = { siteDirDraft = "rtl" },
                            label = { Text("RTL (عربي)") },
                        )
                        FilterChip(
                            selected = siteDirDraft == "ltr",
                            onClick = { siteDirDraft = "ltr" },
                            label = { Text("LTR (English)") },
                        )
                    }
                    OutlinedGlowButton(
                        text = if (isRtl) "حفظ إعدادات البناء الافتراضية" else "Save Build Defaults",
                        icon = Icons.Rounded.Save,
                        onClick = { onSetBuildDefaults(pkgPrefixDraft, siteDirDraft) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_build_defaults_btn",
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Per-project Generated App Settings (Biometric & Web Office PDF) Entry Card
            GlowingFrameCard(
                modifier = Modifier.fillMaxWidth().testTag("generated_app_settings_entry_card"),
                glowing = false,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, null, tint = ext.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRtl) "إعدادات التطبيق المُولّد (بصمة • Web Office PDF)" else "Generated App Settings (Biometric • Web Office PDF)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (isRtl) {
                            "قفل البصمة وأدوات PDF عبر Web Office تُضبط بشكل مستقل لكل تطبيق أو موقع تقوم ببنائه، بدون قفل تطبيق WebForge نفسه."
                        } else {
                            "Biometric lock and Web Office PDF tools are configured independently per generated app/site without locking WebForge."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "فتح إعدادات التطبيق المُولّد للمشروع النشط" else "Open Generated App Settings for Active Project",
                        icon = Icons.Rounded.Tune,
                        onClick = { onOpenGeneratedAppSettings(state.activeProjectId) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_active_generated_settings_btn",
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
                    onClearAllData()
                }) { Text(strings.deleteProject, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancel) }
            },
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

    renameTargetProject?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTargetProject = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isRtl) "إعادة تسمية المشروع" else "Rename Project",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text(if (isRtl) "اسم المشروع الجديد" else "New Project Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("rename_project_input"),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameDraft.trim().isNotEmpty(),
                    onClick = {
                        onRenameProject(target.id, renameDraft.trim())
                        renameTargetProject = null
                    },
                    modifier = Modifier.testTag("rename_project_confirm_btn"),
                ) {
                    Text(if (isRtl) "حفظ" else "Save", fontWeight = FontWeight.Bold, color = ext.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetProject = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    deleteConfirmProject?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmProject = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isRtl) "نقل المشروع لسلة المحذوفات؟" else "Move Project to Trash?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = if (isRtl) {
                        "سيتم نقل \"${target.name}\" إلى سلة المحذوفات ويمكنك استعادته لاحقاً في أي وقت."
                    } else {
                        "\"${target.name}\" will be moved to the Recycle Bin and can be restored later."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        deleteConfirmProject = null
                        onDeleteProject(id)
                    },
                    modifier = Modifier.testTag("confirm_soft_delete_btn"),
                ) {
                    Text(
                        text = if (isRtl) "نقل للسلة" else "Move to Trash",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmProject = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    permanentDeleteConfirmProject?.let { target ->
        AlertDialog(
            onDismissRequest = { permanentDeleteConfirmProject = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isRtl) "حذف نهائي؟" else "Delete Permanently?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = if (isRtl) {
                        "هل أنت متأكد من الحذف النهائي لمشروع \"${target.name}\"؟ لا يمكن التراجع عن هذا الإجراء."
                    } else {
                        "Permanently delete \"${target.name}\"? This action cannot be undone."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        permanentDeleteConfirmProject = null
                        onPermanentDeleteProject(id)
                    },
                ) {
                    Text(strings.deleteProject, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { permanentDeleteConfirmProject = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (isRtl) "تفريغ سلة المحذوفات؟" else "Empty Trash?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isRtl) "سيتم حذف جميع المشاريع داخل السلة نهائياً."
                    else "All projects inside Trash will be permanently deleted.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyTrashConfirm = false
                        onEmptyTrash()
                    },
                ) {
                    Text(if (isRtl) "تفريغ" else "Empty", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text(strings.cancel) }
            },
        )
    }
}
