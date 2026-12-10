package com.example.ai

import android.content.Context
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

/**
 * Global proxy configuration for Gemini REST requests.
 * Uses DEFAULT_PROXY_URL automatically for all users (admin, members, guests) without sign-in
 * and without storing any API key on the client device.
 */
object GeminiConfig {
    const val DEFAULT_PROXY_URL = "https://webforge-ai.alrwysm239.workers.dev"
    const val DEFAULT_MODEL = "gemini-3.5-flash"
    const val MODEL = DEFAULT_MODEL

    private const val PREFS_NAME = "webforge_gemini_prefs"
    private const val KEY_PROXY_URL = "gemini_proxy_url"
    private const val KEY_MODEL = "gemini_model"
    private const val KEY_AI_ENABLED = "gemini_ai_enabled"
    private const val KEY_ADMIN_PW_SALT = "admin_pw_salt"
    private const val KEY_ADMIN_PW_HASH = "admin_pw_hash"

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * Validates an optional admin proxy URL.
     * Blank input is allowed and means "use DEFAULT_PROXY_URL".
     * Non-blank input MUST start with "https://" after trim().
     */
    fun validateProxyUrl(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.success("")
        if (!trimmed.startsWith("https://")) {
            return Result.failure(
                IllegalArgumentException(
                    "رابط الخادم الوسيط غير صالح: يجب أن يبدأ بـ https:// بعد إزالة المسافات."
                )
            )
        }
        val normalized = trimmed.removeSuffix("/v1beta").trimEnd('/')
        val afterScheme = normalized.removePrefix("https://")
        val host = afterScheme.substringBefore('/')
        if (afterScheme.isBlank() ||
            trimmed.any { it.isWhitespace() } ||
            host.isBlank() ||
            !host.contains('.')
        ) {
            return Result.failure(
                IllegalArgumentException(
                    "رابط الخادم الوسيط غير مكتمل: أدخل عنوان خادم صحيح يبدأ بـ https:// مثل $DEFAULT_PROXY_URL"
                )
            )
        }
        return Result.success(normalized)
    }

    /** Returns the custom proxy URL configured by the admin, or empty string if none is set. */
    fun getCustomProxyUrl(context: Context? = appContext): String {
        val ctx = context?.applicationContext ?: appContext ?: return ""
        val saved = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROXY_URL, "")
            ?.trim()
            .orEmpty()
        return validateProxyUrl(saved).getOrDefault("")
    }

    /** Returns the effective proxy URL: admin override if valid & non-blank, otherwise DEFAULT_PROXY_URL. */
    fun resolveProxyUrl(context: Context? = appContext): String {
        val custom = getCustomProxyUrl(context)
        return custom.ifBlank { DEFAULT_PROXY_URL }
    }

    fun getProxyUrl(context: Context? = appContext): String = resolveProxyUrl(context)

    fun saveCustomProxyUrl(rawUrl: String, context: Context? = appContext): Result<String> {
        val validated = validateProxyUrl(rawUrl)
        val clean = validated.getOrElse { return Result.failure(it) }
        val ctx = context?.applicationContext ?: appContext
        ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.apply {
                if (clean.isEmpty()) remove(KEY_PROXY_URL) else putString(KEY_PROXY_URL, clean)
            }
            ?.commit()
        return Result.success(clean)
    }

    fun getCustomModel(context: Context? = appContext): String {
        val ctx = context?.applicationContext ?: appContext ?: return ""
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODEL, "")
            ?.trim()
            .orEmpty()
    }

    fun resolveModel(context: Context? = appContext): String {
        return getCustomModel(context).ifBlank { DEFAULT_MODEL }
    }

    fun saveCustomModel(rawModel: String, context: Context? = appContext): Result<String> {
        val clean = rawModel.trim()
        if (clean.any { it.isWhitespace() } || clean.contains('/') || clean.contains(':')) {
            return Result.failure(
                IllegalArgumentException("اسم النموذج غير صالح: أدخل معرف نموذج صحيح مثل $DEFAULT_MODEL")
            )
        }
        val ctx = context?.applicationContext ?: appContext
        ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.apply {
                if (clean.isEmpty()) remove(KEY_MODEL) else putString(KEY_MODEL, clean)
            }
            ?.commit()
        return Result.success(clean)
    }

    fun isAiEnabled(context: Context? = appContext): Boolean {
        val ctx = context?.applicationContext ?: appContext ?: return true
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AI_ENABLED, true)
    }

    fun getLocalAdminPasswordSalt(context: Context? = appContext): String {
        val ctx = context?.applicationContext ?: appContext ?: return ""
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ADMIN_PW_SALT, "")
            .orEmpty()
    }

    fun getLocalAdminPasswordHash(context: Context? = appContext): String {
        val ctx = context?.applicationContext ?: appContext ?: return ""
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ADMIN_PW_HASH, "")
            .orEmpty()
    }

    fun applyPublicRuntime(
        aiEnabled: Boolean,
        proxyUrl: String,
        defaultModel: String = DEFAULT_MODEL,
        context: Context? = appContext,
    ) {
        val ctx = context?.applicationContext ?: appContext ?: return
        val cleanProxy = validateProxyUrl(proxyUrl).getOrDefault("")
        val cleanModel = defaultModel.trim()
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AI_ENABLED, aiEnabled)
            .apply {
                if (cleanProxy.isEmpty()) remove(KEY_PROXY_URL) else putString(KEY_PROXY_URL, cleanProxy)
                if (cleanModel.isEmpty() || cleanModel == DEFAULT_MODEL) remove(KEY_MODEL) else putString(KEY_MODEL, cleanModel)
            }
            .commit()
    }

    fun applyAdminCloudSettings(
        aiEnabled: Boolean,
        proxyUrl: String,
        passwordSalt: String,
        passwordHash: String,
        defaultModel: String = DEFAULT_MODEL,
        context: Context? = appContext,
    ) {
        val ctx = context?.applicationContext ?: appContext ?: return
        val cleanProxy = validateProxyUrl(proxyUrl).getOrDefault("")
        val cleanModel = defaultModel.trim()
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AI_ENABLED, aiEnabled)
            .apply {
                if (cleanProxy.isEmpty()) remove(KEY_PROXY_URL) else putString(KEY_PROXY_URL, cleanProxy)
                if (cleanModel.isEmpty() || cleanModel == DEFAULT_MODEL) remove(KEY_MODEL) else putString(KEY_MODEL, cleanModel)
                if (passwordSalt.isBlank()) remove(KEY_ADMIN_PW_SALT) else putString(KEY_ADMIN_PW_SALT, passwordSalt)
                if (passwordHash.isBlank()) remove(KEY_ADMIN_PW_HASH) else putString(KEY_ADMIN_PW_HASH, passwordHash)
            }
            .commit()
    }

    fun resetCustomSettings(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: appContext ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PROXY_URL)
            .remove(KEY_MODEL)
            .putBoolean(KEY_AI_ENABLED, true)
            .commit()
    }
}

