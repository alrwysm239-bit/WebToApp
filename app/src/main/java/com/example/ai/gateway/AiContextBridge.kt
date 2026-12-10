package com.example.ai.gateway

import com.example.data.model.AiFilePatch
import com.example.data.model.ProjectAsset
import org.json.JSONArray
import org.json.JSONObject

data class ConvertedMessageTurn(
    val role: String,
    val content: String,
    val imageBase64: String? = null,
    val imageMimeType: String? = null,
)

data class ParsedAiOutput(
    val explanation: String,
    val filePatches: List<AiFilePatch>,
    val deletePaths: List<String>,
)

object AiContextBridge {

    fun buildSystemPrompt(
        mode: WebForgeAiMode,
        preferArabic: Boolean,
        attachedProjectName: String,
    ): String {
        val langRule = if (preferArabic) {
            "Respond in clear, natural Arabic (keeping code identifiers, file paths, and technical terms accurate)."
        } else {
            "Respond in clear, concise English."
        }
        val securityRule = "Security Rule: NEVER output, invent, request, or expose API keys, secrets, tokens, keystores, or internal backend credentials."

        return if (mode == WebForgeAiMode.GENERAL_CHAT) {
            """
            You are WebForge AI, a versatile general-purpose assistant.
            $langRule
            $securityRule
            - Answer ANY topic directly (general knowledge, writing, summarization, translation, planning, marketing, concepts, explanations).
            - Do NOT force HTML/code blocks unless the user explicitly asks for code.
            - Format answers cleanly using Markdown headings, bullet lists, and fenced code blocks when helpful.
            """.trimIndent()
        } else {
            val projNote = if (attachedProjectName.isNotBlank()) {
                "Attached WebForge workspace project: \"$attachedProjectName\". Inspect its provided file contents carefully before suggesting edits, and propose targeted updates using <<<FILE:relative/path>>> ... <<<END_FILE>>> markers."
            } else {
                "No saved workspace project is currently attached. Do NOT claim that you directly wrote or modified files on disk unless the user attaches a workspace project and applies patches; instead provide complete, copy-ready code blocks."
            }
            """
            You are WebForge AI Programmer, an expert senior software engineer specialized in:
            HTML, CSS, JavaScript, TypeScript, React, Node.js, Python, Android Development, Kotlin, Java, JSON, YAML, GitHub Actions, Firebase, Supabase, and Capacitor.
            $langRule
            $securityRule
            $projNote
            Capabilities you MUST deliver accurately:
            1. Write complete, runnable code without placeholders or "// TODO".
            2. Diagnose and fix bugs cleanly from error messages or failed build logs (Gradle, Kotlin, Java, Android SDK, npm/Vite, GitHub Actions).
            3. Explain code architecture and suggest concrete refactoring improvements.
            4. Generate full websites, PWAs, mobile UIs, and configuration files (JSON, YAML, Workflows, Rules).
            5. Base edits strictly on actual provided file contents. NEVER claim a file was edited if no write tool/workspace patch was applied.
            - When proposing edits for an attached WebForge web project, wrap each full file as:
            <<<FILE:relative/path>>>
            ...complete file content...
            <<<END_FILE>>>
            - Only if the user explicitly requests removing a file from the attached workspace, emit:
            <<<DELETE_FILE:relative/path>>>
            """.trimIndent()
        }
    }

