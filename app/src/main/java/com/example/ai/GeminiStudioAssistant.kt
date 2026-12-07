package com.example.ai

import android.util.Log
import com.example.data.model.AiAssistantSettings
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatMode
import com.example.data.model.AiCodeReviewResult
import com.example.data.model.AiFilePatch
import com.example.data.model.AiIconStyle
import com.example.data.model.AiIdentitySuggestion
import com.example.data.model.AttachedDocumentPayload
import com.example.data.model.IdentityNameItem
import com.example.data.model.PendingVisionAttachment
import com.example.data.model.ProjectAsset
import com.example.domain.AssetAndStoreGenerator
import com.example.domain.HtmlToolkit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiStudioAssistant"

enum class AiQuickAction {
    FIX_BUGS,
    MAKE_RESPONSIVE,
    CONVERT_RTL_ARABIC,
    ADD_DARK_MODE,
    TRANSLATE_EN_AR,
    OPTIMIZE_SEO_SPEED,
    EXPLAIN_CODE,
    SUGGEST_BRAND,
    ADD_BOTTOM_NAV,
    ADD_OFFLINE_STORAGE,
    ADD_SEARCH_FILTER,
    ADD_SPLASH_ANIMATIONS,
    ADD_WHATSAPP_CONTACT,
    CONVERT_MULTIPAGE,
}

data class StoreDescriptionsResult(
    val ar: String,
    val en: String,
    val fr: String,
    val es: String,
)

data class AutoPickEverythingResult(
    val identity: AiIdentitySuggestion,
    val description: String,
    val iconOptions: List<String>,
    val primaryColorHex: String,
)

class GeminiStudioAssistant {

