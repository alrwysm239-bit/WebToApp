package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.gateway.AiProviderId
import com.example.ai.gateway.AiUserUsageSummary
import com.example.ai.gateway.ProviderConnectionStatus
import com.example.ai.gateway.WebForgeAiMode
import com.example.ai.gateway.WfAiConversation
import com.example.ai.gateway.WfAiMessage
import com.example.data.model.AiFilePatch
import com.example.data.model.ProjectSummary
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.WebForgeStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import java.text.DateFormat
import java.util.Date

@Immutable
data class WfAiMessageActions(
    val onCopyText: (String) -> Unit,
    val onSaveCodeSnippet: (lang: String, code: String) -> Unit,
    val onToggleReadAloud: (msgId: String, text: String) -> Unit,
    val onOpenProgrammerPatches: (patches: List<AiFilePatch>, deletePaths: List<String>) -> Unit,
    val onRegenerateLast: () -> Unit,
)

private sealed interface WfMarkdownBlock {
    data class Paragraph(val markdown: String) : WfMarkdownBlock
    data class Code(val language: String, val code: String) : WfMarkdownBlock
}

private fun parseWfMarkdown(raw: String): List<WfMarkdownBlock> {
    val result = mutableListOf<WfMarkdownBlock>()
    val regex = Regex("""```([a-zA-Z0-9_+.-]*)\n([\s\S]*?)```""")
    var cursor = 0
    for (m in regex.findAll(raw)) {
        if (m.range.first > cursor) {
            val txt = raw.substring(cursor, m.range.first).trim()
            if (txt.isNotEmpty()) result.add(WfMarkdownBlock.Paragraph(txt))
        }
        val lang = m.groupValues[1].trim().ifBlank { "code" }
        val code = m.groupValues[2].trimEnd()
        if (code.isNotEmpty()) result.add(WfMarkdownBlock.Code(lang, code))
        cursor = m.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) result.add(WfMarkdownBlock.Paragraph(tail))
    }
    if (result.isEmpty() && raw.isNotBlank()) {
        result.add(WfMarkdownBlock.Paragraph(raw))
    }
    return result
}

private fun formatInlineStyles(line: String): AnnotatedString = buildAnnotatedString {
    var idx = 0
    while (idx < line.length) {
        val boldStart = line.indexOf("**", idx)
        val codeStart = line.indexOf('`', idx)
        val next = listOfNotNull(
            boldStart.takeIf { it >= 0 },
            codeStart.takeIf { it >= 0 },
        ).minOrNull()

        if (next == null) {
            append(line.substring(idx))
            break
        }
        if (next > idx) append(line.substring(idx, next))

        if (next == boldStart) {
            val end = line.indexOf("**", next + 2)
            if (end > next + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(line.substring(next + 2, end))
                }
                idx = end + 2
            } else {
                append("**")
                idx = next + 2
            }
        } else {
            val end = line.indexOf('`', next + 1)
            if (end > next + 1) {
                withStyle(SpanStyle(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold)) {
                    append(line.substring(next + 1, end))
                }
                idx = end + 1
            } else {
                append('`')
                idx = next + 1
            }
        }
    }
}

private val CODE_KEYWORD_REGEX = Regex(
    """\b(fun|val|var|class|interface|object|package|import|export|from|const|let|function|return|async|await|if|else|when|for|while|switch|case|break|try|catch|throw|new|public|private|def|elif|True|False|None|true|false|null|undefined|extends|implements|data|sealed)\b""",
)
private val CODE_TOKEN_REGEX = Regex(
    """(//[^\n]*|/\*[\s\S]*?\*/|#[^\n]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|</?[a-zA-Z0-9_-]+(?:\s|>|/>)|${CODE_KEYWORD_REGEX.pattern})""",
)

