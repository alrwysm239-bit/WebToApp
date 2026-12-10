package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.GeminiConfig
import com.example.data.model.AppLanguage
import com.example.data.model.DiffLine
import com.example.data.model.DiffType
import com.example.data.model.EditorTheme
import com.example.data.model.ProjectSnapshot
import com.example.data.model.ProjectSort
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectType
import com.example.data.model.RecentPdfItem
import com.example.data.model.ThemeMode
import com.example.data.model.formatByteSize
import com.example.data.model.formatFileCountLabel
import com.example.data.model.formatRelativeDateLabel
import com.example.domain.ProToolkit
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.WebAdProvider
import com.example.ui.WebForgeUiState
import com.example.ui.components.AdminControlPanelDialog
import com.example.ui.components.ColorPickerDialog
import com.example.ui.components.GlowingFrameCard
import com.example.ui.components.GradientButton
import com.example.ui.components.OutlinedGlowButton
import com.example.ui.components.MonetizationStudioCard
import com.example.ui.components.ProjectThumbnailImage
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

data class ProjectListActions(
    val onNewProject: () -> Unit = {},
    val onOpenAppImporter: () -> Unit = {},
    val onSaveProjectNow: () -> Unit = {},
    val onSaveSnapshot: () -> Unit = {},
    val onReopenProject: (Long) -> Unit = {},
    val onRenameProject: (Long, String) -> Unit = { _, _ -> },
    val onToggleFavorite: (Long, Boolean) -> Unit = { _, _ -> },
    val onDuplicateProject: (Long) -> Unit = {},
    val onDeleteProject: (Long) -> Unit = {},
    val onDeleteProjects: (Set<Long>) -> Unit = {},
    val onRestoreTrashedProject: (Long) -> Unit = {},
    val onPermanentDeleteProject: (Long) -> Unit = {},
    val onEmptyTrash: () -> Unit = {},
    val onRestoreSnapshot: (Long) -> Unit = {},
    val onExportBackup: (saveToDevice: Boolean) -> Unit = {},
    val onExportBackupZip: (saveToDevice: Boolean) -> Unit = {},
    val onExportSelectedZip: (Set<Long>) -> Unit = {},
    val onImportBackup: () -> Unit = {},
    val onOpenDevicePdf: () -> Unit = {},
    val onOpenRecentPdf: (RecentPdfItem) -> Unit = {},
    val onClearRecentPdfs: () -> Unit = {},
    val onShareProjectZip: (Long) -> Unit = {},
    val onCopyProjectShareLink: (Long) -> Unit = {},
    val onLoadSnapshotDiff: suspend (Long) -> Pair<String, List<DiffLine>>? = { null },
)