class GeminiTextResponse(val text: String?)

data class ProxyConnectionTestResult(
    val success: Boolean,
    val model: String,
    val testedUrl: String,
    val latencyMs: Long,
    val message: String,
)

data class GeminiChatTurn(
    val role: String, // "user" or "model"
    val text: String,
    val imageBase64: String? = null,
    val imageMimeType: String? = null,
)

/**
 * OkHttp REST client routing all requests through {proxyUrl}/v1beta/models/{model}:generateContent
 * or :streamGenerateContent?alt=sse.
 *
 * Streaming stops ONLY if no data arrives for 60 seconds (idle timeout), with NO 120s total cap.
 * Test connection uses a strict 20-second timeout and reports model name + latency.
 */
object GeminiRest {
    private const val MAX_RETRYABLE_RETRIES = 2 // 1 initial attempt + 2 retries on 429 / 5xx / transient IO
    private const val STREAM_IDLE_TIMEOUT_MS = 60_000L
    private const val TEST_TIMEOUT_MS = 20_000L
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

    // Streaming client: 60s read idle timeout, NO overall call timeout (callTimeout = 0)
    private val streamClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    // Lightweight test-connection client: strict 20s timeout
    private val testClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private class RetryableProxyException(message: String) : IllegalStateException(message)

    internal fun buildEndpointUrl(
        proxyBaseUrl: String,
        model: String,
        stream: Boolean,
    ): String {
        val cleanBase = proxyBaseUrl.trim().removeSuffix("/v1beta").trimEnd('/')
        val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
        return "$cleanBase/v1beta/models/$model:$action"
    }

    private fun resolveTargetUrl(model: String, stream: Boolean, proxyOverride: String? = null): String {
        if (!GeminiConfig.isAiEnabled()) {
            throw IllegalStateException("تم إيقاف خدمة الذكاء الاصطناعي مؤقتاً من قِبل مشرف التطبيق.")
        }
        val baseProxy = if (proxyOverride != null) {
            val validated = GeminiConfig.validateProxyUrl(proxyOverride).getOrElse { throw it }
            validated.ifBlank { GeminiConfig.DEFAULT_PROXY_URL }
        } else {
            GeminiConfig.resolveProxyUrl()
        }
        return buildEndpointUrl(baseProxy, model, stream)
    }

    private fun buildBody(prompt: String, jsonMode: Boolean, maxOutputTokens: Int? = null): String {
        val schema = if (jsonMode) {
            val props = JSONObject()
            val names = listOf("ar", "en", "fr", "es")
            for (n in names) props.put(n, JSONObject().put("type", "STRING"))
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", props)
                .put("required", JSONArray(names))
        } else null
        return buildConversationBody(
            turns = listOf(GeminiChatTurn(role = "user", text = prompt)),
            systemInstruction = null,
            responseSchema = schema,
            maxOutputTokens = maxOutputTokens,
        )
    }

