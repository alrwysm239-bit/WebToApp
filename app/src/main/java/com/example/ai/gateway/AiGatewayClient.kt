package com.example.ai.gateway

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface GatewayStreamEvent {
    data class Meta(val providerId: AiProviderId, val modelId: String, val mode: WebForgeAiMode) : GatewayStreamEvent
    data class Reasoning(val text: String) : GatewayStreamEvent
    data class Delta(val text: String) : GatewayStreamEvent
    data class Done(
        val inputTokens: Int,
        val outputTokens: Int,
        val estimatedCostUsd: Double,
        val usageSummary: AiUserUsageSummary?,
    ) : GatewayStreamEvent
    data class Error(val code: String, val message: String) : GatewayStreamEvent
}

data class GatewayCatalogPayload(
    val settings: AiAdminGatewaySettings,
    val providers: List<AiProviderConfig>,
    val models: List<AiModelDescriptor>,
    val errorLogs: List<GatewayErrorLogItem> = emptyList(),
    val providerTotals: List<ProviderUsageBucket> = emptyList(),
)

data class OpenRouterWorkerHealth(
    val ok: Boolean,
    val status: ProviderConnectionStatus,
    val provider: String,
    val defaultModel: String,
    val message: String,
    val latencyMs: Long,
)

data class OpenRouterChatReply(
    val provider: String,
    val model: String,
    val reply: String,
    val inputTokens: Int,
    val outputTokens: Int,
)

data class GeminiDiscoveryPayload(
    val ok: Boolean,
    val status: ProviderConnectionStatus,
    val models: List<AiModelDescriptor>,
    val isLegacyFixedProxy: Boolean = false,
    val detectedProxyModel: String = "",
    val latencyMs: Long = 0L,
    val message: String = "",
)

class OpenRouterHttpException(
    val httpStatus: Int,
    val code: String,
    override val message: String,
) : IOException(message)

/**
 * Pure client-side HTTP/SSE gateway caller.
 * ZERO provider API keys reside in Android; every call routes either through the active
 * OpenRouter Cloudflare Worker (https://webforge-ai.alrwysm239.workers.dev) or the admin gateway
 * with Firebase Auth ID token (`Authorization: Bearer <idToken>`).
 */
class AiGatewayClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build(),
    private val idTokenProvider: suspend () -> String? = {
        runCatching { Firebase.auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
    },
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().removeSuffix("/").ifBlank { com.example.ai.GeminiConfig.DEFAULT_PROXY_URL }

    private fun normalizeWorkerUrl(raw: String): String =
        raw.trim().removeSuffix("/").ifBlank { OPENROUTER_WORKER_URL }

    suspend fun checkOpenRouterWorkerHealth(
        workerUrl: String = OPENROUTER_WORKER_URL,
    ): OpenRouterWorkerHealth = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val target = normalizeWorkerUrl(workerUrl)
        val req = Request.Builder()
            .url(target)
            .header("Accept", "application/json")
            .get()
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val latency = System.currentTimeMillis() - started
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                val success = obj?.optBoolean("success", false) == true
                val statusStr = obj?.optString("status").orEmpty()
                val provider = obj?.optString("provider").orEmpty().ifBlank { "OpenRouter" }
                val defaultModel = obj?.optString("defaultModel").orEmpty().ifBlank { OPENROUTER_DEFAULT_MODEL }
                val msg = AiFreeRouteGuard.sanitizeSecretText(
                    obj?.optString("message").orEmpty().ifBlank { "HTTP ${res.code}" },
                )
                if (res.isSuccessful && success && statusStr.equals("online", ignoreCase = true)) {
                    OpenRouterWorkerHealth(
                        ok = true,
                        status = ProviderConnectionStatus.CONNECTED,
                        provider = provider,
                        defaultModel = defaultModel,
                        message = msg,
                        latencyMs = latency,
                    )
                } else {
                    OpenRouterWorkerHealth(
                        ok = false,
                        status = ProviderConnectionStatus.ERROR,
                        provider = provider,
                        defaultModel = defaultModel,
                        message = msg,
                        latencyMs = latency,
                    )
                }
            }
        }.getOrElse { err ->
            OpenRouterWorkerHealth(
                ok = false,
                status = ProviderConnectionStatus.ERROR,
                provider = "OpenRouter",
                defaultModel = OPENROUTER_DEFAULT_MODEL,
                message = AiFreeRouteGuard.sanitizeSecretText(err.localizedMessage ?: "Worker unreachable"),
                latencyMs = System.currentTimeMillis() - started,
            )
        }
    }

    suspend fun fetchOpenRouterFreeModels(
        modelsEndpointUrl: String = "https://openrouter.ai/api/v1/models",
    ): List<AiModelDescriptor> = withContext(Dispatchers.IO) {
        val autoRouter = AiCatalogSeed.defaultModels().first { it.providerId == AiProviderId.OPENROUTER }
        val req = Request.Builder()
            .url(modelsEndpointUrl)
            .header("Accept", "application/json")
            .get()
            .build()
        runCatching {
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use listOf(autoRouter)
                val raw = res.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("data") ?: return@use listOf(autoRouter)
                val discovered = mutableListOf<AiModelDescriptor>()
                val seen = hashSetOf(OPENROUTER_DEFAULT_MODEL)
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val id = m.optString("id").trim()
                    if (id.isBlank() || !id.endsWith(":free", ignoreCase = true) || !seen.add(id)) continue
                    val arch = m.optJSONObject("architecture")
                    val modalities = arch?.optJSONArray("input_modalities")
                    var supportsVision = false
                    if (modalities != null) {
                        for (k in 0 until modalities.length()) {
                            if (modalities.optString(k).equals("image", ignoreCase = true)) {
                                supportsVision = true
                            }
                        }
                    }
                    val paramsArr = m.optJSONArray("supported_parameters")
                    var supportsReasoning = id.contains("thinking", ignoreCase = true) ||
                        id.contains("reason", ignoreCase = true) ||
                        id.contains("r1", ignoreCase = true)
                    if (paramsArr != null) {
                        for (k in 0 until paramsArr.length()) {
                            if (paramsArr.optString(k).equals("reasoning", ignoreCase = true)) {
                                supportsReasoning = true
                            }
                        }
                    }
                    val topProv = m.optJSONObject("top_provider")
                    discovered.add(
                        AiModelDescriptor(
                            id = "openrouter:$id",
                            providerId = AiProviderId.OPENROUTER,
                            modelId = id,
                            displayName = m.optString("name").trim().ifBlank { id },
                            isEnabled = true,
                            isDefault = false,
                            isFreeTier = true,
                            supportsStreaming = false,
                            supportsVision = supportsVision,
                            supportsCodeTools = true,
                            supportsReasoning = supportsReasoning,
                            contextWindow = m.optInt("context_length", 32_768).takeIf { it > 0 } ?: 32_768,
                            maxOutputTokens = topProv?.optInt("max_completion_tokens", 8_192)?.takeIf { it > 0 } ?: 8_192,
                            inputCostPer1M = 0.0,
                            outputCostPer1M = 0.0,
                            tier = AiModelTier.FREE,
                            isAutoRouter = false,
                            isVerifiedLive = true,
                        ),
                    )
                }
                listOf(autoRouter) + discovered
            }
        }.getOrElse { listOf(autoRouter) }
    }

    suspend fun checkAndDiscoverGemini(
        proxyUrl: String = com.example.ai.GeminiConfig.resolveProxyUrl(),
        probeLegacyFallback: Boolean = true,
    ): GeminiDiscoveryPayload {
        val res = com.example.ai.GeminiRest.fetchAvailableModels(
            proxyUrlInput = proxyUrl,
            probeLegacyFallback = probeLegacyFallback,
        )
        if (!res.ok || res.models.isEmpty()) {
            return GeminiDiscoveryPayload(
                ok = false,
                status = ProviderConnectionStatus.ERROR,
                models = emptyList(),
                isLegacyFixedProxy = res.isLegacyFixedProxy,
                detectedProxyModel = res.detectedProxyModel,
                latencyMs = res.latencyMs,
                message = AiFreeRouteGuard.sanitizeSecretText(res.message),
            )
        }
        val autoDescriptor = AiModelDescriptor(
            id = "gemini:$AUTO_MODEL_ID",
            providerId = AiProviderId.GEMINI,
            modelId = AUTO_MODEL_ID,
            displayName = "Auto (Best Available Gemini)",
            isEnabled = true,
            isDefault = true,
            isFreeTier = false,
            supportsStreaming = true,
            supportsVision = true,
            supportsCodeTools = true,
            supportsReasoning = true,
            contextWindow = res.models.maxOfOrNull { it.inputTokenLimit } ?: 1_048_576,
            maxOutputTokens = res.models.maxOfOrNull { it.outputTokenLimit } ?: 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
            isAutoRouter = true,
            isVerifiedLive = true,
            availabilityNote = if (res.isLegacyFixedProxy && res.detectedProxyModel.isNotBlank()) {
                "Proxy v4 → ${res.detectedProxyModel}"
            } else {
                ""
            },
        )
        val descriptors = res.models.map { gm ->
            AiModelDescriptor(
                id = "gemini:${gm.modelId}",
                providerId = AiProviderId.GEMINI,
                modelId = gm.modelId,
                displayName = gm.displayName,
                isEnabled = true,
                isDefault = gm.isDefault,
                isFreeTier = false,
                supportsStreaming = true,
                supportsVision = gm.supportsVision,
                supportsCodeTools = true,
                supportsReasoning = gm.supportsReasoning,
                contextWindow = gm.inputTokenLimit,
                maxOutputTokens = gm.outputTokenLimit,
                tier = AiModelTier.GEMINI_API_PLAN,
                isAutoRouter = false,
                isVerifiedLive = gm.isVerifiedLive,
                availabilityNote = if (res.isLegacyFixedProxy && res.detectedProxyModel.isNotBlank() && gm.modelId != res.detectedProxyModel) {
                    "Proxy v4 routes via ${res.detectedProxyModel}"
                } else {
                    ""
                },
            )
        }
        return GeminiDiscoveryPayload(
            ok = true,
            status = ProviderConnectionStatus.CONNECTED,
            models = listOf(autoDescriptor) + descriptors,
            isLegacyFixedProxy = res.isLegacyFixedProxy,
            detectedProxyModel = res.detectedProxyModel,
            latencyMs = res.latencyMs,
            message = AiFreeRouteGuard.sanitizeSecretText(res.message),
        )
    }

    suspend fun sendOpenRouterChat(
        workerUrl: String = OPENROUTER_WORKER_URL,
        modelId: String = OPENROUTER_DEFAULT_MODEL,
        systemPrompt: String,
        turns: List<ConvertedMessageTurn>,
        preferArabic: Boolean = false,
    ): Result<OpenRouterChatReply> = withContext(Dispatchers.IO) {
        val cleanModel = modelId.trim().ifBlank { OPENROUTER_DEFAULT_MODEL }
        if (!AiFreeRouteGuard.isAllowedFreeOpenRouterModel(cleanModel)) {
            return@withContext Result.failure(
                OpenRouterHttpException(
                    httpStatus = 403,
                    code = "PAID_MODEL_FORBIDDEN",
                    message = if (preferArabic) {
                        "لا يُسمح باستخدام نموذج مدفوع ($cleanModel) عبر المسار المجاني openrouter/free."
                    } else {
                        "Paid model ($cleanModel) cannot be routed through the free openrouter/free Worker path."
                    },
                ),
            )
        }

        val target = normalizeWorkerUrl(workerUrl)
        val messagesArray = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    JSONObject()
                        .put("role", "system")
                        .put("content", systemPrompt),
                )
            }
            turns.forEach { t ->
                if (t.content.isNotBlank()) {
                    put(
                        JSONObject()
                            .put("role", if (t.role == "assistant") "assistant" else "user")
                            .put("content", t.content),
                    )
                }
            }
        }
        val payload = JSONObject()
            .put("model", cleanModel)
            .put("messages", messagesArray)

        val req = Request.Builder()
            .url(target)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()

                if (!res.isSuccessful) {
                    val serverErr = obj?.optJSONObject("error")?.optString("message")
                        ?.ifBlank { null }
                        ?: obj?.optString("error")?.ifBlank { null }
                        ?: obj?.optString("message")?.ifBlank { null }
                        ?: "HTTP ${res.code}"
                    val safeServerErr = AiFreeRouteGuard.sanitizeSecretText(serverErr)
                    val friendly = mapHttpError(res.code, safeServerErr, preferArabic)
                    throw OpenRouterHttpException(res.code, "HTTP_${res.code}", friendly)
                }

                if (obj == null) {
                    throw OpenRouterHttpException(
                        res.code,
                        "INVALID_RESPONSE",
                        if (preferArabic) "استجابة غير صالحة من الخادم." else "Invalid JSON response from Worker.",
                    )
                }

                if (!obj.optBoolean("success", false)) {
                    val errText = AiFreeRouteGuard.sanitizeSecretText(
                        obj.optJSONObject("error")?.optString("message")
                            ?.ifBlank { null }
                            ?: obj.optString("error").ifBlank { null }
                            ?: obj.optString("message").ifBlank { "OpenRouter error" },
                    )
                    throw OpenRouterHttpException(502, "OPENROUTER_ERROR", errText)
                }

                val reply = obj.optString("reply").trim()
                if (reply.isEmpty()) {
                    throw OpenRouterHttpException(
                        502,
                        "EMPTY_REPLY",
                        if (preferArabic) "أعاد OpenRouter رداً فارغاً. حاول مرة أخرى." else "OpenRouter returned an empty reply. Please retry.",
                    )
                }

                val usageObj = obj.optJSONObject("usage")
                val inTok = usageObj?.optInt("prompt_tokens", 0) ?: 0
                val outTok = usageObj?.optInt("completion_tokens", 0) ?: 0
                OpenRouterChatReply(
                    provider = obj.optString("provider").ifBlank { "OpenRouter" },
                    model = obj.optString("model").ifBlank { cleanModel },
                    reply = reply,
                    inputTokens = inTok,
                    outputTokens = outTok,
                )
            }
        }
    }

    private fun mapHttpError(statusCode: Int, serverDetail: String, preferArabic: Boolean): String {
        return when (statusCode) {
            401 -> if (preferArabic) "خطأ مصادقة (401): تحقق من تسجيل الدخول أو صلاحية الخادم. ($serverDetail)" else "Unauthorized (401): Verify authentication or Worker credentials. ($serverDetail)"
            403 -> if (preferArabic) "وصول مرفوض (403): الطلب غير مسموح به. ($serverDetail)" else "Forbidden (403): Request blocked by policy. ($serverDetail)"
            429 -> if (preferArabic) "تجاوز حد الطلبات (429): انتظر لحظة ثم أعد المحاولة. ($serverDetail)" else "Rate limit exceeded (429): Please wait a moment and retry. ($serverDetail)"
            in 500..599 -> if (preferArabic) "خطأ في الخادم ($statusCode): $serverDetail" else "Server error ($statusCode): $serverDetail"
            else -> serverDetail
        }
    }

    fun streamChat(
        gatewayUrl: String,
        conversationId: String,
        providerId: AiProviderId,
        modelId: String,
        mode: WebForgeAiMode,
        systemPrompt: String,
        turns: List<ConvertedMessageTurn>,
        temperature: Float = 0.6f,
        maxTokens: Int = 8192,
    ): Flow<GatewayStreamEvent> = callbackFlow {
        val token = idTokenProvider()
        if (token.isNullOrBlank()) {
            trySend(GatewayStreamEvent.Error("AUTH_REQUIRED", "Sign in with Google to use WebForge AI."))
            close()
            return@callbackFlow
        }

        val url = "${normalizeBaseUrl(gatewayUrl)}/api/ai/chat/stream"
        val payload = JSONObject().apply {
            put("conversationId", conversationId)
            put("providerId", providerId.id)
            put("modelId", modelId)
            put("mode", mode.wireValue)
            put("systemPrompt", systemPrompt)
            put("temperature", temperature.toDouble())
            put("maxTokens", maxTokens)
            put("messages", AiContextBridge.toJsonMessages(turns))
        }

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        var call: Call? = null
        try {
            call = httpClient.newCall(req)
            val response = call.execute()
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                val errJson = runCatching { JSONObject(errBody).optJSONObject("error") }.getOrNull()
                val code = errJson?.optString("code").orEmpty().ifBlank { "HTTP_${response.code}" }
                val msg = errJson?.optString("message").orEmpty()
                    .ifBlank { "Gateway request failed (HTTP ${response.code})" }
                trySend(GatewayStreamEvent.Error(code, msg))
                close()
                return@callbackFlow
            }

            val body = response.body
            if (body == null) {
                trySend(GatewayStreamEvent.Error("EMPTY_STREAM", "Empty response stream from gateway."))
                close()
                return@callbackFlow
            }

            body.source().use { source ->
                var currentEvent = "message"
                val dataBuf = StringBuilder()
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.isEmpty() -> {
                            val rawJson = dataBuf.toString().trim()
                            dataBuf.clear()
                            if (rawJson.isNotEmpty()) {
                                dispatchSseJson(currentEvent, rawJson, ::trySend)
                            }
                            currentEvent = "message"
                        }
                        line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> {
                            if (dataBuf.isNotEmpty()) dataBuf.append('\n')
                            dataBuf.append(line.removePrefix("data:").trimStart())
                        }
                    }
                }
                if (dataBuf.isNotEmpty()) {
                    dispatchSseJson(currentEvent, dataBuf.toString().trim(), ::trySend)
                }
            }
        } catch (e: CancellationException) {
            call?.cancel()
            throw e
        } catch (e: IOException) {
            trySend(GatewayStreamEvent.Error("NETWORK_ERROR", e.localizedMessage ?: "Network connection error"))
        } catch (e: Throwable) {
            trySend(GatewayStreamEvent.Error("CLIENT_ERROR", e.localizedMessage ?: "Unexpected streaming error"))
        } finally {
            close()
        }

        awaitClose {
            call?.cancel()
        }
    }.flowOn(Dispatchers.IO)

    private fun dispatchSseJson(
        event: String,
        rawJson: String,
        emit: (GatewayStreamEvent) -> Any,
    ) {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        when (event) {
            "meta" -> emit(
                GatewayStreamEvent.Meta(
                    providerId = AiProviderId.fromId(obj.optString("providerId")),
                    modelId = obj.optString("modelId"),
                    mode = WebForgeAiMode.fromWire(obj.optString("mode")),
                ),
            )
            "reasoning" -> {
                val txt = obj.optString("text")
                if (txt.isNotEmpty()) emit(GatewayStreamEvent.Reasoning(txt))
            }
            "delta" -> {
                val txt = obj.optString("text")
                if (txt.isNotEmpty()) emit(GatewayStreamEvent.Delta(txt))
            }
            "done" -> {
                val usage = obj.optJSONObject("usage")
                val quotaObj = obj.optJSONObject("quota")
                emit(
                    GatewayStreamEvent.Done(
                        inputTokens = usage?.optInt("inputTokens", 0) ?: 0,
                        outputTokens = usage?.optInt("outputTokens", 0) ?: 0,
                        estimatedCostUsd = usage?.optDouble("estimatedCostUsd", 0.0) ?: 0.0,
                        usageSummary = quotaObj?.let(::parseUsageSummary),
                    ),
                )
            }
            "error" -> emit(
                GatewayStreamEvent.Error(
                    code = obj.optString("code", "GATEWAY_ERROR"),
                    message = obj.optString("message", "Provider error"),
                ),
            )
        }
    }

    suspend fun fetchPublicCatalog(gatewayUrl: String): Result<GatewayCatalogPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${normalizeBaseUrl(gatewayUrl)}/api/ai/catalog")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException("Catalog fetch failed (HTTP ${res.code})")
                }
                parseCatalogJson(JSONObject(raw), gatewayUrl)
            }
        }
    }

    suspend fun fetchUsageSummary(gatewayUrl: String): Result<AiUserUsageSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val token = idTokenProvider() ?: throw IllegalStateException("Authentication required.")
            val req = Request.Builder()
                .url("${normalizeBaseUrl(gatewayUrl)}/api/ai/usage")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException("Usage fetch failed (HTTP ${res.code})")
                }
                parseUsageSummary(JSONObject(raw))
            }
        }
    }

    suspend fun fetchAdminConfig(gatewayUrl: String): Result<GatewayCatalogPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val token = idTokenProvider() ?: throw IllegalStateException("Admin sign-in required.")
            val req = Request.Builder()
                .url("${normalizeBaseUrl(gatewayUrl)}/api/ai/admin/config")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
                    throw IllegalStateException(msg?.ifBlank { null } ?: "Admin config fetch failed (HTTP ${res.code})")
                }
                parseCatalogJson(JSONObject(raw), gatewayUrl)
            }
        }
    }

    suspend fun saveAdminProviderUpdate(
        gatewayUrl: String,
        settings: AiAdminGatewaySettings,
        providers: List<AiProviderConfig>,
        writeOnlyKeys: Map<AiProviderId, String> = emptyMap(),
        clearKeyIds: Set<AiProviderId> = emptySet(),
    ): Result<GatewayCatalogPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val token = idTokenProvider() ?: throw IllegalStateException("Admin sign-in required.")
            val body = JSONObject().apply {
                put(
                    "settings",
                    JSONObject().apply {
                        put("multiModelEnabled", settings.multiModelEnabled)
                        put("emergencyStop", settings.emergencyStop)
                        put("defaultProviderId", settings.defaultProviderId.id)
                        put("defaultModelId", settings.defaultModelId)
                        put("dailyUserMessageLimit", settings.dailyUserMessageLimit)
                        put("dailyUserTokenLimit", settings.dailyUserTokenLimit)
                        put("monthlyUserTokenLimit", settings.monthlyUserTokenLimit)
                        put("globalDailyTokenLimit", settings.globalDailyTokenLimit)
                        put("quotaWarningPercent", settings.quotaWarningPercent)
                        put("rateLimitPerMinute", settings.rateLimitPerMinute)
                    },
                )
                put(
                    "providers",
                    JSONArray().apply {
                        providers.forEach { p ->
                            put(
                                JSONObject().apply {
                                    put("id", p.id.id)
                                    put("isEnabled", p.isEnabled)
                                    put("useResponsesApi", p.useResponsesApi)
                                    val newKey = writeOnlyKeys[p.id]?.trim().orEmpty()
                                    if (newKey.isNotEmpty()) {
                                        put("apiKey", newKey)
                                    } else if (p.id in clearKeyIds) {
                                        put("clearApiKey", true)
                                    }
                                },
                            )
                        }
                    },
                )
            }
            val req = Request.Builder()
                .url("${normalizeBaseUrl(gatewayUrl)}/api/ai/admin/config")
                .header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
                    throw IllegalStateException(msg?.ifBlank { null } ?: "Admin save failed (HTTP ${res.code})")
                }
                val root = JSONObject(raw)
                val configObj = root.optJSONObject("config") ?: root
                parseCatalogJson(configObj, gatewayUrl)
            }
        }
    }

    suspend fun upsertAdminModel(
        gatewayUrl: String,
        model: AiModelDescriptor,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = idTokenProvider() ?: throw IllegalStateException("Admin sign-in required.")
            val payload = JSONObject().put(
                "model",
                JSONObject().apply {
                    put("providerId", model.providerId.id)
                    put("modelId", model.modelId)
                    put("displayName", model.displayName)
                    put("isEnabled", model.isEnabled)
                    put("isDefault", model.isDefault)
                    put("supportsStreaming", model.supportsStreaming)
                    put("supportsVision", model.supportsVision)
                    put("supportsCodeTools", model.supportsCodeTools)
                    put("supportsReasoning", model.supportsReasoning)
                    put("useResponsesApi", model.useResponsesApi)
                    put("contextWindow", model.contextWindow)
                    put("maxOutputTokens", model.maxOutputTokens)
                    put("inputCostPer1M", model.inputCostPer1M)
                    put("outputCostPer1M", model.outputCostPer1M)
                },
            )
            val req = Request.Builder()
                .url("${normalizeBaseUrl(gatewayUrl)}/api/ai/admin/models")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    throw IllegalStateException("Model update failed (HTTP ${res.code})")
                }
            }
        }
    }

    suspend fun testProviderConnection(
        gatewayUrl: String,
        providerId: AiProviderId,
        modelId: String? = null,
        candidateApiKey: String? = null,
    ): GatewayTestResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val token = idTokenProvider()
        if (token.isNullOrBlank()) {
            return@withContext GatewayTestResult(
                ok = false,
                providerId = providerId,
                status = ProviderConnectionStatus.ERROR,
                latencyMs = 0L,
                message = "Sign in as Admin first to test provider connection.",
            )
        }
        val payload = JSONObject().apply {
            put("providerId", providerId.id)
            if (!modelId.isNullOrBlank()) put("modelId", modelId)
            if (!candidateApiKey.isNullOrBlank()) put("apiKey", candidateApiKey.trim())
        }
        val req = Request.Builder()
            .url("${normalizeBaseUrl(gatewayUrl)}/api/ai/admin/test-provider")
            .header("Authorization", "Bearer $token")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
                GatewayTestResult(
                    ok = obj.optBoolean("ok", false),
                    providerId = providerId,
                    status = ProviderConnectionStatus.fromWire(obj.optString("status")),
                    latencyMs = obj.optLong("latencyMs", System.currentTimeMillis() - started),
                    message = obj.optString("message").ifBlank { "HTTP ${res.code}" },
                )
            }
        }.getOrElse { err ->
            GatewayTestResult(
                ok = false,
                providerId = providerId,
                status = ProviderConnectionStatus.ERROR,
                latencyMs = System.currentTimeMillis() - started,
                message = err.localizedMessage ?: "Gateway unreachable",
            )
        }
    }

    private fun parseUsageSummary(obj: JSONObject): AiUserUsageSummary {
        val buckets = mutableListOf<ProviderUsageBucket>()
        val byProv = obj.optJSONObject("byProvider")
        if (byProv != null) {
            val keys = byProv.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val b = byProv.optJSONObject(k) ?: continue
                buckets.add(
                    ProviderUsageBucket(
                        providerId = k,
                        requests = b.optInt("requests", 0),
                        tokens = b.optLong("tokens", 0L),
                        costUsd = b.optDouble("costUsd", 0.0),
                    ),
                )
            }
        }
        return AiUserUsageSummary(
            dailyMessagesUsed = obj.optInt("dailyMessagesUsed", 0),
            dailyMessagesLimit = obj.optInt("dailyMessagesLimit", 100),
            dailyTokensUsed = obj.optInt("dailyTokensUsed", 0),
            dailyTokensLimit = obj.optInt("dailyTokensLimit", 250_000),
            monthlyTokensUsed = obj.optInt("monthlyTokensUsed", 0),
            monthlyTokensLimit = obj.optInt("monthlyTokensLimit", 3_000_000),
            warningThresholdReached = obj.optBoolean("warningThresholdReached", false),
            byProvider = buckets,
        )
    }

    private fun parseCatalogJson(root: JSONObject, gatewayUrl: String): GatewayCatalogPayload {
        val settingsObj = root.optJSONObject("settings")
        val limitsObj = root.optJSONObject("limits")
        val settings = AiAdminGatewaySettings(
            multiModelEnabled = settingsObj?.optBoolean("multiModelEnabled")
                ?: root.optBoolean("multiModelEnabled", true),
            emergencyStop = settingsObj?.optBoolean("emergencyStop")
                ?: root.optBoolean("emergencyStop", false),
            gatewayUrl = gatewayUrl,
            defaultProviderId = AiProviderId.fromId(
                settingsObj?.optString("defaultProviderId") ?: root.optString("defaultProviderId", "chatgpt"),
            ),
            defaultModelId = (settingsObj?.optString("defaultModelId") ?: root.optString("defaultModelId"))
                .ifBlank { "gpt-4o-mini" },
            dailyUserMessageLimit = settingsObj?.optInt("dailyUserMessageLimit")
                ?: limitsObj?.optInt("dailyUserMessageLimit") ?: 100,
            dailyUserTokenLimit = settingsObj?.optInt("dailyUserTokenLimit")
                ?: limitsObj?.optInt("dailyUserTokenLimit") ?: 250_000,
            monthlyUserTokenLimit = settingsObj?.optInt("monthlyUserTokenLimit")
                ?: limitsObj?.optInt("monthlyUserTokenLimit") ?: 3_000_000,
            globalDailyTokenLimit = settingsObj?.optInt("globalDailyTokenLimit") ?: 5_000_000,
            quotaWarningPercent = settingsObj?.optInt("quotaWarningPercent")
                ?: limitsObj?.optInt("quotaWarningPercent") ?: 80,
            rateLimitPerMinute = settingsObj?.optInt("rateLimitPerMinute") ?: 20,
        )

        val providersArr = root.optJSONArray("providers") ?: JSONArray()
        val providers = buildList {
            for (i in 0 until providersArr.length()) {
                val p = providersArr.optJSONObject(i) ?: continue
                add(
                    AiProviderConfig(
                        id = AiProviderId.fromId(p.optString("id")),
                        displayName = p.optString("displayName"),
                        vendorName = p.optString("vendorName"),
                        isEnabled = p.optBoolean("isEnabled", true),
                        useResponsesApi = p.optBoolean("useResponsesApi", false),
                        hasApiKey = p.optBoolean("hasApiKey", false),
                        maskedApiKey = p.optString("maskedApiKey"),
                        connectionStatus = ProviderConnectionStatus.fromWire(p.optString("connectionStatus")),
                        lastTestedAt = p.optLong("lastTestedAt").takeIf { it > 0L },
                        lastError = p.optString("lastError"),
                        priorityOrder = p.optInt("priorityOrder", i),
                        isFreeRoute = p.optBoolean("isFreeRoute", false),
                        discoveredCount = p.optInt("discoveredCount", 0),
                    ),
                )
            }
        }

        val modelsArr = root.optJSONArray("models") ?: JSONArray()
        val models = buildList {
            for (i in 0 until modelsArr.length()) {
                val m = modelsArr.optJSONObject(i) ?: continue
                val pid = AiProviderId.fromId(m.optString("providerId"))
                val isFree = m.optBoolean("isFreeTier", pid == AiProviderId.OPENROUTER)
                val tierRaw = m.optString("tier")
                val tier = when {
                    tierRaw.equals("FREE", ignoreCase = true) || isFree -> AiModelTier.FREE
                    tierRaw.equals("GEMINI_API_PLAN", ignoreCase = true) || pid == AiProviderId.GEMINI -> AiModelTier.GEMINI_API_PLAN
                    else -> AiModelTier.PAID
                }
                add(
                    AiModelDescriptor(
                        id = m.optString("id"),
                        providerId = pid,
                        modelId = m.optString("modelId"),
                        displayName = m.optString("displayName"),
                        isEnabled = m.optBoolean("isEnabled", true),
                        isDefault = m.optBoolean("isDefault", false),
                        isFreeTier = isFree,
                        supportsStreaming = m.optBoolean("supportsStreaming", true),
                        supportsVision = m.optBoolean("supportsVision", false),
                        supportsCodeTools = m.optBoolean("supportsCodeTools", true),
                        supportsReasoning = m.optBoolean("supportsReasoning", false),
                        useResponsesApi = m.optBoolean("useResponsesApi", false),
                        contextWindow = m.optInt("contextWindow", 128_000),
                        maxOutputTokens = m.optInt("maxOutputTokens", 8_192),
                        inputCostPer1M = m.optDouble("inputCostPer1M", 0.0),
                        outputCostPer1M = m.optDouble("outputCostPer1M", 0.0),
                        tier = tier,
                        isAutoRouter = m.optBoolean("isAutoRouter", false),
                        isVerifiedLive = m.optBoolean("isVerifiedLive", true),
                    ),
                )
            }
        }

        val analyticsObj = root.optJSONObject("analytics")
        val errorArr = analyticsObj?.optJSONArray("recentErrors") ?: JSONArray()
        val errorLogs = buildList {
            for (i in 0 until errorArr.length()) {
                val e = errorArr.optJSONObject(i) ?: continue
                add(
                    GatewayErrorLogItem(
                        id = e.optString("id"),
                        providerId = e.optString("providerId"),
                        modelId = e.optString("modelId"),
                        status = e.optString("status"),
                        errorCode = e.optString("errorCode"),
                        errorSummary = e.optString("errorSummary"),
                        createdAt = e.optLong("createdAt"),
                    ),
                )
            }
        }

        val totalsObj = analyticsObj?.optJSONObject("perProviderTotals")
        val providerTotals = buildList {
            if (totalsObj != null) {
                val keys = totalsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val t = totalsObj.optJSONObject(k) ?: continue
                    add(
                        ProviderUsageBucket(
                            providerId = k,
                            requests = t.optInt("requests", 0),
                            errors = t.optInt("errors", 0),
                            tokens = t.optLong("tokens", 0L),
                            costUsd = t.optDouble("costUsd", 0.0),
                        ),
                    )
                }
            }
        }

        return GatewayCatalogPayload(
            settings = settings,
            providers = providers,
            models = models,
            errorLogs = errorLogs,
            providerTotals = providerTotals,
        )
    }
}