    /**
     * Converts existing conversation history to fit cleanly across OpenRouter, Gemini, ChatGPT,
     * Claude, DeepSeek, Grok, Groq, Llama, Qwen, and Mistral without losing context on long threads.
     */
    fun convertHistoryForProvider(
        history: List<WfAiMessage>,
        targetProviderId: AiProviderId,
        targetModel: AiModelDescriptor?,
        newUserMessage: String,
        projectHtml: String,
        projectAssets: List<ProjectAsset>,
        includeProjectContext: Boolean,
        pendingImageBase64: String? = null,
        pendingImageMimeType: String? = null,
        pendingFileName: String? = null,
        pendingFileSnippet: String? = null,
    ): List<ConvertedMessageTurn> {
        val contextBudgetChars = ((targetModel?.contextWindow ?: 64_000) * 2).coerceIn(18_000, 140_000)
        val maxWindowTurns = 16
        val perHistoricalTurnLimit = (contextBudgetChars / maxWindowTurns).coerceIn(1_200, 4_500)

        val validHistory = history.filter { it.content.isNotBlank() && it.status != "ERROR" }
        val trimmedEarlierCount = (validHistory.size - maxWindowTurns).coerceAtLeast(0)
        val recent = validHistory.takeLast(maxWindowTurns)

        val turns = mutableListOf<ConvertedMessageTurn>()
        if (trimmedEarlierCount > 0) {
            turns.add(
                ConvertedMessageTurn(
                    role = "user",
                    content = "[Conversation memory note: $trimmedEarlierCount earlier message(s) omitted to stay within context window. Continue seamlessly from the recent turns below.]",
                ),
            )
        }

        for (msg in recent) {
            val role = if (msg.isUser) "user" else "assistant"
            val text = if (!msg.isUser && msg.providerId != targetProviderId) {
                "[Earlier reply via ${msg.providerId.shortName} (${msg.modelId})]\n${msg.content.take(perHistoricalTurnLimit)}"
            } else {
                msg.content.take(perHistoricalTurnLimit)
            }
            val last = turns.lastOrNull()
            if (last != null && last.role == role && last.imageBase64 == null) {
                turns[turns.lastIndex] = last.copy(content = "${last.content}\n\n$text")
            } else {
                turns.add(ConvertedMessageTurn(role = role, content = text))
            }
        }

        val currentPrompt = buildString {
            append(newUserMessage.trim())
            if (!pendingFileName.isNullOrBlank() && !pendingFileSnippet.isNullOrBlank()) {
                appendLine("\n\n[Attached File: $pendingFileName]:")
                appendLine(pendingFileSnippet.take(12_000))
            }
            if (includeProjectContext && projectHtml.isNotBlank()) {
                appendLine("\n\n[Project Workspace Snapshot]:")
                appendLine("--- index.html ---")
                appendLine(projectHtml.take(24_000))
                val allowedAssets = projectAssets
                    .filter { !it.textContent.isNullOrBlank() && !MultiModelPatchCodec.isSensitiveProjectFile(it.path) }
                    .take(5)
                allowedAssets.forEach { a ->
                    appendLine("--- ${a.path} ---")
                    appendLine(a.textContent.orEmpty().take(4_500))
                }
            }
        }

        turns.add(
            ConvertedMessageTurn(
                role = "user",
                content = currentPrompt,
                imageBase64 = if (targetModel?.supportsVision == true) pendingImageBase64 else null,
                imageMimeType = if (targetModel?.supportsVision == true) pendingImageMimeType else null,
            ),
        )
        return turns
    }

    fun parseAiProgrammerResponse(raw: String, preferArabic: Boolean): ParsedAiOutput {
        val fileRegex = Regex("""<<<FILE:([^\n>]+)>>>\s*([\s\S]*?)<<<END_FILE>>>""")
        val deleteRegex = Regex("""<<<DELETE_FILE:([^\n>]+)>>>""")

        val patches = mutableListOf<AiFilePatch>()
        for (m in fileRegex.findAll(raw)) {
            val cleanPath = m.groupValues[1].trim().removePrefix("./").trimStart('/')
            val body = stripFences(m.groupValues[2].trim())
            if (cleanPath.isNotBlank() && body.isNotBlank() && !MultiModelPatchCodec.isSensitiveProjectFile(cleanPath)) {
                patches.add(AiFilePatch(cleanPath, body))
            }
        }

        val deletes = deleteRegex.findAll(raw)
            .map { it.groupValues[1].trim().removePrefix("./").trimStart('/') }
            .filter { it.isNotBlank() && !MultiModelPatchCodec.isSensitiveProjectFile(it) }
            .distinct()
            .toList()

        if (patches.isEmpty()) {
            val startCode = raw.indexOf("<<<CODE>>>")
            val endCode = raw.indexOf("<<<END_CODE>>>")
            if (startCode >= 0 && endCode > startCode) {
                val html = stripFences(raw.substring(startCode + "<<<CODE>>>".length, endCode).trim())
                if (html.isNotBlank()) patches.add(AiFilePatch("index.html", html))
            }
        }

        val firstMarkerIdx = listOfNotNull(
            raw.indexOf("<<<FILE:").takeIf { it >= 0 },
            raw.indexOf("<<<CODE>>>").takeIf { it >= 0 },
            raw.indexOf("<<<DELETE_FILE:").takeIf { it >= 0 },
        ).minOrNull()

        val explanation = if (firstMarkerIdx != null) {
            raw.substring(0, firstMarkerIdx).trim().ifBlank {
                if (preferArabic) "تم إعداد التعديلات المقترحة للمشروع:" else "Prepared proposed project updates:"
            }
        } else {
            raw.trim()
        }

        return ParsedAiOutput(
            explanation = explanation,
            filePatches = patches,
            deletePaths = deletes,
        )
    }

    private fun stripFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutOpen.removeSuffix("```").trim()
    }

    fun toJsonMessages(turns: List<ConvertedMessageTurn>): JSONArray = JSONArray().apply {
        turns.forEach { t ->
            put(
                JSONObject().apply {
                    put("role", t.role)
                    put("content", t.content)
                    if (!t.imageBase64.isNullOrBlank()) {
                        put("imageBase64", t.imageBase64)
                        put("imageMimeType", t.imageMimeType ?: "image/jpeg")
                    }
                },
            )
        }
    }
}
