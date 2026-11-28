package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.AiIconRenderer
import com.example.data.model.AiAssistantSettings
import com.example.data.model.AiChatConversation
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatMode
import com.example.data.model.AiFilePatch
import com.example.data.model.AiResponseLength
import com.example.data.model.AiTaskState
import com.example.data.model.AttachedDocumentPayload
import com.example.data.model.PendingVisionAttachment
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily

private sealed interface MarkdownSegment {
    data class TextBlock(val markdown: String) : MarkdownSegment
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment
}

private fun splitMarkdownBlocks(raw: String): List<MarkdownSegment> {
    val result = mutableListOf<MarkdownSegment>()
    val regex = Regex("""```([a-zA-Z0-9_+-]*)\n([\s\S]*?)```""")
    var cursor = 0
    for (m in regex.findAll(raw)) {
        if (m.range.first > cursor) {
            val txt = raw.substring(cursor, m.range.first).trim()
            if (txt.isNotEmpty()) result.add(MarkdownSegment.TextBlock(txt))
        }
        val lang = m.groupValues[1].trim().ifBlank { "code" }
        val code = m.groupValues[2].trimEnd()
        if (code.isNotEmpty()) result.add(MarkdownSegment.CodeBlock(lang, code))
        cursor = m.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) result.add(MarkdownSegment.TextBlock(tail))
    }
    if (result.isEmpty() && raw.isNotBlank()) {
        result.add(MarkdownSegment.TextBlock(raw))
    }
    return result
}