    fun streamGenerateWebsite(
        description: String,
        preferArabic: Boolean,
        isMobileAppMode: Boolean = false,
    ): Flow<String> = flow {
        val langNote = if (preferArabic) {
            "Use natural Arabic with <html lang=\"ar\" dir=\"rtl\"> by default, clean Cairo/system Arabic typography, and RTL layout."
        } else {
            "Use clean English UI copy and <html lang=\"en\" dir=\"ltr\">."
        }
        val modeGuide = if (isMobileAppMode) {
            """
            Build a COMPLETE interactive HTML5 Mobile Application designed to run inside an Android/iOS WebView or PWA:
            - App shell layout with 100dvh, fixed top app bar, smooth bottom navigation bar switching between 3-4 functional views/tabs, and floating action controls.
            - Full offline interactivity in vanilla JavaScript with localStorage persistence (saving items, settings, scores, cart, or tasks cleanly).
            - Touch-friendly >=44px tap targets, smooth CSS transitions, dark/modern glassmorphic card UI, crisp inline SVG icons, and responsive viewport meta (width=device-width, initial-scale=1, viewport-fit=cover).
            - Zero placeholder/dead buttons: every button, form, filter, and modal MUST genuinely work in JS.
            """.trimIndent()
        } else {
            """
            Build a COMPLETE modern responsive Website with embedded <style> and <script>:
            - Responsive mobile-first layout (flexbox/grid), navigation header with mobile menu, hero section, rich feature cards, interactive JS widgets/forms, footer, and SEO meta tags.
            - High-contrast accessible palette, sleek animations, and crisp inline SVG visuals.
            - Zero dead buttons: every interactive control and form must work in JS.
            """.trimIndent()
        }
        val prompt = """
            You are an expert senior frontend & mobile HTML5 engineer inside WebForge Studio.
            $langNote
            $modeGuide
            Return ONLY the complete single-file HTML5 document starting directly with <!DOCTYPE html> (NO markdown ``` fences, NO explanations).
            User Request: $description
        """.trimIndent()

        val acc = StringBuilder()
        try {
            GeminiRest.stream(prompt).collect { chunk ->
                if (chunk.isNotEmpty()) {
                    acc.append(chunk)
                    emit(acc.toString())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini site generation failed", e)
            throw IllegalStateException(e.localizedMessage ?: "فشل إنشاء التطبيق بالذكاء الاصطناعي.", e)
        }
    }

    suspend fun runQuickTransform(
        action: AiQuickAction,
        currentCode: String,
        preferArabic: Boolean,
    ): Pair<String, String?> {
        val expectsCode = action != AiQuickAction.EXPLAIN_CODE && action != AiQuickAction.SUGGEST_BRAND
        val instruction = when (action) {
            AiQuickAction.FIX_BUGS -> "Find and fix all HTML, CSS, and JavaScript bugs in this code. Keep the design intact."
            AiQuickAction.MAKE_RESPONSIVE -> "Make this website 100% responsive for mobile, tablet, and desktop with viewport meta and fluid CSS."
            AiQuickAction.CONVERT_RTL_ARABIC -> "Convert this page to Arabic RTL (<html lang=\"ar\" dir=\"rtl\">), translating UI text cleanly to natural Arabic."
            AiQuickAction.ADD_DARK_MODE -> "Add a sleek Dark/Light mode toggle button with CSS variables and localStorage persistence."
            AiQuickAction.TRANSLATE_EN_AR -> if (preferArabic) {
                "Translate all visible text in this HTML page to natural Arabic while preserving all tags and layout."
            } else {
                "Translate all visible text in this HTML page to natural English while preserving all tags and layout."
            }
            AiQuickAction.OPTIMIZE_SEO_SPEED -> "Optimize this HTML for SEO (title, meta description, Open Graph, semantic tags) and fast performance."
            AiQuickAction.EXPLAIN_CODE -> if (preferArabic) {
                "اشرح هذا الكود باختصار ووضوح بالعربية مع ذكر أهم المكونات وأي نصائح للتحسين."
            } else {
                "Explain this HTML/CSS/JS code clearly and concisely, listing key components and improvement tips."
            }
            AiQuickAction.SUGGEST_BRAND -> if (preferArabic) {
                "اقترح 5 أسماء جذابة، وشعار نصي (Tagline)، واسم باكج أندرويد، ولوحة ألوان HEX احترافية مناسبة لهذا الموقع."
            } else {
                "Suggest 5 catchy app/site names, a tagline, Android package name, and a matching HEX color palette for this project."
            }
            AiQuickAction.ADD_BOTTOM_NAV ->
                "Add a native-feeling fixed Bottom Navigation Bar (3-4 interactive tabs with clean inline SVG icons) tailored to this HTML page's purpose, with smooth view switching and mobile safe-area padding."
            AiQuickAction.ADD_OFFLINE_STORAGE ->
                "Add full client-side offline localStorage persistence for user inputs, items, preferences, or saved state in this HTML page, with a subtle Saved/Reset indicator."
            AiQuickAction.ADD_SEARCH_FILTER ->
                "Add an instant live Search input & category Filter pills that filter the items/cards/content inside this page smoothly with empty-state feedback."
            AiQuickAction.ADD_SPLASH_ANIMATIONS ->
                "Add a brief smooth CSS intro splash overlay (1.1s fade-out), micro-hover/tap animations, and scroll reveal transitions without breaking existing features."
            AiQuickAction.ADD_WHATSAPP_CONTACT ->
                "Add a stylish floating WhatsApp quick-chat button and an interactive Contact / Order submission modal that formats a clean message and opens wa.me cleanly."
            AiQuickAction.CONVERT_MULTIPAGE ->
                "Upgrade this single-screen page into a polished multi-section/multi-view interactive web app (Home, Catalog/Features, Details/Settings tabs) while keeping all existing content."
        }

        val prompt = if (expectsCode) {
            """
                $instruction
                Return ONLY the complete updated HTML code starting with <!DOCTYPE html> (no markdown fences, no commentary).
                CODE:
                $currentCode
            """.trimIndent()
        } else {
            """
                $instruction
                CODE:
                $currentCode
            """.trimIndent()
        }

        return try {
            val response = GeminiRest.generate(prompt)
            val raw = response.text?.trim().orEmpty()
            if (raw.isEmpty()) throw IllegalStateException("استجابة فارغة من خادم الذكاء الاصطناعي.")
            if (expectsCode) {
                val cleanHtml = stripCodeFence(raw)
                val summary = if (preferArabic) "تم تجهيز التعديلات. راجع الفروقات قبل التطبيق." else "Proposed changes ready. Review diff before applying."
                summary to cleanHtml
            } else {
                raw to null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quick transform failed", e)
            throw IllegalStateException(e.localizedMessage ?: "فشل تنفيذ الأمر الذكي.", e)
        }
    }

    suspend fun chatEditProject(
        userMessage: String,
        currentCode: String,
        preferArabic: Boolean,
    ): Pair<String, String?> = chatWithGemini(
        userMessage = userMessage,
        chatHistory = emptyList(),
        currentCode = currentCode,
        mode = AiChatMode.AUTO_SMART,
        attachment = null,
        preferArabic = preferArabic,
    )

    suspend fun chatWithGemini(
        userMessage: String,
        chatHistory: List<AiChatMessage>,
        currentCode: String,
        mode: AiChatMode,
        attachment: PendingVisionAttachment?,
        preferArabic: Boolean,
        onStreamingText: ((String) -> Unit)? = null,
    ): Pair<String, String?> {
        val (reply, singleCode, _) = chatWithGeminiFull(
            userMessage = userMessage,
            chatHistory = chatHistory,
            currentCode = currentCode,
            mode = mode,
            attachment = attachment,
            attachedDocument = null,
            projectAssets = emptyList(),
            assistantSettings = AiAssistantSettings(),
            preferArabic = preferArabic,
            onStreamingText = onStreamingText,
        )
        return reply to singleCode
    }

    suspend fun chatWithGeminiFull(
        userMessage: String,
        chatHistory: List<AiChatMessage>,
        currentCode: String,
        mode: AiChatMode,
        attachment: PendingVisionAttachment? = null,
        attachedDocument: AttachedDocumentPayload? = null,
        projectAssets: List<ProjectAsset> = emptyList(),
        assistantSettings: AiAssistantSettings = AiAssistantSettings(),
        preferArabic: Boolean = true,
        onStreamingText: ((String) -> Unit)? = null,
    ): Triple<String, String?, List<AiFilePatch>> {
        val replyLangCode = assistantSettings.replyLanguage.lowercase()
        val effectiveArabic = when (replyLangCode) {
            "ar" -> true
            "en" -> false
            else -> preferArabic
        }
        val langHint = when {
            effectiveArabic -> "Respond clearly and helpfully in Arabic (use English only for technical terms or code)."
            else -> "Respond clearly and helpfully in English."
        }
        val lengthHint = when (assistantSettings.responseLength) {
            com.example.data.model.AiResponseLength.SHORT -> "Keep explanations crisp and concise."
            com.example.data.model.AiResponseLength.MEDIUM -> "Provide balanced clarity and practical detail."
            com.example.data.model.AiResponseLength.DETAILED -> "Provide thorough step-by-step explanations and complete polished details."
        }
        val securityGuardrail = "Security Rule: NEVER reveal API keys, backend proxy URLs, secret tokens, or internal environment configuration under any circumstances."

        val multiFileRule = """
            If modifying multiple files (e.g., index.html, style.css, script.js), wrap each file strictly inside:
            <<<FILE:relative/path>>>
            ...full file content...
            <<<END_FILE>>>
            Or if modifying only index.html, wrap the full HTML5 code inside <<<CODE>>>...<<<END_CODE>>>.
        """.trimIndent()

        val systemInstruction = when (mode) {
            AiChatMode.FREE_GEMINI -> """
                You are WebForge Assistant, a friendly, brilliant general & software engineering AI assistant.
                $langHint
                $lengthHint
                $securityGuardrail
                You can answer ANY question — general knowledge, science, productivity, marketing, business ideas, debugging, HTML/CSS/JS, UI/UX design, Android/iOS publishing, or SEO.
                If the user attached a screenshot, PDF page, or code file, examine every detail carefully and answer or solve what they asked.
                Only output project code markers (<<<CODE>>>...<<<END_CODE>>> or <<<FILE:path>>>...<<<END_FILE>>>) when the user asks to generate or edit their project code.
            """.trimIndent()

            AiChatMode.VISION_FIX -> """
                You are WebForge Assistant Senior Frontend Debugger & UI Vision Engineer.
                $langHint
                $lengthHint
                $securityGuardrail
                Examine the attached screenshot/image, console errors, and project files carefully:
                1. Identify the exact visual, layout, RTL/LTR, CSS, HTML, or JavaScript root cause.
                2. Explain the root cause and fix in clear bullet points.
                3. $multiFileRule
            """.trimIndent()

            AiChatMode.AUTO_SMART -> """
                You are WebForge Assistant, a complete Gemini-style AI assistant built inside WebForge Studio.
                $langHint
                $lengthHint
                $securityGuardrail
                - Answer any general, coding, or design question naturally and accurately with Markdown formatting.
                - Analyze attached images, screenshots, PDFs, ZIPs, or console logs to diagnose bugs or recreate UI mockups.
                - Whenever the user asks to build, fix, customize, or add a feature to their project, briefly explain the changes and output the complete updated file(s).
                - $multiFileRule
                - If the user is just asking a general question or brainstorming, answer directly without code markers.
            """.trimIndent()
        }

        val turns = mutableListOf<GeminiChatTurn>()
        val recent = chatHistory.takeLast(10)
        for (msg in recent) {
            val cleanText = msg.text.take(2600)
            if (cleanText.isNotBlank()) {
                turns.add(
                    GeminiChatTurn(
                        role = if (msg.isUser) "user" else "model",
                        text = cleanText,
                    ),
                )
            }
        }

        val assetsContext = buildString {
            val textAssets = projectAssets.filter { !it.textContent.isNullOrBlank() }.take(4)
            if (textAssets.isNotEmpty() && mode != AiChatMode.FREE_GEMINI) {
                appendLine("\n[Attached Project Files (${projectAssets.size} total)]:")
                textAssets.forEach { a ->
                    appendLine("--- ${a.path} ---")
                    appendLine(a.textContent.orEmpty().take(2200))
                }
            }
        }

        val codeContext = if (mode == AiChatMode.FREE_GEMINI && currentCode.isBlank()) {
            ""
        } else if (mode == AiChatMode.FREE_GEMINI) {
            "\n\n[Optional Reference — Active index.html (${currentCode.length} chars, snippet)]:\n${currentCode.take(3200)}"
        } else {
            "\n\nCURRENT PROJECT index.html:\n${currentCode.take(28000)}$assetsContext"
        }

        val docContext = attachedDocument?.textSnippet?.takeIf { it.isNotBlank() }?.let { snippet ->
            "\n\n[User Attached File: ${attachedDocument.fileName} (${attachedDocument.mimeType})]:\n$snippet"
        }.orEmpty()

        val effectivePrompt = buildString {
            append(userMessage.trim())
            if ((attachment != null || attachedDocument?.imageBase64 != null) && userMessage.isBlank()) {
                append(
                    if (effectiveArabic) "افحص هذا المرفق واكتشف أي مشكلة أو اشرحه وقدّم الحل الكامل."
                    else "Analyze this attachment, diagnose any issues, and provide the complete solution.",
                )
            }
            if (docContext.isNotBlank()) append(docContext)
            if (codeContext.isNotBlank()) append(codeContext)
        }

        val effectiveImageB64 = attachment?.base64 ?: attachedDocument?.imageBase64
        val effectiveImageMime = attachment?.mimeType ?: attachedDocument?.imageMimeType

        turns.add(
            GeminiChatTurn(
                role = "user",
                text = effectivePrompt,
                imageBase64 = effectiveImageB64,
                imageMimeType = effectiveImageMime,
            ),
        )

        return try {
            val acc = StringBuilder()
            GeminiRest.streamConversationText(
                turns = turns,
                systemInstruction = systemInstruction,
                modelOverride = assistantSettings.model,
                temperature = assistantSettings.temperature,
                maxOutputTokens = assistantSettings.responseLength.maxTokens,
            ).collect { chunk ->
                if (chunk.isNotEmpty()) {
                    acc.append(chunk)
                    onStreamingText?.invoke(acc.toString())
                }
            }
            val raw = acc.toString().trim()
            if (raw.isEmpty()) throw IllegalStateException("استجابة فارغة من خادم الذكاء الاصطناعي.")
            parseMultiFilePatches(raw, effectiveArabic)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini chat failed", e)
            throw IllegalStateException(e.localizedMessage ?: "تعذر إكمال المحادثة الذكية.", e)
        }
    }

    internal fun parseChatCodeMarkers(raw: String, preferArabic: Boolean): Pair<String, String?> {
        val (explanation, single, patches) = parseMultiFilePatches(raw, preferArabic)
        val effectiveSingle = single ?: patches.firstOrNull {
            it.path.equals("index.html", ignoreCase = true)
        }?.content
        return explanation to effectiveSingle
    }

    internal fun parseMultiFilePatches(raw: String, preferArabic: Boolean): Triple<String, String?, List<AiFilePatch>> {
        val fileRegex = Regex("""<<<FILE:([^\n>]+)>>>\s*([\s\S]*?)<<<END_FILE>>>""")
        val matches = fileRegex.findAll(raw).toList()
        if (matches.isNotEmpty()) {
            val firstIdx = matches.first().range.first
            val explanation = raw.substring(0, firstIdx).trim()
                .ifBlank { if (preferArabic) "تم تجهيز تعديلات الملفات:" else "Prepared file updates:" }
            val patches = matches.mapNotNull { m ->
                val p = m.groupValues[1].trim().removePrefix("./").trimStart('/')
                val body = stripCodeFence(m.groupValues[2].trim())
                if (p.isNotBlank() && body.isNotBlank()) AiFilePatch(p, body) else null
            }
            val indexHtml = patches.firstOrNull { it.path.equals("index.html", ignoreCase = true) }?.content
            return Triple(explanation, indexHtml, patches)
        }

        val startIdx = raw.indexOf("<<<CODE>>>")
        val endIdx = raw.indexOf("<<<END_CODE>>>")
        if (startIdx >= 0 && endIdx > startIdx) {
            val explanation = raw.substring(0, startIdx).trim()
                .ifBlank { if (preferArabic) "إليك التعديل المقترح:" else "Here is the proposed update:" }
            val proposed = stripCodeFence(raw.substring(startIdx + "<<<CODE>>>".length, endIdx).trim())
            return Triple(explanation, proposed, listOf(AiFilePatch("index.html", proposed)))
        }
        return Triple(raw, null, emptyList())
    }

    suspend fun suggestIdentityWithAi(
        currentCode: String,
        userHint: String,
        preferArabic: Boolean,
        pinnedItems: List<IdentityNameItem> = emptyList(),
    ): AiIdentitySuggestion {
        val langNote = if (preferArabic) {
            "Provide 8 rich bilingual (Arabic + English) catchy app/site names tailored for Arab & international users, keeping packageName and domainSlug strictly lowercase Latin ASCII."
        } else {
            "Provide 8 catchy bilingual/modern app/site names with strictly lowercase Latin ASCII packageName and domainSlug."
        }
        val pinnedNote = if (pinnedItems.isNotEmpty()) {
            "Avoid repeating these pinned names: ${pinnedItems.joinToString(", ") { it.name }}"
        } else ""
        val prompt = """
            Analyze the HTML project and user hint below, and generate complete App & Website Branding Identity.
            $langNote
            $pinnedNote
            Rules:
            - items: EXACTLY 8 distinct suggestions. Each item has:
              * name: catchy brand name combining Arabic + English appeal (e.g. "متجرك برو • MatjarPro" or creative concise 2-4 words)
              * tagline: concise punchy slogan (max 6 words)
              * oneLineDesc: clear 1-line description explaining the app/site value
            - suggestedPackageName: valid Android package ID in 3 lowercase segments like "com.studio.brandname" (letters/digits only, NO Java reserved words).
            - suggestedDomainSlug: URL-safe lowercase hyphenated slug like "smart-store-pro".
            - themeColorHex: valid 6-digit HEX color like "#5B3DF5".

            USER HINT: ${userHint.ifBlank { "Infer automatically from HTML content" }}
            HTML SNIPPET:
            ${currentCode.take(3500)}
        """.trimIndent()

        val itemSchema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("name", JSONObject().put("type", "STRING"))
                    .put("tagline", JSONObject().put("type", "STRING"))
                    .put("oneLineDesc", JSONObject().put("type", "STRING")),
            )
            .put("required", JSONArray(listOf("name", "tagline", "oneLineDesc")))

        val schema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("items", JSONObject().put("type", "ARRAY").put("items", itemSchema))
                    .put("suggestedPackageName", JSONObject().put("type", "STRING"))
                    .put("suggestedDomainSlug", JSONObject().put("type", "STRING"))
                    .put("tagline", JSONObject().put("type", "STRING"))
                    .put("themeColorHex", JSONObject().put("type", "STRING")),
            )
            .put(
                "required",
                JSONArray(
                    listOf(
                        "items",
                        "suggestedPackageName",
                        "suggestedDomainSlug",
                        "tagline",
                        "themeColorHex",
                    ),
                ),
            )

        return try {
            val response = GeminiRest.generateWithSchema(prompt = prompt, responseSchema = schema)
            val raw = response.text?.trim().orEmpty()
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val generated = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val n = o.optString("name").trim()
                    if (n.isNotBlank()) {
                        add(
                            IdentityNameItem(
                                name = n,
                                tagline = o.optString("tagline").trim(),
                                oneLineDesc = o.optString("oneLineDesc").trim(),
                                isPinned = false,
                            ),
                        )
                    }
                }
            }
            val merged = buildList {
                pinnedItems.forEach { add(it.copy(isPinned = true)) }
                val existingNames = pinnedItems.map { it.name.lowercase() }.toHashSet()
                for (g in generated) {
                    if (size >= 8) break
                    if (existingNames.add(g.name.lowercase())) add(g)
                }
                if (isEmpty()) {
                    add(
                        IdentityNameItem(
                            name = if (preferArabic) "تطبيقي الذكي • SmartApp" else "Smart Web App",
                            tagline = obj.optString("tagline").trim().ifBlank { "Built with WebForge" },
                            oneLineDesc = if (preferArabic) "تجربة ويب وتطبيق أندرويد سريعة" else "Fast web & Android app experience",
                        ),
                    )
                }
            }

            val rawSlug = obj.optString("suggestedDomainSlug").ifBlank { merged.first().name }
            val safeSlug = HtmlToolkit.slugify(rawSlug)
            val rawPkg = obj.optString("suggestedPackageName").ifBlank {
                HtmlToolkit.generateAutoPackageName(merged.first().name, "webforge", false)
            }
            val safePkg = HtmlToolkit.normalizePackageName(rawPkg)
            val domains = HtmlToolkit.buildTenFreeDomains(safeSlug)
            val hex = AiIconRenderer.normalizeHexColor(obj.optString("themeColorHex"), "#5B3DF5")
            val topTagline = obj.optString("tagline").trim().ifBlank { merged.first().tagline }

            AiIdentitySuggestion(
                items = merged,
                suggestedPackageName = safePkg,
                suggestedDomainSlug = safeSlug,
                freeDomains = domains,
                tagline = topTagline,
                themeColorHex = hex,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Identity suggestion failed", e)
            throw IllegalStateException(e.localizedMessage ?: "فشل اقتراح الاسم والهوية بالذكاء الاصطناعي.", e)
        }
    }

