package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.formatByteSize
import com.example.domain.pdf.ExternalPdfApp
import com.example.domain.pdf.ExternalPdfOpener
import com.example.domain.pdf.PdfPageRenderer
import com.example.domain.pdf.PdfPageText
import com.example.domain.pdf.PdfSearchMatch
import com.example.domain.pdf.PdfTextExtractor
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ActivePdfDocument(
    val fileName: String,
    val assetPath: String? = null,
    val pdfKey: String,
    val cacheFile: File,
    val sizeBytes: Int,
)

private val NightInvertColorMatrix = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

@Composable
fun PdfReaderDialog(
    document: ActivePdfDocument,
    initialPage: Int = 0,
    isRtl: Boolean,
    defaultViewerPackage: String? = null,
    onPageChanged: (pdfKey: String, pageIndex: Int) -> Unit,
    onSharePdf: (ActivePdfDocument) -> Unit,
    onSaveCopyPdf: (ActivePdfDocument) -> Unit,
    onOpenWithExternal: (ActivePdfDocument, String?, Boolean) -> Unit,
    onEmbedPdfInProject: ((ActivePdfDocument) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val context = LocalContext.current

    val renderer = remember(document.cacheFile.absolutePath) { PdfPageRenderer(document.cacheFile) }
    var isOpening by remember { mutableStateOf(true) }
    var openError by remember { mutableStateOf<String?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(initialPage.coerceAtLeast(0)) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRenderingPage by remember { mutableStateOf(false) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var readerNightMode by remember { mutableStateOf(false) }

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var extractedPages by remember { mutableStateOf<List<PdfPageText>?>(null) }
    var searchMatches by remember { mutableStateOf<List<PdfSearchMatch>>(emptyList()) }
    var activeMatchIdx by remember { mutableIntStateOf(0) }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }
    var showOpenWithSheet by remember { mutableStateOf(false) }

    DisposableEffect(renderer) {
        onDispose {
            renderer.close()
        }
    }

    LaunchedEffect(document.cacheFile.absolutePath) {
        isOpening = true
        openError = null
        val ok = renderer.open()
        if (ok) {
            pageCount = renderer.pageCount
            currentPage = initialPage.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
            isOpening = false
            // Extract text in background for instant offline search
            val bytes = withContext(Dispatchers.IO) {
                runCatching { document.cacheFile.readBytes() }.getOrNull()
            }
            if (bytes != null) {
                extractedPages = withContext(Dispatchers.Default) {
                    PdfTextExtractor.extractPageTexts(bytes, renderer.pageCount)
                }
            }
        } else {
            openError = if (renderer.isPasswordProtected) {
                strings.pdfPasswordProtectedError
            } else {
                renderer.openError ?: strings.pdfPasswordProtectedError
            }
            isOpening = false
        }
    }

    LaunchedEffect(currentPage, pageCount, isOpening) {
        if (!isOpening && openError == null && pageCount > 0) {
            isRenderingPage = true
            val safeIdx = currentPage.coerceIn(0, pageCount - 1)
            onPageChanged(document.pdfKey, safeIdx)
            val bmp = renderer.renderPage(safeIdx, targetWidthPx = 1280)
            pageBitmap = bmp
            isRenderingPage = false
        }
    }

    fun goToPage(target: Int) {
        if (pageCount <= 0) return
        val next = target.coerceIn(0, pageCount - 1)
        currentPage = next
        panOffset = Offset.Zero
    }

    fun runSearch(query: String) {
        val pages = extractedPages ?: emptyList()
        val matches = PdfTextExtractor.search(pages, query)
        searchMatches = matches
        activeMatchIdx = 0
        if (matches.isNotEmpty()) {
            goToPage(matches.first().pageIndex)
        }
    }

    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (readerNightMode) Color(0xFF0E0F18) else MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp).testTag("pdf_reader_close_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = document.fileName.substringAfterLast('/'),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (pageCount > 0) {
                                        "${currentPage + 1} / $pageCount • ${formatByteSize(document.sizeBytes)}"
                                    } else {
                                        formatByteSize(document.sizeBytes)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { showSearchBar = !showSearchBar },
                                modifier = Modifier.size(48.dp).testTag("pdf_search_toggle_btn"),
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = if (isRtl) "بحث" else "Search",
                                    tint = if (showSearchBar) ext.accent else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = { readerNightMode = !readerNightMode },
                                modifier = Modifier.size(48.dp).testTag("pdf_night_mode_btn"),
                            ) {
                                Icon(
                                    imageVector = if (readerNightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (isRtl) "وضع القراءة" else "Reading Theme",
                                    tint = if (readerNightMode) ext.warning else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = { showOpenWithSheet = true },
                                modifier = Modifier.size(48.dp).testTag("pdf_open_with_btn"),
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = if (isRtl) "فتح باستخدام" else "Open With", tint = ext.accent)
                            }
                        }

                        // Secondary quick action strip (Save Copy, Share, Embed, Open with WPS/External)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { showOpenWithSheet = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("pdf_wps_open_btn"),
                            ) {
                                Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp), tint = ext.accent)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isRtl) "فتح بـ WPS / خارجي" else "Open With / WPS",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            if (onEmbedPdfInProject != null) {
                                OutlinedButton(
                                    onClick = { onEmbedPdfInProject(document) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).testTag("pdf_embed_in_project_btn"),
                                ) {
                                    Icon(Icons.Rounded.Code, null, modifier = Modifier.size(16.dp), tint = ext.softViolet)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = strings.embedPdfInProject,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onSharePdf(document) },
                                modifier = Modifier.size(48.dp).testTag("pdf_share_btn"),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = if (isRtl) "مشاركة" else "Share", tint = ext.accent)
                            }
                            IconButton(
                                onClick = { onSaveCopyPdf(document) },
                                modifier = Modifier.size(48.dp).testTag("pdf_save_copy_btn"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = if (isRtl) "حفظ نسخة" else "Save Copy", tint = ext.success)
                            }
                        }

                        AnimatedVisibility(visible = showSearchBar) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = {
                                            searchQuery = it
                                            if (it.length >= 2) runSearch(it) else searchMatches = emptyList()
                                        },
                                        label = { Text(if (isRtl) "ابحث داخل ملف PDF..." else "Search inside PDF...") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { runSearch(searchQuery) }),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("pdf_search_input"),
                                    )
                                    if (searchMatches.isNotEmpty()) {
                                        Text(
                                            text = "${activeMatchIdx + 1}/${searchMatches.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.accent,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        IconButton(
                                            onClick = {
                                                activeMatchIdx = if (activeMatchIdx - 1 < 0) searchMatches.lastIndex else activeMatchIdx - 1
                                                goToPage(searchMatches[activeMatchIdx].pageIndex)
                                            },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowUp, "Prev match")
                                        }
                                        IconButton(
                                            onClick = {
                                                activeMatchIdx = (activeMatchIdx + 1) % searchMatches.size
                                                goToPage(searchMatches[activeMatchIdx].pageIndex)
                                            },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowDown, "Next match")
                                        }
                                    }
                                    IconButton(
                                        onClick = { showSearchBar = false },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, "Close search")
                                    }
                                }
                                searchMatches.getOrNull(activeMatchIdx)?.let { hit ->
                                    Text(
                                        text = if (isRtl) "صفحة ${hit.pageIndex + 1}: ${hit.snippet}" else "Page ${hit.pageIndex + 1}: ${hit.snippet}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Main Page Viewport
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .background(if (readerNightMode) Color(0xFF0A0B12) else Color(0xFF1A1C2A)),
                    contentAlignment = Alignment.Center,
                ) {
                    val density = LocalDensity.current
                    val maxWpx = with(density) { maxWidth.toPx() }
                    val maxHpx = with(density) { maxHeight.toPx() }

                    when {
                        isOpening -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = ext.accent)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (isRtl) "جارٍ فتح ملف PDF..." else "Opening PDF...",
                                    color = Color.White,
                                )
                            }
                        }
                        openError != null -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(38.dp))
                                    Text(
                                        text = openError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    OutlinedGlowButton(
                                        text = if (isRtl) "فتح عبر WPS Office / تطبيق خارجي" else "Open With External PDF App",
                                        icon = Icons.Rounded.OpenInNew,
                                        onClick = { showOpenWithSheet = true },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        pageBitmap != null -> {
                            val bmp = pageBitmap!!
                            val imgModifier = Modifier
                                .fillMaxSize()
                                .pointerInput(currentPage) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (zoomScale > 1.15f) {
                                                zoomScale = 1f
                                                panOffset = Offset.Zero
                                            } else {
                                                zoomScale = 2f
                                            }
                                        },
                                    )
                                }
                                .pointerInput(currentPage) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (zoomScale * zoom).coerceIn(0.75f, 3.5f)
                                        zoomScale = nextScale
                                        if (nextScale <= 1.01f) {
                                            panOffset = Offset.Zero
                                        } else {
                                            val limitX = ((maxWpx * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                            val limitY = ((maxHpx * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                            panOffset = Offset(
                                                x = (panOffset.x + pan.x).coerceIn(-limitX, limitX),
                                                y = (panOffset.y + pan.y).coerceIn(-limitY, limitY),
                                            )
                                        }
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                }
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF Page ${currentPage + 1}",
                                contentScale = ContentScale.Fit,
                                colorFilter = if (readerNightMode) ColorFilter.colorMatrix(NightInvertColorMatrix) else null,
                                modifier = imgModifier.padding(10.dp),
                            )
                            if (isRenderingPage) {
                                CircularProgressIndicator(
                                    color = ext.accent,
                                    modifier = Modifier.align(Alignment.Center).size(32.dp),
                                )
                            }
                        }
                        else -> {
                            CircularProgressIndicator(color = ext.accent)
                        }
                    }
                }

                // Bottom Page & Zoom Navigation Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { goToPage(currentPage - 1) },
                                enabled = currentPage > 0,
                                modifier = Modifier.size(48.dp).testTag("pdf_prev_page_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = if (isRtl) "السابق" else "Previous")
                            }
                            Surface(
                                onClick = {
                                    jumpInput = "${currentPage + 1}"
                                    showJumpDialog = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = ext.accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("pdf_page_jump_btn"),
                            ) {
                                Text(
                                    text = if (pageCount > 0) "${currentPage + 1} / $pageCount" else "0 / 0",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                            IconButton(
                                onClick = { goToPage(currentPage + 1) },
                                enabled = currentPage < pageCount - 1,
                                modifier = Modifier.size(48.dp).testTag("pdf_next_page_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = if (isRtl) "التالي" else "Next")
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    zoomScale = (zoomScale - 0.25f).coerceIn(0.75f, 3.5f)
                                    if (zoomScale <= 1.01f) panOffset = Offset.Zero
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out")
                            }
                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            IconButton(
                                onClick = { zoomScale = (zoomScale + 0.25f).coerceIn(0.75f, 3.5f) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog && pageCount > 0) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (isRtl) "الانتقال إلى صفحة" else "Go to Page", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { txt -> jumpInput = txt.filter { it.isDigit() } },
                    label = { Text("1 .. $pageCount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val pageNum = jumpInput.toIntOrNull()
                    if (pageNum != null) {
                        goToPage((pageNum - 1).coerceIn(0, pageCount - 1))
                    }
                    showJumpDialog = false
                }) {
                    Text(if (isRtl) "انتقال" else "Go", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text(if (isRtl) "إلغاء" else "Cancel")
                }
            },
        )
    }

    if (showOpenWithSheet) {
        PdfOpenWithSheet(
            fileName = document.fileName,
            sizeBytes = document.sizeBytes,
            isRtl = isRtl,
            currentDefaultPackage = defaultViewerPackage,
            onSelectInternal = { setAsDefault ->
                showOpenWithSheet = false
                if (setAsDefault) {
                    onOpenWithExternal(document, "internal", true)
                }
            },
            onSelectExternalApp = { app, setAsDefault ->
                showOpenWithSheet = false
                onOpenWithExternal(document, app?.packageName, setAsDefault)
            },
            onDismiss = { showOpenWithSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfOpenWithSheet(
    fileName: String,
    sizeBytes: Int,
    isRtl: Boolean,
    currentDefaultPackage: String?,
    onSelectInternal: (setAsDefault: Boolean) -> Unit,
    onSelectExternalApp: (app: ExternalPdfApp?, setAsDefault: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ext = LocalWebForgeColors.current
    val installedApps = remember(context) { ExternalPdfOpener.queryInstalledPdfApps(context) }
    var setAsDefault by remember(currentDefaultPackage) {
        mutableStateOf(!currentDefaultPackage.isNullOrBlank())
    }

    LockedModalBottomSheet(
        title = if (isRtl) "فتح ملف PDF باستخدام" else "Open PDF With",
        isRtl = isRtl,
        onDismiss = onDismiss,
        closeButtonTestTag = "pdf_open_with_back_btn",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF43F5E).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFFB7185))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${fileName.substringAfterLast('/')} • ${formatByteSize(sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isRtl) "تعيين الاختيار كافتراضي لفتح PDF تلقائياً" else "Always use selected app as default",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = setAsDefault,
                    onCheckedChange = { setAsDefault = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = ext.accent),
                    modifier = Modifier.testTag("pdf_set_default_switch"),
                )
            }

            HorizontalDivider(color = ext.cardBorder)

            // Option 1: Built-in WebForge PDF Reader
            Surface(
                onClick = { onSelectInternal(setAsDefault) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    1.dp,
                    if (currentDefaultPackage == null || currentDefaultPackage == "internal") ext.accent else ext.cardBorder,
                ),
                modifier = Modifier.fillMaxWidth().testTag("pdf_choice_internal"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, null, tint = ext.accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRtl) "عارض WebForge الداخلي" else "WebForge Internal PDF Reader",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isRtl) "قراءة مباشرة بدون مغادرة التطبيق • بحث وتكبير" else "Read offline inside app • Zoom & text search",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (installedApps.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.warning.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isRtl) {
                            "لم يتم العثور على WPS Office أو عارض PDF خارجي مثبت حالياً. يمكنك استخدام العارض الداخلي أو منتقي النظام."
                        } else {
                            "No external PDF viewer (such as WPS Office) was detected. You can use the built-in reader or system chooser."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                installedApps.forEach { app ->
                    val isDefault = currentDefaultPackage == app.packageName
                    Surface(
                        onClick = { onSelectExternalApp(app, setAsDefault) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (app.isWps) ext.success.copy(alpha = 0.08f) else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            if (isDefault || app.isWps) 1.5.dp else 1.dp,
                            if (isDefault) ext.success else if (app.isWps) ext.accent else ext.cardBorder,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("pdf_choice_${app.packageName}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (app.isWps) Icons.Rounded.Star else Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = if (app.isWps) ext.success else ext.accent,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (app.isWps) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ext.success.copy(alpha = 0.2f),
                                        ) {
                                            Text(
                                                text = "WPS",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.success,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (isDefault) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ext.accent.copy(alpha = 0.2f),
                                        ) {
                                            Text(
                                                text = if (isRtl) "افتراضي" else "Default",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.accent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedGlowButton(
                text = if (isRtl) "اختيار تطبيق آخر من النظام..." else "More Apps (System Chooser)...",
                icon = Icons.Rounded.OpenInNew,
                onClick = { onSelectExternalApp(null, false) },
                modifier = Modifier.fillMaxWidth().testTag("pdf_system_chooser_btn"),
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}
