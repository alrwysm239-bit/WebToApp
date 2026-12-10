package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AiFilePatch
import com.example.data.model.DiffLine
import com.example.data.model.DiffType
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProgrammerPanelSheet(
    patches: List<AiFilePatch>,
    deletePaths: List<String>,
    diffsByPath: Map<String, List<DiffLine>>,
    canRollback: Boolean,
    fallbackHtmlPreview: String,
    onApplyPatches: (editedPatches: List<AiFilePatch>, confirmedDeletes: List<String>) -> Unit,
    onRollback: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current

    val editedContents = remember(patches) {
        mutableStateMapOf<String, String>().apply {
            patches.forEach { put(it.path, it.content) }
        }
    }
    var selectedFileIndex by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Diff, 1 = Code Editor, 2 = Live Preview
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val safeIndex = selectedFileIndex.coerceIn(0, (patches.size - 1).coerceAtLeast(0))
    val activePatch = patches.getOrNull(safeIndex)
    val previewHtml = remember(editedContents.toMap(), fallbackHtmlPreview) {
        editedContents["index.html"]
            ?: editedContents.entries.firstOrNull { it.key.endsWith(".html", ignoreCase = true) }?.value
            ?: fallbackHtmlPreview
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.aiProgrammerDiffTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canRollback) {
                        OutlinedButton(
                            onClick = onRollback,
                            modifier = Modifier.heightIn(min = 40.dp).testTag("wf_programmer_rollback_btn"),
                        ) {
                            Icon(Icons.Rounded.Undo, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.aiRollbackBackupBtn, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }
            }

            if (patches.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    patches.forEachIndexed { index, patch ->
                        FilterChip(
                            selected = safeIndex == index,
                            onClick = { selectedFileIndex = index },
                            label = {
                                Text(patch.path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                        )
                    }
                }
            }

            if (deletePaths.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${strings.aiConfirmDeleteFilesBody} ${deletePaths.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text(strings.aiProgrammerDiffTab, maxLines = 1) },
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text(strings.aiProgrammerCodeTab, maxLines = 1) },
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text(strings.aiProgrammerPreviewTab, maxLines = 1) },
                )
            }

            when (activeTab) {
                0 -> {
                    val diffLines = activePatch?.let { diffsByPath[it.path] }.orEmpty()
                    Surface(
                        color = Color(0xFF0E111B),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            items(diffLines) { line ->
                                val (prefix, bg, fg) = when (line.type) {
                                    DiffType.ADDED -> Triple("+ ", Color(0x3310B981), Color(0xFF6EE7B7))
                                    DiffType.REMOVED -> Triple("- ", Color(0x33EF4444), Color(0xFFFCA5A5))
                                    DiffType.UNCHANGED -> Triple("  ", Color.Transparent, Color(0xFFCBD5E1))
                                }
                                Text(
                                    text = "$prefix${line.text}",
                                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.5.sp),
                                    color = fg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(bg)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (activePatch != null) {
                        val currentCode = editedContents[activePatch.path] ?: activePatch.content
                        OutlinedTextField(
                            value = currentCode,
                            onValueChange = { editedContents[activePatch.path] = it },
                            textStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 12.sp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(280.dp).testTag("wf_programmer_code_editor"),
                        )
                    }
                }
                2 -> {
                    Surface(
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webViewClient = WebViewClient()
                                    loadDataWithBaseURL("https://webforge.local/", previewHtml, "text/html", "UTF-8", null)
                                }
                            },
                            update = { view ->
                                view.loadDataWithBaseURL("https://webforge.local/", previewHtml, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            GradientButton(
                text = strings.aiApplyWithBackupBtn,
                icon = Icons.Rounded.AutoFixHigh,
                onClick = {
                    if (deletePaths.isNotEmpty()) {
                        showDeleteConfirmDialog = true
                    } else {
                        val finalPatches = patches.map { p ->
                            p.copy(content = editedContents[p.path] ?: p.content)
                        }
                        onApplyPatches(finalPatches, emptyList())
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "wf_programmer_apply_btn",
            )
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                    Text(strings.aiConfirmDeleteFilesTitle, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.aiConfirmDeleteFilesBody)
                    deletePaths.forEach { path ->
                        Text("• $path", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        val finalPatches = patches.map { p ->
                            p.copy(content = editedContents[p.path] ?: p.content)
                        }
                        onApplyPatches(finalPatches, deletePaths)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("wf_programmer_confirm_delete_btn"),
                ) {
                    Text(strings.aiConfirmDeleteBtn, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}