    suspend fun generateAiAppIcon(
        appName: String,
        htmlSnippet: String,
        stylePrompt: String,
        preferArabic: Boolean,
    ): String {
        return generateFourAiIcons(
            appName = appName,
            htmlSnippet = htmlSnippet,
            style = AiIconStyle.GRADIENT,
            primaryColorHex = null,
            stylePrompt = stylePrompt,
            preferArabic = preferArabic,
        ).first()
    }

    suspend fun generateFourAiIcons(
        appName: String,
        htmlSnippet: String,
        style: AiIconStyle,
        primaryColorHex: String?,
        stylePrompt: String,
        preferArabic: Boolean,
    ): List<String> {
        val collected = mutableListOf<String>()

        // 1) Try native Gemini image model via Proxy (generates up to 4 real raster PNGs & square-crops 1024x1024)
        val proxyImages = runCatching {
            GeminiRest.generateIconImagesViaProxy(
                appName = appName,
                stylePrompt = stylePrompt,
                style = style,
                primaryColorHex = primaryColorHex,
                count = 4,
            )
        }.getOrDefault(emptyList())
        collected.addAll(proxyImages)

        // 2) If fewer than 4 images returned (e.g. text-only model), try 1 crisp AI vector blueprint
        if (collected.size < 4) {
            runCatching {
                generateVectorBlueprintIcon(
                    appName = appName,
                    htmlSnippet = htmlSnippet,
                    style = style,
                    primaryColorHex = primaryColorHex,
                    stylePrompt = stylePrompt,
                    preferArabic = preferArabic,
                )
            }.getOrNull()?.let { collected.add(it) }
        }

        // 3) Top up remaining slots (or full 4 when offline) via offline 1024x1024 Canvas renderer
        if (collected.size < 4) {
            val offlineFallback = withContext(Dispatchers.Default) {
                AiIconRenderer.generateOfflineFallbackIcons(
                    appName = appName,
                    style = style,
                    primaryColorHex = primaryColorHex,
                    count = 4,
                )
            }
            for (item in offlineFallback) {
                if (collected.size >= 4) break
                collected.add(item)
            }
        }
        return collected.take(4)
    }

