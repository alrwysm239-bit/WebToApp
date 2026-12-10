package com.example.ai.gateway

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.WebForgeDatabase
import com.example.data.model.AiFilePatch
import com.example.data.model.ProjectAsset
import com.example.ui.i18n.FallbackEnglishStrings
import com.example.ui.i18n.LocalStrings
import com.example.ui.screens.WebForgeAiScreen
import com.example.ui.screens.WebForgeAiScreenActions
import com.example.ui.theme.WebForgeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiModelAiEngineTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `cross-provider conversion preserves history tags previous providers and blocks sensitive files`() {
        val history = listOf(
            WfAiMessage(
                id = "m1",
                conversationId = "c1",
                userId = "u1",
                isUser = true,
                content = "Build a responsive Arabic landing page",
                providerId = AiProviderId.CHATGPT,
                modelId = "gpt-4o-mini",
            ),
            WfAiMessage(
                id = "m2",
                conversationId = "c1",
                userId = "u1",
                isUser = false,
                content = "Created base layout with hero section.",
                providerId = AiProviderId.CHATGPT,
                modelId = "gpt-4o-mini",
            ),
            WfAiMessage(
                id = "m3",
                conversationId = "c1",
                userId = "u1",
                isUser = false,
                content = "Added RTL navigation bar.",
                providerId = AiProviderId.CLAUDE,
                modelId = "claude-sonnet-4-20250514",
            ),
        )

        val claudeModel = AiCatalogSeed.defaultModels().first { it.providerId == AiProviderId.DEEPSEEK }
        val turns = AiContextBridge.convertHistoryForProvider(
            history = history,
            targetProviderId = AiProviderId.DEEPSEEK,
            targetModel = claudeModel,
            newUserMessage = "Now add a dark theme toggle",
            projectHtml = "<html><body><h1>App</h1></body></html>",
            projectAssets = listOf(
                ProjectAsset(path = "styles.css", mimeType = "text/css", textContent = "body{margin:0}"),
                ProjectAsset(path = ".env", mimeType = "text/plain", textContent = "SECRET=123"),
                ProjectAsset(path = "google-services.json", mimeType = "application/json", textContent = "{}"),
                ProjectAsset(path = "keystore.jks", mimeType = "application/octet-stream", textContent = "bad"),
            ),
            includeProjectContext = true,
        )

        // Two prior assistant messages from different providers merge cleanly into one tagged assistant turn
        assertEquals(3, turns.size)
        assertEquals("user", turns[0].role)
        assertEquals("assistant", turns[1].role)
        assertTrue(turns[1].content.contains("Earlier reply via ChatGPT"))
        assertTrue(turns[1].content.contains("Earlier reply via Claude"))
        assertEquals("user", turns[2].role)
        assertTrue(turns[2].content.contains("--- index.html ---"))
        assertTrue(turns[2].content.contains("--- styles.css ---"))
        assertFalse(turns[2].content.contains("SECRET=123"))
        assertFalse(turns[2].content.contains("google-services.json"))
        assertFalse(turns[2].content.contains("keystore.jks"))
    }

    @Test
    fun `programmer response parser extracts patches and deletes while filtering sensitive paths`() {
        val raw = """
            Updated HTML and CSS, and removed unused script:
            <<<FILE:index.html>>>
            ```html
            <!DOCTYPE html><html><body>Updated</body></html>
            ```
            <<<END_FILE>>>
            <<<FILE:.env>>>
            OPENAI_API_KEY=sk-forbidden
            <<<END_FILE>>>
            <<<DELETE_FILE:legacy/old.js>>>
            <<<DELETE_FILE:app/google-services.json>>>
        """.trimIndent()

        val parsed = AiContextBridge.parseAiProgrammerResponse(raw, preferArabic = false)
        assertEquals(1, parsed.filePatches.size)
        assertEquals("index.html", parsed.filePatches[0].path)
        assertEquals("<!DOCTYPE html><html><body>Updated</body></html>", parsed.filePatches[0].content)
        assertEquals(listOf("legacy/old.js"), parsed.deletePaths)
        assertTrue(parsed.explanation.contains("Updated HTML and CSS"))
    }

    @Test
    fun `patch codec roundtrip and sensitive path checks`() {
        assertTrue(MultiModelPatchCodec.isSensitiveProjectFile(".env"))
        assertTrue(MultiModelPatchCodec.isSensitiveProjectFile("config/.env.production"))
        assertTrue(MultiModelPatchCodec.isSensitiveProjectFile("signing/release.jks"))
        assertTrue(MultiModelPatchCodec.isSensitiveProjectFile("server.pem"))
        assertTrue(MultiModelPatchCodec.isSensitiveProjectFile("private.key"))
        assertTrue(MultiModelPatchCodec.isSensitiveProjectFile("app/google-services.json"))
        assertFalse(MultiModelPatchCodec.isSensitiveProjectFile("src/main.js"))

        val encoded = MultiModelPatchCodec.encodePatches(
            patches = listOf(AiFilePatch("app.js", "console.log('ok')")),
            deletePaths = listOf("temp.css"),
        )
        val (upserts, deletes) = MultiModelPatchCodec.decodePatches(encoded)
        assertEquals(1, upserts.size)
        assertEquals("app.js", upserts[0].path)
        assertEquals("console.log('ok')", upserts[0].content)
        assertEquals(listOf("temp.css"), deletes)
    }

    @Test
    fun `multiModelAiRepository isolates conversations messages and usage logs strictly per user`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WebForgeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MultiModelAiRepository(context, db.multiModelAiDao())
            val convA = repo.createConversation(
                userId = "user_alpha",
                title = "Alpha Chat",
                mode = WebForgeAiMode.GENERAL_CHAT,
                providerId = AiProviderId.CHATGPT,
                modelId = "gpt-4o-mini",
            )
            val convB = repo.createConversation(
                userId = "user_beta",
                title = "Beta Chat",
                mode = WebForgeAiMode.AI_PROGRAMMER,
                providerId = AiProviderId.CLAUDE,
                modelId = "claude-sonnet-4-20250514",
            )

            repo.appendMessage(
                WfAiMessage(
                    id = "msg_a1",
                    conversationId = convA.id,
                    userId = "user_alpha",
                    isUser = true,
                    content = "Private alpha prompt",
                    providerId = AiProviderId.CHATGPT,
                    modelId = "gpt-4o-mini",
                ),
            )
            repo.recordUsageLog(
                userId = "user_alpha",
                conversationId = convA.id,
                providerId = AiProviderId.CHATGPT,
                modelId = "gpt-4o-mini",
                mode = WebForgeAiMode.GENERAL_CHAT,
                tokenInput = 120,
                tokenOutput = 300,
                estimatedCostUsd = 0.002,
                latencyMs = 420,
                status = "OK",
            )

            val alphaConvs = repo.observeConversations("user_alpha").first()
            val betaConvs = repo.observeConversations("user_beta").first()
            assertEquals(listOf(convA.id), alphaConvs.map { it.id })
            assertEquals(listOf(convB.id), betaConvs.map { it.id })

            // Cross-user message query must return empty for user_beta on convA
            assertEquals(1, repo.observeMessages(convA.id, "user_alpha").first().size)
            assertTrue(repo.observeMessages(convA.id, "user_beta").first().isEmpty())

            val usageAlpha = repo.getLocalUsageSummary("user_alpha", AiAdminGatewaySettings())
            val usageBeta = repo.getLocalUsageSummary("user_beta", AiAdminGatewaySettings())
            assertEquals(1, usageAlpha.dailyMessagesUsed)
            assertEquals(420, usageAlpha.dailyTokensUsed)
            assertEquals(0, usageBeta.dailyMessagesUsed)
        } finally {
            db.close()
        }
    }

    @Test
    fun `aiGatewayClient parses SSE stream and enforces Bearer ID token`() = runBlocking {
        var capturedAuthHeader = ""
        val ssePayload = buildString {
            append("event: meta\n")
            append("data: {\"providerId\":\"grok\",\"modelId\":\"grok-3\",\"mode\":\"GENERAL_CHAT\"}\n\n")
            append("event: reasoning\n")
            append("data: {\"text\":\"Checking constraints\"}\n\n")
            append("event: delta\n")
            append("data: {\"text\":\"Hello \"}\n\n")
            append("event: delta\n")
            append("data: {\"text\":\"WebForge!\"}\n\n")
            append("event: done\n")
            append("data: {\"usage\":{\"inputTokens\":12,\"outputTokens\":8,\"estimatedCostUsd\":0.0001},\"quota\":{\"dailyMessagesUsed\":1,\"dailyMessagesLimit\":100,\"dailyTokensUsed\":20,\"dailyTokensLimit\":250000,\"monthlyTokensUsed\":20,\"monthlyTokensLimit\":3000000,\"warningThresholdReached\":false}}\n\n")
        }.toByteArray(Charsets.UTF_8)

        val server = ServerSocket(0)
        val serverThread = thread(start = true) {
            server.use { ss ->
                val socket = ss.accept()
                socket.use { s ->
                    val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                    var line: String?
                    var contentLength = 0
                    while (reader.readLine().also { line = it } != null) {
                        val l = line ?: break
                        if (l.isEmpty()) break
                        if (l.startsWith("Authorization:", ignoreCase = true)) {
                            capturedAuthHeader = l.substringAfter(":").trim()
                        }
                        if (l.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = l.substringAfter(":").trim().toIntOrNull() ?: 0
                        }
                    }
                    if (contentLength > 0) {
                        val buf = CharArray(contentLength)
                        var read = 0
                        while (read < contentLength) {
                            val n = reader.read(buf, read, contentLength - read)
                            if (n <= 0) break
                            read += n
                        }
                    }
                    val out = s.getOutputStream()
                    out.write(
                        (
                            "HTTP/1.1 200 OK\r\n" +
                                "Content-Type: text/event-stream; charset=utf-8\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray(Charsets.US_ASCII),
                    )
                    out.write(ssePayload)
                    out.flush()
                }
            }
        }

        val client = AiGatewayClient(idTokenProvider = { "firebase-id-token-xyz" })
        val events = client.streamChat(
            gatewayUrl = "http://127.0.0.1:${server.localPort}",
            conversationId = "c_sse",
            providerId = AiProviderId.GROK,
            modelId = "grok-3",
            mode = WebForgeAiMode.GENERAL_CHAT,
            systemPrompt = "Be concise",
            turns = listOf(ConvertedMessageTurn(role = "user", content = "Say hi")),
        ).toList()

        serverThread.join(3000)

        assertEquals("Bearer firebase-id-token-xyz", capturedAuthHeader)
        assertTrue(events[0] is GatewayStreamEvent.Meta)
        assertEquals(AiProviderId.GROK, (events[0] as GatewayStreamEvent.Meta).providerId)
        assertTrue(events[1] is GatewayStreamEvent.Reasoning)
        val combinedDelta = events.filterIsInstance<GatewayStreamEvent.Delta>().joinToString("") { it.text }
        assertEquals("Hello WebForge!", combinedDelta)
        val done = events.filterIsInstance<GatewayStreamEvent.Done>().single()
        assertEquals(12, done.inputTokens)
        assertEquals(8, done.outputTokens)
        assertEquals(1, done.usageSummary?.dailyMessagesUsed)
    }

    @Test
    fun `aiGatewayClient checks OpenRouter Worker health, parses chat reply, and blocks paid model on free route`() = runBlocking {
        var capturedRequestJson = ""
        val server = ServerSocket(0)
        val serverThread = thread(start = true) {
            server.use { ss ->
                repeat(2) {
                    val socket = ss.accept()
                    socket.use { s ->
                        val input = s.getInputStream()
                        val headerBuf = java.io.ByteArrayOutputStream()
                        var prev3 = 0
                        var prev2 = 0
                        var prev1 = 0
                        while (true) {
                            val b = input.read()
                            if (b == -1) break
                            headerBuf.write(b)
                            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                                break
                            }
                            prev3 = prev2
                            prev2 = prev1
                            prev1 = b
                        }
                        val headersText = headerBuf.toString(Charsets.US_ASCII.name())
                        val headerLines = headersText.split("\r\n")
                        val firstLine = headerLines.firstOrNull().orEmpty()
                        var contentLength = 0
                        for (h in headerLines) {
                            if (h.startsWith("Content-Length:", ignoreCase = true)) {
                                contentLength = h.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                        }
                        if (contentLength > 0) {
                            val bodyBytes = ByteArray(contentLength)
                            var read = 0
                            while (read < contentLength) {
                                val n = input.read(bodyBytes, read, contentLength - read)
                                if (n <= 0) break
                                read += n
                            }
                            capturedRequestJson = String(bodyBytes, 0, read, Charsets.UTF_8)
                        }
                        val responseJson = if (firstLine.startsWith("GET")) {
                            """{"success":true,"status":"online","service":"WebForge AI","provider":"OpenRouter","defaultModel":"openrouter/free","message":"WebForge AI Worker is running"}"""
                        } else {
                            """{"success":true,"provider":"OpenRouter","model":"nvidia/nemotron-3.5-super-vl:free","reply":"أهلاً بك من OpenRouter!","usage":{"prompt_tokens":14,"completion_tokens":19,"total_tokens":33,"cost":0}}"""
                        }
                        val responseBytes = responseJson.toByteArray(Charsets.UTF_8)
                        val out = s.getOutputStream()
                        out.write(
                            (
                                "HTTP/1.1 200 OK\r\n" +
                                    "Content-Type: application/json; charset=utf-8\r\n" +
                                    "Content-Length: ${responseBytes.size}\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray(Charsets.US_ASCII),
                        )
                        out.write(responseBytes)
                        out.flush()
                    }
                }
            }
        }

        val workerUrl = "http://127.0.0.1:${server.localPort}"
        val client = AiGatewayClient()
        val health = client.checkOpenRouterWorkerHealth(workerUrl)
        assertTrue(health.ok)
        assertEquals(ProviderConnectionStatus.CONNECTED, health.status)
        assertEquals("openrouter/free", health.defaultModel)

        val chatRes = client.sendOpenRouterChat(
            workerUrl = workerUrl,
            modelId = OPENROUTER_DEFAULT_MODEL,
            systemPrompt = "Answer clearly",
            turns = listOf(ConvertedMessageTurn(role = "user", content = "مرحبا")),
            preferArabic = true,
        )
        assertTrue(chatRes.isSuccess)
        val reply = chatRes.getOrThrow()
        assertEquals("أهلاً بك من OpenRouter!", reply.reply)
        assertEquals("nvidia/nemotron-3.5-super-vl:free", reply.model)
        assertEquals(14, reply.inputTokens)
        assertEquals(19, reply.outputTokens)
        val parsedReq = org.json.JSONObject(capturedRequestJson)
        assertEquals("openrouter/free", parsedReq.getString("model"))

        // Paid model blocked locally before network call
        val blockedPaid = client.sendOpenRouterChat(
            workerUrl = workerUrl,
            modelId = "openai/gpt-4o",
            systemPrompt = "",
            turns = listOf(ConvertedMessageTurn(role = "user", content = "Hi")),
            preferArabic = false,
        )
        assertTrue(blockedPaid.isFailure)
        val ex = blockedPaid.exceptionOrNull() as OpenRouterHttpException
        assertEquals(403, ex.httpStatus)
        assertEquals("PAID_MODEL_FORBIDDEN", ex.code)

        serverThread.join(3000)
    }

    @Test
    fun `openRouter errors redact secrets and handle 401 429 500 cleanly`() = runBlocking {
        for ((code, body) in listOf(
            401 to """{"error":"Unauthorized sk-or-v1-secret1234567890"}""",
            429 to """{"error":"Rate limit reached"}""",
            500 to """{"error":"Upstream error"}""",
        )) {
            val server = ServerSocket(0)
            val t = thread(start = true) {
                server.use { ss ->
                    val s = ss.accept()
                    s.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        var contentLength = 0
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val l = line ?: break
                            if (l.isEmpty()) break
                            if (l.startsWith("Content-Length:", ignoreCase = true)) {
                                contentLength = l.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                        }
                        if (contentLength > 0) reader.read(CharArray(contentLength))
                        val out = sock.getOutputStream()
                        out.write(
                            (
                                "HTTP/1.1 $code Error\r\n" +
                                    "Content-Type: application/json\r\n" +
                                    "Connection: close\r\n\r\n" +
                                    body
                                ).toByteArray(Charsets.UTF_8),
                        )
                        out.flush()
                    }
                }
            }
            val client = AiGatewayClient()
            val res = client.sendOpenRouterChat(
                workerUrl = "http://127.0.0.1:${server.localPort}",
                modelId = OPENROUTER_DEFAULT_MODEL,
                systemPrompt = "",
                turns = listOf(ConvertedMessageTurn(role = "user", content = "Test")),
                preferArabic = false,
            )
            t.join(2000)
            assertTrue(res.isFailure)
            val err = res.exceptionOrNull() as OpenRouterHttpException
            assertEquals(code, err.httpStatus)
            assertFalse(err.message.contains("sk-or-v1-secret1234567890"))
        }
    }

    @Test
    fun `availableProvidersForUser hides unconfigured providers and allows connected openrouter free`() {
        val defaultState = WebForgeAiWorkspaceState()
        val available = defaultState.availableProvidersForUser()
        assertEquals(listOf(AiProviderId.OPENROUTER), available.map { it.id })
        assertEquals(
            listOf(OPENROUTER_DEFAULT_MODEL),
            defaultState.availableModelsForProvider(AiProviderId.OPENROUTER).map { it.modelId },
        )
        assertTrue(defaultState.availableModelsForProvider(AiProviderId.CHATGPT).isEmpty())
        assertTrue(defaultState.availableModelsForProvider(AiProviderId.CLAUDE).isEmpty())
    }

    @Test
    fun `repository checkAndReserveQuota blocks rapid spam cooldown and enforces daily limit`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WebForgeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MultiModelAiRepository(context, db.multiModelAiDao())
            val settings = AiAdminGatewaySettings(dailyUserMessageLimit = 1, monthlyUserMessageLimit = 5, rateLimitPerMinute = 5)
            val first = repo.checkAndReserveQuota("user_q", settings, "Hello", preferArabic = false)
            assertTrue(first.allowed)

            repo.recordUsageLog(
                userId = "user_q",
                conversationId = "c1",
                providerId = AiProviderId.OPENROUTER,
                modelId = "nvidia/nemotron-3.5-super-vl:free",
                mode = WebForgeAiMode.GENERAL_CHAT,
                tokenInput = 10,
                tokenOutput = 15,
                estimatedCostUsd = 0.0,
                latencyMs = 120,
                status = "OK",
            )

            val spamCheck = repo.checkAndReserveQuota("user_q", settings, "Fast repeat", preferArabic = false)
            assertFalse(spamCheck.allowed)
            assertTrue(spamCheck.code == "COOLDOWN_SPAM" || spamCheck.code == "DAILY_QUOTA_EXCEEDED")

            val summary = repo.getLocalUsageSummary("user_q", settings)
            assertEquals(1, summary.dailyMessagesUsed)
            assertEquals(1, summary.monthlyRequestsUsed)
            assertEquals("nvidia/nemotron-3.5-super-vl:free", summary.lastUsedModel)
            assertEquals(1, summary.recentLogs.size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `aiProgrammer system prompt covers all requested stacks cleanly`() {
        val prompt = AiContextBridge.buildSystemPrompt(
            mode = WebForgeAiMode.AI_PROGRAMMER,
            attachedProjectName = "ShopApp",
            preferArabic = true,
        )
        for (tech in listOf("HTML", "CSS", "JavaScript", "TypeScript", "React", "Node.js", "Python", "Kotlin", "Java", "YAML", "GitHub Actions", "Firebase", "Supabase", "Capacitor")) {
            assertTrue("Missing $tech in AI Programmer prompt", prompt.contains(tech, ignoreCase = true))
        }
    }

    @Test
    fun `webForgeAiScreen keeps bottom composer and toolbar visible inside compact viewport`() {
        val sampleState = WebForgeAiWorkspaceState(
            isSignedIn = true,
            userId = "u_ui_test",
            messages = listOf(
                WfAiMessage(
                    id = "m_u1",
                    conversationId = "c_ui",
                    userId = "u_ui_test",
                    isUser = true,
                    content = "هلا",
                    providerId = AiProviderId.OPENROUTER,
                    modelId = OPENROUTER_DEFAULT_MODEL,
                ),
                WfAiMessage(
                    id = "m_a1",
                    conversationId = "c_ui",
                    userId = "u_ui_test",
                    isUser = false,
                    content = "كيف يمكنني مساعدتك اليوم؟ أنا WebForge، مساعد ذكي ومتعدد الاستخدامات. يمكنني الإجابة عن أسئلة عامة، كتابة النصوص، الترجمة، التحليل، أو أي موضوع آخر يناسبك.\n\nما الذي تحتاجه؟",
                    providerId = AiProviderId.OPENROUTER,
                    modelId = "nvidia/nemotron-3.5-super-vl:free",
                ),
            ),
        )
        val noopActions = WebForgeAiScreenActions(
            onBack = {},
            onSignInGoogle = {},
            onSelectProvider = {},
            onSelectModel = {},
            onSelectMode = {},
            onDismissSwitchNotice = {},
            onNewConversation = {},
            onSelectConversation = {},
            onRenameConversation = { _, _ -> },
            onDeleteConversation = {},
            onAttachActiveProject = {},
            onAttachSavedProject = { _, _ -> },
            onDetachProject = {},
            onSendMessage = {},
            onStopGeneration = {},
            onRetryLast = {},
            onRegenerateLast = {},
            onPickGalleryImage = {},
            onTakeCameraPhoto = {},
            onPickDocument = {},
            onStartVoiceInput = {},
            onClearAttachments = {},
            onCopyText = {},
            onSaveCodeSnippet = { _, _ -> },
            onToggleReadAloud = { _, _ -> },
            onComputeDiffs = { emptyMap() },
            onApplyPatches = { _, _ -> },
            onRollbackLastPatch = {},
            onOpenAdminDashboard = {},
        )

        composeRule.setContent {
            WebForgeTheme {
                CompositionLocalProvider(LocalStrings provides FallbackEnglishStrings) {
                    Box(modifier = Modifier.size(width = 360.dp, height = 420.dp)) {
                        WebForgeAiScreen(
                            state = sampleState,
                            activeProjectName = "TestApp",
                            activeProjectHtml = "<html></html>",
                            savedProjects = emptyList(),
                            hasPrePatchBackup = false,
                            speakingMessageId = null,
                            actions = noopActions,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("wf_attach_image_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("wf_attach_camera_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("wf_attach_file_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("wf_voice_input_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("wf_ai_prompt_input").assertIsDisplayed()
        composeRule.onNodeWithTag("wf_ai_send_stop_btn").assertIsDisplayed()
    }
}
