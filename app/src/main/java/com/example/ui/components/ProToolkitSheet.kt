package com.example.ui.components

import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.ProjectAsset
import com.example.domain.ProToolkit
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

@Composable
fun ProToolkitSheet(
    isRtl: Boolean,
    assets: List<ProjectAsset>,
    enabledPlugins: Set<String>,
    onTogglePlugin: (pluginId: String, enabled: Boolean) -> Unit,
    onApplyPluginsToProject: () -> Unit,
    onInsertCssBlock: (String) -> Unit,
    onInsertHtmlComponent: (String) -> Unit,
    onInsertSvgIcon: (String) -> Unit,
    onImportFontFile: () -> Unit,
    onInsertFontFaceCss: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    var selectedTab by remember { mutableIntStateOf(0) }

    LockedModalBottomSheet(
        title = if (isRtl) "أدوات التطوير الاحترافية (Pro Studio)" else "Pro Developer Toolkit Studio",
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "pro_toolkit_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "منشئ CSS البصري" else "CSS Builder") },
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.Widgets, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "مكتبة المكونات" else "Components") },
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.FontDownload, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "الأيقونات والخطوط" else "Icons & Fonts") },
                )
                FilterChip(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    leadingIcon = { Icon(Icons.Rounded.Extension, null, Modifier.size(16.dp)) },
                    label = { Text(if (isRtl) "الإضافات (${enabledPlugins.size})" else "Plugins (${enabledPlugins.size})") },
                )
            }

            when (selectedTab) {
                0 -> VisualCssBuilderSection(isRtl = isRtl, onInsertCssBlock = onInsertCssBlock)
                1 -> UiComponentsSection(isRtl = isRtl, onInsertHtmlComponent = onInsertHtmlComponent)
                2 -> IconsAndFontsSection(
                    isRtl = isRtl,
                    assets = assets,
                    onInsertSvgIcon = onInsertSvgIcon,
                    onImportFontFile = onImportFontFile,
                    onInsertFontFaceCss = onInsertFontFaceCss,
                )
                3 -> PluginsManagerSection(
                    isRtl = isRtl,
                    enabledPlugins = enabledPlugins,
                    onTogglePlugin = onTogglePlugin,
                    onApplyPluginsToProject = onApplyPluginsToProject,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun VisualCssBuilderSection(
    isRtl: Boolean,
    onInsertCssBlock: (String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    var paddingPx by remember { mutableIntStateOf(20) }
    var marginPx by remember { mutableIntStateOf(12) }
    var radiusPx by remember { mutableIntStateOf(18) }
    var shadowPx by remember { mutableIntStateOf(24) }
    var gradientAngle by remember { mutableIntStateOf(135) }
    var bgStart by remember { mutableStateOf("#5B3DF5") }
    var bgEnd by remember { mutableStateOf("#00C6FF") }
    var flexDirection by remember { mutableStateOf("column") }
    var justifyContent by remember { mutableStateOf("center") }

    val colorPairs = listOf(
        "#5B3DF5" to "#00C6FF",
        "#0F172A" to "#1E293B",
        "#10B981" to "#059669",
        "#EC4899" to "#8B5CF6",
        "#F59E0B" to "#EF4444",
    )

    val generatedCss = remember(
        paddingPx, marginPx, radiusPx, shadowPx, bgStart, bgEnd, gradientAngle, flexDirection, justifyContent,
    ) {
        ProToolkit.generateCustomCssBlock(
            paddingPx = paddingPx,
            marginPx = marginPx,
            borderRadiusPx = radiusPx,
            shadowBlurPx = shadowPx,
            bgStartHex = bgStart,
            bgEndHex = bgEnd,
            gradientAngle = gradientAngle,
            flexDirection = flexDirection,
            justifyContent = justifyContent,
        )
    }

    val previewHtml = remember(generatedCss, isRtl) {
        val sampleText = if (isRtl) "معاينة حية للعنصر (.wf-styled-box)" else "Live Component Preview (.wf-styled-box)"
        """
        <html><body style="margin:0;padding:8px;background:#0C0A20;font-family:sans-serif;">
        <style>$generatedCss</style>
        <div class="wf-styled-box"><strong>$sampleText</strong><span>Flex: $flexDirection</span></div>
        </body></html>
        """.trimIndent()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isRtl) "معاينة فورية" else "Live CSS Preview",
                style = MaterialTheme.typography.labelLarge,
                color = ext.accent,
                fontWeight = FontWeight.Bold,
            )
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.parseColor("#0C0A20"))
                        settings.javaScriptEnabled = false
                    }
                },
                update = { wv ->
                    wv.loadDataWithBaseURL("https://webforge.local/", previewHtml, "text/html", "UTF-8", null)
                },
                modifier = Modifier.fillMaxWidth().height(130.dp),
            )

            Text("${if (isRtl) "الحشو الداخلي" else "Padding"}: ${paddingPx}px", style = MaterialTheme.typography.labelSmall)
            Slider(value = paddingPx.toFloat(), onValueChange = { paddingPx = it.roundToInt() }, valueRange = 4f..48f)

            Text("${if (isRtl) "استدارة الحواف" else "Border Radius"}: ${radiusPx}px", style = MaterialTheme.typography.labelSmall)
            Slider(value = radiusPx.toFloat(), onValueChange = { radiusPx = it.roundToInt() }, valueRange = 0f..40f)

            Text("${if (isRtl) "الظل" else "Box Shadow"}: ${shadowPx}px", style = MaterialTheme.typography.labelSmall)
            Slider(value = shadowPx.toFloat(), onValueChange = { shadowPx = it.roundToInt() }, valueRange = 0f..48f)

            Text("${if (isRtl) "زاوية التدرج" else "Gradient Angle"}: ${gradientAngle}°", style = MaterialTheme.typography.labelSmall)
            Slider(value = gradientAngle.toFloat(), onValueChange = { gradientAngle = it.roundToInt() }, valueRange = 0f..360f)

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                colorPairs.forEachIndexed { idx, (s, e) ->
                    FilterChip(
                        selected = bgStart == s && bgEnd == e,
                        onClick = { bgStart = s; bgEnd = e },
                        label = { Text("${if (isRtl) "تدرج" else "Grad"} ${idx + 1}") },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = flexDirection == "column",
                    onClick = { flexDirection = "column" },
                    label = { Text("flex: column") },
                )
                FilterChip(
                    selected = flexDirection == "row",
                    onClick = { flexDirection = "row" },
                    label = { Text("flex: row") },
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = ColorCodeBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = generatedCss,
                        style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, color = ext.accent),
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            GradientButton(
                text = if (isRtl) "إدراج التنسيق CSS في المشروع" else "Insert CSS into Project",
                icon = Icons.Rounded.Add,
                onClick = { onInsertCssBlock(generatedCss) },
                modifier = Modifier.fillMaxWidth().testTag("insert_visual_css_btn"),
            )
        }
    }
}

