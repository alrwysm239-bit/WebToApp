package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.mutableIntStateOf
import com.example.ai.AiQuickAction
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatMode
import com.example.data.model.AiCodeReviewResult
import com.example.data.model.AiFilePatch
import com.example.data.model.AiIconStyle
import com.example.data.model.AiIdentitySuggestion
import com.example.data.model.AiTaskState
import com.example.data.model.AppExportConfig
import com.example.data.model.DiffType
import com.example.data.model.PendingVisionAttachment
import com.example.data.model.ProjectAsset
import com.example.data.model.SubdomainCheckResult
import com.example.data.model.formatByteSize
import com.example.data.model.TemplateItem
import com.example.domain.CodeLinterAndAudit
import com.example.domain.TemplateCatalog
import androidx.compose.runtime.Immutable
import com.example.ui.WebForgeUiState
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily

@Immutable
class AiStudioSheetCoreActions(
    val onGenerateSite: (prompt: String, mobileAppMode: Boolean) -> Unit,
    val onQuickAction: (AiQuickAction) -> Unit,
    val onPickVisionImage: () -> Unit,
    val onClearVisionImage: () -> Unit,
    val onSendChat: (String, AiChatMode) -> Unit,
    val onClearChat: () -> Unit,
    val onApplyProposedCode: (String) -> Unit,
    val onApplyAndPreview: (String) -> Unit,
    val onApplyAndBuildApk: (String) -> Unit,
    val onApplyFilePatches: (List<AiFilePatch>) -> Unit = {},
    val onOpenFullGeminiChat: () -> Unit = {},
    val onOpenOfflineHistory: () -> Unit = {},
    val onStopAi: () -> Unit = {},
    val onRetryLastAction: () -> Unit,
    val onDiscardTask: () -> Unit,
    val onCopiedFeedback: () -> Unit,
)

