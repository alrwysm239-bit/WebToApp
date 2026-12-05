package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.TabletMac
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DeviceFrame
import com.example.data.model.ProjectAsset
import com.example.domain.CodeLinterAndAudit
import com.example.domain.ZipArchiveManager
import com.example.ui.WebForgeUiState
import com.example.ui.components.GlowingFrameCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PrimaryCtaBrush
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import java.io.ByteArrayInputStream

private const val LOCAL_BASE_URL = "https://webforge.local/"

private fun captureWebViewBitmap(webView: WebView): Bitmap? = runCatching {
    val w = webView.width
    val h = webView.height
    if (w <= 0 || h <= 0) return@runCatching null
    val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(raw)
    webView.draw(canvas)
    val maxDim = maxOf(w, h)
    if (maxDim <= 1280) {
        raw
    } else {
        val ratio = 1280f / maxDim.toFloat()
        Bitmap.createScaledBitmap(
            raw,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        ).also { if (it !== raw) raw.recycle() }
    }
}.getOrNull()

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(
    state: WebForgeUiState,
    onSelectDevice: (DeviceFrame) -> Unit,
    onToggleOrientation: () -> Unit,
    onReload: () -> Unit,
    onConsoleLog: (String, String) -> Unit,
    onShowQr: () -> Unit,
    onPublishClick: () -> Unit,
    onCaptureScreenshotToAi: (Bitmap) -> Unit = {},
    onFixConsoleErrorsWithAi: (Bitmap?) -> Unit = {},
    onOpenPdfAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val isRtl = state.settings.language.isRtl
    var showConsole by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var jsCommand by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val errorCount = remember(state.consoleLogs) {
        state.consoleLogs.count { it.level.equals("ERROR", ignoreCase = true) }
    }
    val liveAudit = remember(state.effectiveEntryHtml, state.assets, showDiagnostics) {
        if (showDiagnostics) CodeLinterAndAudit.auditWebsite(state.effectiveEntryHtml, state.assets) else null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
        ) {
            // Header + Console, Rotate, Fullscreen, Screenshot, QR & Reload
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.livePreview,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (errorCount > 0) {
                        Surface(
                            onClick = {
                                val snap = webViewRef?.let(::captureWebViewBitmap)
                                onFixConsoleErrorsWithAi(snap)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            modifier = Modifier.padding(end = 6.dp).testTag("preview_fix_console_ai_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isRtl) "أصلحها بالذكاء ✨ ($errorCount)" else "Fix Errors AI ✨ ($errorCount)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { showDiagnostics = !showDiagnostics },
                        shape = RoundedCornerShape(12.dp),
                        color = if (showDiagnostics) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.padding(end = 6.dp).testTag("toggle_diagnostics_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Analytics, if (isRtl) "فحص الأداء" else "Diagnostics", tint = ext.success, modifier = Modifier.size(16.dp))
                            Text(if (isRtl) "فحص" else "Audit", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Surface(
                        onClick = { showDiagnostics = !showDiagnostics },
                        shape = RoundedCornerShape(12.dp),
                        color = if (showDiagnostics) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.padding(end = 6.dp).testTag("toggle_diagnostics_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Analytics, if (isRtl) "فحص الأداء" else "Diagnostics", tint = ext.success, modifier = Modifier.size(16.dp))
                            Text(if (isRtl) "فحص" else "Audit", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Surface(
                        onClick = { showConsole = !showConsole },
                        shape = RoundedCornerShape(12.dp),
                        color = if (showConsole) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.testTag("toggle_console_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Terminal, strings.consoleTitle, tint = ext.accent, modifier = Modifier.size(16.dp))
                            Text(state.consoleLogs.size.toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    IconButton(
                        onClick = {
                            webViewRef?.let(::captureWebViewBitmap)?.let(onCaptureScreenshotToAi)
                        },
                        modifier = Modifier.testTag("preview_screenshot_to_ai_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = if (isRtl) "إرسال لقطة للذكاء الاصطناعي" else "Send Screenshot to AI",
                            tint = ext.accent,
                        )
                    }

                    IconButton(
                        onClick = onToggleOrientation,
                        modifier = Modifier.testTag("rotate_preview_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = strings.rotateScreen,
                            tint = if (state.isLandscapePreview) ext.success else ext.accent,
                        )
                    }

                    IconButton(
                        onClick = { showFullscreen = true },
                        modifier = Modifier.testTag("fullscreen_preview_button"),
                    ) {
                        Icon(Icons.Rounded.Fullscreen, strings.fullscreen, tint = ext.accent)
                    }

                    IconButton(onClick = onShowQr) {
                        Icon(Icons.Rounded.QrCode2, strings.qrCardTitle, tint = ext.softViolet)
                    }

                    IconButton(
                        onClick = onReload,
                        modifier = Modifier.testTag("reload_preview_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, strings.reloadPreview, tint = ext.accent)
                    }
                }
            }

            // URL Bar Pill
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ext.success))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.previewDisplayUrl,
                            style = TextStyle(fontFamily = MonoFontFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showDiagnostics && liveAudit != null) {
                val report = liveAudit
                if (report != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("preview_diagnostics_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isRtl) "تقرير الفحص والأداء (${report.grade})" else "Live Diagnostics (${report.grade})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (report.overallScore >= 80) ext.success else ext.warning,
                                )
                                Text(
                                    text = "${report.overallScore}/100",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.accent,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    (if (isRtl) "الأداء" else "Perf") to report.performanceScore,
                                    "SEO" to report.seoScore,
                                    (if (isRtl) "الوصول" else "A11y") to report.accessibilityScore,
                                    (if (isRtl) "الأمان" else "Sec") to report.securityScore,
                                    (if (isRtl) "الروابط" else "Links") to report.linksScore,
                                ).forEach { (label, score) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = "$label: $score%",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            val failed = report.findings.filter { !it.passed }.take(3)
                            if (failed.isEmpty()) {
                                Text(
                                    text = if (isRtl) "✓ جميع الفحوصات الأساسية ناجحة" else "✓ All core checks passed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.success,
                                )
                            } else {
                                failed.forEach { finding ->
                                    Text(
                                        text = "• ${if (isRtl) finding.titleAr else finding.titleEn}: ${if (isRtl) finding.detailAr else finding.detailEn}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.warning,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showDiagnostics && liveAudit != null) {
                val report = liveAudit
                if (report != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("preview_diagnostics_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isRtl) "تقرير الفحص والأداء (${report.grade})" else "Live Diagnostics (${report.grade})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (report.overallScore >= 80) ext.success else ext.warning,
                                )
                                Text(
                                    text = "${report.overallScore}/100",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.accent,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    (if (isRtl) "الأداء" else "Perf") to report.performanceScore,
                                    "SEO" to report.seoScore,
                                    (if (isRtl) "الوصول" else "A11y") to report.accessibilityScore,
                                    (if (isRtl) "الأمان" else "Sec") to report.securityScore,
                                    (if (isRtl) "الروابط" else "Links") to report.linksScore,
                                ).forEach { (label, score) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = "$label: $score%",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            val failed = report.findings.filter { !it.passed }.take(3)
                            if (failed.isEmpty()) {
                                Text(
                                    text = if (isRtl) "✓ جميع الفحوصات الأساسية ناجحة" else "✓ All core checks passed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.success,
                                )
                            } else {
                                failed.forEach { finding ->
                                    Text(
                                        text = "• ${if (isRtl) finding.titleAr else finding.titleEn}: ${if (isRtl) finding.detailAr else finding.detailEn}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.warning,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Responsive Device Frame Preview with Landscape Support
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val targetWidth by animateDpAsState(
                    targetValue = when (state.selectedDevice) {
                        DeviceFrame.PHONE -> if (state.isLandscapePreview) minOf(maxWidth, 540.dp) else minOf(maxWidth, 340.dp)
                        DeviceFrame.TABLET -> if (state.isLandscapePreview) maxWidth else minOf(maxWidth, 560.dp)
                        DeviceFrame.PC -> maxWidth
                    },
                    animationSpec = spring(stiffness = 380f),
                    label = "deviceFrameWidth",
                )
                val cornerRadius by animateDpAsState(
                    targetValue = when (state.selectedDevice) {
                        DeviceFrame.PHONE -> 28.dp
                        DeviceFrame.TABLET -> 20.dp
                        DeviceFrame.PC -> 14.dp
                    },
                    label = "deviceFrameCorner",
                )

                GlowingFrameCard(
                    modifier = Modifier
                        .width(targetWidth)
                        .fillMaxSize(),
                    shape = RoundedCornerShape(cornerRadius),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        when (state.selectedDevice) {
                            DeviceFrame.PHONE -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(modifier = Modifier.width(54.dp).height(5.dp).clip(CircleShape).background(ext.cardBorder))
                                }
                            }
                            DeviceFrame.TABLET -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ext.cardBorder))
                                }
                            }
                            DeviceFrame.PC -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                                }
                            }
                        }

                        val entryHtml = state.effectiveEntryHtml
                        val assetsSnapshot = remember(state.assets) { state.assets }
                        val loadKey = remember(entryHtml, state.assets, state.previewRevision, state.selectedDevice) {
                            "${state.previewRevision}-${state.selectedDevice.name}-${entryHtml.hashCode()}"
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        ) {
                            LiveHtmlWebView(
                                html = entryHtml,
                                assets = assetsSnapshot,
                                deviceFrame = state.selectedDevice,
                                loadKey = loadKey,
                                isOffline = state.isEffectiveOffline,
                                onConsoleLog = onConsoleLog,
                                onOpenPdfAsset = onOpenPdfAsset,
                                onWebViewReady = { webViewRef = it },
                            )
                        }
                    }
                }
            }

            // Collapsible Interactive JS Console (Eruda-style evaluator + logs)
            AnimatedVisibility(visible = showConsole) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.consoleTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                                fontWeight = FontWeight.Bold,
                            )
                            if (errorCount > 0) {
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        val snap = webViewRef?.let(::captureWebViewBitmap)
                                        onFixConsoleErrorsWithAi(snap)
                                    },
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isRtl) "أصلحها بالذكاء ✨" else "Fix Errors AI ✨",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(82.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            if (state.consoleLogs.isEmpty()) {
                                Text(
                                    text = strings.noConsoleLogs,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                state.consoleLogs.forEach { log ->
                                    Text(
                                        text = "[${log.level}] ${log.message}",
                                        style = TextStyle(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            color = if (log.level == "ERROR") MaterialTheme.colorScheme.error else ext.success,
                                        ),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = jsCommand,
                                    onValueChange = { jsCommand = it },
                                    label = { Text("Eval JS (e.g. document.title)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        val cmd = jsCommand.trim()
                                        if (cmd.isNotEmpty()) {
                                            onConsoleLog("CMD", "> $cmd")
                                            webViewRef?.evaluateJavascript(cmd) { result ->
                                                onConsoleLog("RESULT", result ?: "undefined")
                                            }
                                            jsCommand = ""
                                        }
                                    },
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, "Run JS", tint = ext.accent)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                DeviceTogglePill(
                    label = strings.phone,
                    icon = Icons.Rounded.PhoneAndroid,
                    selected = state.selectedDevice == DeviceFrame.PHONE,
                    onClick = { onSelectDevice(DeviceFrame.PHONE) },
                    testTag = "device_phone_pill",
                )
                DeviceTogglePill(
                    label = strings.tablet,
                    icon = Icons.Rounded.TabletMac,
                    selected = state.selectedDevice == DeviceFrame.TABLET,
                    onClick = { onSelectDevice(DeviceFrame.TABLET) },
                    testTag = "device_tablet_pill",
                )
                DeviceTogglePill(
                    label = strings.pc,
                    icon = Icons.Rounded.DesktopWindows,
                    selected = state.selectedDevice == DeviceFrame.PC,
                    onClick = { onSelectDevice(DeviceFrame.PC) },
                    testTag = "device_pc_pill",
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            GradientButton(
                text = strings.publishWebsite,
                icon = Icons.Rounded.Publish,
                brush = PrimaryCtaBrush,
                testTag = "publish_website_button",
                onClick = onPublishClick,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                val fsHtml = state.effectiveEntryHtml
                LiveHtmlWebView(
                    html = fsHtml,
                    assets = state.assets,
                    deviceFrame = DeviceFrame.PHONE,
                    loadKey = "fs-${state.previewRevision}-${fsHtml.hashCode()}",
                    isOffline = state.isEffectiveOffline,
                    onConsoleLog = onConsoleLog,
                    onOpenPdfAsset = onOpenPdfAsset,
                )
                Surface(
                    onClick = { showFullscreen = false },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                ) {
                    Icon(Icons.Rounded.Close, strings.close, tint = Color.White, modifier = Modifier.padding(10.dp))
                }
            }
        }
    }
}

@Composable
private fun DeviceTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val ext = LocalWebForgeColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        label = "pillBg",
    )
    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                shape = RoundedCornerShape(50.dp),
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, label, tint = contentColor, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = contentColor, fontWeight = FontWeight.Bold)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveHtmlWebView(
    html: String,
    assets: List<ProjectAsset>,
    deviceFrame: DeviceFrame,
    loadKey: String,
    isOffline: Boolean,
    onConsoleLog: (String, String) -> Unit,
    onOpenPdfAsset: (String) -> Unit = {},
    onWebViewReady: (WebView) -> Unit = {},
) {
    val latestAssetsMap by rememberUpdatedState(
        assets.associateBy { it.path.lowercase().trimStart('/') },
    )
    val latestOnConsoleLog by rememberUpdatedState(onConsoleLog)
    val latestOnOpenPdfAsset by rememberUpdatedState(onOpenPdfAsset)
    val lastLoadedKey = remember { mutableStateOf("") }
    val lastScale = remember { mutableStateOf(-1) }

    val cleanHtml = remember(html) {
        html.removePrefix("\uFEFF").ifBlank {
            "<!DOCTYPE html><html><body style='margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0C0A20;color:#F4F6FF;font-family:sans-serif;text-align:center;padding:24px'><div><h3>Empty HTML</h3><p style='color:#A8AED8'>Paste or import an HTML file to preview.</p></div></body></html>"
        }
    }

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .testTag("live_preview_webview"),
        factory = { context ->
            WebView(context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(0xFF0C0A20.toInt())
                settings.javaScriptEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.allowFileAccess = true
                settings.allowContentAccess = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false

                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        if (consoleMessage != null) {
                            latestOnConsoleLog(
                                consoleMessage.messageLevel().name,
                                consoleMessage.message(),
                            )
                        }
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val url = request?.url ?: return false
                        if (url.host.equals("webforge.local", ignoreCase = true)) {
                            val relPath = url.path?.trimStart('/')?.lowercase().orEmpty()
                            if (relPath.endsWith(".pdf")) {
                                val matched = latestAssetsMap[relPath]
                                    ?: latestAssetsMap.entries.firstOrNull { it.key.endsWith("/$relPath") }?.value
                                if (matched != null) {
                                    latestOnOpenPdfAsset(matched.path)
                                    return true
                                }
                            }
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val url = request?.url ?: return null
                        if (url.host.equals("webforge.local", ignoreCase = true)) {
                            val relPath = url.path?.trimStart('/')?.lowercase().orEmpty()
                            val cors = mapOf("Access-Control-Allow-Origin" to "*")
                            val assetsMap = latestAssetsMap
                            val asset = assetsMap[relPath]
                                ?: assetsMap.entries.firstOrNull { it.key.endsWith("/$relPath") }?.value
                            if (asset != null) {
                                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return null
                                return WebResourceResponse(
                                    asset.mimeType,
                                    "UTF-8",
                                    200,
                                    "OK",
                                    cors,
                                    ByteArrayInputStream(bytes),
                                )
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        if (request?.isForMainFrame == true) {
                            latestOnConsoleLog(
                                "ERROR",
                                error?.description?.toString() ?: "Preview load error",
                            )
                        }
                    }
                }
                onWebViewReady(this)
            }
        },
        update = { webView ->
            webView.settings.cacheMode = if (isOffline) {
                WebSettings.LOAD_CACHE_ELSE_NETWORK
            } else {
                WebSettings.LOAD_DEFAULT
            }

            val targetScale = when (deviceFrame) {
                DeviceFrame.PHONE -> 0
                DeviceFrame.TABLET -> 65
                DeviceFrame.PC -> 42
            }
            if (lastScale.value != targetScale) {
                lastScale.value = targetScale
                webView.setInitialScale(targetScale)
            }

            if (lastLoadedKey.value != loadKey) {
                lastLoadedKey.value = loadKey
                webView.loadDataWithBaseURL(
                    LOCAL_BASE_URL,
                    cleanHtml,
                    "text/html",
                    "UTF-8",
                    "${LOCAL_BASE_URL}index.html",
                )
            }
        },
    )
}
