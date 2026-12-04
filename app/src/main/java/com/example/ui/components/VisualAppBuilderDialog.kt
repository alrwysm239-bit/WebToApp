package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.ProjectType
import com.example.domain.BuilderBlockKind
import com.example.domain.SpecializedBuilderPreset
import com.example.domain.VisualBlockItem
import com.example.domain.VisualBuilderCatalog
import com.example.ui.theme.LocalWebForgeColors
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VisualAppBuilderDialog(
    isRtl: Boolean,
    onDismiss: () -> Unit,
    onCreateNewProject: (name: String, type: ProjectType, html: String) -> Unit,
    onApplyToCurrentProject: (name: String, type: ProjectType, html: String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // 0 = 13 Specialized Builders, 1 = Custom Visual Block Builder, 2 = Live Preview
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedPreset by remember { mutableStateOf<SpecializedBuilderPreset?>(VisualBuilderCatalog.specializedBuilders.first()) }
    var projectTitle by remember { mutableStateOf(if (isRtl) "تطبيقي الذكي" else "My Smart App") }
    var projectType by remember { mutableStateOf(ProjectType.APP) }
    var accentHex by remember { mutableStateOf("#5B3DF5") }
    var useRtlOutput by remember { mutableStateOf(isRtl) }

    val customBlocks = remember {
        mutableStateListOf(
            VisualBlockItem("init_1", BuilderBlockKind.NAVBAR, projectTitle, "Menu", if (isRtl) "ابدأ" else "Start"),
            VisualBlockItem("init_2", BuilderBlockKind.HERO, if (isRtl) "مرحباً بك" else "Welcome", if (isRtl) "مبني بالبناء المرئي بدون كود" else "Built visually without code", if (isRtl) "اكتشف" else "Explore"),
            VisualBlockItem("init_3", BuilderBlockKind.CRUD_LIST, if (isRtl) "إدارة المهام" else "Item Manager", if (isRtl) "أضف واحذف بسهولة" else "Add and remove items", "+"),
            VisualBlockItem("init_4", BuilderBlockKind.FOOTER, projectTitle, "© 2026", ""),
        )
    }

    val generatedHtml = remember(activeTab, selectedPreset, projectTitle, accentHex, useRtlOutput, customBlocks.toList()) {
        val preset = selectedPreset
        if (activeTab == 0 && preset != null) {
            preset.buildHtml(projectTitle.ifBlank { if (useRtlOutput) preset.titleAr else preset.titleEn }, accentHex, useRtlOutput)
        } else {
            VisualBuilderCatalog.assembleCustomBlocksHtml(
                projectTitle = projectTitle,
                accentHex = accentHex,
                isRtl = useRtlOutput,
                blocks = customBlocks.toList(),
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("visual_app_builder_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 700.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "البناء المرئي و 13 منشئ تطبيقات متخصص" else "Visual No-Code & 13 Specialized Builders",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isRtl) "صمّم مواقع وتطبيقات متكاملة بدون كود مع معاينة حية فورية" else "Build interactive apps & sites visually with live preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Mode Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text(if (isRtl) "13 منشئ متخصص" else "13 Specialized Builders", maxLines = 1) },
                    modifier = Modifier.testTag("builder_tab_specialized"),
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text(if (isRtl) "بناء العناصر البصري" else "Visual Block Editor", maxLines = 1) },
                    modifier = Modifier.testTag("builder_tab_blocks"),
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.Visibility, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "معاينة حية" else "Live Preview", maxLines = 1) },
                    modifier = Modifier.testTag("builder_tab_preview"),
                )
            }

            // Shared Title, Accent & Type Controls
            OutlinedTextField(
                value = projectTitle,
                onValueChange = { projectTitle = it },
                label = { Text(if (isRtl) "اسم التطبيق / الموقع" else "App / Site Title") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = projectType == ProjectType.APP,
                    onClick = { projectType = ProjectType.APP },
                    leadingIcon = { Icon(Icons.Rounded.Android, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "تطبيق" else "App") },
                )
                FilterChip(
                    selected = projectType == ProjectType.WEBSITE,
                    onClick = { projectType = ProjectType.WEBSITE },
                    leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "موقع" else "Site") },
                )
                Spacer(Modifier.weight(1f))
                listOf("#5B3DF5", "#00C6FF", "#34E0A1", "#F59E0B", "#F43F5E").forEach { hex ->
                    val c = Color(android.graphics.Color.parseColor(hex))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (accentHex == hex) 2.5.dp else 1.dp,
                                color = if (accentHex == hex) Color.White else ext.cardBorder,
                                shape = CircleShape,
                            )
                            .clickable { accentHex = hex },
                    )
                }
            }

            when (activeTab) {
                0 -> {
                    // 13 Specialized App & Website Builders
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VisualBuilderCatalog.specializedBuilders.forEach { preset ->
                            val isSelected = selectedPreset?.id == preset.id
                            val pAccent = runCatching { Color(android.graphics.Color.parseColor(preset.accentHex)) }.getOrDefault(ext.accent)
                            Surface(
                                onClick = {
                                    selectedPreset = preset
                                    projectType = preset.defaultType
                                    accentHex = preset.accentHex
                                    projectTitle = if (isRtl) preset.titleAr else preset.titleEn
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) pAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.background,
                                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) pAccent else ext.cardBorder),
                                modifier = Modifier.fillMaxWidth().testTag("specialized_builder_${preset.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(pAccent.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("${preset.number}", color = pAccent, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isRtl) preset.titleAr else preset.titleEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (isRtl) preset.descAr else preset.descEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    // Reorderable Visual Block Builder
                    Text(
                        text = if (isRtl) "أضف أو رتّب عناصر الصفحة:" else "Add or reorder visual blocks:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BuilderBlockKind.entries.forEach { kind ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    customBlocks.add(
                                        VisualBlockItem(
                                            uid = UUID.randomUUID().toString(),
                                            kind = kind,
                                            title = if (isRtl) kind.labelAr else kind.labelEn,
                                            subtitle = if (isRtl) "وصف قابل للتعديل" else "Editable description",
                                            ctaText = if (isRtl) "تنفيذ" else "Action",
                                        ),
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(14.dp)) },
                                label = { Text(if (isRtl) kind.labelAr else kind.labelEn, maxLines = 1) },
                            )
                        }
                    }
                    customBlocks.forEachIndexed { index, block ->
                        Surface(
                            color = MaterialTheme.colorScheme.background,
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
                                    Text(
                                        text = "${index + 1}. ${if (isRtl) block.kind.labelAr else block.kind.labelEn}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        enabled = index > 0,
                                        onClick = {
                                            val item = customBlocks.removeAt(index)
                                            customBlocks.add(index - 1, item)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        enabled = index < customBlocks.lastIndex,
                                        onClick = {
                                            val item = customBlocks.removeAt(index)
                                            customBlocks.add(index + 1, item)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { customBlocks.removeAt(index) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                                OutlinedTextField(
                                    value = block.title,
                                    onValueChange = { customBlocks[index] = block.copy(title = it) },
                                    label = { Text(if (isRtl) "العنوان" else "Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = block.subtitle,
                                    onValueChange = { customBlocks[index] = block.copy(subtitle = it) },
                                    label = { Text(if (isRtl) "الوصف" else "Subtitle") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
                else -> {
                    // Live Interactive Preview inside Sheet
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                    ) {
                        @SuppressLint("SetJavaScriptEnabled")
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webChromeClient = WebChromeClient()
                                    loadDataWithBaseURL("https://webforge.local/", generatedHtml, "text/html", "UTF-8", null)
                                }
                            },
                            update = { wv ->
                                wv.loadDataWithBaseURL("https://webforge.local/", generatedHtml, "text/html", "UTF-8", null)
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GradientButton(
                    text = if (isRtl) "إنشاء مشروع جديد" else "Create Project",
                    icon = Icons.Rounded.AddCircleOutline,
                    onClick = {
                        onCreateNewProject(projectTitle.ifBlank { "Visual App" }, projectType, generatedHtml)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "visual_builder_create_project_btn",
                )
                OutlinedButton(
                    onClick = {
                        onApplyToCurrentProject(projectTitle.ifBlank { "Visual App" }, projectType, generatedHtml)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("visual_builder_apply_current_btn"),
                ) {
                    Text(if (isRtl) "تطبيق على الحالي" else "Apply to Current", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
