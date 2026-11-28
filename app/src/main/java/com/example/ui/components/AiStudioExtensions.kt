package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiIconRenderer
import com.example.ai.AiQuickAction
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatMode
import com.example.data.model.AiCodeReviewResult
import com.example.data.model.AiIconStyle
import com.example.data.model.AiIdentitySuggestion
import com.example.data.model.AiTaskState
import com.example.data.model.AppExportConfig
import com.example.data.model.PendingVisionAttachment
import com.example.data.model.SubdomainCheckResult
import com.example.domain.HtmlToolkit
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun AiChatAndVisionSection(
    chatHistory: List<AiChatMessage>,
    aiTaskState: AiTaskState,
    pendingAttachment: PendingVisionAttachment?,
    isOffline: Boolean,
    isRtl: Boolean,
    onPickVisionImage: () -> Unit,
    onClearVisionImage: () -> Unit,
    onSendChat: (String, AiChatMode) -> Unit,
    onClearChat: () -> Unit,
    onApplyProposedCode: (String) -> Unit,
    onApplyAndPreview: (String) -> Unit,
    onCopiedFeedback: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current
    var chatMode by remember { mutableStateOf(AiChatMode.AUTO_SMART) }
    var chatInput by remember { mutableStateOf("") }
    val isBusy = aiTaskState is AiTaskState.Loading || aiTaskState is AiTaskState.Streaming

    val quickPrompts = remember(isRtl) {
        if (isRtl) {
            listOf(
                "افحص الكود وأصلح الأخطاء",
                "حوّل التصميم بالصورة إلى HTML5",
                "اقترح ميزات تزيد جودة التطبيق",
                "كيف أنشر الموقع مجاناً على الإنترنت؟",
            )
        } else {
            listOf(
                "Inspect my HTML and fix issues",
                "Convert attached UI image to HTML5",
                "Suggest high-impact app features",
                "How do I publish for free?",
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Chat Mode Selector
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = chatMode == AiChatMode.AUTO_SMART,
                onClick = { chatMode = AiChatMode.AUTO_SMART },
                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (isRtl) "مساعد شامل" else "Smart Studio") },
                modifier = Modifier.testTag("ai_chat_mode_smart"),
            )
            FilterChip(
                selected = chatMode == AiChatMode.FREE_GEMINI,
                onClick = { chatMode = AiChatMode.FREE_GEMINI },
                leadingIcon = { Icon(Icons.Rounded.Chat, null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (isRtl) "اسأل Gemini أي شيء" else "Ask Gemini Anything") },
                modifier = Modifier.testTag("ai_chat_mode_free"),
            )
            FilterChip(
                selected = chatMode == AiChatMode.VISION_FIX,
                onClick = { chatMode = AiChatMode.VISION_FIX },
                leadingIcon = { Icon(Icons.Rounded.ImageSearch, null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (isRtl) "حل مشكلة بالصورة" else "Screenshot Bug Fix") },
                modifier = Modifier.testTag("ai_chat_mode_vision"),
            )
        }

        // Screenshot / Vision Helper Banner
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.ImageSearch, null, tint = ext.accent, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "دردشة Gemini المتكاملة + تحليل صور الأخطاء" else "Full Gemini Chat + Screenshot Debugging",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isRtl) {
                            "اسأل Gemini في أي مجال، أو التقط صورة لمشكلة في موقعك أو كود HTML وأرفقها ليحلّها لك فوراً."
                        } else {
                            "Ask Gemini anything or attach a screenshot of any website/HTML layout bug to get an instant fix."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Quick Starter Question Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            quickPrompts.forEach { preset ->
                FilterChip(
                    selected = false,
                    onClick = { chatInput = preset },
                    label = { Text(preset, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        if (chatHistory.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isRtl) "سجل المحادثة (${chatHistory.size})" else "Chat History (${chatHistory.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onClearChat,
                    modifier = Modifier.testTag("ai_clear_chat_button"),
                ) {
                    Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRtl) "مسح الدردشة" else "Clear Chat", color = MaterialTheme.colorScheme.error)
                }
            }

            chatHistory.takeLast(14).forEach { msg ->
                val thumbBitmap = remember(msg.attachedImagePreviewBase64) {
                    AiIconRenderer.decodeBase64Bitmap(msg.attachedImagePreviewBase64)?.asImageBitmap()
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else ext.cardBorder,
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
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(msg.text))
                                    onCopiedFeedback()
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, "Copy", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        if (thumbBitmap != null) {
                            Image(
                                bitmap = thumbBitmap,
                                contentDescription = if (isRtl) "صورة مرفقة" else "Attached image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, ext.cardBorder, RoundedCornerShape(10.dp)),
                            )
                        } else if (msg.hasImageAttachment) {
                            Text(
                                text = if (isRtl) "📎 [صورة مرفقة]" else "📎 [Image Attached]",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                            )
                        }

                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodySmall,
                        )

                        if (msg.proposedCode != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onApplyAndPreview(msg.proposedCode) }) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp), tint = ext.success)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isRtl) "معاينة ▶" else "Preview ▶", color = ext.success)
                                }
                                if (!msg.isApplied) {
                                    TextButton(onClick = { onApplyProposedCode(msg.proposedCode) }) {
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
        }

        // Pending Vision Attachment Preview
        if (pendingAttachment != null) {
            val previewBmp = remember(pendingAttachment.base64) {
                AiIconRenderer.decodeBase64Bitmap(pendingAttachment.base64)?.asImageBitmap()
            }
            Surface(
                color = ext.accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("ai_vision_attachment_card"),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp,
                            contentDescription = if (isRtl) "معاينة الصورة المرفقة" else "Attached preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRtl) "صورة مشكلة/واجهة مرفقة ✓" else "Screenshot attached ✓",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.accent,
                        )
                        Text(
                            text = if (isRtl) "سيقوم Gemini بفحصها وحل المشكلة أو كتابة الكود" else "Gemini will inspect it with your message",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onClearVisionImage,
                        modifier = Modifier.size(48.dp).testTag("ai_clear_vision_attachment_btn"),
                    ) {
                        Icon(Icons.Rounded.Close, strings.close, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Input Composer with Photo Picker Button + Send
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(
                onClick = onPickVisionImage,
                enabled = !isBusy,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ext.accent.copy(alpha = 0.14f))
                    .testTag("ai_attach_vision_image_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = if (isRtl) "إرفاق صورة مشكلة" else "Attach Screenshot",
                    tint = ext.accent,
                )
            }

            OutlinedTextField(
                value = chatInput,
                onValueChange = { chatInput = it },
                label = {
                    Text(
                        when (chatMode) {
                            AiChatMode.FREE_GEMINI -> if (isRtl) "اسأل Gemini أي سؤال..." else "Ask Gemini anything..."
                            AiChatMode.VISION_FIX -> if (isRtl) "صف المشكلة الظاهرة بالصورة..." else "Describe the bug in screenshot..."
                            AiChatMode.AUTO_SMART -> if (isRtl) "اطلب أي تعديل أو سؤال من Gemini..." else "Ask Gemini or request a feature..."
                        },
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("ai_chat_input"),
            )

            IconButton(
                onClick = {
                    if (!isBusy && (chatInput.isNotBlank() || pendingAttachment != null)) {
                        onSendChat(chatInput, chatMode)
                        chatInput = ""
                    }
                },
                enabled = !isBusy && (chatInput.isNotBlank() || pendingAttachment != null),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ext.accent.copy(alpha = 0.18f))
                    .testTag("ai_chat_send_btn"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = ext.accent)
            }
        }
    }
}

private data class SmartFeatureEntry(
    val action: AiQuickAction,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val icon: ImageVector,
)

@Composable
fun AiSmartFeaturesSection(
    isOffline: Boolean,
    isRtl: Boolean,
    isBusy: Boolean,
    onQuickAction: (AiQuickAction) -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val items = remember {
        listOf(
            SmartFeatureEntry(AiQuickAction.FIX_BUGS, "إصلاح الأخطاء", "Fix Bugs", "فحص وإصلاح HTML/CSS/JS", "Detect & fix code errors", Icons.Rounded.AutoFixHigh),
            SmartFeatureEntry(AiQuickAction.MAKE_RESPONSIVE, "تحسين التجاوب", "Responsive", "توافق مع الجوال والتابلت", "Mobile & tablet layout", Icons.Rounded.Devices),
            SmartFeatureEntry(AiQuickAction.CONVERT_RTL_ARABIC, "تعريب RTL كامل", "Arabic RTL", "تحويل الصفحة للعربية", "Full Arabic RTL layout", Icons.Rounded.Translate),
            SmartFeatureEntry(AiQuickAction.ADD_DARK_MODE, "الوضع الداكن/الفاتح", "Dark/Light Mode", "زر تبديل مع حفظ التفضيل", "Theme toggle + persistence", Icons.Rounded.DarkMode),
            SmartFeatureEntry(AiQuickAction.ADD_BOTTOM_NAV, "شريط تنقل سفلي للتطبيق", "Bottom App Nav", "تبويبات تنقل مثل التطبيقات", "Native-like bottom bar tabs", Icons.Rounded.ViewCarousel),
            SmartFeatureEntry(AiQuickAction.ADD_OFFLINE_STORAGE, "حفظ بيانات بدون نت", "Offline Storage", "تخزين تلقائي في المتصفح", "Save state in localStorage", Icons.Rounded.Save),
            SmartFeatureEntry(AiQuickAction.ADD_SEARCH_FILTER, "بحث وفلاتر فورية", "Search & Filters", "بحث وتصنيف البطاقات", "Instant live search & tags", Icons.Rounded.FindInPage),
            SmartFeatureEntry(AiQuickAction.ADD_SPLASH_ANIMATIONS, "شاشة ترحيب وحركات", "Splash & Motion", "أنيميشن دخول سلس وحديث", "Intro splash + micro-motion", Icons.Rounded.Animation),
            SmartFeatureEntry(AiQuickAction.ADD_WHATSAPP_CONTACT, "زر واتساب ونموذج تواصل", "WhatsApp & Form", "تواصل وطلب مباشر لواتساب", "Floating WA + order form", Icons.Rounded.Chat),
            SmartFeatureEntry(AiQuickAction.CONVERT_MULTIPAGE, "تحويل لتطبيق متعدد التبويبات", "Multi-View App", "تقسيم لشاشات وأقسام", "Home/Catalog/Details views", Icons.Rounded.Web),
            SmartFeatureEntry(AiQuickAction.OPTIMIZE_SEO_SPEED, "تحسين SEO والسرعة", "SEO & Speed", "وسوم ميتا ومحركات البحث", "Meta tags, OG & speed", Icons.Rounded.Speed),
            SmartFeatureEntry(AiQuickAction.TRANSLATE_EN_AR, "ترجمة المحتوى", "Translate Copy", "ترجمة ذكية مع حفظ التصميم", "Translate text cleanly", Icons.Rounded.Language),
            SmartFeatureEntry(AiQuickAction.EXPLAIN_CODE, "شرح الكود", "Explain Code", "ملخص المكونات ونصائح", "Code explanation & tips", Icons.Rounded.AutoAwesome),
            SmartFeatureEntry(AiQuickAction.SUGGEST_BRAND, "اقتراح علامة وألوان", "Brand & Colors", "أسماء وشعار وألوان HEX", "Names, tagline & colors", Icons.Rounded.Palette),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isRtl) "أدوات تطوير تطبيقك وموقعك بنقرة واحدة (14 ميزة ذكية)" else "One-Tap AI App & Site Upgrades (14 Smart Tools)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = ext.accent,
        )
        items.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { entry ->
                    Surface(
                        onClick = { if (!isBusy) onQuickAction(entry.action) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(entry.icon, null, tint = ext.accent, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isRtl) entry.titleAr else entry.titleEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isRtl) entry.descAr else entry.descEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AiIdentityIconDomainSection(
    projectName: String,
    appConfig: AppExportConfig,
    currentCode: String,
    identitySuggestion: AiIdentitySuggestion?,
    isGeneratingIdentity: Boolean,
    isGeneratingIcon: Boolean,
    aiGeneratedIconBase64: String?,
    aiIconOptions: List<String> = emptyList(),
    selectedAiIconIndex: Int = 0,
    canUndoWebsiteCustomize: Boolean = false,
    subdomainChecks: Map<String, SubdomainCheckResult> = emptyMap(),
    isCheckingSubdomains: Boolean = false,
    isOffline: Boolean,
    isRtl: Boolean,
    onAutoDetectIdentity: () -> Unit,
    onSuggestIdentityWithAi: (hint: String) -> Unit,
    onPinIdentityItem: (index: Int) -> Unit = {},
    onAutoPickEverything: () -> Unit = {},
    onGenerateSuffixPackage: () -> Unit = {},
    onApplyIdentity: (name: String, packageName: String, domain: String, colorHex: String, updateHtml: Boolean) -> Unit,
    onGenerateAiIcon: (stylePrompt: String) -> Unit,
    onGenerateFourIcons: (style: AiIconStyle, primaryColorHex: String?, stylePrompt: String) -> Unit = { _, _, p -> onGenerateAiIcon(p) },
    onSelectAiIconOption: (index: Int) -> Unit = {},
    onApplyAiIcon: () -> Unit,
    onExportFullIconPack: () -> Unit = {},
    onApplyFullWebsiteProps: (
        siteName: String,
        slug: String,
        title: String,
        description: String,
        shareImageUrl: String,
        lang: String,
        dir: String,
        faviconUrl: String,
        domain: String,
        themeColorHex: String,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onUndoWebsiteCustomize: () -> Unit = {},
    onCheckSubdomains: (List<String>) -> Unit = {},
    onCustomizeWebsiteWithAi: (siteName: String, domain: String, colorHex: String, notes: String) -> Unit,
    onCopiedFeedback: () -> Unit = {},
) {
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current
    val autoMeta = remember(currentCode, projectName) {
        HtmlToolkit.extractSiteMetadata(currentCode, projectName)
    }

    var hintInput by remember { mutableStateOf("") }
    var editableName by remember(projectName, appConfig.appName) {
        mutableStateOf(appConfig.appName.ifBlank { projectName })
    }
    var editablePkg by remember(appConfig.packageName) {
        mutableStateOf(appConfig.packageName)
    }
    var editableSlug by remember(appConfig.siteSlug, projectName) {
        mutableStateOf(appConfig.siteSlug.ifBlank { HtmlToolkit.slugify(projectName) })
    }
    var editableSiteTitle by remember(projectName, autoMeta.detectedName) {
        mutableStateOf(appConfig.appName.ifBlank { autoMeta.detectedName })
    }
    var editableDesc by remember(appConfig.seoDescription) {
        mutableStateOf(appConfig.seoDescription)
    }
    var editableShareImg by remember(appConfig.shareImageUrl) {
        mutableStateOf(appConfig.shareImageUrl)
    }
    var editableLang by remember(appConfig.siteLang) {
        mutableStateOf(appConfig.siteLang.ifBlank { if (isRtl) "ar" else "en" })
    }
    var editableDir by remember(appConfig.siteDir) {
        mutableStateOf(appConfig.siteDir.ifBlank { if (isRtl) "rtl" else "ltr" })
    }
    var editableFavicon by remember(appConfig.faviconUrl) {
        mutableStateOf(appConfig.faviconUrl)
    }
    var editableDomain by remember(appConfig.customDomain, autoMeta.suggestedDomainSlug) {
        mutableStateOf(appConfig.customDomain.ifBlank { autoMeta.freeDomains.firstOrNull().orEmpty() })
    }
    var editableColor by remember(appConfig.themeColorHex) {
        mutableStateOf(appConfig.themeColorHex)
    }

    var selectedIconStyle by remember { mutableStateOf(AiIconStyle.GRADIENT) }
    var selectedIconColorHex by remember { mutableStateOf("AUTO") }
    var iconStylePrompt by remember { mutableStateOf("") }
    var showAdaptiveSafeZone by remember { mutableStateOf(false) }
    var siteCustomNotes by remember { mutableStateOf("") }

    val pkgError = remember(editablePkg, isRtl) {
        HtmlToolkit.validatePackageName(editablePkg, isRtl)
    }
    val colorPresets = listOf("#5B3DF5", "#00C6FF", "#34E0A1", "#FF5C7C", "#F59E0B", "#0C0A20")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 0. One-Tap ✨ اختر لي كل شيء
        GradientButton(
            text = if (isRtl) "✨ اختر لي كل شيء (اسم + وصف + Package + أيقونة + ألوان)" else "✨ Auto-Pick Everything (Name, Package, Icon, Colors)",
            icon = Icons.Rounded.AutoAwesome,
            brush = MintCtaBrush,
            contentColor = Color(0xFF0C0A20),
            enabled = !isGeneratingIdentity && !isGeneratingIcon,
            onClick = onAutoPickEverything,
            modifier = Modifier.fillMaxWidth(),
            testTag = "ai_pick_everything_btn",
        )

        // 1. Auto-Detection & 8 Bilingual AI Names + Package Validator
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Radar, null, tint = ext.success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "التعرّف التلقائي واقتراح 8 أسماء والباكج" else "Auto-Detect & 8 Bilingual AI Names",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.success,
                    )
                }

                Text(
                    text = buildString {
                        append(if (isRtl) "الاسم المكتشف: ${autoMeta.detectedName}" else "Detected Name: ${autoMeta.detectedName}")
                        append("\n")
                        append(if (isRtl) "اللون: ${autoMeta.themeColorHex}" else "Color: ${autoMeta.themeColorHex}")
                        if (autoMeta.iconHref.isNotBlank()) append(" | Icon: ${autoMeta.iconHref.take(28)}")
                        if (!autoMeta.existingPackageName.isNullOrBlank()) {
                            append("\n")
                            append(if (isRtl) "باكج موجود بالكود: ${autoMeta.existingPackageName}" else "Existing Package: ${autoMeta.existingPackageName}")
                        }
                    },
                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedGlowButton(
                    text = if (isRtl) "تعرّف تلقائي وتعبئة كل الحقول من الكود" else "Auto-Detect & Fill All Metadata from Code",
                    icon = Icons.Rounded.Radar,
                    onClick = {
                        onAutoDetectIdentity()
                        editableName = autoMeta.detectedName
                        editableSiteTitle = autoMeta.detectedName
                        editableDesc = autoMeta.description
                        editablePkg = autoMeta.existingPackageName ?: autoMeta.suggestedPackageName
                        editableSlug = autoMeta.suggestedDomainSlug
                        if (autoMeta.lang.isNotBlank()) editableLang = autoMeta.lang
                        if (autoMeta.dir.isNotBlank()) editableDir = autoMeta.dir
                        if (autoMeta.iconHref.isNotBlank()) editableFavicon = autoMeta.iconHref
                        if (editableDomain.isBlank()) editableDomain = autoMeta.freeDomains.firstOrNull().orEmpty()
                        editableColor = autoMeta.themeColorHex
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "ai_auto_detect_identity_btn",
                )

                OutlinedTextField(
                    value = hintInput,
                    onValueChange = { hintInput = it },
                    label = { Text(if (isRtl) "مجال التطبيق/الموقع (اختياري)" else "Topic hint for AI naming (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                GradientButton(
                    text = if (isGeneratingIdentity) {
                        if (isRtl) "جاري توليد 8 أسماء ثنائية اللغة..." else "Generating 8 Bilingual Names..."
                    } else {
                        if (identitySuggestion != null) (if (isRtl) "✨ إعادة التوليد (مع حفظ المثبّتة)" else "✨ Regenerate (Keep Pinned)")
                        else (if (isRtl) "✨ اقترح 8 أسماء + Package + دومين" else "✨ Suggest 8 Names & Identity")
                    },
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !isOffline && !isGeneratingIdentity,
                    onClick = { onSuggestIdentityWithAi(hintInput) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "ai_suggest_identity_btn",
                )

                if (identitySuggestion != null && identitySuggestion.items.isNotEmpty()) {
                    Text(
                        text = if (isRtl) "الأسماء المقترحة (ثبّت أو طبّق مباشرة):" else "8 Suggested Bilingual Names (Pin or Apply):",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.accent,
                        fontWeight = FontWeight.Bold,
                    )
                    identitySuggestion.items.forEachIndexed { idx, item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (item.isPinned) ext.warning else if (editableName == item.name) ext.accent else ext.cardBorder,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    if (item.tagline.isNotBlank()) {
                                        Text(item.tagline, style = MaterialTheme.typography.labelSmall, color = ext.accent)
                                    }
                                    if (item.oneLineDesc.isNotBlank()) {
                                        Text(
                                            text = item.oneLineDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onPinIdentityItem(idx) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (item.isPinned) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        editableName = item.name
                                        editableSiteTitle = item.name
                                        if (item.oneLineDesc.isNotBlank()) editableDesc = item.oneLineDesc
                                        editableSlug = HtmlToolkit.slugify(item.name)
                                        editablePkg = HtmlToolkit.generateAutoPackageName(item.name)
                                        editableColor = identitySuggestion.themeColorHex
                                        onApplyIdentity(
                                            item.name,
                                            editablePkg,
                                            editableDomain,
                                            identitySuggestion.themeColorHex,
                                            true,
                                        )
                                    },
                                ) {
                                    Text(if (isRtl) "تطبيق" else "Apply", color = ext.success, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Package Name Editor + Live Validator + Random Suffix + Copy
                OutlinedTextField(
                    value = editablePkg,
                    onValueChange = { v -> editablePkg = v },
                    label = { Text(if (isRtl) "معرّف الحزمة (Package Name)" else "Android Package Name") },
                    isError = pkgError != null,
                    supportingText = pkgError?.let { err -> { Text(err, color = MaterialTheme.colorScheme.error) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_identity_package_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { editablePkg = HtmlToolkit.generateAutoPackageName(editableName, "webforge", false) },
                        label = { Text(if (isRtl) "توليد تلقائي" else "Auto-Generate") },
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val generated = HtmlToolkit.generateAutoPackageName(editableName, "webforge", true)
                            editablePkg = generated
                            onGenerateSuffixPackage()
                        },
                        label = { Text(if (isRtl) "+ لاحقة عشوائية" else "+ Random Suffix") },
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            clipboard.setText(AnnotatedString(editablePkg))
                            onCopiedFeedback()
                        },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(14.dp)) },
                        label = { Text(if (isRtl) "نسخ الباكج" else "Copy Package") },
                    )
                }
            }
        }

        // 2. AI App Icon Generator (6 Styles, 4 PNGs 1024x1024, Adaptive Preview, Works Offline!)
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Brush, null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "توليد 4 أيقونات (1024px) بالذكاء أو أوفلاين" else "4x App Icon Studio (1024px + Adaptive)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.accent,
                    )
                }

                // 6 Icon Styles
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AiIconStyle.entries.forEach { st ->
                        FilterChip(
                            selected = selectedIconStyle == st,
                            onClick = { selectedIconStyle = st },
                            label = { Text(if (isRtl) st.labelAr else st.labelEn) },
                        )
                    }
                }

                // Icon Primary Color or "AUTO"
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = selectedIconColorHex == "AUTO",
                        onClick = { selectedIconColorHex = "AUTO" },
                        label = { Text(if (isRtl) "لون تلقائي" else "Auto Color") },
                    )
                    colorPresets.forEach { hex ->
                        val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ext.glowBorder)
                        val selected = selectedIconColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .border(if (selected) 3.dp else 1.dp, if (selected) ext.accent else ext.cardBorder, CircleShape)
                                .clickable { selectedIconColorHex = hex },
                        )
                    }
                }

                OutlinedTextField(
                    value = iconStylePrompt,
                    onValueChange = { iconStylePrompt = it },
                    label = { Text(if (isRtl) "وصف الأيقونة (اختياري)" else "Icon description (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                GradientButton(
                    text = if (isGeneratingIcon) {
                        if (isRtl) "جاري توليد 4 أيقونات 1024px..." else "Generating 4x 1024px Icons..."
                    } else if (isOffline) {
                        if (isRtl) "توليد 4 أيقونات محلية أوفلاين ✨" else "Generate 4 Offline Icons ✨"
                    } else {
                        if (isRtl) "توليد 4 خيارات أيقونة PNG ✨" else "Generate 4 PNG Icon Options ✨"
                    },
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !isGeneratingIcon,
                    onClick = {
                        onGenerateFourIcons(
                            selectedIconStyle,
                            selectedIconColorHex.takeIf { it != "AUTO" },
                            iconStylePrompt,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "ai_generate_icon_btn",
                )

                if (isGeneratingIcon) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ext.accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRtl) "جاري رسم الأيقونات وقصّها بحجم 1024..." else "Rendering 1024px square icons...")
                    }
                }

                // 4 PNG Thumbnail Grid
                if (aiIconOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        aiIconOptions.forEachIndexed { idx, b64 ->
                            val isSelected = idx == selectedAiIconIndex
                            val shape = if (showAdaptiveSafeZone) CircleShape else RoundedCornerShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .border(
                                        if (isSelected) 3.dp else 1.dp,
                                        if (isSelected) ext.success else ext.cardBorder,
                                        shape,
                                    )
                                    .clickable { onSelectAiIconOption(idx) },
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIconPreview(
                                    customIconBase64 = b64,
                                    modifier = Modifier
                                        .size(if (showAdaptiveSafeZone) 56.dp else 68.dp)
                                        .padding(if (showAdaptiveSafeZone) 6.dp else 0.dp)
                                        .clip(shape),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = showAdaptiveSafeZone,
                            onClick = { showAdaptiveSafeZone = !showAdaptiveSafeZone },
                            label = { Text(if (isRtl) "معاينة Adaptive Safe-Zone" else "Adaptive Safe-Zone") },
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (aiGeneratedIconBase64 != null) {
                        OutlinedGlowButton(
                            text = if (isRtl) "اعتماد المحدّدة ✓" else "Apply Selected ✓",
                            icon = Icons.Rounded.Check,
                            onClick = onApplyAiIcon,
                            modifier = Modifier.weight(1f),
                            testTag = "ai_apply_icon_btn",
                        )
                    }
                    OutlinedGlowButton(
                        text = if (isRtl) "تصدير كل الأحجام ZIP" else "Export All Sizes ZIP",
                        icon = Icons.Rounded.Download,
                        onClick = onExportFullIconPack,
                        modifier = Modifier.weight(1f),
                        testTag = "ai_export_icon_pack_btn",
                    )
                }
            }
        }

        // 3. Website Properties, 10 Free Subdomains + API Check & AI Customization + Undo
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Public, null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "تعديل الموقع والدومين (10 اقتراحات + فحص التوفر)" else "Website Identity, SEO & 10 Free Subdomains",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.accent,
                    )
                }

                OutlinedTextField(
                    value = editableName,
                    onValueChange = { editableName = it },
                    label = { Text(if (isRtl) "اسم التطبيق / الموقع" else "App / Website Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_identity_name_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editableSlug,
                        onValueChange = { editableSlug = it },
                        label = { Text(if (isRtl) "الرابط المختصر (Slug)" else "URL Slug") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = editableLang,
                        onValueChange = { editableLang = it },
                        label = { Text("lang") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.55f),
                    )
                    OutlinedTextField(
                        value = editableDir,
                        onValueChange = { editableDir = it },
                        label = { Text("dir") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.55f),
                    )
                }

                OutlinedTextField(
                    value = editableSiteTitle,
                    onValueChange = { editableSiteTitle = it },
                    label = { Text(if (isRtl) "عنوان الصفحة (<title>)" else "Page <title>") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editableDesc,
                    onValueChange = { editableDesc = it },
                    label = { Text(if (isRtl) "وصف الموقع (Meta Description)" else "Meta Description") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editableShareImg,
                        onValueChange = { editableShareImg = it },
                        label = { Text(if (isRtl) "صورة المشاركة (og:image)" else "Share Image URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = editableFavicon,
                        onValueChange = { editableFavicon = it },
                        label = { Text("Favicon URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = editableDomain,
                    onValueChange = { editableDomain = it },
                    label = { Text(if (isRtl) "الدومين المختار أو المخصّص" else "Selected Subdomain / Custom Domain") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_identity_domain_input"),
                )

                val freeTen = remember(editableSlug, identitySuggestion) {
                    identitySuggestion?.freeDomains?.takeIf { it.size >= 10 }
                        ?: HtmlToolkit.buildTenFreeDomains(editableSlug)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isRtl) "10 دومينات مجانية مقترحة:" else "10 Free Subdomain Ideas:",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.accent,
                    )
                    TextButton(
                        enabled = !isOffline && !isCheckingSubdomains,
                        onClick = { onCheckSubdomains(freeTen) },
                    ) {
                        if (isCheckingSubdomains) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(if (isRtl) "فحص التوفر 🔍" else "Check Availability 🔍", color = ext.success)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    freeTen.forEach { dom ->
                        val chk = subdomainChecks[dom]
                        val statusTag = when (chk?.isAvailable) {
                            true -> " ✓"
                            false -> " ✗"
                            null -> ""
                        }
                        FilterChip(
                            selected = editableDomain == dom,
                            onClick = { editableDomain = dom },
                            label = { Text("$dom$statusTag") },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    colorPresets.forEach { hex ->
                        val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ext.glowBorder)
                        val selected = editableColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .border(if (selected) 3.dp else 1.dp, if (selected) ext.accent else ext.cardBorder, CircleShape)
                                .clickable { editableColor = hex },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedGlowButton(
                        text = if (isRtl) "حفظ خصائص الموقع ✓" else "Save Website Settings ✓",
                        icon = Icons.Rounded.Check,
                        onClick = {
                            onApplyFullWebsiteProps(
                                editableName,
                                editableSlug,
                                editableSiteTitle,
                                editableDesc,
                                editableShareImg,
                                editableLang,
                                editableDir,
                                editableFavicon,
                                editableDomain,
                                editableColor,
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "ai_save_identity_now_btn",
                    )
                    if (canUndoWebsiteCustomize) {
                        OutlinedGlowButton(
                            text = if (isRtl) "تراجع" else "Undo",
                            icon = Icons.Rounded.Undo,
                            onClick = onUndoWebsiteCustomize,
                            modifier = Modifier.weight(0.55f),
                            testTag = "ai_undo_website_btn",
                        )
                    }
                }

                OutlinedTextField(
                    value = siteCustomNotes,
                    onValueChange = { siteCustomNotes = it },
                    label = { Text(if (isRtl) "عدّل الصفحة حسب طلبي (تعليمات التخصيص بالذكاء)" else "Customize page per my request...") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                GradientButton(
                    text = if (isRtl) "✨ عدّل الصفحة حسب طلبي (مع عرض Diff)" else "✨ Customize Page with AI (Preview Diff)",
                    icon = Icons.Rounded.AutoAwesome,
                    brush = MintCtaBrush,
                    contentColor = Color(0xFF0C0A20),
                    enabled = !isOffline,
                    onClick = {
                        onCustomizeWebsiteWithAi(editableName, editableDomain, editableColor, siteCustomNotes)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "ai_customize_full_site_btn",
                )
            }
        }
    }
}

@Composable
fun AiProToolsSection(
    appName: String,
    aiCodeReviewResult: AiCodeReviewResult?,
    isRunningAiReview: Boolean,
    generatedMarketingCopy: String?,
    generatedLegalHtml: String?,
    isOffline: Boolean,
    isRtl: Boolean,
    onRunDeepReview: (includeAutoFix: Boolean) -> Unit,
    onApplyFixedHtml: (String) -> Unit,
    onGeneratePage: (description: String) -> Unit,
    onPickScreenshotToHtml: () -> Unit,
    onGenerateMarketingCopy: (notes: String) -> Unit,
    onGenerateMultiLangLegal: (docType: String, langCode: String, email: String, notes: String) -> Unit,
    onAddLegalPageToAssets: (fileName: String, html: String) -> Unit,
    onCopiedFeedback: () -> Unit,
) {
    val ext = LocalWebForgeColors.current
    val clipboard = LocalClipboardManager.current
    var pageDesc by remember { mutableStateOf("") }
    var marketingNotes by remember { mutableStateOf("") }
    var legalType by remember { mutableStateOf("privacy") }
    var legalLang by remember { mutableStateOf("ar") }
    var legalEmail by remember { mutableStateOf("") }
    var legalNotes by remember { mutableStateOf("") }

    val legalLangs = listOf(
        "ar" to "العربية",
        "en" to "English",
        "fr" to "Français",
        "es" to "Español",
        "tr" to "Türkçe",
        "de" to "Deutsch",
        "id" to "Indonesia",
        "ur" to "اردو",
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Deep Security, Performance, SEO & Accessibility Review
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "فحص عميق (أمان، سرعة، SEO، وصول)" else "AI Deep Audit (Security, Speed, SEO, A11y)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.accent,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = if (isRunningAiReview) (if (isRtl) "جاري الفحص..." else "Auditing...")
                        else (if (isRtl) "تشغيل الفحص 🔍" else "Run Audit 🔍"),
                        icon = Icons.Rounded.Security,
                        enabled = !isOffline && !isRunningAiReview,
                        onClick = { onRunDeepReview(false) },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "فحص + إصلاح تلقائي ✨" else "Audit + Auto-Fix ✨",
                        icon = Icons.Rounded.AutoFixHigh,
                        enabled = !isOffline && !isRunningAiReview,
                        onClick = { onRunDeepReview(true) },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (aiCodeReviewResult != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = (if (isRtl) "النتيجة الإجمالية: " else "Overall Score: ") + "${aiCodeReviewResult.score}/100",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.success,
                            )
                            Text("🔒 ${aiCodeReviewResult.securitySummary}", style = MaterialTheme.typography.bodySmall)
                            Text("⚡ ${aiCodeReviewResult.performanceSummary}", style = MaterialTheme.typography.bodySmall)
                            Text("🔍 ${aiCodeReviewResult.seoSummary}", style = MaterialTheme.typography.bodySmall)
                            Text("♿ ${aiCodeReviewResult.accessibilitySummary}", style = MaterialTheme.typography.bodySmall)
                            aiCodeReviewResult.recommendations.forEach { rec ->
                                Text("• $rec", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                            }
                            aiCodeReviewResult.proposedFixedHtml?.let { fixed ->
                                TextButton(onClick = { onApplyFixedHtml(fixed) }) {
                                    Text(if (isRtl) "تطبيق الكود المُصلح ✓" else "Apply Fixed HTML ✓", color = ext.success)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Page Generator + Screenshot-to-HTML
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isRtl) "توليد صفحة من وصف أو تحويل صورة إلى HTML" else "Generate Page or Screenshot-to-HTML",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.accent,
                )
                OutlinedTextField(
                    value = pageDesc,
                    onValueChange = { pageDesc = it },
                    label = { Text(if (isRtl) "صف الصفحة المطلوبة (مثال: صفحة هبوط لتطبيق توصيل)" else "Describe the page to generate...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = if (isOffline) (if (isRtl) "جدولة صفحة أوفلاين ⏱" else "Queue Page Offline ⏱")
                        else (if (isRtl) "توليد صفحة ✨" else "Generate Page ✨"),
                        icon = Icons.Rounded.Web,
                        enabled = pageDesc.isNotBlank(),
                        onClick = { onGeneratePage(pageDesc) },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedGlowButton(
                        text = if (isRtl) "صورة ← HTML 🖼" else "Screenshot ← HTML",
                        icon = Icons.Rounded.AddPhotoAlternate,
                        enabled = !isOffline,
                        onClick = onPickScreenshotToHtml,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 3. Marketing & Ad Launch Copy Generator
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Campaign, null, tint = ext.success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "كاتب الإعلانات ونصوص التسويق بـ AI" else "AI Marketing & Ad Copy Kit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.success,
                    )
                }
                OutlinedTextField(
                    value = marketingNotes,
                    onValueChange = { marketingNotes = it },
                    label = { Text(if (isRtl) "مزايا إضافية للإعلان (اختياري)" else "Key selling points (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                GradientButton(
                    text = if (isRtl) "توليد حملة إعلانية كاملة ✨" else "Generate Launch Ads Copy ✨",
                    icon = Icons.Rounded.Campaign,
                    enabled = !isOffline,
                    onClick = { onGenerateMarketingCopy(marketingNotes) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!generatedMarketingCopy.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(generatedMarketingCopy, style = MaterialTheme.typography.bodySmall)
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(generatedMarketingCopy))
                                    onCopiedFeedback()
                                },
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isRtl) "نسخ الإعلان" else "Copy Ad Kit")
                            }
                        }
                    }
                }
            }
        }

        // 4. Multi-Language Privacy Policy & Terms Generator (Works Offline & Online!)
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Gavel, null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "مولّد سياسة الخصوصية والشروط (8 لغات)" else "Multi-Lang Privacy Policy & Terms (8 Languages)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.accent,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = legalType == "privacy",
                        onClick = { legalType = "privacy" },
                        label = { Text(if (isRtl) "سياسة الخصوصية" else "Privacy Policy") },
                    )
                    FilterChip(
                        selected = legalType == "terms",
                        onClick = { legalType = "terms" },
                        label = { Text(if (isRtl) "شروط الاستخدام" else "Terms of Use") },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    legalLangs.forEach { (code, name) ->
                        FilterChip(
                            selected = legalLang == code,
                            onClick = { legalLang = code },
                            label = { Text(name) },
                        )
                    }
                }
                OutlinedTextField(
                    value = legalEmail,
                    onValueChange = { legalEmail = it },
                    label = { Text(if (isRtl) "بريد التواصل ($appName)" else "Contact Email ($appName)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = legalNotes,
                    onValueChange = { legalNotes = it },
                    label = { Text(if (isRtl) "بنود خاصة لتفصيلها بالذكاء (اختياري)" else "Custom clauses (optional, uses AI)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                GradientButton(
                    text = if (isRtl) "توليد الصفحة القانونية ⚡" else "Generate Legal HTML ⚡",
                    icon = Icons.Rounded.Gavel,
                    onClick = { onGenerateMultiLangLegal(legalType, legalLang, legalEmail, legalNotes) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!generatedLegalHtml.isNullOrBlank()) {
                    val fileName = if (legalType == "terms") "terms-$legalLang.html" else "privacy-$legalLang.html"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedGlowButton(
                            text = if (isRtl) "إضافة $fileName للمشروع ✓" else "Add $fileName to Project ✓",
                            icon = Icons.Rounded.Check,
                            onClick = { onAddLegalPageToAssets(fileName, generatedLegalHtml) },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(generatedLegalHtml))
                                onCopiedFeedback()
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRtl) "نسخ" else "Copy")
                        }
                    }
                }
            }
        }
    }
}