private fun formatInlineMarkdown(line: String): AnnotatedString = buildAnnotatedString {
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
                withStyle(
                    SpanStyle(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                ) {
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

@Composable
fun AiChatFullScreenDialog(
    conversations: List<AiChatConversation>,
    activeConversationId: Long,
    chatHistory: List<AiChatMessage>,
    aiTaskState: AiTaskState,
    pendingVisionAttachment: PendingVisionAttachment?,
    pendingDocumentAttachment: AttachedDocumentPayload?,
    assistantSettings: AiAssistantSettings,
    isOffline: Boolean,
    isRtl: Boolean,
    speakingMessageId: Long?,
    onSelectConversation: (Long) -> Unit,
    onNewConversation: () -> Unit,
    onRenameConversation: (Long, String) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onClearAllConversations: () -> Unit,
    onClearCurrentChat: () -> Unit,
    onUpdateAssistantSettings: (AiAssistantSettings) -> Unit,
    onSendChat: (String, AiChatMode) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateLast: () -> Unit,
    onEditAndResend: (Long, String) -> Unit,
    onRetryLast: () -> Unit,
    onPickGalleryImage: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onStartVoiceInput: ((String) -> Unit) -> Unit,
    onClearAttachments: () -> Unit,
    onApplyProposedCode: (String) -> Unit,
    onApplyAndPreview: (String) -> Unit,
    onApplyFilePatches: (List<AiFilePatch>) -> Unit,
    onToggleReadAloud: (messageId: Long, text: String) -> Unit,
    onCopiedFeedback: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current

    var chatMode by remember { mutableStateOf(AiChatMode.AUTO_SMART) }
    var chatInput by remember { mutableStateOf("") }
    var showConversationsMenu by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<AiChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<AiChatConversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val isBusy = aiTaskState is AiTaskState.Loading || aiTaskState is AiTaskState.Streaming
    val activeConv = conversations.firstOrNull { it.id == activeConversationId }

    LaunchedEffect(chatHistory.size, isBusy) {
        if (chatHistory.isNotEmpty()) {
            runCatching {
                listState.animateScrollToItem(chatHistory.size - 1)
            }
        }
    }

    val quickChips = remember(isRtl) {
        if (isRtl) {
            listOf(
                "اسأل Gemini أي سؤال عام" to "اشرح لي كيف أبني خطة تطبيق مربح خطوة بخطوة",
                "فحص الكود وإصلاح الأخطاء" to "افحص كود index.html وأصلح أي خطأ HTML/CSS/JS مع الحفاظ على التصميم",
                "مراجعة الأمان والـ SEO" to "حلّل أمان الكود وسرعته ووسوم SEO واقترح تحسينات عملية",
                "تعريب الصفحة RTL" to "حوّل هذه الصفحة إلى العربية RTL بالكامل بخط عربي جميل",
                "إضافة الوضع الداكن" to "أضف زر تبديل الوضع الداكن/الفاتح مع الحفظ في localStorage",
                "شريط تنقل سفلي" to "أضف شريط تنقل سفلي للتطبيق بـ 4 تبويبات متفاعلة",
                "حفظ أوفلاين localStorage" to "أضف حفظاً تلقائياً لكل البيانات في localStorage للعمل بدون إنترنت",
                "تحويل الصورة إلى كود" to "حوّل التصميم في الصورة المرفقة إلى HTML5 + CSS + JS متجاوب",
                "تحسين الألوان والخطوط" to "حدّث لوحة الألوان والخطوط والتباعدات لتبدو واجهة احترافية حديثة",
                "إضافة نموذج تواصل وواتساب" to "أضف زر واتساب عائم ونموذج طلب مباشر يفتح wa.me",
            )
        } else {
            listOf(
                "Ask Anything" to "Explain best architecture & monetization tips for mobile web apps",
                "Debug & Fix Code" to "Inspect index.html and fix any HTML, CSS, or JavaScript issues cleanly",
                "Security & SEO Audit" to "Audit security, performance, and SEO tags in this code and propose improvements",
                "Arabic RTL Layout" to "Convert this page to clean Arabic RTL with balanced typography",
                "Add Dark Mode" to "Add a sleek Dark/Light theme toggle saved in localStorage",
                "Bottom App Nav" to "Add a native-feeling interactive Bottom Navigation Bar with tabs",
                "Offline localStorage" to "Add full offline persistence using localStorage",
                "Screenshot to Code" to "Convert the attached UI screenshot into responsive HTML5 + CSS + JS",
                "Upgrade Polish & Colors" to "Modernize typography, spacing, shadows, and accent contrast",
                "WhatsApp Contact CTA" to "Add a floating WhatsApp CTA and order modal",
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp).testTag("ai_fullscreen_close_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, strings.close)
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    onClick = { showConversationsMenu = true },
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_conv_selector_btn"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = activeConv?.title ?: (if (isRtl) "مساعد Gemini المتكامل" else "Gemini Assistant"),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${assistantSettings.model} • ${conversations.size} " + (if (isRtl) "محادثة" else "chats"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                        Icon(Icons.Rounded.ExpandMore, "Conversations")
                                    }
                                }

                                DropdownMenu(
                                    expanded = showConversationsMenu,
                                    onDismissRequest = { showConversationsMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (isRtl) "محادثة جديدة +" else "New Chat +", fontWeight = FontWeight.Bold, color = ext.accent) },
                                        leadingIcon = { Icon(Icons.Rounded.Add, null, tint = ext.accent) },
                                        onClick = {
                                            showConversationsMenu = false
                                            onNewConversation()
                                        },
                                    )
                                    HorizontalDivider()
                                    conversations.forEach { conv ->
                                        val isCurrent = conv.id == activeConversationId
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = conv.title,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            showConversationsMenu = false
                                                            renamingConv = conv
                                                            renameDraft = conv.title
                                                        },
                                                        modifier = Modifier.size(32.dp),
                                                    ) {
                                                        Icon(Icons.Rounded.DriveFileRenameOutline, "Rename", Modifier.size(16.dp))
                                                    }
                                                    if (conversations.size > 1) {
                                                        IconButton(
                                                            onClick = {
                                                                showConversationsMenu = false
                                                                onDeleteConversation(conv.id)
                                                            },
                                                            modifier = Modifier.size(32.dp),
                                                        ) {
                                                            Icon(Icons.Rounded.DeleteOutline, "Delete", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                                        }
                                                    }
                                                }
                                            },
                                            onClick = {
                                                showConversationsMenu = false
                                                onSelectConversation(conv.id)
                                            },
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(if (isRtl) "مسح رسائل هذه المحادثة" else "Clear Current Messages") },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) },
                                        onClick = {
                                            showConversationsMenu = false
                                            onClearCurrentChat()
                                        },
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier.size(48.dp).testTag("ai_assistant_settings_btn"),
                            ) {
                                Icon(Icons.Rounded.Tune, if (isRtl) "إعدادات المساعد" else "Assistant Settings", tint = ext.accent)
                            }
                        }

                        // Mode Chips
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = chatMode == AiChatMode.AUTO_SMART,
                                onClick = { chatMode = AiChatMode.AUTO_SMART },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(15.dp)) },
                                label = { Text(if (isRtl) "مساعد شامل + ملفات" else "Smart Studio + Files") },
                            )
                            FilterChip(
                                selected = chatMode == AiChatMode.FREE_GEMINI,
                                onClick = { chatMode = AiChatMode.FREE_GEMINI },
                                leadingIcon = { Icon(Icons.Rounded.Chat, null, Modifier.size(15.dp)) },
                                label = { Text(if (isRtl) "اسأل أي شيء" else "Ask Anything") },
                            )
                            FilterChip(
                                selected = chatMode == AiChatMode.VISION_FIX,
                                onClick = { chatMode = AiChatMode.VISION_FIX },
                                leadingIcon = { Icon(Icons.Rounded.ImageSearch, null, Modifier.size(15.dp)) },
                                label = { Text(if (isRtl) "تشخيص صور وأخطاء" else "Vision Bug Fix") },
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Quick Actions Chips Bar
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            quickChips.forEach { (label, fullPrompt) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { chatInput = fullPrompt },
                                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }

                        // Active Attachments Preview
                        if (pendingVisionAttachment != null || pendingDocumentAttachment != null) {
                            Surface(
                                color = ext.accent.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val thumbB64 = pendingVisionAttachment?.base64 ?: pendingDocumentAttachment?.imageBase64
                                    val bmp = remember(thumbB64) {
                                        AiIconRenderer.decodeBase64Bitmap(thumbB64)?.asImageBitmap()
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = "Attachment preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Description, null, tint = ext.accent)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pendingDocumentAttachment?.fileName
                                                ?: (if (isRtl) "صورة جاهزة للإرسال" else "Image ready"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (isRtl) "سيُحلّل مع رسالتك القادمة" else "Will be analyzed with your message",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = onClearAttachments, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.Close, strings.close, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        // Multimodal Input Toolbar + Composer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = onPickGalleryImage,
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp).testTag("full_chat_gallery_btn"),
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, if (isRtl) "معرض الصور" else "Gallery", tint = ext.accent)
                            }
                            IconButton(
                                onClick = onTakeCameraPhoto,
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp).testTag("full_chat_camera_btn"),
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, if (isRtl) "كاميرا" else "Camera", tint = ext.accent)
                            }
                            IconButton(
                                onClick = onPickDocument,
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp).testTag("full_chat_file_btn"),
                            ) {
                                Icon(Icons.Rounded.AttachFile, if (isRtl) "إرفاق ملف" else "Attach File", tint = ext.softViolet)
                            }
                            IconButton(
                                onClick = {
                                    onStartVoiceInput { spoken ->
                                        if (spoken.isNotBlank()) {
                                            chatInput = if (chatInput.isBlank()) spoken else "$chatInput $spoken"
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp).testTag("full_chat_voice_btn"),
                            ) {
                                Icon(Icons.Rounded.Mic, if (isRtl) "إدخال صوتي" else "Voice Input", tint = ext.success)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it },
                                label = {
                                    Text(
                                        when (chatMode) {
                                            AiChatMode.FREE_GEMINI -> if (isRtl) "اسأل أي سؤال..." else "Ask anything..."
                                            AiChatMode.VISION_FIX -> if (isRtl) "صف المشكلة أو أرفق صورة..." else "Describe the bug or attach photo..."
                                            AiChatMode.AUTO_SMART -> if (isRtl) "تحدّث مع Gemini أو اطلب تعديل ملفات..." else "Chat or request code/multi-file edits..."
                                        },
                                    )
                                },
                                maxLines = 4,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).testTag("full_chat_input"),
                            )

                            if (isBusy) {
                                IconButton(
                                    onClick = onStopGeneration,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
                                        .testTag("full_chat_stop_btn"),
                                ) {
                                    Icon(Icons.Rounded.Stop, if (isRtl) "إيقاف" else "Stop", tint = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        if (chatInput.isNotBlank() || pendingVisionAttachment != null || pendingDocumentAttachment != null) {
                                            onSendChat(chatInput, chatMode)
                                            chatInput = ""
                                        }
                                    },
                                    enabled = chatInput.isNotBlank() || pendingVisionAttachment != null || pendingDocumentAttachment != null,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ext.accent.copy(alpha = 0.2f))
                                        .testTag("full_chat_send_btn"),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = ext.accent)
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (chatHistory.isEmpty() && aiTaskState is AiTaskState.Idle) {
                    item {
                        GlowingFrameCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isRtl) "مرحباً! أنا مساعد WebForge المتكامل ✨" else "Welcome to WebForge Full AI Assistant ✨",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.accent,
                                )
                                Text(
                                    text = if (isRtl) {
                                        "اسألني أي سؤال عام أو برمجي، أرسل صورة من المعرض أو الكاميرا أو لقطة معاينة، أرفق ملف PDF/ZIP/HTML، أو استعمل المايكروفون والقراءة الصوتية."
                                    } else {
                                        "Ask any question, send photos/camera shots/preview screenshots, attach PDF/ZIP/HTML files, or use Voice Input & Read Aloud."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isOffline) {
                                    Text(
                                        text = if (isRtl) "أنت حالياً أوفلاين — يمكنك إرسال طلبك ليُحفظ ويُنفّذ تلقائياً عند عودة الإنترنت." else "Offline mode — requests will queue and run automatically when back online.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.warning,
                                    )
                                }
                            }
                        }
                    }
                }

                itemsIndexed(chatHistory, key = { idx, msg -> if (msg.id > 0L) msg.id else idx.toLong() }) { index, msg ->
                    val isLastAssistant = !msg.isUser && index == chatHistory.lastIndex
                    ChatMessageBubble(
                        msg = msg,
                        isLastAssistant = isLastAssistant,
                        isSpeaking = speakingMessageId != null && speakingMessageId == msg.id,
                        isRtl = isRtl,
                        onCopy = { txt ->
                            clipboard.setText(AnnotatedString(txt))
                            onCopiedFeedback()
                        },
                        onEditUser = {
                            editingMessage = msg
                            editDraft = msg.text
                        },
                        onRegenerate = onRegenerateLast,
                        onApplyCode = onApplyProposedCode,
                        onApplyAndPreview = onApplyAndPreview,
                        onApplyPatches = onApplyFilePatches,
                        onToggleReadAloud = {
                            onToggleReadAloud(msg.id.takeIf { it > 0L } ?: index.toLong(), msg.text)
                        },
                    )
                }

                when (aiTaskState) {
                    AiTaskState.Loading -> item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ext.accent, strokeWidth = 2.dp)
                                Text(
                                    text = if (isRtl) "جاري التفكير والتوليد..." else "Thinking...",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onStopGeneration) {
                                    Text(if (isRtl) "إيقاف" else "Stop", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    is AiTaskState.Streaming -> item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.accent),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Gemini ✨ (Streaming...)", style = MaterialTheme.typography.labelMedium, color = ext.accent, fontWeight = FontWeight.Bold)
                                    TextButton(onClick = onStopGeneration) {
                                        Icon(Icons.Rounded.Stop, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "إيقاف" else "Stop", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Text(
                                    text = aiTaskState.text,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    is AiTaskState.Error -> item {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = aiTaskState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRetryLast) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isRtl) "إعادة" else "Retry")
                                }
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    if (editingMessage != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text(if (isRtl) "تعديل الرسالة وإعادة الإرسال" else "Edit Message & Resend") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = editingMessage
                        editingMessage = null
                        if (target != null && editDraft.isNotBlank()) {
                            onEditAndResend(target.id, editDraft)
                        }
                    },
                ) { Text(if (isRtl) "إرسال" else "Resend") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text(strings.cancel) }
            },
        )
    }

    if (renamingConv != null) {
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text(if (isRtl) "إعادة تسمية المحادثة" else "Rename Conversation") },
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
                        val target = renamingConv
                        renamingConv = null
                        if (target != null && renameDraft.isNotBlank()) {
                            onRenameConversation(target.id, renameDraft)
                        }
                    },
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text(strings.cancel) }
            },
        )
    }

    if (showSettingsDialog) {
        AssistantSettingsDialog(
            settings = assistantSettings,
            isRtl = isRtl,
            onSave = {
                onUpdateAssistantSettings(it)
                showSettingsDialog = false
            },
            onClearAllConversations = {
                showSettingsDialog = false
                onClearAllConversations()
            },
            onDismiss = { showSettingsDialog = false },
        )
    }
}

