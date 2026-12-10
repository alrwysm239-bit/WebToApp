package com.example.ai.gateway

import androidx.compose.runtime.Immutable
import com.example.data.model.AiFilePatch
import org.json.JSONArray
import org.json.JSONObject

const val OPENROUTER_WORKER_URL = "https://webforge-ai.alrwysm239.workers.dev"
const val OPENROUTER_DEFAULT_MODEL = "openrouter/free"
const val AUTO_MODEL_ID = "auto"

enum class AiModelTier(val wireValue: String) {
    FREE("FREE"),
    GEMINI_API_PLAN("GEMINI_API_PLAN"),
    PAID("PAID");
}

enum class AiProviderId(
    val id: String,
    val shortName: String,
    val vendorName: String,
) {
    OPENROUTER("openrouter", "OpenRouter", "OpenRouter Free"),
    GEMINI("gemini", "Gemini", "Google"),
    CHATGPT("chatgpt", "ChatGPT", "OpenAI"),
    CLAUDE("claude", "Claude", "Anthropic"),
    DEEPSEEK("deepseek", "DeepSeek", "DeepSeek"),
    GROK("grok", "Grok", "xAI"),
    GROQ("groq", "Groq", "Groq"),
    LLAMA("llama", "Llama", "Meta / Gateway"),
    QWEN("qwen", "Qwen", "Alibaba / Gateway"),
    MISTRAL("mistral", "Mistral", "Mistral AI");

    companion object {
        fun fromId(raw: String?): AiProviderId =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: OPENROUTER
    }
}

enum class ProviderConnectionStatus(val wireValue: String) {
    NOT_CONFIGURED("NOT_CONFIGURED"),
    UNTESTED("UNTESTED"),
    CONNECTED("CONNECTED"),
    ERROR("ERROR");

    companion object {
        fun fromWire(raw: String?): ProviderConnectionStatus =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: NOT_CONFIGURED
    }
}

enum class WebForgeAiMode(val wireValue: String) {
    GENERAL_CHAT("GENERAL_CHAT"),
    AI_PROGRAMMER("AI_PROGRAMMER");

    companion object {
        fun fromWire(raw: String?): WebForgeAiMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL_CHAT
    }
}

object AiFreeRouteGuard {
    fun isAllowedFreeOpenRouterModel(modelId: String): Boolean {
        val clean = modelId.trim().lowercase()
        return clean == OPENROUTER_DEFAULT_MODEL || clean.endsWith(":free")
    }

    fun isPaidModelBlockedOnFreeRoute(
        providerId: AiProviderId,
        modelId: String,
        descriptor: AiModelDescriptor?,
    ): Boolean {
        if (providerId != AiProviderId.OPENROUTER) return false
        if (descriptor != null && !descriptor.isFreeTier) return true
        return !isAllowedFreeOpenRouterModel(modelId)
    }