private val ColorCodeBg = androidx.compose.ui.graphics.Color(0xFF0A091B)

@Composable
private fun UiComponentsSection(
    isRtl: Boolean,
    onInsertHtmlComponent: (String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProToolkit.componentSnippets.forEach { comp ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isRtl) comp.titleAr else comp.titleEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            color = ext.accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = if (isRtl) comp.categoryAr else comp.categoryEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onInsertHtmlComponent(comp.htmlCss) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("insert_comp_${comp.id}"),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRtl) "إدراج المكون في الصفحة" else "Insert Component into HTML")
                    }
                }
            }
        }
    }
}

@Composable
private fun IconsAndFontsSection(
    isRtl: Boolean,
    assets: List<ProjectAsset>,
    onInsertSvgIcon: (String) -> Unit,
    onImportFontFile: () -> Unit,
    onInsertFontFaceCss: (String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val fontAssets = remember(assets) {
        assets.filter {
            it.path.endsWith(".ttf", true) ||
                it.path.endsWith(".otf", true) ||
                it.path.endsWith(".woff", true) ||
                it.path.endsWith(".woff2", true)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isRtl) "أيقونات SVG سريعة (تُدرج مباشرة في الكود)" else "Vector SVG Icons (Insert Inline)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.accent,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProToolkit.svgIcons.forEach { iconAsset ->
                        OutlinedButton(
                            onClick = { onInsertSvgIcon(iconAsset.svg) },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(if (isRtl) iconAsset.labelAr else iconAsset.labelEn)
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isRtl) "مدير الخطوط المحلية (@font-face)" else "Local Fonts Manager (@font-face)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.success,
                )
                Text(
                    text = if (isRtl) "عدد ملفات الخطوط في المشروع: ${fontAssets.size}"
                    else "Font files in project: ${fontAssets.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onImportFontFile,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isRtl) "استيراد ملف خط" else "Import Font File")
                    }
                    OutlinedButton(
                        enabled = fontAssets.isNotEmpty(),
                        onClick = {
                            val css = ProToolkit.generateFontFaceCss(assets)
                            if (css.isNotBlank()) onInsertFontFaceCss(css)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isRtl) "توليد @font-face" else "Inject @font-face")
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginsManagerSection(
    isRtl: Boolean,
    enabledPlugins: Set<String>,
    onTogglePlugin: (pluginId: String, enabled: Boolean) -> Unit,
    onApplyPluginsToProject: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProToolkit.availablePlugins.forEach { plugin ->
            val enabled = plugin.id in enabledPlugins
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, if (enabled) ext.success.copy(alpha = 0.5f) else ext.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRtl) plugin.nameAr else plugin.nameEn,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isRtl) plugin.descAr else plugin.descEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onTogglePlugin(plugin.id, it) },
                        modifier = Modifier.testTag("plugin_switch_${plugin.id}"),
                    )
                }
            }
        }
        GradientButton(
            text = if (isRtl) "تطبيق الإضافات المفعّلة على المشروع الحالي" else "Apply Enabled Plugins to Current Project",
            icon = Icons.Rounded.AutoAwesome,
            onClick = onApplyPluginsToProject,
            modifier = Modifier.fillMaxWidth().testTag("apply_plugins_to_project_btn"),
        )
    }
}