@Composable
private fun ChatMessageBubble(
    msg: AiChatMessage,
    isLastAssistant: Boolean,
    isSpeaking: Boolean,
    isRtl: Boolean,
    onCopy: (String) -> Unit,
    onEditUser: () -> Unit,
    onRegenerate: () -> Unit,
    onApplyCode: (String) -> Unit,
    onApplyAndPreview: (String) -> Unit,
    onApplyPatches: (List<AiFilePatch>) -> Unit,
    onToggleReadAloud: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val strings = LocalStrings.current
    val thumbBitmap = remember(msg.attachedImagePreviewBase64) {
        AiIconRenderer.decodeBase64Bitmap(msg.attachedImagePreviewBase64)?.asImageBitmap()
    }
    val segments = remember(msg.text) { splitMarkdownBlocks(msg.text) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f) else ext.cardBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (msg.isUser) (if (isRtl) "أنت" else "You") else "Gemini ✨",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (msg.isUser) ext.accent else ext.success,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!msg.isUser) {
                        IconButton(onClick = onToggleReadAloud, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                contentDescription = if (isRtl) "قراءة صوتية" else "Read Aloud",
                                tint = if (isSpeaking) MaterialTheme.colorScheme.error else ext.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (msg.isUser && msg.id > 0L) {
                        IconButton(onClick = onEditUser, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Edit, if (isRtl) "تعديل" else "Edit", tint = ext.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (isLastAssistant) {
                        IconButton(onClick = onRegenerate, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, if (isRtl) "إعادة توليد" else "Regenerate", tint = ext.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    IconButton(onClick = { onCopy(msg.text) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ContentCopy, "Copy", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                }
            }

            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap,
                    contentDescription = if (isRtl) "صورة مرفقة" else "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(110.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, ext.cardBorder, RoundedCornerShape(10.dp)),
                )
            }
            if (!msg.attachedFileName.isNullOrBlank()) {
                Surface(
                    color = ext.accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "📎 ${msg.attachedFileName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            segments.forEach { seg ->
                when (seg) {
                    is MarkdownSegment.TextBlock -> {
                        seg.markdown.lines().forEach { rawLine ->
                            val trimmed = rawLine.trimStart()
                            when {
                                trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                                    Text(
                                        text = formatInlineMarkdown(trimmed.trimStart('#', ' ')),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.accent,
                                    )
                                }
                                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                                    Text(
                                        text = formatInlineMarkdown("• ${trimmed.drop(2)}"),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                else -> {
                                    Text(
                                        text = formatInlineMarkdown(rawLine),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }

                    is MarkdownSegment.CodeBlock -> {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Surface(
                                color = Color(0xFF0A091B),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = seg.language.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.accent,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(onClick = { onCopy(seg.code) }) {
                                                Text(if (isRtl) "نسخ" else "Copy", fontSize = 11.sp)
                                            }
                                            if (seg.language.equals("html", true) || seg.code.contains("<html", true)) {
                                                TextButton(onClick = { onApplyCode(seg.code) }) {
                                                    Text(if (isRtl) "تطبيق" else "Apply", fontSize = 11.sp, color = ext.success)
                                                }
                                            }
                                        }
                                    }
                                    Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                        Text(
                                            text = seg.code,
                                            style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, color = Color(0xFFE5E9FF)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (msg.filePatches.isNotEmpty()) {
                Surface(
                    color = ext.success.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isRtl) {
                                "ملفات جاهزة للتطبيق (${msg.filePatches.size}): " + msg.filePatches.joinToString(", ") { it.path }
                            } else {
                                "File updates (${msg.filePatches.size}): " + msg.filePatches.joinToString(", ") { it.path }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.success,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!msg.isApplied) {
                                OutlinedGlowButton(
                                    text = if (isRtl) "تطبيق ${msg.filePatches.size} ملف ✓" else "Apply ${msg.filePatches.size} File(s) ✓",
                                    icon = Icons.Rounded.Check,
                                    onClick = { onApplyPatches(msg.filePatches) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Text(
                                    text = if (isRtl) "تم التطبيق ✓" else "Applied ✓",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.success,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            msg.proposedCode?.let { htmlCode ->
                                OutlinedGlowButton(
                                    text = if (isRtl) "معاينة ▶" else "Preview ▶",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = { onApplyAndPreview(htmlCode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else if (msg.proposedCode != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onApplyAndPreview(msg.proposedCode) }) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp), tint = ext.success)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRtl) "معاينة ▶" else "Preview ▶", color = ext.success)
                    }
                    if (!msg.isApplied) {
                        TextButton(onClick = { onApplyCode(msg.proposedCode) }) {
                            Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp), tint = ext.accent)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.aiApplyDiff, color = ext.accent)
                        }
                    } else {
                        Text(
                            text = if (isRtl) "مطبّق ✓" else "Applied ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.success,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantSettingsDialog(
    settings: AiAssistantSettings,
    isRtl: Boolean,
    onSave: (AiAssistantSettings) -> Unit,
    onClearAllConversations: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    var model by remember(settings) { mutableStateOf(settings.model) }
    var temperature by remember(settings) { mutableFloatStateOf(settings.temperature) }
    var length by remember(settings) { mutableStateOf(settings.responseLength) }
    var replyLang by remember(settings) { mutableStateOf(settings.replyLanguage) }

    val models = listOf("gemini-3.7-flash", "gemini-2.5-flash", "gemini-2.5-pro")
    val langOptions = listOf(
        "auto" to (if (isRtl) "تلقائي" else "Auto"),
        "ar" to "العربية",
        "en" to "English",
    )

    Dialog(onDismissRequest = onDismiss) {
        GlowingFrameCard(modifier = Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (isRtl) "إعدادات مساعد الذكاء الاصطناعي" else "AI Assistant Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                Text(if (isRtl) "الموديل:" else "Model:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    models.forEach { m ->
                        FilterChip(selected = model == m, onClick = { model = m }, label = { Text(m) })
                    }
                }

                Text(
                    text = if (isRtl) "درجة الإبداع (Temperature): ${"%.1f".format(temperature)}" else "Creativity: ${"%.1f".format(temperature)}",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0f..1.2f,
                )

                Text(if (isRtl) "طول الإجابة:" else "Response Length:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiResponseLength.entries.forEach { len ->
                        FilterChip(
                            selected = length == len,
                            onClick = { length = len },
                            label = { Text(if (isRtl) len.labelAr else len.labelEn) },
                        )
                    }
                }

                Text(if (isRtl) "لغة الرد:" else "Reply Language:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    langOptions.forEach { (code, label) ->
                        FilterChip(
                            selected = replyLang == code,
                            onClick = { replyLang = code },
                            label = { Text(label) },
                        )
                    }
                }

                TextButton(onClick = onClearAllConversations) {
                    Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRtl) "مسح جميع المحادثات المحفوظة" else "Clear All Saved Chats", color = MaterialTheme.colorScheme.error)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                AiAssistantSettings(
                                    model = model,
                                    temperature = temperature,
                                    responseLength = length,
                                    replyLanguage = replyLang,
                                ),
                            )
                        },
                    ) { Text(strings.save, color = ext.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