private fun formatCodeSyntax(code: String): AnnotatedString = buildAnnotatedString {
    var idx = 0
    for (m in CODE_TOKEN_REGEX.findAll(code)) {
        if (m.range.first > idx) {
            append(code.substring(idx, m.range.first))
        }
        val token = m.value
        val color = when {
            token.startsWith("//") || token.startsWith("/*") || token.startsWith("#") -> Color(0xFF6B7280)
            token.startsWith("\"") || token.startsWith("'") -> Color(0xFF86EFAC)
            token.startsWith("<") -> Color(0xFF67E8F9)
            else -> Color(0xFFC084FC)
        }
        withStyle(SpanStyle(color = color, fontWeight = if (color == Color(0xFFC084FC)) FontWeight.SemiBold else FontWeight.Normal)) {
            append(token)
        }
        idx = m.range.last + 1
    }
    if (idx < code.length) {
        append(code.substring(idx))
    }
}

@Composable
fun ProviderStatusLabel(status: ProviderConnectionStatus, strings: WebForgeStrings): Pair<String, Color> {
    val ext = LocalWebForgeColors.current
    return when (status) {
        ProviderConnectionStatus.CONNECTED -> strings.aiStatusConnected to ext.success
        ProviderConnectionStatus.UNTESTED -> strings.aiStatusUntested to ext.accent
        ProviderConnectionStatus.NOT_CONFIGURED -> strings.aiStatusNotConfigured to ext.warning
        ProviderConnectionStatus.ERROR -> strings.aiStatusError to MaterialTheme.colorScheme.error
    }
}

@Composable
fun ProviderColorAccent(providerId: AiProviderId): Color {
    return when (providerId) {
        AiProviderId.OPENROUTER -> Color(0xFF38BDF8)
        AiProviderId.GEMINI -> Color(0xFF4285F4)
        AiProviderId.CHATGPT -> Color(0xFF10A37F)
        AiProviderId.CLAUDE -> Color(0xFFD97757)
        AiProviderId.DEEPSEEK -> Color(0xFF4D6BFE)
        AiProviderId.GROK -> Color(0xFFA855F7)
        AiProviderId.GROQ -> Color(0xFFF97316)
        AiProviderId.LLAMA -> Color(0xFF0EA5E9)
        AiProviderId.QWEN -> Color(0xFF8B5CF6)
        AiProviderId.MISTRAL -> Color(0xFFF59E0B)
    }
}