    fun sanitizeSecretText(raw: String): String {
        if (raw.isBlank()) return raw
        return raw
            .replace(Regex("""sk-or-v1-[A-Za-z0-9_-]{8,}"""), "[REDACTED_KEY]")
            .replace(Regex("""sk-[A-Za-z0-9_-]{12,}"""), "[REDACTED_KEY]")
            .replace(Regex("""AIza[A-Za-z0-9_-]{12,}"""), "[REDACTED_KEY]")
            .replace(Regex("""gsk_[A-Za-z0-9_-]{12,}"""), "[REDACTED_KEY]")
            .replace(Regex("""xai-[A-Za-z0-9_-]{12,}"""), "[REDACTED_KEY]")
            .replace(Regex("""Bearer\s+[A-Za-z0-9._-]{16,}""", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
    }
}

@Immutable
data class AiProviderConfig(
    val id: AiProviderId,
    val displayName: String,
    val vendorName: String,
    val isEnabled: Boolean = true,
    val useResponsesApi: Boolean = false,
    val hasApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val connectionStatus: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val lastTestedAt: Long? = null,
    val lastError: String = "",
    val priorityOrder: Int = 0,
    val isFreeRoute: Boolean = false,
    val discoveredCount: Int = 0,
    val isLegacyFixedProxy: Boolean = false,
    val proxyDetectedModel: String = "",
)

@Immutable
data class AiModelDescriptor(
    val id: String,
    val providerId: AiProviderId,
    val modelId: String,
    val displayName: String,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val isFreeTier: Boolean = false,
    val supportsStreaming: Boolean = true,
    val supportsVision: Boolean = false,
    val supportsCodeTools: Boolean = true,
    val supportsReasoning: Boolean = false,
    val useResponsesApi: Boolean = false,
    val contextWindow: Int = 128_000,
    val maxOutputTokens: Int = 8_192,
    val inputCostPer1M: Double = 0.0,
    val outputCostPer1M: Double = 0.0,
    val tier: AiModelTier = if (isFreeTier) AiModelTier.FREE else AiModelTier.PAID,
    val isAutoRouter: Boolean = false,
    val isVerifiedLive: Boolean = true,
    val availabilityNote: String = "",
)

@Immutable
data class AiAdminGatewaySettings(
    val multiModelEnabled: Boolean = true,
    val emergencyStop: Boolean = false,
    val gatewayUrl: String = com.example.ai.GeminiConfig.DEFAULT_PROXY_URL,
    val openRouterWorkerUrl: String = OPENROUTER_WORKER_URL,
    val defaultProviderId: AiProviderId = AiProviderId.OPENROUTER,
    val defaultModelId: String = OPENROUTER_DEFAULT_MODEL,
    val dailyUserMessageLimit: Int = 50,
    val monthlyUserMessageLimit: Int = 500,
    val dailyUserTokenLimit: Int = 250_000,
    val monthlyUserTokenLimit: Int = 3_000_000,
    val globalDailyTokenLimit: Int = 5_000_000,
    val quotaWarningPercent: Int = 80,
    val rateLimitPerMinute: Int = 15,
)

@Immutable
data class WfAiConversation(
    val id: String,
    val userId: String,
    val title: String,
    val mode: WebForgeAiMode = WebForgeAiMode.GENERAL_CHAT,
    val providerId: AiProviderId = AiProviderId.OPENROUTER,
    val modelId: String = OPENROUTER_DEFAULT_MODEL,
    val attachedProjectId: Long? = null,
    val attachedProjectName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
data class WfAiMessage(
    val id: String,
    val conversationId: String,
    val userId: String,
    val isUser: Boolean,
    val content: String,
    val reasoningSummary: String = "",
    val providerId: AiProviderId = AiProviderId.OPENROUTER,
    val modelId: String = OPENROUTER_DEFAULT_MODEL,
    val routedModel: String = "",
    val mode: WebForgeAiMode = WebForgeAiMode.GENERAL_CHAT,
    val tokenInput: Int = 0,
    val tokenOutput: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val filePatches: List<AiFilePatch> = emptyList(),
    val deletePaths: List<String> = emptyList(),
    val attachedImageBase64: String? = null,
    val attachedFileName: String? = null,
    val status: String = "COMPLETED",
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Immutable
data class ProviderUsageBucket(
    val providerId: String,
    val requests: Int = 0,
    val errors: Int = 0,
    val tokens: Long = 0L,
    val costUsd: Double = 0.0,
)

@Immutable
data class WfUsageLogItem(
    val id: String,
    val providerId: String,
    val modelId: String,
    val mode: String,
    val tokenInput: Int,
    val tokenOutput: Int,
    val latencyMs: Long,
    val status: String,
    val errorCode: String?,
    val errorSummary: String?,
    val createdAt: Long,
)

@Immutable
data class GatewayErrorLogItem(
    val id: String,
    val providerId: String,
    val modelId: String,
    val status: String,
    val errorCode: String,
    val errorSummary: String,
    val createdAt: Long,
)

@Immutable
data class AiUserUsageSummary(
    val dailyMessagesUsed: Int = 0,
    val dailyMessagesLimit: Int = 50,
    val monthlyRequestsUsed: Int = 0,
    val monthlyRequestsLimit: Int = 500,
    val dailyTokensUsed: Int = 0,
    val dailyTokensLimit: Int = 250_000,
    val monthlyTokensUsed: Int = 0,
    val monthlyTokensLimit: Int = 3_000_000,
    val warningThresholdReached: Boolean = false,
    val lastRequestAt: Long? = null,
    val lastUsedModel: String = "",
    val workerStatus: ProviderConnectionStatus = ProviderConnectionStatus.UNTESTED,
    val workerStatusMessage: String = "",
    val byProvider: List<ProviderUsageBucket> = emptyList(),
    val recentLogs: List<WfUsageLogItem> = emptyList(),
)

@Immutable
data class GatewayTestResult(
    val ok: Boolean,
    val providerId: AiProviderId,
    val status: ProviderConnectionStatus,
    val latencyMs: Long,
    val message: String,
)

sealed interface WfAiStreamState {
    data object Idle : WfAiStreamState
    data class Connecting(val providerId: AiProviderId, val modelId: String) : WfAiStreamState
    data class Streaming(
        val providerId: AiProviderId,
        val modelId: String,
        val partialText: String,
        val partialReasoning: String = "",
    ) : WfAiStreamState
    data class Error(
        val providerId: AiProviderId,
        val modelId: String,
        val message: String,
        val code: String = "",
    ) : WfAiStreamState
}

@Immutable
data class WebForgeAiWorkspaceState(
    val isSignedIn: Boolean = false,
    val userId: String = "",
    val userEmail: String = "",
    val isAdmin: Boolean = false,
    val gatewayUrl: String = com.example.ai.GeminiConfig.DEFAULT_PROXY_URL,
    val openRouterWorkerUrl: String = OPENROUTER_WORKER_URL,
    val adminSettings: AiAdminGatewaySettings = AiAdminGatewaySettings(),
    val providers: List<AiProviderConfig> = AiCatalogSeed.defaultProviders(),
    val models: List<AiModelDescriptor> = AiCatalogSeed.defaultModels(),
    val selectedProviderId: AiProviderId = AiProviderId.OPENROUTER,
    val selectedModelId: String = OPENROUTER_DEFAULT_MODEL,
    val selectedMode: WebForgeAiMode = WebForgeAiMode.GENERAL_CHAT,
    val conversations: List<WfAiConversation> = emptyList(),
    val activeConversationId: String? = null,
    val messages: List<WfAiMessage> = emptyList(),
    val streamState: WfAiStreamState = WfAiStreamState.Idle,
    val usageSummary: AiUserUsageSummary = AiUserUsageSummary(),
    val attachedProjectId: Long? = null,
    val attachedProjectName: String = "",
    val pendingImageBase64: String? = null,
    val pendingImageMimeType: String? = null,
    val pendingFileName: String? = null,
    val pendingFileSnippet: String? = null,
    val lastProviderSwitchNotice: String? = null,
    val adminRecentErrors: List<GatewayErrorLogItem> = emptyList(),
    val adminProviderTotals: List<ProviderUsageBucket> = emptyList(),
) {
    /**
     * Never exposes offline or unconfigured paid providers/models in the chat selector.
     * Only OpenRouter Free (when live/available) and Gateway-verified CONNECTED providers appear.
     */
    fun availableProvidersForUser(): List<AiProviderConfig> =
        providers.filter { p ->
            p.isEnabled && (
                (p.id == AiProviderId.OPENROUTER && p.connectionStatus != ProviderConnectionStatus.NOT_CONFIGURED) ||
                    p.connectionStatus == ProviderConnectionStatus.CONNECTED
                )
        }

    fun availableModelsForProvider(providerId: AiProviderId): List<AiModelDescriptor> {
        val provider = providers.firstOrNull { it.id == providerId } ?: return emptyList()
        val providerAvailable = provider.isEnabled && (
            (provider.id == AiProviderId.OPENROUTER && provider.connectionStatus != ProviderConnectionStatus.NOT_CONFIGURED) ||
                provider.connectionStatus == ProviderConnectionStatus.CONNECTED
            )
        if (!providerAvailable) return emptyList()
        return models.filter { m ->
            m.providerId == providerId &&
                m.isEnabled &&
                !(providerId == AiProviderId.OPENROUTER && !AiFreeRouteGuard.isAllowedFreeOpenRouterModel(m.modelId))
        }
    }
}

object AiCatalogSeed {
    fun defaultProviders(): List<AiProviderConfig> = listOf(
        AiProviderConfig(
            id = AiProviderId.OPENROUTER,
            displayName = "OpenRouter Free",
            vendorName = "OpenRouter",
            isEnabled = true,
            useResponsesApi = false,
            hasApiKey = true,
            maskedApiKey = "worker-managed",
            connectionStatus = ProviderConnectionStatus.UNTESTED,
            priorityOrder = 1,
            isFreeRoute = true,
        ),
        AiProviderConfig(
            id = AiProviderId.GEMINI,
            displayName = "Google Gemini",
            vendorName = "Google",
            isEnabled = true,
            useResponsesApi = false,
            hasApiKey = true,
            maskedApiKey = "api-key-configured",
            connectionStatus = ProviderConnectionStatus.CONNECTED,
            priorityOrder = 2,
        ),
        AiProviderConfig(
            id = AiProviderId.CHATGPT,
            displayName = "ChatGPT (OpenAI)",
            vendorName = "OpenAI",
            isEnabled = false,
            useResponsesApi = true,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 3,
        ),
        AiProviderConfig(
            id = AiProviderId.CLAUDE,
            displayName = "Claude (Anthropic)",
            vendorName = "Anthropic",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 4,
        ),
        AiProviderConfig(
            id = AiProviderId.DEEPSEEK,
            displayName = "DeepSeek",
            vendorName = "DeepSeek",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 5,
        ),
        AiProviderConfig(
            id = AiProviderId.GROK,
            displayName = "Grok (xAI)",
            vendorName = "xAI",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 6,
        ),
        AiProviderConfig(
            id = AiProviderId.GROQ,
            displayName = "Groq",
            vendorName = "Groq",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 7,
        ),
        AiProviderConfig(
            id = AiProviderId.LLAMA,
            displayName = "Llama Models",
            vendorName = "Meta / Gateway",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 8,
        ),
        AiProviderConfig(
            id = AiProviderId.QWEN,
            displayName = "Qwen Models",
            vendorName = "Alibaba / Gateway",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 9,
        ),
        AiProviderConfig(
            id = AiProviderId.MISTRAL,
            displayName = "Mistral Models",
            vendorName = "Mistral AI",
            isEnabled = false,
            useResponsesApi = false,
            connectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
            priorityOrder = 10,
        ),
    )

    fun defaultModels(): List<AiModelDescriptor> = listOf(
        AiModelDescriptor(
            id = "openrouter:openrouter/free",
            providerId = AiProviderId.OPENROUTER,
            modelId = OPENROUTER_DEFAULT_MODEL,
            displayName = "OpenRouter Free (Auto Free Router)",
            isEnabled = true,
            isDefault = true,
            isFreeTier = true,
            supportsStreaming = false,
            supportsVision = false,
            supportsCodeTools = true,
            supportsReasoning = true,
            contextWindow = 128_000,
            maxOutputTokens = 8_192,
            inputCostPer1M = 0.0,
            outputCostPer1M = 0.0,
            tier = AiModelTier.FREE,
            isAutoRouter = true,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-3.8-flash",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            isEnabled = true,
            isDefault = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            contextWindow = 2_097_152,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-3.5-flash",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-3.5-flash",
            displayName = "Gemini 3.5 Flash",
            isEnabled = true,
            isDefault = true,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            contextWindow = 1_048_576,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-3.5-flash-lite",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            isEnabled = true,
            isDefault = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = false,
            contextWindow = 1_048_576,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-3.1-flash-lite",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-3.1-flash-lite",
            displayName = "Gemini 3.1 Flash-Lite",
            isEnabled = true,
            isDefault = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = false,
            contextWindow = 1_048_576,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-3.1-pro-preview",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-3.1-pro-preview",
            displayName = "Gemini 3.1 Pro Preview",
            isEnabled = true,
            isDefault = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            contextWindow = 2_097_152,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-2.5-flash",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            isEnabled = true,
            isDefault = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            contextWindow = 1_048_576,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "gemini:gemini-2.5-pro",
            providerId = AiProviderId.GEMINI,
            modelId = "gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            isEnabled = true,
            isDefault = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            contextWindow = 2_097_152,
            maxOutputTokens = 8_192,
            tier = AiModelTier.GEMINI_API_PLAN,
        ),
        AiModelDescriptor(
            id = "chatgpt:gpt-4.1",
            providerId = AiProviderId.CHATGPT,
            modelId = "gpt-4.1",
            displayName = "GPT-4.1",
            isEnabled = false,
            isFreeTier = false,
            supportsVision = true,
            useResponsesApi = true,
            contextWindow = 1_000_000,
            maxOutputTokens = 16_384,
            inputCostPer1M = 2.0,
            outputCostPer1M = 8.0,
        ),
        AiModelDescriptor(
            id = "chatgpt:gpt-4o-mini",
            providerId = AiProviderId.CHATGPT,
            modelId = "gpt-4o-mini",
            displayName = "GPT-4o mini",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            supportsVision = true,
            useResponsesApi = true,
            contextWindow = 128_000,
            maxOutputTokens = 16_384,
            inputCostPer1M = 0.15,
            outputCostPer1M = 0.60,
        ),
        AiModelDescriptor(
            id = "chatgpt:o4-mini",
            providerId = AiProviderId.CHATGPT,
            modelId = "o4-mini",
            displayName = "o4-mini (Reasoning)",
            isEnabled = false,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            useResponsesApi = true,
            contextWindow = 200_000,
            maxOutputTokens = 16_384,
            inputCostPer1M = 1.1,
            outputCostPer1M = 4.4,
        ),
        AiModelDescriptor(
            id = "claude:claude-sonnet-4-20250514",
            providerId = AiProviderId.CLAUDE,
            modelId = "claude-sonnet-4-20250514",
            displayName = "Claude Sonnet 4",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            supportsVision = true,
            supportsReasoning = true,
            contextWindow = 200_000,
            maxOutputTokens = 8_192,
            inputCostPer1M = 3.0,
            outputCostPer1M = 15.0,
        ),
        AiModelDescriptor(
            id = "deepseek:deepseek-chat",
            providerId = AiProviderId.DEEPSEEK,
            modelId = "deepseek-chat",
            displayName = "DeepSeek Chat (V3)",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            supportsVision = false,
            contextWindow = 64_000,
            maxOutputTokens = 8_192,
            inputCostPer1M = 0.27,
            outputCostPer1M = 1.10,
        ),
        AiModelDescriptor(
            id = "deepseek:deepseek-reasoner",
            providerId = AiProviderId.DEEPSEEK,
            modelId = "deepseek-reasoner",
            displayName = "DeepSeek Reasoner (R1)",
            isEnabled = false,
            isFreeTier = false,
            supportsVision = false,
            supportsReasoning = true,
            contextWindow = 64_000,
            maxOutputTokens = 8_192,
            inputCostPer1M = 0.55,
            outputCostPer1M = 2.19,
        ),
        AiModelDescriptor(
            id = "grok:grok-3",
            providerId = AiProviderId.GROK,
            modelId = "grok-3",
            displayName = "Grok 3",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            supportsVision = true,
            contextWindow = 131_072,
            maxOutputTokens = 8_192,
            inputCostPer1M = 3.0,
            outputCostPer1M = 15.0,
        ),
        AiModelDescriptor(
            id = "groq:llama-3.3-70b-versatile",
            providerId = AiProviderId.GROQ,
            modelId = "llama-3.3-70b-versatile",
            displayName = "Llama 3.3 70B (Groq)",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            contextWindow = 128_000,
            maxOutputTokens = 8_192,
        ),
        AiModelDescriptor(
            id = "llama:meta-llama/llama-3.3-70b-instruct",
            providerId = AiProviderId.LLAMA,
            modelId = "meta-llama/llama-3.3-70b-instruct",
            displayName = "Llama 3.3 70B Instruct",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            contextWindow = 128_000,
            maxOutputTokens = 8_192,
        ),
        AiModelDescriptor(
            id = "qwen:qwen/qwen-2.5-coder-32b-instruct",
            providerId = AiProviderId.QWEN,
            modelId = "qwen/qwen-2.5-coder-32b-instruct",
            displayName = "Qwen 2.5 Coder 32B",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            contextWindow = 128_000,
            maxOutputTokens = 8_192,
        ),
        AiModelDescriptor(
            id = "mistral:mistralai/mistral-large-latest",
            providerId = AiProviderId.MISTRAL,
            modelId = "mistralai/mistral-large-latest",
            displayName = "Mistral Large",
            isEnabled = false,
            isDefault = true,
            isFreeTier = false,
            contextWindow = 128_000,
            maxOutputTokens = 8_192,
        ),
    )
}

object MultiModelPatchCodec {
    private val SENSITIVE_PATH_REGEX = Regex(
        """(^|/)(\.env(\..*)?|google-services\.json|id_rsa.*|.*\.(jks|keystore|pem|key))$""",
        RegexOption.IGNORE_CASE,
    )

    fun isSensitiveProjectFile(path: String): Boolean =
        SENSITIVE_PATH_REGEX.containsMatchIn(path.trim())

    fun encodePatches(patches: List<AiFilePatch>, deletePaths: List<String> = emptyList()): String {
        if (patches.isEmpty() && deletePaths.isEmpty()) return "[]"
        val arr = JSONArray()
        patches.forEach { p ->
            arr.put(
                JSONObject()
                    .put("op", "upsert")
                    .put("path", p.path)
                    .put("content", p.content),
            )
        }
        deletePaths.forEach { d ->
            arr.put(
                JSONObject()
                    .put("op", "delete")
                    .put("path", d),
            )
        }
        return arr.toString()
    }

    fun decodePatches(json: String): Pair<List<AiFilePatch>, List<String>> {
        if (json.isBlank() || json == "[]") return emptyList<AiFilePatch>() to emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val upserts = mutableListOf<AiFilePatch>()
            val deletes = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val op = o.optString("op", "upsert")
                val path = o.optString("path").trim()
                if (path.isBlank()) continue
                if (op == "delete") {
                    deletes.add(path)
                } else {
                    upserts.add(AiFilePatch(path = path, content = o.optString("content")))
                }
            }
            upserts to deletes
        }.getOrDefault(emptyList<AiFilePatch>() to emptyList())
    }
}