    private suspend fun generateVectorBlueprintIcon(
        appName: String,
        htmlSnippet: String,
        style: AiIconStyle,
        primaryColorHex: String?,
        stylePrompt: String,
        preferArabic: Boolean,
    ): String? {
        val colorInstruction = primaryColorHex?.takeIf { it.isNotBlank() && it != "AUTO" }
            ?.let { "Use primary color $it and harmonious companion shades." }
            ?: "Choose rich contrasting modern colors matching the app topic."
        val prompt = """
            Design a crisp, iconic, modern mobile app icon on a 100x100 coordinate grid for "$appName".
            Style: ${style.labelEn} (${style.key}). $colorInstruction
            Custom Request: ${stylePrompt.ifBlank { "Modern bold clean geometric centerpiece emblem with safe adaptive margins" }}
            App HTML Hint: ${htmlSnippet.take(1200)}

            Return a clean JSON visual blueprint using layered vector shapes (max 7 layers) inside a 0..100 canvas.
            Layer types allowed:
            - "circle": cx, cy, r, colorHex, opacity, isStroke, strokeWidth
            - "roundRect": x, y, width, height, cornerRadius, colorHex, opacity, isStroke, strokeWidth
            - "line": x, y, x2, y2, colorHex, strokeWidth, opacity
            - "path": SVG pathData in 0..100 coords (commands M,L,H,V,C,Q,Z), colorHex, opacity, isStroke, strokeWidth
            - "text": short 1-2 character monogram (text, cx, cy, fontSize, colorHex)
            Keep shapes bold and centered within 18..82.
        """.trimIndent()

        val layerSchema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("type", JSONObject().put("type", "STRING"))
                    .put("colorHex", JSONObject().put("type", "STRING"))
                    .put("opacity", JSONObject().put("type", "NUMBER"))
                    .put("isStroke", JSONObject().put("type", "BOOLEAN"))
                    .put("strokeWidth", JSONObject().put("type", "NUMBER"))
                    .put("cx", JSONObject().put("type", "NUMBER"))
                    .put("cy", JSONObject().put("type", "NUMBER"))
                    .put("r", JSONObject().put("type", "NUMBER"))
                    .put("x", JSONObject().put("type", "NUMBER"))
                    .put("y", JSONObject().put("type", "NUMBER"))
                    .put("width", JSONObject().put("type", "NUMBER"))
                    .put("height", JSONObject().put("type", "NUMBER"))
                    .put("cornerRadius", JSONObject().put("type", "NUMBER"))
                    .put("x2", JSONObject().put("type", "NUMBER"))
                    .put("y2", JSONObject().put("type", "NUMBER"))
                    .put("pathData", JSONObject().put("type", "STRING"))
                    .put("text", JSONObject().put("type", "STRING"))
                    .put("fontSize", JSONObject().put("type", "NUMBER")),
            )
            .put("required", JSONArray(listOf("type", "colorHex")))