@Immutable
class AiStudioSheetProActions(
    val onAutoDetectIdentity: () -> Unit,
    val onSuggestIdentityWithAi: (String) -> Unit,
    val onPinIdentityItem: (Int) -> Unit = {},
    val onAutoPickEverything: () -> Unit = {},
    val onGenerateSuffixPackage: () -> Unit = {},
    val onApplyIdentity: (name: String, packageName: String, domain: String, colorHex: String, updateHtml: Boolean) -> Unit,
    val onGenerateAiIcon: (stylePrompt: String) -> Unit,
    val onGenerateFourIcons: (AiIconStyle, String?, String) -> Unit = { _, _, p -> onGenerateAiIcon(p) },
    val onSelectAiIconOption: (Int) -> Unit = {},
    val onApplyAiIcon: () -> Unit,
    val onExportFullIconPack: () -> Unit = {},
    val onApplyFullWebsiteProps: (String, String, String, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    val onUndoWebsiteCustomize: () -> Unit = {},
    val onCheckSubdomains: (List<String>) -> Unit = {},
    val onCustomizeWebsiteWithAi: (siteName: String, domain: String, colorHex: String, notes: String) -> Unit,
    val onRunDeepReview: (Boolean) -> Unit = {},
    val onGeneratePage: (String) -> Unit = {},
    val onPickScreenshotToHtml: () -> Unit = {},
    val onGenerateMarketingCopy: (String) -> Unit = {},
    val onGenerateMultiLangLegal: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    val onAddLegalPageToAssets: (String, String) -> Unit = { _, _ -> },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesBrowserSheet(
    isRtl: Boolean,
    onSelectTemplate: (TemplateItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("ALL") }

    val categories = remember(isRtl) {
        val all = TemplateCatalog.allTemplates.map { if (isRtl) it.categoryAr else it.categoryEn }.distinct()
        listOf("ALL") + all
    }

    val filtered = remember(search, selectedCat, isRtl) {
        TemplateCatalog.allTemplates.filter { item ->
            val cat = if (isRtl) item.categoryAr else item.categoryEn
            val matchesCat = selectedCat == "ALL" || cat == selectedCat
            val title = if (isRtl) item.titleAr else item.titleEn
            val desc = if (isRtl) item.descriptionAr else item.descriptionEn
            val matchesSearch = search.isBlank() ||
                title.contains(search, true) ||
                desc.contains(search, true)
            matchesCat && matchesSearch
        }
    }

    LockedModalBottomSheet(
        title = strings.templatesTitle,
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "templates_sheet_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = ext.accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50.dp),
                ) {
                    Text(
                        text = "${TemplateCatalog.allTemplates.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(strings.searchPlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("templates_search_input"),
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(if (cat == "ALL") (if (isRtl) "الكل" else "All") else cat) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            filtered.forEach { tpl ->
                Surface(
                    onClick = {
                        onSelectTemplate(tpl)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TemplateThumbnailImage(
                            templateId = tpl.id,
                            title = if (isRtl) tpl.titleAr else tpl.titleEn,
                            html = tpl.html,
                            accentHex = tpl.accentHex,
                            modifier = Modifier.size(width = 72.dp, height = 52.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRtl) tpl.titleAr else tpl.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isRtl) tpl.descriptionAr else tpl.descriptionEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = ext.accent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = if (isRtl) tpl.categoryAr else tpl.categoryEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileManagerSheet(
    assets: List<ProjectAsset>,
    selectedPath: String?,
    unusedAssetPaths: Set<String> = emptySet(),
    isRtl: Boolean = true,
    onSelectFile: (String?) -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameFile: (oldPath: String, newPath: String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onAttachLocalFile: () -> Unit,
    onAttachImageFile: () -> Unit = onAttachLocalFile,
    onAttachFontFile: () -> Unit = onAttachLocalFile,
    onAttachPdfFile: () -> Unit = onAttachLocalFile,
    onOpenPdfFile: (String) -> Unit = {},
    onOpenPdfWith: (String) -> Unit = {},
    onSharePdfFile: (String) -> Unit = {},
    onEmbedPdfFile: (String) -> Unit = {},
    onDuplicateFile: (String) -> Unit = {},
    onDetectUnused: () -> Unit = {},
    onDeleteUnused: () -> Unit = {},
    onCompressAssetWebP: (String) -> Unit = {},
    onOptimizeSvgFile: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    var newFilePath by remember { mutableStateOf("styles/custom.css") }
    var renamingAsset by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var onlyPdfFilter by remember { mutableStateOf(false) }

    val pdfCount = remember(assets) {
        assets.count { it.path.endsWith(".pdf", true) || it.mimeType.equals("application/pdf", true) }
    }
    val visibleAssets = remember(assets, onlyPdfFilter) {
        if (onlyPdfFilter) {
            assets.filter { it.path.endsWith(".pdf", true) || it.mimeType.equals("application/pdf", true) }
        } else {
            assets
        }
    }

    LockedModalBottomSheet(
        title = strings.fileManagerTitle,
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "file_manager_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newFilePath,
                    onValueChange = { newFilePath = it },
                    label = { Text("path/file.css | .js | .html") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (newFilePath.isNotBlank()) {
                            onCreateFile(newFilePath)
                            newFilePath = ""
                        }
                    },
                    modifier = Modifier.size(48.dp).testTag("create_file_button"),
                ) {
                    Icon(Icons.Rounded.Add, "Create", tint = ext.success)
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onAttachPdfFile,
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp), tint = Color(0xFFFB7185)) },
                    label = { Text(if (isRtl) "ملف PDF" else "PDF File") },
                    modifier = Modifier.testTag("fm_upload_pdf_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onAttachImageFile,
                    leadingIcon = { Icon(Icons.Rounded.Image, null, Modifier.size(16.dp), tint = ext.accent) },
                    label = { Text(if (isRtl) "صورة (images/)" else "Image (images/)") },
                    modifier = Modifier.testTag("fm_upload_image_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onAttachFontFile,
                    leadingIcon = { Icon(Icons.Rounded.FontDownload, null, Modifier.size(16.dp), tint = ext.softViolet) },
                    label = { Text(if (isRtl) "خط (fonts/)" else "Font (fonts/)") },
                    modifier = Modifier.testTag("fm_upload_font_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onAttachLocalFile,
                    leadingIcon = { Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp), tint = ext.success) },
                    label = { Text(if (isRtl) "ملف عام" else "Any File") },
                    modifier = Modifier.testTag("fm_upload_file_chip"),
                )
            }

            if (assets.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (pdfCount > 0) {
                        FilterChip(
                            selected = onlyPdfFilter,
                            onClick = { onlyPdfFilter = !onlyPdfFilter },
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp), tint = Color(0xFFFB7185)) },
                            label = { Text("PDF ($pdfCount)") },
                            modifier = Modifier.testTag("fm_filter_pdf_chip"),
                        )
                    }
                    FilterChip(
                        selected = unusedAssetPaths.isNotEmpty(),
                        onClick = onDetectUnused,
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(16.dp), tint = ext.warning) },
                        label = {
                            Text(
                                if (isRtl) "فحص غير المستخدمة" else "Detect Unused",
                            )
                        },
                        modifier = Modifier.testTag("fm_detect_unused_chip"),
                    )
                    if (unusedAssetPaths.isNotEmpty()) {
                        FilterChip(
                            selected = true,
                            onClick = onDeleteUnused,
                            leadingIcon = {
                                Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            },
                            label = {
                                Text(
                                    text = if (isRtl) "حذف غير المستخدم (${unusedAssetPaths.size})"
                                    else "Delete Unused (${unusedAssetPaths.size})",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            modifier = Modifier.testTag("fm_delete_unused_chip"),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            if (!onlyPdfFilter) {
                Surface(
                    onClick = {
                        onSelectFile(null)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedPath == null) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, if (selectedPath == null) ext.accent else ext.cardBorder),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Description, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("index.html (Entry)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            visibleAssets.forEach { asset ->
                val isSelected = selectedPath == asset.path
                val isUnused = asset.path in unusedAssetPaths
                val isPdf = asset.path.endsWith(".pdf", ignoreCase = true) ||
                    asset.mimeType.equals("application/pdf", ignoreCase = true)
                val isCompressibleImage = asset.mimeType.startsWith("image/", ignoreCase = true) &&
                    !asset.mimeType.contains("webp", ignoreCase = true) &&
                    !asset.mimeType.contains("svg", ignoreCase = true) &&
                    !asset.base64Content.isNullOrBlank()
                Surface(
                    onClick = {
                        if (isPdf) {
                            onDismiss()
                            onOpenPdfFile(asset.path)
                        } else if (asset.isText) {
                            onSelectFile(asset.path)
                            onDismiss()
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        isPdf -> Color(0xFFF43F5E).copy(alpha = 0.08f)
                        isUnused -> ext.warning.copy(alpha = 0.1f)
                        else -> MaterialTheme.colorScheme.background
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSelected -> ext.accent
                            isPdf -> Color(0xFFFB7185).copy(alpha = 0.5f)
                            isUnused -> ext.warning.copy(alpha = 0.65f)
                            else -> ext.cardBorder
                        },
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isPdf) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFF43F5E).copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFFB7185), modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = asset.path,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isPdf) {
                                        Surface(
                                            color = Color(0xFFF43F5E).copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "PDF",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFB7185),
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (isUnused && !isPdf) {
                                        Surface(
                                            color = ext.warning.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = if (isRtl) "غير مستخدم" else "Unused",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.warning,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${asset.mimeType} • ${formatByteSize(asset.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (isPdf) {
                                Row(
                                    modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenPdfFile(asset.path)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("fm_open_pdf_${asset.path}"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "فتح" else "Open", color = Color(0xFFFB7185), fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenPdfWith(asset.path)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("fm_open_with_pdf_${asset.path}"),
                                    ) {
                                        Icon(Icons.Rounded.OpenInNew, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "فتح باستخدام" else "Open With", color = ext.accent)
                                    }
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onEmbedPdfFile(asset.path)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("fm_embed_pdf_${asset.path}"),
                                    ) {
                                        Text(strings.embedPdfInProject, color = ext.softViolet, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else if (asset.path.endsWith(".svg", ignoreCase = true) && asset.isText) {
                                TextButton(
                                    onClick = { onOptimizeSvgFile(asset.path) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("optimize_svg_${asset.path}"),
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(strings.optimizeSvgBtn, color = ext.accent, fontWeight = FontWeight.Bold)
                                }
                            } else if (isCompressibleImage) {
                                TextButton(
                                    onClick = { onCompressAssetWebP(asset.path) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("compress_webp_${asset.path}"),
                                ) {
                                    Icon(Icons.Rounded.Compress, null, tint = ext.success, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("WebP", color = ext.success, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isPdf) {
                                    IconButton(
                                        onClick = { onSharePdfFile(asset.path) },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Share, if (isRtl) "مشاركة" else "Share", tint = ext.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { onDuplicateFile(asset.path) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, if (isRtl) "نسخ" else "Copy", tint = ext.accent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        renamingAsset = asset.path
                                        renameInput = asset.path
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, "Rename", tint = ext.accent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteFile(asset.path) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (renamingAsset != null) {
        AlertDialog(
            onDismissRequest = { renamingAsset = null },
            title = { Text("Rename / Move") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = renamingAsset
                    if (target != null) onRenameFile(target, renameInput)
                    renamingAsset = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingAsset = null }) { Text(strings.cancel) }
            },
        )
    }
}

@Composable
fun UrlGithubImportDialog(
    onImportUrl: (String) -> Unit,
    onImportGitHub: (owner: String, repo: String, branch: String, token: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    var mode by remember { mutableStateOf(0) } // 0 = URL, 1 = GitHub
    var urlInput by remember { mutableStateOf("https://example.com") }
    var owner by remember { mutableStateOf("") }
    var repo by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("main") }
    var ghToken by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        GlowingFrameCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.importFromUrl, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, strings.close)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        label = { Text("Web URL") },
                    )
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        label = { Text("GitHub Repo") },
                    )
                }

                Spacer(Modifier.height(10.dp))
                if (mode == 0) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("https://...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("import_url_input"),
                    )
                    Spacer(Modifier.height(14.dp))
                    GradientButton(
                        text = strings.importFromUrl,
                        icon = Icons.Rounded.CloudDownload,
                        onClick = {
                            onImportUrl(urlInput)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = owner,
                        onValueChange = { owner = it },
                        label = { Text("GitHub Owner / Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = repo,
                        onValueChange = { repo = it },
                        label = { Text("Repository Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = branch,
                            onValueChange = { branch = it },
                            label = { Text("Branch") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = ghToken,
                            onValueChange = { ghToken = it },
                            label = { Text("Token (Optional)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    GradientButton(
                        text = strings.importFromGithub,
                        icon = Icons.Rounded.CloudDownload,
                        onClick = {
                            onImportGitHub(owner, repo, branch.ifBlank { "main" }, ghToken)
                            onDismiss()
                        },
                        enabled = owner.isNotBlank() && repo.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiAiStudioSheet(
    initialPrompt: String?,
    initialMobileAppMode: Boolean = true,
    state: WebForgeUiState,
    coreActions: AiStudioSheetCoreActions,
    proActions: AiStudioSheetProActions,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val projectName = state.projectName
    val appConfig = state.appConfig
    val currentCode = state.currentEditorCode
    val aiTaskState = state.aiTaskState
    val chatHistory = state.aiChatHistory
    val pendingVisionAttachment = state.pendingVisionAttachment
    val aiIdentitySuggestion = state.aiIdentitySuggestion
    val isGeneratingIdentity = state.isGeneratingIdentity
    val isGeneratingAiIcon = state.isGeneratingAiIcon
    val aiGeneratedIconPreviewBase64 = state.aiGeneratedIconPreviewBase64
    val aiIconOptions = state.aiIconOptions
    val selectedAiIconIndex = state.selectedAiIconIndex
    val canUndoWebsiteCustomize = state.canUndoWebsiteCustomize
    val subdomainChecks = state.subdomainChecks
    val isCheckingSubdomains = state.isCheckingSubdomains
    val aiCodeReviewResult = state.aiCodeReviewResult
    val isRunningAiReview = state.isRunningAiReview
    val generatedMarketingCopy = state.generatedMarketingCopy
    val generatedLegalHtml = state.generatedLegalHtml
    val isOffline = state.isEffectiveOffline
    val isRtl = state.settings.language.isRtl

    var activeTab by remember { mutableIntStateOf(0) } // 0=Build, 1=Chat+Vision, 2=Smart 14, 3=Identity+Icon+Domain, 4=Pro AI
    var sitePrompt by remember(initialPrompt) { mutableStateOf(initialPrompt.orEmpty()) }
    var isMobileAppMode by remember(initialMobileAppMode) { mutableStateOf(initialMobileAppMode) }

    val ideaPresets = remember(isRtl) {
        if (isRtl) {
            listOf(
                "متجر إلكتروني" to "تطبيق متجر إلكتروني متكامل بالعربية مع أقسام المنتجات، سلة تسوق تحفظ محلياً، البحث، وإتمام الطلب",
                "تطبيق مهام To-Do" to "تطبيق إدارة المهام اليومية والأولويات مع فئات وإحصائيات إنجاز وحفظ تلقائي localStorage",
                "آلة حاسبة علمية" to "تطبيق آلة حاسبة علمية حديثة مع سجل العمليات الحسابية ووضع داكن وأزرار سلسة",
                "لعبة ذكاء X-O" to "لعبة إكس أو وتحدي الذاكرة بتصميم نيون جذاب مع نظام نقاط ومؤثرات صوتية برمجية",
                "تطبيق اختبارات Quiz" to "تطبيق اختبارات ثقافية وبرمجية تفاعلي مع مؤقت عد تنازلي وحساب النتيجة والرتبة",
                "قائمة مطعم + واتساب" to "تطبيق منيو مطعم وكافيه فاخر مع سلة طلبات وإرسال الفاتورة مباشرة عبر واتساب",
                "محفظة أعمال" to "موقع بورتفوليو شخصي احترافي مع معرض مشاريع ونموذج تواصل وإحصائيات",
                "لوحة تحكم SaaS" to "لوحة تحكم تحليلات ومبيعات تفاعلية مع رسوم بيانية SVG وجداول ومقاييس أداء",
            )
        } else {
            listOf(
                "E-Commerce App" to "Complete mobile e-commerce app with product catalog, search, localStorage cart, and checkout modal",
                "Task Manager" to "Interactive To-Do & habit tracker mobile app with tabs, priority filters, stats, and localStorage sync",
                "Calculator App" to "Sleek scientific calculator mobile app with calculation history drawer and haptic-style visual feedback",
                "Puzzle Game" to "Modern neon Tic-Tac-Toe & Memory Match mini-game app with scoreboard and difficulty modes",
                "Quiz Challenge" to "Interactive trivia quiz app with countdown timer, progress bar, and score breakdown",
                "Restaurant Menu" to "Digital restaurant menu app with food categories, cart drawer, and WhatsApp order summary",
                "Portfolio Site" to "Modern responsive developer portfolio website with animated hero, project gallery, and contact form",
                "SaaS Dashboard" to "Interactive analytics dashboard web-app with SVG charts, KPI cards, and dark/light toggle",
            )
        }
    }

    LockedModalBottomSheet(
        title = if (isRtl) "استوديو Gemini المتكامل للذكاء الاصطناعي" else "Full Gemini AI Studio",
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "ai_studio_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = ext.accent)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "بناء، دردشة حرة، فحص صور المشاكل، توليد اسم وباكج وأيقونة ودومين" else "Build, ask anything, screenshot debugging, AI brand/icon/domain",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = coreActions.onOpenOfflineHistory,
                    modifier = Modifier.testTag("ai_studio_offline_history_btn"),
                ) {
                    Icon(Icons.Rounded.History, if (isRtl) "سجل الأوفلاين" else "Offline History", tint = ext.accent)
                }
            }
            Spacer(Modifier.height(8.dp))

            OutlinedGlowButton(
                text = if (isRtl) "فتح دردشة Gemini بملء الشاشة ✨" else "Open Fullscreen Gemini Chat ✨",
                icon = Icons.Rounded.OpenInFull,
                onClick = coreActions.onOpenFullGeminiChat,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ai_open_fullscreen_chat_btn",
            )
            Spacer(Modifier.height(10.dp))

            if (isOffline) {
                Text(strings.offlineAiDisabledMsg, color = ext.warning, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
            }

            // 5-Tab Studio Bar
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "بناء" else "Build") },
                    modifier = Modifier.testTag("ai_tab_build"),
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.Chat, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "دردشة وصور" else "Chat & Vision") },
                    modifier = Modifier.testTag("ai_tab_chat"),
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "ميزات ذكية (14)" else "Smart (14)") },
                    modifier = Modifier.testTag("ai_tab_features"),
                )
                FilterChip(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "الهوية والأيقونة والدومين" else "Brand, Icon & Domain") },
                    modifier = Modifier.testTag("ai_tab_identity"),
                )
                FilterChip(
                    selected = activeTab == 4,
                    onClick = { activeTab = 4 },
                    leadingIcon = { Icon(Icons.Rounded.Build, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "أدوات متقدمة" else "Pro AI Tools") },
                    modifier = Modifier.testTag("ai_tab_pro_tools"),
                )
            }

            Spacer(Modifier.height(10.dp))

            when (activeTab) {
                0 -> {
                    // Build Mode Selector: Interactive HTML5 App vs Responsive Website
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isMobileAppMode,
                            onClick = { isMobileAppMode = true },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (isRtl) "تطبيق جوال HTML5" else "Mobile HTML5 App") },
                            modifier = Modifier.testTag("ai_mode_app_chip"),
                        )
                        FilterChip(
                            selected = !isMobileAppMode,
                            onClick = { isMobileAppMode = false },
                            leadingIcon = { Icon(Icons.Rounded.Language, null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (isRtl) "موقع ويب متكامل" else "Responsive Website") },
                            modifier = Modifier.testTag("ai_mode_website_chip"),
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ideaPresets.forEach { (title, fullPrompt) ->
                            FilterChip(
                                selected = sitePrompt == fullPrompt,
                                onClick = { sitePrompt = fullPrompt },
                                label = { Text(title) },
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = sitePrompt,
                        onValueChange = { sitePrompt = it },
                        label = { Text(strings.aiGenerateHint) },
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("ai_site_prompt_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    GradientButton(
                        text = if (isOffline) {
                            if (isRtl) "جدولة التوليد للعمل أوفلاين ⏱" else "Queue AI Build for Offline Sync ⏱"
                        } else if (isRtl) {
                            if (isMobileAppMode) "صناعة التطبيق الآن بذكاء Gemini ✨" else "إنشاء الموقع الآن بذكاء Gemini ✨"
                        } else {
                            if (isMobileAppMode) "Build HTML5 App with Gemini ✨" else "Build Website with Gemini ✨"
                        },
                        icon = Icons.Rounded.AutoAwesome,
                        enabled = sitePrompt.isNotBlank() && aiTaskState !is AiTaskState.Loading && aiTaskState !is AiTaskState.Streaming,
                        onClick = { coreActions.onGenerateSite(sitePrompt, isMobileAppMode) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_generate_site_button",
                    )

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isRtl) "أوامر سريعة:" else "Quick Actions:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val actions = listOf(
                            AiQuickAction.FIX_BUGS to (if (isRtl) "إصلاح الأخطاء" else "Fix Bugs"),
                            AiQuickAction.MAKE_RESPONSIVE to (if (isRtl) "تحسين التجاوب" else "Responsive"),
                            AiQuickAction.CONVERT_RTL_ARABIC to (if (isRtl) "تحويل لعربي RTL" else "Arabic RTL"),
                            AiQuickAction.ADD_DARK_MODE to (if (isRtl) "الوضع الداكن" else "Dark Mode"),
                            AiQuickAction.ADD_BOTTOM_NAV to (if (isRtl) "شريط تنقل سفلي" else "Bottom Nav"),
                            AiQuickAction.OPTIMIZE_SEO_SPEED to (if (isRtl) "تحسين SEO" else "SEO & Speed"),
                        )
                        actions.forEach { (action, label) ->
                            FilterChip(
                                selected = false,
                                onClick = { coreActions.onQuickAction(action) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                1 -> {
                    AiChatAndVisionSection(
                        chatHistory = chatHistory,
                        aiTaskState = aiTaskState,
                        pendingAttachment = pendingVisionAttachment,
                        isOffline = isOffline,
                        isRtl = isRtl,
                        onPickVisionImage = coreActions.onPickVisionImage,
                        onClearVisionImage = coreActions.onClearVisionImage,
                        onSendChat = coreActions.onSendChat,
                        onClearChat = coreActions.onClearChat,
                        onApplyProposedCode = coreActions.onApplyProposedCode,
                        onApplyAndPreview = coreActions.onApplyAndPreview,
                        onCopiedFeedback = coreActions.onCopiedFeedback,
                    )
                }
                2 -> {
                    AiSmartFeaturesSection(
                        isOffline = isOffline,
                        isRtl = isRtl,
                        isBusy = aiTaskState is AiTaskState.Loading || aiTaskState is AiTaskState.Streaming,
                        onQuickAction = coreActions.onQuickAction,
                    )
                }
                3 -> {
                    AiIdentityIconDomainSection(
                        projectName = projectName,
                        appConfig = appConfig,
                        currentCode = currentCode,
                        identitySuggestion = aiIdentitySuggestion,
                        isGeneratingIdentity = isGeneratingIdentity,
                        isGeneratingIcon = isGeneratingAiIcon,
                        aiGeneratedIconBase64 = aiGeneratedIconPreviewBase64,
                        aiIconOptions = aiIconOptions,
                        selectedAiIconIndex = selectedAiIconIndex,
                        canUndoWebsiteCustomize = canUndoWebsiteCustomize,
                        subdomainChecks = subdomainChecks,
                        isCheckingSubdomains = isCheckingSubdomains,
                        isOffline = isOffline,
                        isRtl = isRtl,
                        onAutoDetectIdentity = proActions.onAutoDetectIdentity,
                        onSuggestIdentityWithAi = proActions.onSuggestIdentityWithAi,
                        onPinIdentityItem = proActions.onPinIdentityItem,
                        onAutoPickEverything = proActions.onAutoPickEverything,
                        onGenerateSuffixPackage = proActions.onGenerateSuffixPackage,
                        onApplyIdentity = proActions.onApplyIdentity,
                        onGenerateAiIcon = proActions.onGenerateAiIcon,
                        onGenerateFourIcons = proActions.onGenerateFourIcons,
                        onSelectAiIconOption = proActions.onSelectAiIconOption,
                        onApplyAiIcon = proActions.onApplyAiIcon,
                        onExportFullIconPack = proActions.onExportFullIconPack,
                        onApplyFullWebsiteProps = proActions.onApplyFullWebsiteProps,
                        onUndoWebsiteCustomize = proActions.onUndoWebsiteCustomize,
                        onCheckSubdomains = proActions.onCheckSubdomains,
                        onCustomizeWebsiteWithAi = proActions.onCustomizeWebsiteWithAi,
                        onCopiedFeedback = coreActions.onCopiedFeedback,
                    )
                }
                else -> {
                    AiProToolsSection(
                        appName = appConfig.appName.ifBlank { projectName },
                        aiCodeReviewResult = aiCodeReviewResult,
                        isRunningAiReview = isRunningAiReview,
                        generatedMarketingCopy = generatedMarketingCopy,
                        generatedLegalHtml = generatedLegalHtml,
                        isOffline = isOffline,
                        isRtl = isRtl,
                        onRunDeepReview = proActions.onRunDeepReview,
                        onApplyFixedHtml = coreActions.onApplyProposedCode,
                        onGeneratePage = proActions.onGeneratePage,
                        onPickScreenshotToHtml = proActions.onPickScreenshotToHtml,
                        onGenerateMarketingCopy = proActions.onGenerateMarketingCopy,
                        onGenerateMultiLangLegal = proActions.onGenerateMultiLangLegal,
                        onAddLegalPageToAssets = proActions.onAddLegalPageToAssets,
                        onCopiedFeedback = coreActions.onCopiedFeedback,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Unified AI Task Output & Instant Preview / APK Pipeline
            when (aiTaskState) {
                AiTaskState.Idle -> Unit
                AiTaskState.Loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = ext.accent)
                        Spacer(Modifier.width(10.dp))
                        Text(if (isRtl) "Gemini يعمل الآن..." else "Gemini is working...")
                        Spacer(Modifier.width(10.dp))
                        TextButton(onClick = coreActions.onStopAi) {
                            Icon(Icons.Rounded.Stop, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRtl) "إيقاف" else "Stop", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                is AiTaskState.Streaming -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, ext.accent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                            ) {
                                Text(
                                    text = aiTaskState.text.takeLast(1800),
                                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, color = ext.accent),
                                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(10.dp),
                                )
                            }
                        }
                        OutlinedGlowButton(
                            text = if (isRtl) "إيقاف التوليد ⏹" else "Stop Generation ⏹",
                            icon = Icons.Rounded.Stop,
                            onClick = coreActions.onStopAi,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                is AiTaskState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("ai_error_card"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = aiTaskState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedGlowButton(
                                    text = if (isRtl) "إعادة المحاولة" else "Retry",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = coreActions.onRetryLastAction,
                                    modifier = Modifier.weight(1f),
                                    testTag = "ai_retry_button",
                                )
                                TextButton(onClick = coreActions.onDiscardTask) {
                                    Text(strings.close)
                                }
                            }
                        }
                    }
                }
                is AiTaskState.Success -> {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.success),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(aiTaskState.text, style = MaterialTheme.typography.bodySmall, color = ext.success, fontWeight = FontWeight.SemiBold)
                            if (aiTaskState.filePatches.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedGlowButton(
                                    text = if (isRtl) "تطبيق ${aiTaskState.filePatches.size} ملف ✓" else "Apply ${aiTaskState.filePatches.size} File Patch(es) ✓",
                                    icon = Icons.Rounded.Check,
                                    onClick = { coreActions.onApplyFilePatches(aiTaskState.filePatches) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            val proposed = aiTaskState.proposedCode
                            if (proposed != null) {
                                Spacer(Modifier.height(8.dp))
                                DiffPreviewBox(oldCode = currentCode, newCode = proposed)
                                Spacer(Modifier.height(10.dp))
                                GradientButton(
                                    text = if (isRtl) "تشغيل ومعاينة التطبيق فوراً ▶" else "Apply & Live Preview ▶",
                                    icon = Icons.Rounded.PlayArrow,
                                    brush = MintCtaBrush,
                                    contentColor = Color(0xFF0C0A20),
                                    onClick = { coreActions.onApplyAndPreview(proposed) },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "ai_apply_preview_button",
                                )
                                Spacer(Modifier.height(8.dp))
                                GradientButton(
                                    text = if (isRtl) "اعتماد وتحويل إلى تطبيق أندرويد APK" else "Apply & Build Android APK",
                                    icon = Icons.Rounded.Android,
                                    onClick = { coreActions.onApplyAndBuildApk(proposed) },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "ai_apply_apk_button",
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedGlowButton(
                                        text = strings.aiApplyDiff,
                                        icon = Icons.Rounded.Check,
                                        onClick = { coreActions.onApplyProposedCode(proposed) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "ai_apply_diff_button",
                                    )
                                    OutlinedGlowButton(
                                        text = strings.aiDiscardDiff,
                                        icon = Icons.Rounded.Close,
                                        onClick = coreActions.onDiscardTask,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DiffPreviewBox(oldCode: String, newCode: String) {
    val diff = remember(oldCode, newCode) {
        CodeLinterAndAudit.computeLineDiff(oldCode, newCode).take(60)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            color = Color(0xFF0A091B),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp),
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(8.dp)) {
                diff.forEach { line ->
                    val prefix = when (line.type) {
                        DiffType.ADDED -> "+ "
                        DiffType.REMOVED -> "- "
                        DiffType.UNCHANGED -> "  "
                    }
                    val color = when (line.type) {
                        DiffType.ADDED -> Color(0xFF34E0A1)
                        DiffType.REMOVED -> Color(0xFFFF5C7C)
                        DiffType.UNCHANGED -> Color(0xFFA8AED8)
                    }
                    Text(
                        text = prefix + line.text,
                        style = TextStyle(fontFamily = MonoFontFamily, fontSize = 10.5.sp, color = color),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