@Composable
fun WfAiQuotaBanner(
    usage: AiUserUsageSummary,
    onOpenUsageDetails: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val msgRatio = if (usage.dailyMessagesLimit > 0) {
        (usage.dailyMessagesUsed.toFloat() / usage.dailyMessagesLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val tokRatio = if (usage.dailyTokensLimit > 0) {
        (usage.dailyTokensUsed.toFloat() / usage.dailyTokensLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val warn = usage.warningThresholdReached

    Surface(
        color = if (warn) ext.warning.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (warn) ext.warning.copy(alpha = 0.5f) else ext.cardBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenUsageDetails)
            .testTag("wf_ai_quota_banner"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${strings.aiQuotaMessagesLabel}: ${usage.dailyMessagesUsed}/${usage.dailyMessagesLimit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${strings.aiMonthlyRequestsLabel}: ${usage.monthlyRequestsUsed}/${usage.monthlyRequestsLimit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Rounded.Analytics,
                    contentDescription = strings.aiUsageDetailsTitle,
                    tint = ext.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            LinearProgressIndicator(
                progress = { maxOf(msgRatio, tokRatio) },
                color = if (warn) ext.warning else ext.accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
            )
            AnimatedVisibility(visible = warn) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = ext.warning, modifier = Modifier.size(14.dp))
                    Text(
                        text = strings.aiQuotaWarningBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.warning,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun WfUsageDetailsDialog(
    usage: AiUserUsageSummary,
    onRefreshStatus: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val (workerText, workerColor) = ProviderStatusLabel(usage.workerStatus, strings)
    val lastTimeFormatted = remember(usage.lastRequestAt) {
        usage.lastRequestAt?.let {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
        } ?: "—"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Analytics, null, tint = ext.accent)
                Text(strings.aiUsageDetailsTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UsageMetricRow(strings.aiWorkerStatusLabel, workerText, valueColor = workerColor)
                        if (usage.workerStatusMessage.isNotBlank()) {
                            Text(
                                text = usage.workerStatusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(color = ext.cardBorder)
                        UsageMetricRow(strings.aiQuotaMessagesLabel, "${usage.dailyMessagesUsed} / ${usage.dailyMessagesLimit}")
                        UsageMetricRow(strings.aiMonthlyRequestsLabel, "${usage.monthlyRequestsUsed} / ${usage.monthlyRequestsLimit}")
                        UsageMetricRow(strings.aiQuotaTokensLabel, "${usage.dailyTokensUsed} / ${usage.dailyTokensLimit}")
                        UsageMetricRow(strings.aiLastModelLabel, usage.lastUsedModel.ifBlank { "openrouter/free" })
                        UsageMetricRow(strings.aiLastRequestLabel, lastTimeFormatted)
                    }
                }

                if (usage.recentLogs.isEmpty()) {
                    Text(
                        text = strings.aiUsageHistoryEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(usage.recentLogs.take(15), key = { it.id }) { row ->
                            val isErr = row.status != "OK"
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, if (isErr) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else ext.cardBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${row.providerId} • ${row.modelId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isErr && !row.errorSummary.isNullOrBlank()) {
                                            Text(
                                                text = row.errorSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isErr) row.status else "${row.tokenInput + row.tokenOutput} tok",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isErr) MaterialTheme.colorScheme.error else ext.success,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onRefreshStatus) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.aiRefreshStatusBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        },
    )
}

@Composable
private fun UsageMetricRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp),
        )
    }
}

@Composable
fun WfAiMessageBubble(
    message: WfAiMessage,
    isLastAssistant: Boolean,
    isSpeaking: Boolean,
    actions: WfAiMessageActions,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val providerColor = ProviderColorAccent(message.providerId)

    val displayBody = remember(message.content, message.mode, message.filePatches.size) {
        if (message.filePatches.isNotEmpty() && message.content.contains("<<<FILE:")) {
            message.content.substringBefore("<<<FILE:").trim().ifBlank { message.content }
        } else {
            message.content
        }
    }
    val blocks = remember(displayBody) { parseWfMarkdown(displayBody) }

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                if (message.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else ext.cardBorder,
            ),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp,
            ),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(if (message.isUser) 0.86f else 0.94f),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!message.isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = providerColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, providerColor.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Text(
                                text = "${message.providerId.shortName} • ${message.modelId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = providerColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        if (message.tokenInput + message.tokenOutput > 0) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${message.tokenInput + message.tokenOutput} tok",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (!message.attachedImageBase64.isNullOrBlank()) {
                    val bmp = remember(message.attachedImageBase64) {
                        runCatching {
                            val raw = Base64.decode(message.attachedImageBase64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(raw, 0, raw.size)
                        }.getOrNull()
                    }
                    bmp?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = message.attachedFileName ?: "Attachment",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }
                }

                if (!message.attachedFileName.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "📎 ${message.attachedFileName}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                if (message.reasoningSummary.isNotBlank()) {
                    var showReasoning by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = { showReasoning = !showReasoning },
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Text(
                            text = "${strings.aiReasoningLabel} ${if (showReasoning) "▲" else "▼"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.accent,
                        )
                    }
                    AnimatedVisibility(visible = showReasoning) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = message.reasoningSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }

                blocks.forEach { block ->
                    when (block) {
                        is WfMarkdownBlock.Paragraph -> {
                            block.markdown.lines().forEach { line ->
                                val clean = line.trimStart('#').trim()
                                val isHeading = line.startsWith("#")
                                Text(
                                    text = formatInlineStyles(clean),
                                    style = if (isHeading) {
                                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        is WfMarkdownBlock.Code -> {
                            val highlightedCode = remember(block.code) { formatCodeSyntax(block.code) }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Surface(
                                    color = Color(0xFF0E111B),
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF171C2B))
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = block.language.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.accent,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Row {
                                                IconButton(
                                                    onClick = { actions.onCopyText(block.code) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.ContentCopy,
                                                        contentDescription = strings.copyCode,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { actions.onSaveCodeSnippet(block.language, block.code) },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.SaveAlt,
                                                        contentDescription = strings.aiSaveCodeBtn,
                                                        tint = ext.success,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(10.dp),
                                        ) {
                                            Text(
                                                text = highlightedCode,
                                                style = TextStyle(
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 12.sp,
                                                    lineHeight = 18.sp,
                                                ),
                                                color = Color(0xFFE2E8F0),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (message.filePatches.isNotEmpty() || message.deletePaths.isNotEmpty()) {
                    GradientButton(
                        text = "${strings.aiOpenProgrammerPanelBtn} (${message.filePatches.size + message.deletePaths.size})",
                        icon = Icons.Rounded.AutoFixHigh,
                        onClick = { actions.onOpenProgrammerPatches(message.filePatches, message.deletePaths) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "wf_open_programmer_patches_btn",
                    )
                }

                if (!message.isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { actions.onCopyText(message.content) },
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.copyCode, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { actions.onToggleReadAloud(message.id, message.content) },
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Icon(Icons.Rounded.VolumeUp, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isSpeaking) strings.aiStopGeneratingBtn else strings.aiReadAloudBtn,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (isLastAssistant) {
                            TextButton(
                                onClick = actions.onRegenerateLast,
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.aiRegenerateBtn, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WfConversationsListPanel(
    conversations: List<WfAiConversation>,
    activeConversationId: String?,
    onSelect: (String) -> Unit,
    onNewChat: () -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    var searchQuery by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<WfAiConversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val filtered = remember(conversations, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) conversations
        else conversations.filter { it.title.contains(q, ignoreCase = true) || it.attachedProjectName.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.aiConversationsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            GradientButton(
                text = strings.aiNewConversation,
                icon = Icons.Rounded.Add,
                onClick = onNewChat,
                height = 42.dp,
                testTag = "wf_new_chat_sheet_btn",
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            placeholder = { Text(strings.aiSearchConversationsHint) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.id }) { conv ->
                val isSelected = conv.id == activeConversationId
                Surface(
                    color = if (isSelected) ext.accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, if (isSelected) ext.accent else ext.cardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(conv.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(conv.providerId.shortName)
                                    append(" • ")
                                    append(conv.modelId)
                                    if (conv.mode == WebForgeAiMode.AI_PROGRAMMER) append(" • PROGRAMMER")
                                    if (conv.attachedProjectName.isNotBlank()) append(" • ${conv.attachedProjectName}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                renamingConv = conv
                                renameDraft = conv.title
                            },
                        ) {
                            Icon(Icons.Rounded.DriveFileRenameOutline, strings.aiRenameConversation, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDelete(conv.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, strings.aiDeleteConversation, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    renamingConv?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text(strings.aiRenameConversation, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(target.id, renameDraft)
                        renamingConv = null
                    },
                ) {
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text(strings.cancel) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WfConversationsBottomSheet(
    conversations: List<WfAiConversation>,
    activeConversationId: String?,
    onSelect: (String) -> Unit,
    onNewChat: () -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        WfConversationsListPanel(
            conversations = conversations,
            activeConversationId = activeConversationId,
            onSelect = {
                onSelect(it)
                onDismiss()
            },
            onNewChat = {
                onNewChat()
                onDismiss()
            },
            onRename = onRename,
            onDelete = onDelete,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        )
    }
}

@Composable
fun WfProjectAttachDialog(
    activeProjectName: String,
    attachedProjectName: String,
    savedProjects: List<ProjectSummary>,
    onAttachActive: () -> Unit,
    onAttachSaved: (Long, String) -> Unit,
    onDetach: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FolderOpen, null, tint = ext.accent)
                Text(strings.aiAttachProjectBtn, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = ext.accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        onAttachActive()
                        onDismiss()
                    },
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(strings.aiActiveProjectOption, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ext.accent)
                        Text(activeProjectName.ifBlank { "WebForge Project" }, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (savedProjects.isEmpty()) {
                    Text(strings.aiNoSavedProjectsOption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(savedProjects, key = { it.id }) { proj ->
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onAttachSaved(proj.id, proj.name)
                                    onDismiss()
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(proj.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Icon(Icons.Rounded.Code, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (attachedProjectName.isNotBlank()) {
                TextButton(
                    onClick = {
                        onDetach()
                        onDismiss()
                    },
                ) {
                    Text(strings.aiDetachProjectBtn, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        },
    )
}