    internal fun buildConversationBody(
        turns: List<GeminiChatTurn>,
        systemInstruction: String? = null,
        responseSchema: JSONObject? = null,
        maxOutputTokens: Int? = null,
        temperature: Float? = null,
    ): String {
        val root = JSONObject()
        if (!systemInstruction.isNullOrBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))),
            )
        }
        val contents = JSONArray()
        for (turn in turns) {
            val parts = JSONArray()
            if (turn.text.isNotBlank()) {
                parts.put(JSONObject().put("text", turn.text))
            }
            if (!turn.imageBase64.isNullOrBlank()) {
                parts.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", turn.imageMimeType ?: "image/jpeg")
                            .put("data", turn.imageBase64),
                    ),
                )
            }
            if (parts.length() > 0) {
                contents.put(
                    JSONObject()
                        .put("role", if (turn.role == "model") "model" else "user")
                        .put("parts", parts),
                )
            }
        }
        root.put("contents", contents)

        val genConfig = JSONObject()
        if (temperature != null) {
            genConfig.put("temperature", temperature.toDouble().coerceIn(0.0, 2.0))
        }
        if (maxOutputTokens != null) {
            genConfig.put("maxOutputTokens", maxOutputTokens)
        }
        if (responseSchema != null) {
            genConfig.put("responseMimeType", "application/json")
            genConfig.put("responseSchema", responseSchema)
        }
        if (genConfig.length() > 0) {
            root.put("generationConfig", genConfig)
        }
        return root.toString()
    }

    private fun extractText(obj: JSONObject): String {
        val cands = obj.optJSONArray("candidates") ?: return ""
        val parts = cands.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            sb.append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
        }
        return sb.toString()
    }

    private fun isRetryableHttpCode(code: Int): Boolean = code == 429 || code in 500..599

    private fun arabicErrorMessage(code: Int, raw: String): String {
        val serverMsg = runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        val detail = serverMsg.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        return when {
            code == 429 -> "تم تجاوز حد الطلبات مؤقتاً (خطأ 429). انتظر قليلاً ثم اضغط إعادة المحاولة."
            code in 500..599 -> "خادم الذكاء الاصطناعي مشغول أو غير متاح حالياً (خطأ $code). يرجى إعادة المحاولة."
            code == 401 || code == 403 -> "رفض الخادم الوسيط الطلب (خطأ $code). تحقق من إعدادات الخادم والمفتاح على Worker."
            code == 404 -> "المسار أو النموذج غير موجود على الخادم الوسيط (خطأ 404). تحقق من رابط Proxy URL."
            code == 400 -> "تعذر تنفيذ الطلب بسبب صيغة غير صالحة (خطأ 400)$detail"
            else -> "فشل الاتصال بخادم الذكاء الاصطناعي (خطأ $code)$detail"
        }
    }

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation {
            try {
                cancel()
            } catch (_: Exception) {
            }
        }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resume(response)
            }
        })
    }

    /**
     * Sends a lightweight test request with a strict 20-second timeout and reports model name + latency.
     */
    suspend fun testConnection(
        proxyUrlInput: String,
        modelOverride: String? = null,
    ): ProxyConnectionTestResult {
        val activeModel = modelOverride?.trim()?.ifBlank { null } ?: GeminiConfig.resolveModel()
        val validated = GeminiConfig.validateProxyUrl(proxyUrlInput)
        val cleanOverride = validated.getOrElse { err ->
            return ProxyConnectionTestResult(
                success = false,
                model = activeModel,
                testedUrl = proxyUrlInput.trim(),
                latencyMs = 0L,
                message = err.localizedMessage ?: "رابط الخادم الوسيط غير صالح.",
            )
        }
        val effectiveProxy = cleanOverride.ifBlank { GeminiConfig.DEFAULT_PROXY_URL }
        val endpoint = buildEndpointUrl(effectiveProxy, activeModel, stream = false)
        val bodyJson = buildBody(prompt = "Reply with OK", jsonMode = false, maxOutputTokens = 16)
        val startMs = System.currentTimeMillis()
        return try {
            val (usedModel, replyText) = withTimeout(TEST_TIMEOUT_MS) {
                val request = Request.Builder()
                    .url(endpoint)
                    .post(bodyJson.toRequestBody(JSON_TYPE))
                    .build()
                val resp = testClient.newCall(request).awaitResponse()
                withContext(Dispatchers.IO) {
                    resp.use {
                        val raw = it.body?.string().orEmpty()
                        if (!it.isSuccessful) {
                            throw IllegalStateException(arabicErrorMessage(it.code, raw))
                        }
                        val json = JSONObject(raw)
                        val modelVersion = json.optString("modelVersion").ifBlank { activeModel }
                        val text = extractText(json).trim().take(40).ifBlank { "OK" }
                        modelVersion to text
                    }
                }
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val secondsFormatted = String.format(Locale.US, "%.2f", elapsed / 1000.0)
            ProxyConnectionTestResult(
                success = true,
                model = usedModel,
                testedUrl = endpoint,
                latencyMs = elapsed,
                message = "الاتصال ناجح ✓\nالموديل: $usedModel\nالزمن: $elapsed مللي ثانية ($secondsFormatted ث)\nالرد: $replyText",
            )
        } catch (e: TimeoutCancellationException) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            ProxyConnectionTestResult(
                success = false,
                model = activeModel,
                testedUrl = endpoint,
                latencyMs = elapsed,
                message = "انتهت مهلة اختبار الاتصال (20 ثانية) بدون استجابة.\nالموديل: $activeModel • الزمن: $elapsed مللي ثانية",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val errMsg = if (e is IOException) {
                "تعذر الاتصال بالخادم الوسيط. تحقق من الإنترنت أو رابط Proxy URL."
            } else {
                e.localizedMessage ?: "فشل اختبار الاتصال بالخادم الوسيط."
            }
            ProxyConnectionTestResult(
                success = false,
                model = activeModel,
                testedUrl = endpoint,
                latencyMs = elapsed,
                message = "$errMsg\nالموديل: $activeModel • الزمن: $elapsed مللي ثانية",
            )
        }
    }

    /**
     * Streams Gemini output via SSE (`streamGenerateContent?alt=sse`).
     * Retries twice on 429 / 5xx / pre-data IO failures.
     * Cancels ONLY if no data arrives for 60 seconds (idle timeout), with no 120s total cap.
     */
    fun stream(
        prompt: String,
        jsonMode: Boolean = false,
        proxyOverride: String? = null,
        modelOverride: String? = null,
        temperature: Float? = null,
        maxOutputTokens: Int? = null,
    ): Flow<String> {
        val bodyJson = if (temperature == null) {
            buildBody(prompt, jsonMode, maxOutputTokens = maxOutputTokens)
        } else {
            buildConversationBody(
                turns = listOf(GeminiChatTurn(role = "user", text = prompt)),
                maxOutputTokens = maxOutputTokens,
                temperature = temperature,
            )
        }
        return streamRawBody(bodyJson = bodyJson, proxyOverride = proxyOverride, modelOverride = modelOverride)
    }

    fun streamConversation(
        turns: List<GeminiChatTurn>,
        systemInstruction: String? = null,
        responseSchema: JSONObject? = null,
        maxOutputTokens: Int? = null,
        proxyOverride: String? = null,
        modelOverride: String? = null,
        temperature: Float? = null,
    ): Flow<String> {
        val bodyJson = buildConversationBody(
            turns = turns,
            systemInstruction = systemInstruction,
            responseSchema = responseSchema,
            maxOutputTokens = maxOutputTokens,
            temperature = temperature,
        )
        return streamRawBody(bodyJson = bodyJson, proxyOverride = proxyOverride, modelOverride = modelOverride)
    }

    private fun streamRawBody(
        bodyJson: String,
        proxyOverride: String? = null,
        modelOverride: String? = null,
    ): Flow<String> = flow {
        val activeModel = modelOverride?.trim()?.ifBlank { null } ?: GeminiConfig.resolveModel()
        val url = resolveTargetUrl(activeModel, stream = true, proxyOverride = proxyOverride)

        var lastError: Throwable? = null
        val totalAttempts = 1 + MAX_RETRYABLE_RETRIES
        for (attempt in 0 until totalAttempts) {
            var emittedAny = false
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(bodyJson.toRequestBody(JSON_TYPE))
                    .build()
                val call = streamClient.newCall(request)
                val jobHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
                try {
                    val resp = try {
                        withTimeout(STREAM_IDLE_TIMEOUT_MS) { call.awaitResponse() }
                    } catch (e: TimeoutCancellationException) {
                        call.cancel()
                        throw RetryableProxyException(
                            "لم تصل أي بيانات من الخادم لمدة 60 ثانية. يرجى إعادة المحاولة."
                        )
                    }
                    resp.use {
                        if (!it.isSuccessful) {
                            val raw = it.body?.string().orEmpty()
                            val msg = arabicErrorMessage(it.code, raw)
                            if (isRetryableHttpCode(it.code)) {
                                throw RetryableProxyException(msg)
                            }
                            throw IllegalStateException(msg)
                        }
                        val source = it.body?.source()
                            ?: throw RetryableProxyException("استجابة فارغة من خادم الذكاء الاصطناعي. يرجى إعادة المحاولة.")
                        var lastDataAtMs = System.currentTimeMillis()
                        while (true) {
                            val line = try {
                                withTimeout(STREAM_IDLE_TIMEOUT_MS) {
                                    withContext(Dispatchers.IO) { source.readUtf8Line() }
                                }
                            } catch (e: TimeoutCancellationException) {
                                call.cancel()
                                throw if (!emittedAny) {
                                    RetryableProxyException(
                                        "لم تصل أي بيانات من الخادم لمدة 60 ثانية. يرجى إعادة المحاولة."
                                    )
                                } else {
                                    IllegalStateException(
                                        "توقف تدفق البيانات من الخادم لمدة 60 ثانية. يرجى إعادة المحاولة."
                                    )
                                }
                            } ?: break

                            if (System.currentTimeMillis() - lastDataAtMs > STREAM_IDLE_TIMEOUT_MS) {
                                call.cancel()
                                throw IllegalStateException(
                                    "توقف تدفق البيانات من الخادم لمدة 60 ثانية. يرجى إعادة المحاولة."
                                )
                            }

                            if (!line.startsWith("data:")) continue
                            val data = line.substring(5).trim()
                            if (data.isEmpty() || data == "[DONE]") continue
                            lastDataAtMs = System.currentTimeMillis()

                            val obj = JSONObject(data)
                            if (obj.has("error")) {
                                val errObj = obj.optJSONObject("error")
                                val errCode = errObj?.optInt("code", 503) ?: 503
                                val errMsg = arabicErrorMessage(errCode, data)
                                if (!emittedAny && isRetryableHttpCode(errCode)) {
                                    throw RetryableProxyException(errMsg)
                                }
                                throw IllegalStateException(errMsg)
                            }
                            val piece = extractText(obj)
                            if (piece.isNotEmpty()) {
                                emittedAny = true
                                emit(piece)
                            }
                        }
                    }
                    if (!emittedAny) {
                        throw RetryableProxyException("لم يصل محتوى من خادم الذكاء الاصطناعي. يرجى إعادة المحاولة.")
                    }
                    return@flow
                } finally {
                    jobHandle?.dispose()
                }
            } catch (e: TimeoutCancellationException) {
                // Any unhandled idle timeout maps cleanly rather than silently cancelling
                val err = IllegalStateException(
                    "لم تصل أي بيانات من الخادم لمدة 60 ثانية. يرجى إعادة المحاولة.",
                    e,
                )
                if (emittedAny) throw err
                lastError = err
                if (attempt < MAX_RETRYABLE_RETRIES) {
                    delay(800L * (attempt + 1))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RetryableProxyException) {
                if (emittedAny) throw e
                lastError = e
                if (attempt < MAX_RETRYABLE_RETRIES) {
                    delay(800L * (attempt + 1))
                }
            } catch (e: IOException) {
                if (emittedAny) {
                    throw IllegalStateException("انقطع الاتصال أثناء البث. يرجى إعادة المحاولة.", e)
                }
                lastError = IllegalStateException(
                    "تعذر الاتصال بخادم الذكاء الاصطناعي. تحقق من الإنترنت أو رابط الخادم ثم أعد المحاولة.",
                    e,
                )
                if (attempt < MAX_RETRYABLE_RETRIES) {
                    delay(800L * (attempt + 1))
                }
            }
        }

        throw IllegalStateException(
            lastError?.message ?: "خادم الذكاء الاصطناعي غير متاح مؤقتاً. يرجى إعادة المحاولة.",
            lastError,
        )
    }.flowOn(Dispatchers.IO)

    suspend fun generate(
        prompt: String,
        jsonMode: Boolean = false,
        modelOverride: String? = null,
        temperature: Float? = null,
    ): GeminiTextResponse {
        val sb = StringBuilder()
        stream(
            prompt = prompt,
            jsonMode = jsonMode,
            modelOverride = modelOverride,
            temperature = temperature,
        ).collect { chunk ->
            sb.append(chunk)
        }
        return GeminiTextResponse(sb.toString())
    }

    suspend fun generateWithSchema(
        prompt: String,
        responseSchema: JSONObject,
        systemInstruction: String? = null,
        modelOverride: String? = null,
        temperature: Float? = null,
    ): GeminiTextResponse {
        val sb = StringBuilder()
        streamConversation(
            turns = listOf(GeminiChatTurn(role = "user", text = prompt)),
            systemInstruction = systemInstruction,
            responseSchema = responseSchema,
            modelOverride = modelOverride,
            temperature = temperature,
        ).collect { chunk ->
            sb.append(chunk)
        }
        return GeminiTextResponse(sb.toString())
    }

    fun streamConversationText(
        turns: List<GeminiChatTurn>,
        systemInstruction: String? = null,
        modelOverride: String? = null,
        temperature: Float? = null,
        maxOutputTokens: Int? = null,
    ): Flow<String> = streamConversation(
        turns = turns,
        systemInstruction = systemInstruction,
        modelOverride = modelOverride,
        temperature = temperature,
        maxOutputTokens = maxOutputTokens,
    )

    /**
     * Attempts to generate square icon PNG variations through the Gemini proxy image model.
     * Falls back cleanly to empty list if offline or if the upstream proxy model doesn't return images.
     */
    suspend fun generateIconImagesViaProxy(
        appName: String,
        stylePrompt: String,
        style: com.example.data.model.AiIconStyle,
        primaryColorHex: String?,
        count: Int = 4,
        proxyOverride: String? = null,
    ): List<String> = coroutineScope {
        if (!GeminiConfig.isAiEnabled()) return@coroutineScope emptyList()
        val endpoint = runCatching {
            resolveTargetUrl("gemini-2.0-flash-preview-image-generation", stream = false, proxyOverride = proxyOverride)
        }.getOrNull() ?: return@coroutineScope emptyList()

        val styleDesc = when (style) {
            com.example.data.model.AiIconStyle.GRADIENT -> "modern smooth vibrant gradient badge, clean centered vector symbol, glossy light accent"
            com.example.data.model.AiIconStyle.THREE_D -> "tactile 3D extruded geometric emblem, soft studio depth and highlights, modern app icon"
            com.example.data.model.AiIconStyle.MINIMAL -> "ultra clean minimalist geometric logo mark, crisp lines, high contrast balanced negative space"
            com.example.data.model.AiIconStyle.FLAT -> "bold flat material design icon, solid shapes, crisp color blocking, sharp edges"
            com.example.data.model.AiIconStyle.NEON -> "dark background with luminous glowing neon outline emblem, cyberpunk vibrant light"
            com.example.data.model.AiIconStyle.GLASS -> "frosted glassmorphism translucent floating emblem over rich colored gradient"
        }
        val colorDesc = primaryColorHex?.takeIf { it.isNotBlank() && it != "AUTO" }
            ?.let { "Primary brand color palette centered around $it." }
            ?: "Harmonious modern color palette suited to the app purpose."

        val variantAngles = listOf(
            "Variant 1: centered iconic symbol, bold clean silhouette",
            "Variant 2: dynamic geometric emblem with subtle depth",
            "Variant 3: emblem integrating subtle monogram feel with balanced padding",
            "Variant 4: sleek minimalist floating badge symbol",
        ).take(count.coerceIn(1, 4))

        val deferred = variantAngles.map { variantNote ->
            async(Dispatchers.IO) {
                runCatching {
                    withTimeout(22_000L) {
                        val fullPrompt = "Design a 1:1 square mobile app icon (no text clutter, centered artwork with safe margins for adaptive mask) for \"$appName\". Style: $styleDesc. $colorDesc ${stylePrompt.take(300)}. $variantNote"
                        val body = JSONObject().apply {
                            put(
                                "contents",
                                JSONArray().put(
                                    JSONObject()
                                        .put("role", "user")
                                        .put("parts", JSONArray().put(JSONObject().put("text", fullPrompt))),
                                ),
                            )
                            put(
                                "generationConfig",
                                JSONObject().put("responseModalities", JSONArray(listOf("IMAGE", "TEXT"))),
                            )
                        }.toString()
                        val req = Request.Builder()
                            .url(endpoint)
                            .post(body.toRequestBody(JSON_TYPE))
                            .build()
                        val resp = testClient.newCall(req).awaitResponse()
                        resp.use {
                            if (!it.isSuccessful) return@withTimeout null
                            val raw = it.body?.string().orEmpty()
                            val json = JSONObject(raw)
                            val parts = json.optJSONArray("candidates")
                                ?.optJSONObject(0)
                                ?.optJSONObject("content")
                                ?.optJSONArray("parts")
                                ?: return@withTimeout null
                            for (i in 0 until parts.length()) {
                                val inline = parts.optJSONObject(i)?.optJSONObject("inlineData") ?: continue
                                val b64 = inline.optString("data").trim()
                                if (b64.isNotBlank()) {
                                    return@withTimeout AiIconRenderer.cropSquareAndResize1024Base64(b64)
                                }
                            }
                            null
                        }
                    }
                }.getOrNull()
            }
        }
        deferred.awaitAll().filterNotNull()
    }

    private val NON_CHAT_MODEL_REGEX = Regex(
        """(embedding|aqa|imagen|veo|lyria|native-audio|tts|robotics|computer-use|image-generation|-image$)""",
        RegexOption.IGNORE_CASE,
    )

    internal fun parseDiscoveredModelsJson(rawJson: String): List<DiscoveredGeminiModel> {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = obj.optJSONArray("models") ?: return emptyList()
        val seen = linkedSetOf<String>()
        val result = mutableListOf<DiscoveredGeminiModel>()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val methodsArr = m.optJSONArray("supportedGenerationMethods")
            val methods = buildList {
                if (methodsArr != null) {
                    for (j in 0 until methodsArr.length()) {
                        val v = methodsArr.optString(j).trim()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            }
            if (methods.isNotEmpty() && methods.none { it == "generateContent" }) continue
            val modelId = m.optString("name").ifBlank { m.optString("modelId") }
                .trim()
                .removePrefix("models/")
            if (modelId.isBlank() || NON_CHAT_MODEL_REGEX.containsMatchIn(modelId)) continue
            if (!modelId.startsWith("gemini", ignoreCase = true) && !modelId.startsWith("gemma", ignoreCase = true)) {
                continue
            }
            if (!seen.add(modelId)) continue

            val displayName = m.optString("displayName").trim().ifBlank { modelId }
            val inputLimit = m.optInt("inputTokenLimit", 1_048_576).takeIf { it > 0 } ?: 1_048_576
            val outputLimit = m.optInt("outputTokenLimit", 8_192).takeIf { it > 0 } ?: 8_192
            val isPro = modelId.contains("pro", ignoreCase = true) || modelId.contains("ultra", ignoreCase = true)
            val isReasoning = modelId.contains("2.5", ignoreCase = true) ||
                modelId.contains("3.", ignoreCase = true) ||
                modelId.contains("thinking", ignoreCase = true) ||
                isPro
            result.add(
                DiscoveredGeminiModel(
                    modelId = modelId,
                    displayName = displayName,
                    description = m.optString("description").trim(),
                    inputTokenLimit = inputLimit,
                    outputTokenLimit = outputLimit,
                    supportsVision = !modelId.startsWith("gemma-", ignoreCase = true),
                    supportsReasoning = isReasoning,
                    isDefault = modelId == "gemini-2.5-flash" || modelId == "gemini-flash-latest",
                    isVerifiedLive = true,
                ),
            )
        }
        return result
    }

    suspend fun fetchAvailableModels(
        proxyUrlInput: String = GeminiConfig.resolveProxyUrl(),
        probeLegacyFallback: Boolean = true,
    ): GeminiModelsDiscoveryResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        if (!GeminiConfig.isAiEnabled()) {
            return@withContext GeminiModelsDiscoveryResult(
                ok = false,
                latencyMs = 0L,
                message = "خدمة Gemini متوقفة من الإعدادات.",
            )
        }
        val validated = GeminiConfig.validateProxyUrl(proxyUrlInput)
        val cleanBase = validated.getOrElse { err ->
            return@withContext GeminiModelsDiscoveryResult(
                ok = false,
                latencyMs = 0L,
                message = err.localizedMessage ?: "رابط الخادم الوسيط غير صالح.",
            )
        }.ifBlank { GeminiConfig.DEFAULT_PROXY_URL }.removeSuffix("/v1beta").trimEnd('/')

        val modelsUrl = "$cleanBase/v1beta/models?pageSize=200"
        return@withContext try {
            val req = Request.Builder()
                .url(modelsUrl)
                .header("Accept", "application/json")
                .get()
                .build()
            val resp = testClient.newCall(req).execute()
            val raw = resp.use { it.body?.string().orEmpty() }
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)

            if (resp.isSuccessful) {
                val parsed = parseDiscoveredModelsJson(raw)
                if (parsed.isNotEmpty()) {
                    return@withContext GeminiModelsDiscoveryResult(
                        ok = true,
                        isLegacyFixedProxy = false,
                        models = parsed,
                        latencyMs = elapsed,
                        message = "تم اكتشاف ${parsed.size} نموذج من Gemini (${elapsed}ms)",
                    )
                }

                // Fallback 1: check upgraded /api/models?provider=gemini on Worker if available
                val apiModelsUrl = "$cleanBase/api/models?provider=gemini&refresh=1"
                val apiReq = Request.Builder().url(apiModelsUrl).header("Accept", "application/json").get().build()
                val apiRaw = runCatching {
                    testClient.newCall(apiReq).execute().use { r -> if (r.isSuccessful) r.body?.string().orEmpty() else "" }
                }.getOrDefault("")
                val apiParsed = parseDiscoveredModelsJson(apiRaw)
                if (apiParsed.isNotEmpty()) {
                    return@withContext GeminiModelsDiscoveryResult(
                        ok = true,
                        isLegacyFixedProxy = false,
                        models = apiParsed,
                        latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                        message = "تم اكتشاف ${apiParsed.size} نموذج عبر بوابة Gemini",
                    )
                }

                // Fallback 2: Legacy Worker plain-text banner ("WebForge AI proxy OK v4")
                if (raw.contains("WebForge AI proxy", ignoreCase = true) || apiRaw.contains("WebForge AI proxy", ignoreCase = true)) {
                    val probeResult = if (probeLegacyFallback) {
                        testConnection(cleanBase, modelOverride = "gemini-2.5-flash")
                    } else {
                        null
                    }
                    val detected = probeResult?.model?.trim()?.removePrefix("models/")?.takeIf {
                        it.isNotBlank() && !it.equals("gemini-2.5-flash", ignoreCase = true)
                    } ?: probeResult?.model?.trim().orEmpty()

                    val knownIds = linkedSetOf(
                        detected.ifBlank { "gemini-2.5-flash" },
                        "gemini-2.5-flash",
                        "gemini-2.5-pro",
                        "gemini-2.5-flash-lite",
                        "gemini-2.0-flash",
                        "gemini-flash-latest",
                        "gemini-pro-latest",
                    )
                    val fallbackModels = knownIds.filter { it.isNotBlank() }.mapIndexed { idx, id ->
                        DiscoveredGeminiModel(
                            modelId = id,
                            displayName = id.replace("-", " ").replaceFirstChar { c -> c.uppercase() },
                            description = if (id == detected) {
                                "Detected active modelVersion from Worker proxy"
                            } else {
                                "Requires upgraded Worker /v1beta/models passthrough for independent routing"
                            },
                            inputTokenLimit = 1_048_576,
                            outputTokenLimit = 8_192,
                            supportsVision = true,
                            supportsReasoning = id.contains("2.5") || id.contains("3.") || id.contains("pro"),
                            isDefault = idx == 0,
                            isVerifiedLive = id == detected || probeResult?.success == true,
                        )
                    }
                    return@withContext GeminiModelsDiscoveryResult(
                        ok = probeResult?.success ?: true,
                        isLegacyFixedProxy = true,
                        detectedProxyModel = detected,
                        models = fallbackModels,
                        latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                        message = if (detected.isNotBlank()) {
                            "الوسيط الحالي (v4) متصل ويرد بنموذج $detected — حدّث Worker لتفعيل models.list الكاملة."
                        } else {
                            "الوسيط الحالي متصل (v4)."
                        },
                    )
                }
            }

            GeminiModelsDiscoveryResult(
                ok = false,
                latencyMs = elapsed,
                message = arabicErrorMessage(resp.code, raw),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GeminiModelsDiscoveryResult(
                ok = false,
                latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                message = e.localizedMessage ?: "تعذر جلب قائمة نماذج Gemini.",
            )
        }
    }

    fun streamConversationWithMeta(
        turns: List<GeminiChatTurn>,
        systemInstruction: String? = null,
        maxOutputTokens: Int? = null,
        proxyOverride: String? = null,
        modelOverride: String? = null,
        temperature: Float? = null,
    ): Flow<GeminiStreamEvent> = flow {
        val activeModel = modelOverride?.trim()?.removePrefix("models/")?.ifBlank { null }
            ?: GeminiConfig.resolveModel()
        val url = resolveTargetUrl(activeModel, stream = true, proxyOverride = proxyOverride)
        val bodyJson = buildConversationBody(
            turns = turns,
            systemInstruction = systemInstruction,
            responseSchema = null,
            maxOutputTokens = maxOutputTokens,
            temperature = temperature,
        )

        var lastError: Throwable? = null
        val totalAttempts = 1 + MAX_RETRYABLE_RETRIES
        for (attempt in 0 until totalAttempts) {
            var emittedAny = false
            var emittedModelVersion = false
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(bodyJson.toRequestBody(JSON_TYPE))
                    .build()
                val call = streamClient.newCall(request)
                val jobHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
                try {
                    val resp = withTimeout(STREAM_IDLE_TIMEOUT_MS) { call.awaitResponse() }
                    resp.use {
                        if (!it.isSuccessful) {
                            val raw = it.body?.string().orEmpty()
                            val msg = arabicErrorMessage(it.code, raw)
                            if (isRetryableHttpCode(it.code)) throw RetryableProxyException(msg)
                            throw IllegalStateException(msg)
                        }
                        val source = it.body?.source()
                            ?: throw RetryableProxyException("استجابة فارغة من خادم الذكاء الاصطناعي.")
                        while (true) {
                            val line = withTimeout(STREAM_IDLE_TIMEOUT_MS) {
                                withContext(Dispatchers.IO) { source.readUtf8Line() }
                            } ?: break

                            if (!line.startsWith("data:")) continue
                            val data = line.substring(5).trim()
                            if (data.isEmpty() || data == "[DONE]") continue

                            val obj = runCatching { JSONObject(data) }.getOrNull() ?: continue
                            if (obj.has("error")) {
                                val errObj = obj.optJSONObject("error")
                                val errCode = errObj?.optInt("code", 503) ?: 503
                                val errMsg = arabicErrorMessage(errCode, data)
                                if (!emittedAny && isRetryableHttpCode(errCode)) throw RetryableProxyException(errMsg)
                                throw IllegalStateException(errMsg)
                            }
                            if (!emittedModelVersion) {
                                val mv = obj.optString("modelVersion").trim().removePrefix("models/")
                                if (mv.isNotEmpty()) {
                                    emittedModelVersion = true
                                    emit(GeminiStreamEvent.ModelVersion(mv))
                                }
                            }
                            val cands = obj.optJSONArray("candidates")
                            val parts = cands?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                            if (parts != null) {
                                for (i in 0 until parts.length()) {
                                    val part = parts.optJSONObject(i) ?: continue
                                    val txt = part.optString("text", "")
                                    if (txt.isNotEmpty()) {
                                        emittedAny = true
                                        if (part.optBoolean("thought", false)) {
                                            emit(GeminiStreamEvent.Reasoning(txt))
                                        } else {
                                            emit(GeminiStreamEvent.Text(txt))
                                        }
                                    }
                                }
                            }
                            val usage = obj.optJSONObject("usageMetadata")
                            if (usage != null) {
                                emit(
                                    GeminiStreamEvent.Usage(
                                        promptTokens = usage.optInt("promptTokenCount", 0),
                                        outputTokens = usage.optInt("candidatesTokenCount", 0),
                                    ),
                                )
                            }
                        }
                    }
                    if (!emittedAny) {
                        throw RetryableProxyException("لم يصل محتوى من خادم الذكاء الاصطناعي. يرجى إعادة المحاولة.")
                    }
                    return@flow
                } finally {
                    jobHandle?.dispose()
                }
            } catch (e: TimeoutCancellationException) {
                val err = IllegalStateException("انتهت مهلة الانتظار من الخادم. يرجى إعادة المحاولة.", e)
                if (emittedAny) throw err
                lastError = err
                if (attempt < MAX_RETRYABLE_RETRIES) delay(800L * (attempt + 1))
            } catch (e: CancellationException) {
                throw e
            } catch (e: RetryableProxyException) {
                if (emittedAny) throw e
                lastError = e
                if (attempt < MAX_RETRYABLE_RETRIES) delay(800L * (attempt + 1))
            } catch (e: IOException) {
                if (emittedAny) throw IllegalStateException("انقطع الاتصال أثناء البث. يرجى إعادة المحاولة.", e)
                lastError = IllegalStateException("تعذر الاتصال بخادم Gemini. تحقق من الإنترنت ثم أعد المحاولة.", e)
                if (attempt < MAX_RETRYABLE_RETRIES) delay(800L * (attempt + 1))
            }
        }
        throw IllegalStateException(lastError?.message ?: "فشل الاتصال بخادم Gemini.", lastError)
    }.flowOn(Dispatchers.IO)
}

data class DiscoveredGeminiModel(
    val modelId: String,
    val displayName: String,
    val description: String = "",
    val inputTokenLimit: Int = 1_048_576,
    val outputTokenLimit: Int = 8_192,
    val supportsVision: Boolean = true,
    val supportsReasoning: Boolean = false,
    val isDefault: Boolean = false,
    val isVerifiedLive: Boolean = true,
)

data class GeminiModelsDiscoveryResult(
    val ok: Boolean,
    val isLegacyFixedProxy: Boolean = false,
    val detectedProxyModel: String = "",
    val models: List<DiscoveredGeminiModel> = emptyList(),
    val latencyMs: Long = 0L,
    val message: String = "",
)

sealed interface GeminiStreamEvent {
    data class ModelVersion(val modelVersion: String) : GeminiStreamEvent
    data class Reasoning(val text: String) : GeminiStreamEvent
    data class Text(val delta: String) : GeminiStreamEvent
    data class Usage(val promptTokens: Int, val outputTokens: Int) : GeminiStreamEvent
}

