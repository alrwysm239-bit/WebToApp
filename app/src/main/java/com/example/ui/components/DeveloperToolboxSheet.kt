package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.DeveloperToolbox
import com.example.domain.HttpToolResult
import com.example.ui.theme.LocalWebForgeColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeveloperToolboxSheet(
    isRtl: Boolean,
    isOffline: Boolean,
    currentEditorCode: String,
    projectName: String,
    onDismiss: () -> Unit,
    onCopyOutput: (String) -> Unit,
    onInsertIntoEditor: (String) -> Unit,
    onSaveAsFile: (path: String, mimeType: String, content: String) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) }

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
                        text = if (isRtl) "صندوق أدوات المطور المتكامل" else "Developer Toolbox Studio",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isRtl) {
                            "تنسيق • تحقق • تشفير • Regex • SVG/QR • SEO • API Tester"
                        } else {
                            "Format • Validate • Encode/Hash • Regex • QR/SVG • SEO • API Tester"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("close_dev_toolbox_btn"),
                ) {
                    Icon(Icons.Rounded.Close, if (isRtl) "إغلاق" else "Close")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tabs = if (isRtl) {
                    listOf("تنسيق وضغط", "تشفير وبصمة", "Regex و MD", "QR و SVG", "CSS و SEO", "HTTP/API")
                } else {
                    listOf("Format", "Encode/Hash", "Regex/MD", "QR & SVG", "CSS & SEO", "HTTP/API")
                }
                tabs.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("toolbox_tab_$idx"),
                    )
                }
            }

            when (tab) {
                0 -> {
                    // Format / Validate / Minify
                    var lang by remember { mutableStateOf("json") }
                    var input by remember { mutableStateOf("{\"app\":\"WebForge\",\"ready\":true}") }
                    var output by remember { mutableStateOf("") }
                    var status by remember { mutableStateOf("") }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("html", "css", "js", "json", "xml").forEach { l ->
                            FilterChip(selected = lang == l, onClick = { lang = l }, label = { Text(l.uppercase()) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { input = currentEditorCode }) {
                            Text(if (isRtl) "استيراد كود المحرر" else "Load Editor Code")
                        }
                        TextButton(onClick = { input = ""; output = ""; status = "" }) {
                            Text(if (isRtl) "مسح" else "Clear")
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            label = { Text(if (isRtl) "الكود المدخل" else "Input Code") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth().testTag("toolbox_format_input"),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val res = DeveloperToolbox.formatAndValidate(input, lang)
                                output = res.output
                                status = res.message
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("toolbox_format_btn"),
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRtl) "تنسيق وتحقق" else "Format & Check")
                        }
                        OutlinedButton(
                            onClick = {
                                output = DeveloperToolbox.minifyCode(input, lang)
                                status = if (isRtl) "تم ضغط الكود ✓" else "Minified ✓"
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("toolbox_minify_btn"),
                        ) {
                            Icon(Icons.Rounded.Compress, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRtl) "ضغط" else "Minify")
                        }
                    }
                    if (status.isNotBlank()) {
                        Text(status, style = MaterialTheme.typography.labelMedium, color = ext.accent)
                    }
                    if (output.isNotBlank()) {
                        ToolboxOutputBox(output, isRtl, onCopyOutput, onInsertIntoEditor) {
                            val mime = if (lang == "json") "application/json" else "text/plain"
                            onSaveAsFile("toolbox_output.$lang", mime, output)
                        }
                    }
                }

                1 -> {
                    // Encode / Decode / Hashes
                    var source by remember { mutableStateOf("WebForge Studio 2026") }
                    var encodedOut by remember { mutableStateOf("") }
                    val hashes = remember(source) { DeveloperToolbox.computeHashes(source) }

                    OutlinedTextField(
                        value = source,
                        onValueChange = { source = it },
                        label = { Text(if (isRtl) "النص للترميز أو التشفير" else "Text to Encode / Hash") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("toolbox_hash_input"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = { encodedOut = DeveloperToolbox.base64Encode(source) }) {
                            Text("Base64 Encode")
                        }
                        OutlinedButton(onClick = {
                            encodedOut = DeveloperToolbox.base64Decode(source).getOrElse { it.localizedMessage ?: "Invalid Base64" }
                        }) {
                            Text("Base64 Decode")
                        }
                        OutlinedButton(onClick = { encodedOut = DeveloperToolbox.urlEncode(source) }) {
                            Text("URL Encode")
                        }
                        OutlinedButton(onClick = {
                            encodedOut = DeveloperToolbox.urlDecode(source).getOrElse { it.localizedMessage ?: "Invalid URL" }
                        }) {
                            Text("URL Decode")
                        }
                    }
                    if (encodedOut.isNotBlank()) {
                        ToolboxOutputBox(encodedOut, isRtl, onCopyOutput, onInsertIntoEditor, null)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Lock, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                Text(if (isRtl) "بصمات التجزئة (Hashes)" else "Cryptographic Hashes", fontWeight = FontWeight.Bold)
                            }
                            hashes.forEach { (alg, hex) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(alg, style = MaterialTheme.typography.labelSmall, color = ext.accent)
                                        Text(hex, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                                    }
                                    IconButton(onClick = { onCopyOutput(hex) }) {
                                        Icon(Icons.Rounded.ContentCopy, "Copy $alg", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Regex Tester & Markdown -> HTML
                    var rxPattern by remember { mutableStateOf("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""") }
                    var rxIgnoreCase by remember { mutableStateOf(true) }
                    var rxSample by remember { mutableStateOf("Contact: support@webforge.app or info@studio.dev") }
                    val rxResult = remember(rxPattern, rxIgnoreCase, rxSample) {
                        DeveloperToolbox.testRegex(rxPattern, rxIgnoreCase, multiline = true, rxSample)
                    }
                    var mdInput by remember { mutableStateOf("# $projectName\n\n- Fast & **Responsive**\n- Built in `WebForge`") }
                    val mdHtml = remember(mdInput) { DeveloperToolbox.markdownToHtml(mdInput) }

                    Text(if (isRtl) "مختبر التعابير النمطية (Regex Tester)" else "Regex Tester", fontWeight = FontWeight.Bold)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = rxPattern,
                            onValueChange = { rxPattern = it },
                            label = { Text("Pattern") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("toolbox_regex_pattern"),
                        )
                        OutlinedTextField(
                            value = rxSample,
                            onValueChange = { rxSample = it },
                            label = { Text("Sample Text") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = rxIgnoreCase, onCheckedChange = { rxIgnoreCase = it })
                        Text(if (isRtl) "تجاهل حالة الأحرف (Ignore Case)" else "Ignore Case")
                    }
                    Text(
                        text = rxResult.error ?: if (isRtl) "المطابقات (${rxResult.matches.size}): ${rxResult.matches.joinToString(" | ")}" else "Matches (${rxResult.matches.size}): ${rxResult.matches.joinToString(" | ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (rxResult.isValid) ext.success else MaterialTheme.colorScheme.error,
                    )

                    Text(if (isRtl) "محول Markdown إلى HTML" else "Markdown → HTML", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = mdInput,
                        onValueChange = { mdInput = it },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("toolbox_markdown_input"),
                    )
                    ToolboxOutputBox(mdHtml, isRtl, onCopyOutput, onInsertIntoEditor) {
                        onSaveAsFile("notes.html", "text/html", mdHtml)
                    }
                }

                3 -> {
                    // QR SVG Generator & SVG Optimizer
                    var qrText by remember { mutableStateOf("https://webforge.app") }
                    var qrSvg by remember(qrText) {
                        mutableStateOf(runCatching { DeveloperToolbox.generateQrSvg(qrText) }.getOrDefault(""))
                    }
                    var svgInput by remember { mutableStateOf("<svg width=\"48\" height=\"48\"><!-- comment -->  <circle cx=\"24\" cy=\"24\" r=\"18\" fill=\"#5B3DF5\"/>  </svg>") }
                    var svgOpt by remember { mutableStateOf("") }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.QrCode2, null, tint = ext.accent)
                        Text(if (isRtl) "مولد رمز QR بصيغة SVG متجهية" else "Vector QR SVG Generator", fontWeight = FontWeight.Bold)
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = qrText,
                            onValueChange = { qrText = it },
                            label = { Text("URL / Text") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("toolbox_qr_input"),
                        )
                    }
                    if (qrSvg.isNotBlank()) {
                        ToolboxOutputBox(qrSvg, isRtl, onCopyOutput, onInsertIntoEditor) {
                            onSaveAsFile("images/qr.svg", "image/svg+xml", qrSvg)
                        }
                    }

                    Text(if (isRtl) "محسّن SVG (SVG Optimizer)" else "SVG Optimizer", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = svgInput,
                        onValueChange = { svgInput = it },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { svgOpt = DeveloperToolbox.optimizeSvg(svgInput) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(if (isRtl) "تنظيف وضغط SVG" else "Optimize SVG")
                    }
                    if (svgOpt.isNotBlank()) {
                        ToolboxOutputBox(svgOpt, isRtl, onCopyOutput, onInsertIntoEditor) {
                            onSaveAsFile("images/icon-opt.svg", "image/svg+xml", svgOpt)
                        }
                    }
                }

                4 -> {
                    // CSS Shadow/Gradient & SEO/Robots/Sitemap + Unit/Timestamp Converter
                    var angle by remember { mutableFloatStateOf(135f) }
                    var radius by remember { mutableFloatStateOf(18f) }
                    var blur by remember { mutableFloatStateOf(24f) }
                    val cssOut = remember(angle, radius, blur) {
                        DeveloperToolbox.buildCssGradientAndShadow(angle.toInt(), "#5B3DF5", "#00C6FF", radius.toInt(), blur.toInt(), 0.35f)
                    }

                    var siteUrl by remember { mutableStateOf("https://example.com") }
                    var siteDesc by remember { mutableStateOf("Built with WebForge Studio") }
                    var robotsAllow by remember { mutableStateOf(true) }
                    val (metaOut, robotsOut, sitemapOut) = remember(projectName, siteDesc, siteUrl, robotsAllow) {
                        DeveloperToolbox.generateSeoRobotsAndSitemap(
                            siteTitle = projectName,
                            description = siteDesc,
                            baseUrl = siteUrl,
                            allowCrawling = robotsAllow,
                            extraPaths = listOf("about.html", "contact.html"),
                        )
                    }
                    var pxInput by remember { mutableStateOf("24") }
                    val unitsOut = remember(pxInput) {
                        DeveloperToolbox.convertPxToRemAndVw(pxInput.toDoubleOrNull() ?: 16.0)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Palette, null, tint = ext.accent)
                        Text(if (isRtl) "مولد تدرج وظل CSS" else "CSS Gradient & Shadow Builder", fontWeight = FontWeight.Bold)
                    }
                    Text("Angle ${angle.toInt()}° • Radius ${radius.toInt()}px • Shadow ${blur.toInt()}px", style = MaterialTheme.typography.labelSmall)
                    Slider(value = angle, onValueChange = { angle = it }, valueRange = 0f..360f)
                    Slider(value = radius, onValueChange = { radius = it }, valueRange = 0f..40f)
                    Slider(value = blur, onValueChange = { blur = it }, valueRange = 0f..64f)
                    ToolboxOutputBox(cssOut, isRtl, onCopyOutput, { onInsertIntoEditor("<style>\n$cssOut\n</style>") }, {
                        onSaveAsFile("styles/effects.css", "text/css", cssOut)
                    })

                    Text(if (isRtl) "محول وحدات CSS (px → rem / em / vw)" else "CSS Unit Converter", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = pxInput,
                        onValueChange = { pxInput = it },
                        label = { Text("px") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(unitsOut, style = MaterialTheme.typography.labelLarge, color = ext.success, fontFamily = FontFamily.Monospace)

                    Text(if (isRtl) "مولد Meta / robots.txt / sitemap.xml" else "SEO Meta / robots.txt / sitemap.xml", fontWeight = FontWeight.Bold)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(value = siteUrl, onValueChange = { siteUrl = it }, label = { Text("Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = siteDesc, onValueChange = { siteDesc = it }, label = { Text("Meta Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = robotsAllow, onCheckedChange = { robotsAllow = it })
                        Text(if (isRtl) "السماح بالفهرسة (Allow Indexing)" else "Allow Search Engine Indexing")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onInsertIntoEditor(metaOut) }) { Text(if (isRtl) "إدراج وسوم Meta" else "Insert Meta Tags") }
                        OutlinedButton(onClick = { onSaveAsFile("robots.txt", "text/plain", robotsOut) }) { Text("Save robots.txt") }
                        OutlinedButton(onClick = { onSaveAsFile("sitemap.xml", "application/xml", sitemapOut) }) { Text("Save sitemap.xml") }
                    }
                }

                else -> {
                    // Live HTTP / API Tester
                    var method by remember { mutableStateOf("GET") }
                    var url by remember { mutableStateOf("https://httpbin.org/get") }
                    var headers by remember { mutableStateOf("Accept: application/json") }
                    var reqBody by remember { mutableStateOf("") }
                    var loading by remember { mutableStateOf(false) }
                    var httpRes by remember { mutableStateOf<HttpToolResult?>(null) }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Http, null, tint = ext.accent)
                        Text(if (isRtl) "مختبر طلبات HTTP / API الحي" else "Live HTTP / API Tester", fontWeight = FontWeight.Bold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GET", "POST", "PUT", "DELETE").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Endpoint URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("toolbox_http_url"),
                        )
                        OutlinedTextField(
                            value = headers,
                            onValueChange = { headers = it },
                            label = { Text("Headers (Key: Value)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (method != "GET") {
                            OutlinedTextField(
                                value = reqBody,
                                onValueChange = { reqBody = it },
                                label = { Text("JSON Body") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (url.isNotBlank() && !isOffline) {
                                loading = true
                                scope.launch {
                                    httpRes = DeveloperToolbox.executeHttpRequest(method, url, headers, reqBody)
                                    loading = false
                                }
                            }
                        },
                        enabled = !loading && !isOffline && url.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("toolbox_http_send_btn"),
                    ) {
                        Icon(Icons.Rounded.Send, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRtl) "إرسال الطلب" else "Send Request")
                    }
                    if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ext.accent)
                    httpRes?.let { r ->
                        Text(
                            text = if (r.error != null) "Error: ${r.error}" else "HTTP ${r.statusCode} • ${r.elapsedMs} ms",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (r.isSuccess) ext.success else MaterialTheme.colorScheme.error,
                        )
                        if (r.body.isNotBlank()) {
                            ToolboxOutputBox(r.body, isRtl, onCopyOutput, null) {
                                onSaveAsFile("api-response.json", "application/json", r.body)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolboxOutputBox(
    output: String,
    isRtl: Boolean,
    onCopy: (String) -> Unit,
    onInsert: ((String) -> Unit)?,
    onSaveFile: (() -> Unit)?,
) {
    val ext = LocalWebForgeColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = output.take(3000),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(onClick = { onCopy(output) }, modifier = Modifier.heightIn(min = 42.dp)) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRtl) "نسخ" else "Copy")
                }
                if (onInsert != null) {
                    OutlinedButton(onClick = { onInsert(output) }, modifier = Modifier.heightIn(min = 42.dp)) {
                        Icon(Icons.Rounded.Code, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRtl) "إدراج في المحرر" else "Insert in Editor")
                    }
                }
                if (onSaveFile != null) {
                    OutlinedButton(onClick = onSaveFile, modifier = Modifier.heightIn(min = 42.dp)) {
                        Icon(Icons.Rounded.Save, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRtl) "حفظ كملف" else "Save as File")
                    }
                }
            }
        }
    }
}