data class ProjectSettingsActions(
    val onOpenOfflineHistory: (tabIndex: Int) -> Unit = {},
    val onLanguageChange: (AppLanguage) -> Unit = {},
    val onThemeModeChange: (ThemeMode) -> Unit = {},
    val onAccentPresetChange: (Int) -> Unit = {},
    val onCustomAccentChange: (Long?) -> Unit = {},
    val onDynamicColorChange: (Boolean) -> Unit = {},
    val onAppFontScaleChange: (Float) -> Unit = {},
    val onEditorFontSizeChange: (Int) -> Unit = {},
    val onEditorThemeChange: (EditorTheme) -> Unit = {},
    val onAutoSaveChange: (Boolean) -> Unit = {},
    val onOfflineModeChange: (Boolean) -> Unit = {},
    val onDefaultPdfViewerChange: (String?) -> Unit = {},
    val onSetMonetizationConfig: (GlobalMonetizationConfig) -> Unit = {},
    val onInjectWebAdIntoProject: (WebAdProvider, String) -> Unit = { _, _ -> },
    val onSetBuildDefaults: (packagePrefix: String, siteDir: String) -> Unit = { _, _ -> },
    val onSetBiometricLockEnabled: (Boolean) -> Unit = {},
    val onSetLockOnBackground: (Boolean) -> Unit = {},
    val onSetInactivityLockMinutes: (Int) -> Unit = {},
    val onSetAllowDeviceCredential: (Boolean) -> Unit = {},
    val onSaveBackupPin: (String) -> Unit = {},
    val onRemoveBackupPin: () -> Unit = {},
    val onVerifyBackupPinOnly: (String) -> Boolean = { false },
    val onBiometricPromptActiveChanged: (Boolean) -> Unit = {},
    val onLockAppNow: () -> Unit = {},
    val onOpenDeviceSecuritySettings: () -> Unit = {},
    val onClearTokens: () -> Unit = {},
    val onClearAllData: () -> Unit = {},
    val onReopenOnboarding: () -> Unit = {},
    val onOpenGeneratedAppSettings: (Long) -> Unit = {},
    val onNotifyMessage: (String) -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
    val onOpenMultiModelAdmin: () -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ProjectsSettingsScreen(
    state: WebForgeUiState,
    savedProjects: List<ProjectSummary>,
    trashedProjects: List<ProjectSummary> = emptyList(),
    historySnapshots: List<ProjectSnapshot>,
    pendingOfflineCount: Int,
    cachedOfflineCount: Int,
    projectActions: ProjectListActions,
    settingsActions: ProjectSettingsActions,
    modifier: Modifier = Modifier,
) {
    val onOpenOfflineHistory = settingsActions.onOpenOfflineHistory
    val onSaveProjectNow = projectActions.onSaveProjectNow
    val onSaveSnapshot = projectActions.onSaveSnapshot
    val onReopenProject = projectActions.onReopenProject
    val onRenameProject = projectActions.onRenameProject
    val onToggleFavorite = projectActions.onToggleFavorite
    val onDuplicateProject = projectActions.onDuplicateProject
    val onDeleteProject = projectActions.onDeleteProject
    val onDeleteProjects = projectActions.onDeleteProjects
    val onRestoreTrashedProject = projectActions.onRestoreTrashedProject
    val onPermanentDeleteProject = projectActions.onPermanentDeleteProject
    val onEmptyTrash = projectActions.onEmptyTrash
    val onRestoreSnapshot = projectActions.onRestoreSnapshot
    val onExportBackup = projectActions.onExportBackup
    val onExportBackupZip = projectActions.onExportBackupZip
    val onExportSelectedZip = projectActions.onExportSelectedZip
    val onImportBackup = projectActions.onImportBackup
    val onOpenDevicePdf = projectActions.onOpenDevicePdf
    val onOpenRecentPdf = projectActions.onOpenRecentPdf
    val onClearRecentPdfs = projectActions.onClearRecentPdfs
    val onShareProjectZip = projectActions.onShareProjectZip
    val onCopyProjectShareLink = projectActions.onCopyProjectShareLink
    val onLoadSnapshotDiff = projectActions.onLoadSnapshotDiff
    val onLanguageChange = settingsActions.onLanguageChange
    val onThemeModeChange = settingsActions.onThemeModeChange
    val onAccentPresetChange = settingsActions.onAccentPresetChange
    val onCustomAccentChange = settingsActions.onCustomAccentChange
    val onDynamicColorChange = settingsActions.onDynamicColorChange
    val onAppFontScaleChange = settingsActions.onAppFontScaleChange
    val onEditorFontSizeChange = settingsActions.onEditorFontSizeChange
    val onEditorThemeChange = settingsActions.onEditorThemeChange
    val onAutoSaveChange = settingsActions.onAutoSaveChange
    val onOfflineModeChange = settingsActions.onOfflineModeChange
    val onSetMonetizationConfig = settingsActions.onSetMonetizationConfig
    val onInjectWebAdIntoProject = settingsActions.onInjectWebAdIntoProject
    val onSetBuildDefaults = settingsActions.onSetBuildDefaults
    val onClearTokens = settingsActions.onClearTokens
    val onClearAllData = settingsActions.onClearAllData
    val onReopenOnboarding = settingsActions.onReopenOnboarding
    val onOpenGeneratedAppSettings = settingsActions.onOpenGeneratedAppSettings
    val onNotifyMessage = settingsActions.onNotifyMessage
    val onOpenUrl = settingsActions.onOpenUrl

    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val context = LocalContext.current
    val isRtl = state.settings.language.isRtl
    val coroutineScope = rememberCoroutineScope()
    val formatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }

    var searchQuery by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(ProjectSort.RECENT) }
    var typeFilter by remember { mutableStateOf<ProjectType?>(null) }
    var favoritesOnlyFilter by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var selectedProjectIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var contextMenuProject by remember { mutableStateOf<ProjectSummary?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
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

    BackHandler(enabled = selectedProjectIds.isNotEmpty()) {
        selectedProjectIds = emptySet()
    }

    val displayedProjects = remember(savedProjects, searchQuery, sortBy, typeFilter, favoritesOnlyFilter) {
        val filtered = savedProjects.filter { p ->
            (searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true)) &&
                (typeFilter == null || p.projectType == typeFilter) &&
                (!favoritesOnlyFilter || p.isFavorite)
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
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

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Import & PDF row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedGlowButton(
                        text = strings.importFromAppTitle,
                        icon = Icons.Rounded.Android,
                        onClick = projectActions.onOpenAppImporter,
                        modifier = Modifier.weight(1f),
                        testTag = "projects_import_from_app_btn",
                    )
                    OutlinedGlowButton(
                        text = strings.openPdfLabel,
                        icon = Icons.Rounded.PictureAsPdf,
                        onClick = onOpenDevicePdf,
                        modifier = Modifier.weight(1f),
                        testTag = "open_device_pdf_button",
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // ZIP & JSON Multi-Project Backup Export / Import
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedGlowButton(
                        text = if (isRtl) "نسخ .zip" else "Backup .zip",
                        icon = Icons.Rounded.Download,
                        onClick = { onExportBackupZip(true) },
                        modifier = Modifier.weight(1f),
                        testTag = "backup_export_zip_button",
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "نسخ .json" else "Backup .json",
                        icon = Icons.Rounded.Download,
                        onClick = { onExportBackup(true) },
                        modifier = Modifier.weight(1f),
                        testTag = "backup_export_json_button",
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "استعادة" else "Restore",
                        icon = Icons.Rounded.UploadFile,
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                        testTag = "backup_import_button",
                    )
                }

                // Recent PDFs strip
                if (state.settings.recentPdfs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.recentPdfsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        TextButton(onClick = onClearRecentPdfs, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(
                                text = if (isRtl) "مسح" else "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.settings.recentPdfs.forEachIndexed { idx, pdf ->
                            Surface(
                                onClick = { onOpenRecentPdf(pdf) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("recent_pdf_chip_$idx"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                                    Column {
                                        Text(
                                            text = pdf.fileName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 160.dp),
                                        )
                                        if (pdf.sizeBytes > 0) {
                                            Text(
                                                text = formatByteSize(pdf.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Contextual Multi-Select Action Bar OR Section Header + View Toggle
                if (selectedProjectIds.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("multi_select_action_bar"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { selectedProjectIds = emptySet() },
                                    modifier = Modifier.size(48.dp).testTag("multi_select_close_btn"),
                                ) {
                                    Icon(Icons.Rounded.Close, strings.cancel, tint = MaterialTheme.colorScheme.onSurface)
                                }
                                Text(
                                    text = "${selectedProjectIds.size} ${strings.selectedCountLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val allIds = displayedProjects.map { it.id }.toSet()
                                        selectedProjectIds = if (selectedProjectIds.containsAll(allIds)) emptySet() else allIds
                                    },
                                    modifier = Modifier.size(48.dp).testTag("multi_select_all_btn"),
                                ) {
                                    Icon(Icons.Rounded.SelectAll, strings.allFilterLabel, tint = ext.accent)
                                }
                                IconButton(
                                    onClick = {
                                        onExportSelectedZip(selectedProjectIds)
                                        selectedProjectIds = emptySet()
                                    },
                                    modifier = Modifier.size(48.dp).testTag("multi_select_share_zip_btn"),
                                ) {
                                    Icon(Icons.Rounded.Share, strings.shareProject, tint = ext.accent)
                                }
                                IconButton(
                                    onClick = { showBulkDeleteConfirm = true },
                                    modifier = Modifier.size(48.dp).testTag("multi_select_delete_btn"),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, strings.deleteProject, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${strings.savedProjectsTitle} (${savedProjects.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (displayedProjects.isNotEmpty()) {
                                        selectedProjectIds = setOf(displayedProjects.first().id)
                                    }
                                },
                                modifier = Modifier.size(48.dp).testTag("projects_enter_select_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckBox,
                                    contentDescription = strings.selectedCountLabel,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { isGridView = !isGridView },
                                modifier = Modifier.size(48.dp).testTag("projects_view_mode_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                    contentDescription = if (isGridView) strings.listViewLabel else strings.gridViewLabel,
                                    tint = ext.accent,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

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
                    FilterChip(
                        selected = typeFilter == null && !favoritesOnlyFilter,
                        onClick = { typeFilter = null; favoritesOnlyFilter = false },
                        label = { Text("${strings.allFilterLabel} (${savedProjects.size})") },
                        modifier = Modifier.testTag("filter_all_chip"),
                    )
                    FilterChip(
                        selected = favoritesOnlyFilter,
                        onClick = { favoritesOnlyFilter = !favoritesOnlyFilter },
                        label = { Text("★ ${strings.favoritesFilterLabel}") },
                        modifier = Modifier.testTag("filter_favorites_chip"),
                    )
                    FilterChip(
                        selected = typeFilter == ProjectType.APP,
                        onClick = { typeFilter = if (typeFilter == ProjectType.APP) null else ProjectType.APP },
                        label = { Text(strings.appsFilterLabel) },
                        modifier = Modifier.testTag("filter_apps_chip"),
                    )
                    FilterChip(
                        selected = typeFilter == ProjectType.WEBSITE,
                        onClick = { typeFilter = if (typeFilter == ProjectType.WEBSITE) null else ProjectType.WEBSITE },
                        label = { Text(strings.websitesFilterLabel) },
                        modifier = Modifier.testTag("filter_websites_chip"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(sortBy == ProjectSort.RECENT, { sortBy = ProjectSort.RECENT }, { Text(strings.sortRecent) })
                    FilterChip(sortBy == ProjectSort.NAME, { sortBy = ProjectSort.NAME }, { Text(strings.sortName) })
                    FilterChip(sortBy == ProjectSort.SIZE, { sortBy = ProjectSort.SIZE }, { Text(strings.sortSizeLabel) })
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
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.FolderOpen, null, tint = ext.accent, modifier = Modifier.size(38.dp))
                                Text(
                                    text = strings.noSavedProjects,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                GradientButton(
                                    text = strings.newProject,
                                    icon = Icons.Rounded.Add,
                                    onClick = projectActions.onNewProject,
                                    testTag = "empty_projects_new_btn",
                                )
                            }
                        }
                    }
                    isGridView -> {
                        val rows = displayedProjects.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    pair.forEach { project ->
                                        CompactProjectCard(
                                            project = project,
                                            isActive = project.id == state.activeProjectId,
                                            isSelected = project.id in selectedProjectIds,
                                            inSelectionMode = selectedProjectIds.isNotEmpty(),
                                            isCompactGrid = true,
                                            isRtl = isRtl,
                                            onClick = {
                                                if (selectedProjectIds.isNotEmpty()) {
                                                    selectedProjectIds = if (project.id in selectedProjectIds) {
                                                        selectedProjectIds - project.id
                                                    } else {
                                                        selectedProjectIds + project.id
                                                    }
                                                } else {
                                                    onReopenProject(project.id)
                                                }
                                            },
                                            onLongClick = { contextMenuProject = project },
                                            onShare = { shareTargetProject = project },
                                            onToggleFavorite = { onToggleFavorite(project.id, project.isFavorite) },
                                            onDuplicate = { onDuplicateProject(project.id) },
                                            onDelete = { deleteConfirmProject = project },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            displayedProjects.forEach { project ->
                                CompactProjectCard(
                                    project = project,
                                    isActive = project.id == state.activeProjectId,
                                    isSelected = project.id in selectedProjectIds,
                                    inSelectionMode = selectedProjectIds.isNotEmpty(),
                                    isCompactGrid = false,
                                    isRtl = isRtl,
                                    onClick = {
                                        if (selectedProjectIds.isNotEmpty()) {
                                            selectedProjectIds = if (project.id in selectedProjectIds) {
                                                selectedProjectIds - project.id
                                            } else {
                                                selectedProjectIds + project.id
                                            }
                                        } else {
                                            onReopenProject(project.id)
                                        }
                                    },
                                    onLongClick = { contextMenuProject = project },
                                    onShare = { shareTargetProject = project },
                                    onToggleFavorite = { onToggleFavorite(project.id, project.isFavorite) },
                                    onDuplicate = { onDuplicateProject(project.id) },
                                    onDelete = { deleteConfirmProject = project },
                                    modifier = Modifier.fillMaxWidth(),
                                )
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

            Spacer(modifier = Modifier.height(84.dp))
        }
    }

        // FAB for New Project
        ExtendedFloatingActionButton(
            onClick = projectActions.onNewProject,
            icon = { Icon(Icons.Rounded.Add, contentDescription = strings.newProject) },
            text = { Text(strings.newProject, fontWeight = FontWeight.Bold) },
            containerColor = ext.accent,
            contentColor = accessibleOnColor(ext.accent),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_project_fab"),
        )
    }

    contextMenuProject?.let { target ->
        AlertDialog(
            onDismissRequest = { contextMenuProject = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(target.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedGlowButton(
                        text = strings.renameProject,
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            contextMenuProject = null
                            renameTargetProject = target
                            renameDraft = target.name
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_rename_project_${target.id}",
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "إعدادات التطبيق المُولّد" else "Generated App Settings",
                        icon = Icons.Rounded.Tune,
                        onClick = {
                            contextMenuProject = null
                            onOpenGeneratedAppSettings(target.id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_generated_settings_${target.id}",
                    )
                    OutlinedGlowButton(
                        text = strings.selectedCountLabel.let { if (isRtl) "تحديد متعدد" else "Select Multiple" },
                        icon = Icons.Rounded.CheckBox,
                        onClick = {
                            contextMenuProject = null
                            selectedProjectIds = selectedProjectIds + target.id
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_select_multiple_${target.id}",
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { contextMenuProject = null }) { Text(strings.cancel) }
            },
        )
    }

    if (showBulkDeleteConfirm && selectedProjectIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.deleteProjectConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text("${strings.deleteProjectConfirmBody} (${selectedProjectIds.size})") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ids = selectedProjectIds
                        showBulkDeleteConfirm = false
                        selectedProjectIds = emptySet()
                        onDeleteProjects(ids)
                    },
                    modifier = Modifier.testTag("confirm_bulk_delete_btn"),
                ) {
                    Text(strings.deleteProject, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text(strings.cancel) }
            },
        )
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
            onOpenMultiModelAdmin = {
                showAdminPanel = false
                settingsActions.onOpenMultiModelAdmin()
            },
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
                    text = strings.deleteProjectConfirmTitle,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "${target.name}\n${strings.deleteProjectConfirmBody}",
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
                        text = strings.deleteProject,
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun CompactProjectCard(
    project: ProjectSummary,
    isActive: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    isCompactGrid: Boolean,
    isRtl: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val borderColor = when {
        isSelected -> ext.accent
        else -> ext.cardBorder
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) ext.accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (isActive) 2.dp else 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("project_card_${project.id}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Thumbnail + Title & Clean 12sp Metadata Line
            if (isCompactGrid) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        ProjectThumbnailImage(
                            projectId = project.id,
                            projectName = project.name,
                            initialPath = project.thumbnailPath,
                            updatedAt = project.updatedAt,
                            modifier = Modifier.fillMaxWidth().height(84.dp),
                        )
                        if (inSelectionMode) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onClick() },
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                    ProjectTitleAndMetaColumn(
                        project = project,
                        isActive = isActive,
                        isRtl = isRtl,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (inSelectionMode) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onClick() },
                            modifier = Modifier.size(48.dp).testTag("select_checkbox_${project.id}"),
                        )
                    }
                    ProjectThumbnailImage(
                        projectId = project.id,
                        projectName = project.name,
                        initialPath = project.thumbnailPath,
                        updatedAt = project.updatedAt,
                        modifier = Modifier.size(72.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    ProjectTitleAndMetaColumn(
                        project = project,
                        isActive = isActive,
                        isRtl = isRtl,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(color = ext.cardBorder)

            // Row 2: Open/Continue primary pill + 4 clean icon buttons (>=48dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onClick,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) ext.success.copy(alpha = 0.14f) else ext.accent.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (isActive) ext.success.copy(alpha = 0.4f) else ext.accent.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reopen_project_${project.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isCompactGrid) 10.dp else 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (isActive) ext.success else ext.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isActive) strings.continueProject else strings.reopenProject,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isActive) ext.success else ext.accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.size(48.dp).testTag("share_project_${project.id}"),
                    ) {
                        Icon(Icons.Rounded.Share, strings.shareProject, tint = ext.accent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp).testTag("favorite_project_${project.id}"),
                    ) {
                        Icon(
                            imageVector = if (project.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = strings.sortFavorites,
                            tint = if (project.isFavorite) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (!isCompactGrid) {
                        IconButton(
                            onClick = onDuplicate,
                            modifier = Modifier.size(48.dp).testTag("duplicate_project_${project.id}"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, strings.duplicateProject, tint = ext.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(48.dp).testTag("delete_project_${project.id}"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, strings.deleteProject, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        }
                    } else {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(48.dp).testTag("delete_project_${project.id}"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, strings.deleteProject, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectTitleAndMetaColumn(
    project: ProjectSummary,
    isActive: Boolean,
    isRtl: Boolean,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                    color = ext.success.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50.dp),
                ) {
                    Text(
                        text = strings.currentlyOpenBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.success,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            val typeText = if (project.projectType == ProjectType.APP) strings.appsFilterLabel else strings.websitesFilterLabel
            Text(
                text = typeText,
                fontSize = 12.sp,
                color = if (project.projectType == ProjectType.APP) ext.accent else ext.softViolet,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "• ${formatRelativeDateLabel(project.updatedAt, isRtl)} • ${formatFileCountLabel(project.assetCount + 1, isRtl)} • ${formatByteSize(project.totalSizeBytes)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