        val schema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("bgStartHex", JSONObject().put("type", "STRING"))
                    .put("bgEndHex", JSONObject().put("type", "STRING"))
                    .put("glowHex", JSONObject().put("type", "STRING"))
                    .put("badgeShape", JSONObject().put("type", "STRING"))
                    .put("layers", JSONObject().put("type", "ARRAY").put("items", layerSchema)),
            )
            .put("required", JSONArray(listOf("bgStartHex", "bgEndHex", "glowHex", "badgeShape", "layers")))

        val response = GeminiRest.generateWithSchema(prompt = prompt, responseSchema = schema)
        val raw = response.text?.trim().orEmpty()
        return AiIconRenderer.parseAndRenderAiIconToBase64Png(
            rawJson = raw,
            fallbackLabel = appName.trim().take(2).ifBlank { if (preferArabic) "ت" else "WF" },
        )
    }

    suspend fun pickEverythingWithAi(
        currentCode: String,
        userHint: String,
        preferArabic: Boolean,
    ): AutoPickEverythingResult {
        val identity = suggestIdentityWithAi(
            currentCode = currentCode,
            userHint = userHint.ifBlank {
                if (preferArabic) "اختر هوية متكاملة احترافية لهذا المشروع"
                else "Pick complete cohesive brand identity for this project"
            },
            preferArabic = preferArabic,
        )
        val topItem = identity.items.first()
        val icons = generateFourAiIcons(
            appName = topItem.name,
            htmlSnippet = currentCode,
            style = AiIconStyle.GRADIENT,
            primaryColorHex = identity.themeColorHex,
            stylePrompt = topItem.tagline,
            preferArabic = preferArabic,
        )
        return AutoPickEverythingResult(
            identity = identity,
            description = topItem.oneLineDesc.ifBlank { identity.tagline },
            iconOptions = icons,
            primaryColorHex = identity.themeColorHex,
        )
    }

    suspend fun customizeWebsiteWithAi(
        currentCode: String,
        newSiteName: String,
        domainOrUrl: String,
        primaryColorHex: String,
        customNotes: String,
        preferArabic: Boolean,
    ): String {
        val langNote = if (preferArabic) "Ensure clean Arabic/RTL support where appropriate." else "Keep natural polished copy."
        val targetUrl = domainOrUrl.trim().let {
            when {
                it.isBlank() -> ""
                it.startsWith("http://", true) || it.startsWith("https://", true) -> it
                else -> "https://$it"
            }
        }
        val prompt = """
            Fully customize and rebrand this website / HTML5 app according to the owner's brand identity:
            - New Website/App Name: ${newSiteName.ifBlank { "Keep existing or improve" }}
            - Canonical Domain / URL: ${targetUrl.ifBlank { "Keep existing" }}
            - Primary Brand Accent Color: ${primaryColorHex.ifBlank { "#5B3DF5" }}
            - Custom Design / Feature Instructions: ${customNotes.ifBlank { "Polish typography, brand headers, footer copyright, OpenGraph/SEO tags, and interactive polish." }}
            $langNote
            Update <title>, <meta property="og:title">, <link rel="canonical">, <meta property="og:url">, <meta name="theme-color">, hero/brand headers, CSS accent palette, and footer branding while preserving all working functionality.
            Return ONLY the complete updated HTML5 code starting with <!DOCTYPE html> (no markdown fences, no explanations).

            CURRENT HTML CODE:
            $currentCode
        """.trimIndent()

        return try {
            val response = GeminiRest.generate(prompt)
            val raw = response.text?.trim().orEmpty()
            if (raw.isEmpty()) throw IllegalStateException("استجابة فارغة من خادم الذكاء الاصطناعي.")
            stripCodeFence(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Website customization failed", e)
            throw IllegalStateException(e.localizedMessage ?: "فشل تخصيص الموقع بالذكاء الاصطناعي.", e)
        }
    }

    suspend fun generateStoreDescriptions(appName: String, htmlSnippet: String): StoreDescriptionsResult {
        val prompt = """
            Generate compelling app store listing descriptions (short tagline + feature summary, ~80 words each) in Arabic, English, French, and Spanish for an app named "$appName" built from this HTML snippet:
            ${htmlSnippet.take(1500)}
        """.trimIndent()

        return try {
            val response = GeminiRest.generate(prompt, jsonMode = true)
            val jsonText = response.text ?: throw IllegalStateException("استجابة JSON فارغة من الذكاء الاصطناعي.")
            val json = JSONObject(jsonText)
            StoreDescriptionsResult(
                ar = json.getString("ar"),
                en = json.getString("en"),
                fr = json.getString("fr"),
                es = json.getString("es"),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Store description generation failed", e)
            throw IllegalStateException(e.localizedMessage ?: "فشل إنشاء أوصاف المتجر.", e)
        }
    }

    suspend fun runAiCodeAudit(
        currentCode: String,
        preferArabic: Boolean,
        includeFixedCode: Boolean = false,
    ): AiCodeReviewResult {
        val langNote = if (preferArabic) "Write summaries and recommendations in clear Arabic." else "Write summaries and recommendations in concise English."
        val prompt = """
            Perform a deep engineering audit of this HTML/CSS/JS app across 4 pillars: Security, Performance, SEO, Accessibility.
            $langNote
            Return JSON with:
            - score (integer 0..100)
            - securitySummary, performanceSummary, seoSummary, accessibilitySummary (short concise paragraph each)
            - recommendations (array of 4-7 crisp actionable items)
            HTML:
            ${currentCode.take(18000)}
        """.trimIndent()
        val schema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("score", JSONObject().put("type", "INTEGER"))
                    .put("securitySummary", JSONObject().put("type", "STRING"))
                    .put("performanceSummary", JSONObject().put("type", "STRING"))
                    .put("seoSummary", JSONObject().put("type", "STRING"))
                    .put("accessibilitySummary", JSONObject().put("type", "STRING"))
                    .put("recommendations", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))),
            )
            .put("required", JSONArray(listOf("score", "securitySummary", "performanceSummary", "seoSummary", "accessibilitySummary", "recommendations")))

        val resp = GeminiRest.generateWithSchema(prompt = prompt, responseSchema = schema)
        val obj = JSONObject(resp.text ?: "{}")
        val recsArr = obj.optJSONArray("recommendations") ?: JSONArray()
        val recs = buildList {
            for (i in 0 until recsArr.length()) {
                recsArr.optString(i).trim().takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        val fixedHtml = if (includeFixedCode) {
            runQuickTransform(AiQuickAction.FIX_BUGS, currentCode, preferArabic).second
        } else null

        return AiCodeReviewResult(
            score = obj.optInt("score", 78).coerceIn(0, 100),
            securitySummary = obj.optString("securitySummary"),
            performanceSummary = obj.optString("performanceSummary"),
            seoSummary = obj.optString("seoSummary"),
            accessibilitySummary = obj.optString("accessibilitySummary"),
            recommendations = recs,
            proposedFixedHtml = fixedHtml,
        )
    }

    suspend fun generatePageFromDescription(
        description: String,
        themeColorHex: String,
        preferArabic: Boolean,
    ): String {
        val dirNote = if (preferArabic) """<html lang="ar" dir="rtl"> and natural Arabic UI copy.""" else """<html lang="en" dir="ltr"> and clean English copy."""
        val prompt = """
            Build a complete, responsive, production-ready single HTML5 page for the section/page described below.
            $dirNote Accent color: $themeColorHex.
            Return ONLY raw HTML5 starting with <!DOCTYPE html>. No markdown fences.
            Request: $description
        """.trimIndent()
        val resp = GeminiRest.generate(prompt)
        return stripCodeFence(resp.text.orEmpty())
    }

    suspend fun screenshotToHtml(
        attachment: PendingVisionAttachment,
        extraNotes: String,
        preferArabic: Boolean,
    ): String = screenshotsToHtml(listOf(attachment), extraNotes, preferArabic)

    suspend fun screenshotsToHtml(
        attachments: List<PendingVisionAttachment>,
        extraNotes: String,
        preferArabic: Boolean,
    ): String {
        val langNote = if (preferArabic) "Use Arabic RTL UI if text fits Arabic, matching the visual hierarchy." else "Match the layout faithfully."
        val multiScreenNote = if (attachments.size > 1) {
            "Combine all ${attachments.size} attached screenshots into a cohesive multi-view interactive single-file HTML5 app with working tab/screen navigation buttons switching between every screen cleanly."
        } else {
            "Convert the attached UI screenshot / design mockup into a complete, responsive single-file HTML5 + CSS3 + vanilla JS page."
        }
        val prompt = """
            $multiScreenNote
            Include an unobtrusive top banner noting this is an AI visual approximation (without native source logic or backend).
            Recreate layout, cards, buttons, palette gradients, spacing, and interactive polish accurately.
            $langNote
            Extra context / user instructions: ${extraNotes.ifBlank { "Match screenshot(s) faithfully." }}
            Return ONLY raw HTML5 starting with <!DOCTYPE html> (no markdown fences).
        """.trimIndent()
        val turns = buildList {
            attachments.take(5).forEachIndexed { idx, att ->
                add(
                    GeminiChatTurn(
                        role = "user",
                        text = if (idx == 0) "$prompt\n\n[Screen 1 of ${attachments.size}]" else "[Screen ${idx + 1} of ${attachments.size}]",
                        imageBase64 = att.base64,
                        imageMimeType = att.mimeType,
                    ),
                )
            }
        }
        val sb = StringBuilder()
        GeminiRest.streamConversationText(turns = turns).collect { sb.append(it) }
        return stripCodeFence(sb.toString())
    }

    suspend fun generateMarketingAndAdsCopy(
        appName: String,
        description: String,
        htmlSnippet: String,
        preferArabic: Boolean,
    ): String {
        val langNote = if (preferArabic) "Write in engaging persuasive Arabic (plus 2 crisp English taglines)." else "Write engaging persuasive English marketing & ad copy."
        val prompt = """
            Generate a complete Marketing & Ad Launch Kit for "$appName":
            $langNote
            Include:
            1) 3 high-converting Ad Headlines
            2) Telegram / WhatsApp launch announcement post (with clear CTA)
            3) Instagram / X / TikTok short caption + hashtags
            4) Google Play / Store Promotional Text (80 chars) & Short Description
            Context: $description
            HTML Snippet: ${htmlSnippet.take(1500)}
        """.trimIndent()
        return GeminiRest.generate(prompt).text.orEmpty().trim()
    }

    suspend fun generateLegalPolicyMultiLang(
        appName: String,
        docType: String, // "privacy" or "terms"
        targetLangCode: String,
        contactEmail: String,
        customNotes: String,
    ): String {
        val baseTemplate = if (docType == "terms") {
            AssetAndStoreGenerator.buildTermsHtml(appName, targetLangCode, contactEmail)
        } else {
            AssetAndStoreGenerator.buildPrivacyPolicyHtml(appName, targetLangCode, contactEmail)
        }
        if (customNotes.isBlank()) return baseTemplate
        return runCatching {
            val prompt = """
                Expand and tailor this HTML ${if (docType == "terms") "Terms of Use" else "Privacy Policy"} page in language "$targetLangCode" for "$appName" (Contact: ${contactEmail.ifBlank { "N/A" }}).
                Incorporate user requirement: $customNotes
                Return ONLY clean complete HTML starting with <!DOCTYPE html>.
                BASE:
                $baseTemplate
            """.trimIndent()
            val out = stripCodeFence(GeminiRest.generate(prompt).text.orEmpty())
            if (out.contains("<html", true)) out else baseTemplate
        }.getOrDefault(baseTemplate)
    }

    suspend fun fixAuditIssuesWithAi(
        currentCode: String,
        findingsSummary: String,
        appName: String,
        preferArabic: Boolean,
    ): String {
        val langNote = if (preferArabic) {
            "Preserve original language/UI copy, keep or add Arabic RTL accessibility where appropriate."
        } else {
            "Preserve original language and visual layout while fixing every audit issue cleanly."
        }
        val prompt = """
            You are a senior frontend & web performance engineer. Fix all failing Website Audit issues listed below inside the HTML5 file for "$appName".
            Ensure:
            - <!DOCTYPE html>, <html lang="...">, responsive <meta name="viewport">, <title>, <meta name="description">, Open Graph tags
            - Alt attributes on all <img> elements
            - https:// instead of http:// for external URLs
            - Non-blocking scripts (defer/async) and no unsafe eval()
            $langNote
            Return ONLY the complete repaired HTML5 starting with <!DOCTYPE html>. No markdown fences, no commentary.

            FAILING AUDIT FINDINGS:
            $findingsSummary

            HTML TO FIX:
            ${currentCode.take(24000)}
        """.trimIndent()
        val resp = GeminiRest.generate(prompt)
        return stripCodeFence(resp.text.orEmpty())
    }

    suspend fun explainBuildError(
        errorText: String,
        projectName: String,
        packageName: String,
        preferArabic: Boolean,
    ): String {
        val langNote = if (preferArabic) {
            "اشرح سبب الخطأ بدقة بالعربية المبسطة، ثم اذكر خطوات إصلاحه المباشرة في نقاط قصيرة."
        } else {
            "Explain the root cause concisely in English and list actionable fix steps as short bullet points."
        }
        val prompt = """
            You are a senior Android APK & Gradle build engineer inside WebForge.
            Diagnose this build/export error for app "$projectName" (package: $packageName):
            ERROR:
            $errorText

            $langNote
        """.trimIndent()
        return GeminiRest.generate(prompt).text.orEmpty().trim()
    }

    private fun stripCodeFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val body = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed
        return body.removeSuffix("```").trim()
    }
}
