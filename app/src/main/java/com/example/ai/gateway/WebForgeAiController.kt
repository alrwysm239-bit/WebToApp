package com.example.ai.gateway

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.ai.AdminConfigRepository
import com.example.ai.GeminiChatTurn
import com.example.ai.GeminiConfig
import com.example.ai.GeminiRest
import com.example.ai.GeminiStreamEvent
import com.example.ai.GoogleAuthHelper
import com.example.data.local.MultiModelAiDao
import com.example.data.model.AiFilePatch
import com.example.data.model.DiffLine
import com.example.data.model.ProjectAsset
import com.example.data.repository.ProjectRepository
import com.example.domain.CodeLinterAndAudit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID

data class ActiveProjectSnapshotProvider(
    val getProjectId: () -> Long,
    val getProjectName: () -> String,
    val getHtmlContent: () -> String,
    val getAssets: () -> List<ProjectAsset>,
    val applyWorkspaceChanges: (html: String, assets: List<ProjectAsset>, statusMessage: String) -> Unit,
    val notifyMessage: (String) -> Unit,
)

data class PrePatchBackup(
    val projectId: Long,
    val htmlContent: String,
    val assets: List<ProjectAsset>,
    val createdAt: Long = System.currentTimeMillis(),
)

class WebForgeAiController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dao: MultiModelAiDao,
    private val projectRepo: ProjectRepository,
    private val workspaceBridge: ActiveProjectSnapshotProvider,
    private val gatewayClient: AiGatewayClient = AiGatewayClient(),
    private val repository: MultiModelAiRepository = MultiModelAiRepository(context, dao),
) {
    private val prefs = context.getSharedPreferences("webforge_multi_ai_prefs", Context.MODE_PRIVATE)
    private val adminRepo by lazy { runCatching { AdminConfigRepository(context.applicationContext) }.getOrNull() }

    private val _state = MutableStateFlow(
        WebForgeAiWorkspaceState(
            gatewayUrl = loadSavedGatewayUrl(),
            adminSettings = AiAdminGatewaySettings(gatewayUrl = loadSavedGatewayUrl()),
        ),
    )
    val state: StateFlow<WebForgeAiWorkspaceState> = _state.asStateFlow()

    private val _lastPrePatchBackup = MutableStateFlow<PrePatchBackup?>(null)
    val lastPrePatchBackup: StateFlow<PrePatchBackup?> = _lastPrePatchBackup.asStateFlow()

    private var authObserverJob: Job? = null
    private var conversationsJob: Job? = null
    private var messagesJob: Job? = null
    private var activeStreamJob: Job? = null
    private var lastFailedPrompt: String? = null
    private var lastFailedPreferArabic: Boolean = false

    private fun loadSavedGatewayUrl(): String {
        val saved = prefs.getString("gateway_url", "")?.trim().orEmpty()
        if (saved.startsWith("https://")) return saved
        val resolved = runCatching { GeminiConfig.resolveProxyUrl(context) }.getOrNull().orEmpty()
        return if (resolved.startsWith("https://")) resolved else GeminiConfig.DEFAULT_PROXY_URL
    }

    private fun persistGatewayUrl(url: String) {
        val clean = url.trim().removeSuffix("/")
        if (clean.startsWith("https://")) {
            prefs.edit().putString("gateway_url", clean).apply()
        }
    }

    fun start() {
        if (authObserverJob != null) return
        authObserverJob = scope.launch {
            runCatching { GoogleAuthHelper.authStateFlow() }
                .getOrElse { kotlinx.coroutines.flow.flowOf(null) }
                .collectLatest { user ->
                    val uid = user?.uid.orEmpty()
                    val email = user?.email.orEmpty()
                    val signedIn = uid.isNotBlank()
                    val isAdmin = if (signedIn) {
                        runCatching { adminRepo?.checkIsAdmin() == true }.getOrDefault(false)
                    } else {
                        false
                    }

                    conversationsJob?.cancel()
                    messagesJob?.cancel()

                    _state.update { cur ->
                        cur.copy(
                            isSignedIn = signedIn,
                            userId = uid,
                            userEmail = email,
                            isAdmin = isAdmin,
                            conversations = if (signedIn) cur.conversations else emptyList(),
                            activeConversationId = if (signedIn) cur.activeConversationId else null,
                            messages = if (signedIn) cur.messages else emptyList(),
                            streamState = WfAiStreamState.Idle,
                            lastProviderSwitchNotice = null,
                        )
                    }

                    refreshCatalogAndPreferences(uid, isAdmin)

                    if (signedIn) {
                        startConversationObservation(uid)
                        withContext(Dispatchers.IO) {
                            repository.syncConversationsFromFirestore(uid)
                            refreshUsage(uid)
                        }
                    }
                }
        }
    }

    private fun startConversationObservation(userId: String) {
        conversationsJob?.cancel()
        conversationsJob = scope.launch {
            repository.observeConversations(userId)
                .catch { emit(emptyList()) }
                .collectLatest { list ->
                    val currentActive = _state.value.activeConversationId
                    val nextActive = when {
                        currentActive != null && list.any { it.id == currentActive } -> currentActive
                        list.isNotEmpty() -> list.first().id
                        else -> null
                    }
                    val activeConv = list.firstOrNull { it.id == nextActive }
                    _state.update { cur ->
                        cur.copy(
                            conversations = list,
                            activeConversationId = nextActive,
                            attachedProjectId = activeConv?.attachedProjectId ?: cur.attachedProjectId,
                            attachedProjectName = activeConv?.attachedProjectName ?: cur.attachedProjectName,
                        )
                    }
                    if (nextActive != null && nextActive != currentActive) {
                        observeMessagesFor(nextActive, userId)
                    } else if (nextActive == null) {
                        messagesJob?.cancel()
                        _state.update { it.copy(messages = emptyList()) }
                    }
                }
        }
    }

    private fun observeMessagesFor(convId: String, userId: String) {
        messagesJob?.cancel()
        messagesJob = scope.launch {
            withContext(Dispatchers.IO) {
                repository.syncMessagesFromFirestore(convId, userId)
            }
            repository.observeMessages(convId, userId)
                .catch { emit(emptyList()) }
                .collectLatest { msgs ->
                    _state.update { it.copy(messages = msgs) }
                }
        }
    }

    private var lastWorkerHealth: OpenRouterWorkerHealth? = null

    fun refreshOpenRouterStatus() {
        scope.launch {
            val health = gatewayClient.checkOpenRouterWorkerHealth(_state.value.openRouterWorkerUrl)
            lastWorkerHealth = health
            _state.update { cur ->
                val updatedProviders = cur.providers.map { p ->
                    if (p.id == AiProviderId.OPENROUTER) {
                        p.copy(
                            connectionStatus = health.status,
                            lastTestedAt = System.currentTimeMillis(),
                            lastError = if (health.ok) "" else health.message,
                        )
                    } else {
                        p
                    }
                }
                cur.copy(
                    providers = updatedProviders,
                    usageSummary = cur.usageSummary.copy(
                        workerStatus = health.status,
                        workerStatusMessage = health.message,
                    ),
                )
            }
        }
    }

    fun refreshAllProviderModels(providerId: AiProviderId? = null) {
        scope.launch {
            val workerUrl = _state.value.openRouterWorkerUrl
            val geminiProxy = GeminiConfig.resolveProxyUrl(context)
            coroutineScope {
                val orDeferred = if (providerId == null || providerId == AiProviderId.OPENROUTER) {
                    async(Dispatchers.IO) { gatewayClient.fetchOpenRouterFreeModels() }
                } else null
                val gemDeferred = if (providerId == null || providerId == AiProviderId.GEMINI) {
                    async(Dispatchers.IO) { gatewayClient.checkAndDiscoverGemini(geminiProxy, probeLegacyFallback = true) }
                } else null

                val orModels = orDeferred?.await()
                val gemDiscovery = gemDeferred?.await()
                val nowTs = System.currentTimeMillis()

                _state.update { cur ->
                    var nextModels = cur.models
                    if (orModels != null && orModels.isNotEmpty()) {
                        nextModels = nextModels.filterNot { it.providerId == AiProviderId.OPENROUTER } + orModels
                    }
                    if (gemDiscovery != null && gemDiscovery.models.isNotEmpty()) {
                        nextModels = nextModels.filterNot { it.providerId == AiProviderId.GEMINI } + gemDiscovery.models
                    }
                    val nextProviders = cur.providers.map { p ->
                        when (p.id) {
                            AiProviderId.OPENROUTER -> {
                                val count = nextModels.count { it.providerId == AiProviderId.OPENROUTER && it.isEnabled }
                                p.copy(discoveredCount = count)
                            }
                            AiProviderId.GEMINI -> if (gemDiscovery != null) {
                                val count = gemDiscovery.models.count { !it.isAutoRouter }
                                p.copy(
                                    isEnabled = gemDiscovery.ok || p.isEnabled,
                                    connectionStatus = gemDiscovery.status,
                                    lastTestedAt = nowTs,
                                    lastError = if (gemDiscovery.ok) "" else gemDiscovery.message,
                                    discoveredCount = count,
                                    isLegacyFixedProxy = gemDiscovery.isLegacyFixedProxy,
                                    proxyDetectedModel = gemDiscovery.detectedProxyModel,
                                )
                            } else p
                            else -> p
                        }
                    }
                    val selectedStillValid = nextModels.any {
                        it.providerId == cur.selectedProviderId && it.modelId == cur.selectedModelId && it.isEnabled
                    }
                    cur.copy(
                        providers = nextProviders,
                        models = nextModels,
                        selectedModelId = if (selectedStillValid) {
                            cur.selectedModelId
                        } else {
                            pickDefaultModelFor(cur.selectedProviderId, nextModels)
                        },
                    )
                }
            }
        }
    }

    suspend fun refreshCatalogAndPreferences(uid: String = _state.value.userId, isAdmin: Boolean = _state.value.isAdmin) {
        val currentUrl = _state.value.gatewayUrl
        val workerUrl = _state.value.openRouterWorkerUrl
        val geminiProxy = GeminiConfig.resolveProxyUrl(context)

        val (workerHealth, openRouterFreeModels, geminiDiscovery, catalog) = coroutineScope {
            val workerJob = async(Dispatchers.IO) { gatewayClient.checkOpenRouterWorkerHealth(workerUrl) }
            val orModelsJob = async(Dispatchers.IO) { gatewayClient.fetchOpenRouterFreeModels() }
            val geminiJob = async(Dispatchers.IO) { gatewayClient.checkAndDiscoverGemini(geminiProxy, probeLegacyFallback = true) }
            val catalogJob = async(Dispatchers.IO) {
                val remote = gatewayClient.fetchPublicCatalog(currentUrl).getOrNull()
                    ?: repository.loadSignedInMultiModelCatalogFromFirestore()
                if (isAdmin && uid.isNotBlank()) {
                    gatewayClient.fetchAdminConfig(currentUrl).getOrNull() ?: remote
                } else {
                    remote
                }
            }
            Quad4(workerJob.await(), orModelsJob.await(), geminiJob.await(), catalogJob.await())
        }
        lastWorkerHealth = workerHealth

        val prefsTriple = if (uid.isNotBlank()) {
            withContext(Dispatchers.IO) { repository.loadUserPreferences(uid) }
        } else {
            null
        }

        val nowTs = System.currentTimeMillis()
        _state.update { cur ->
            val nextSettings = catalog?.settings ?: cur.adminSettings
            val baseProviders = catalog?.providers?.takeIf { it.isNotEmpty() } ?: cur.providers
            var nextModels = catalog?.models?.takeIf { it.isNotEmpty() } ?: cur.models

            if (openRouterFreeModels.isNotEmpty()) {
                nextModels = nextModels.filterNot { it.providerId == AiProviderId.OPENROUTER } + openRouterFreeModels
            }
            if (geminiDiscovery.ok && geminiDiscovery.models.isNotEmpty()) {
                nextModels = nextModels.filterNot { it.providerId == AiProviderId.GEMINI } + geminiDiscovery.models
            }

            val nextProviders = baseProviders.map { p ->
                when (p.id) {
                    AiProviderId.OPENROUTER -> p.copy(
                        isEnabled = true,
                        connectionStatus = workerHealth.status,
                        lastTestedAt = nowTs,
                        lastError = if (workerHealth.ok) "" else workerHealth.message,
                        discoveredCount = nextModels.count { it.providerId == AiProviderId.OPENROUTER && it.isEnabled },
                    )
                    AiProviderId.GEMINI -> p.copy(
                        isEnabled = geminiDiscovery.ok || p.isEnabled,
                        hasApiKey = geminiDiscovery.ok || p.hasApiKey,
                        maskedApiKey = if (geminiDiscovery.ok) "worker-managed" else p.maskedApiKey,
                        connectionStatus = if (geminiDiscovery.ok) ProviderConnectionStatus.CONNECTED else p.connectionStatus,
                        lastTestedAt = nowTs,
                        lastError = if (geminiDiscovery.ok) "" else geminiDiscovery.message,
                        discoveredCount = geminiDiscovery.models.count { !it.isAutoRouter },
                        isLegacyFixedProxy = geminiDiscovery.isLegacyFixedProxy,
                        proxyDetectedModel = geminiDiscovery.detectedProxyModel,
                    )
                    else -> p.copy(
                        discoveredCount = nextModels.count { it.providerId == p.id && it.isEnabled },
                    )
                }
            }

            val activeConv = cur.conversations.firstOrNull { it.id == cur.activeConversationId }

            fun isUsableProvider(pid: AiProviderId): Boolean {
                val cfg = nextProviders.firstOrNull { it.id == pid } ?: return false
                return cfg.isEnabled && (
                    pid == AiProviderId.OPENROUTER ||
                        cfg.connectionStatus == ProviderConnectionStatus.CONNECTED ||
                        (pid == AiProviderId.GEMINI && GeminiConfig.isAiEnabled(context))
                    )
            }

            val candidateProvider = activeConv?.providerId
                ?: prefsTriple?.first
                ?: nextSettings.defaultProviderId
            val resolvedProvider = if (isUsableProvider(candidateProvider)) candidateProvider else AiProviderId.OPENROUTER
            val candidateModel = activeConv?.modelId ?: prefsTriple?.second ?: nextSettings.defaultModelId
            val resolvedModel = candidateModel
                .takeIf { m ->
                    nextModels.any { it.modelId == m && it.providerId == resolvedProvider && it.isEnabled } &&
                        !(resolvedProvider == AiProviderId.OPENROUTER && !AiFreeRouteGuard.isAllowedFreeOpenRouterModel(m))
                }
                ?: pickDefaultModelFor(resolvedProvider, nextModels)
            val resolvedMode = activeConv?.mode ?: prefsTriple?.third ?: cur.selectedMode

            cur.copy(
                gatewayUrl = nextSettings.gatewayUrl.ifBlank { cur.gatewayUrl },
                openRouterWorkerUrl = nextSettings.openRouterWorkerUrl.ifBlank { cur.openRouterWorkerUrl },
                adminSettings = nextSettings,
                providers = nextProviders,
                models = nextModels,
                selectedProviderId = resolvedProvider,
                selectedModelId = resolvedModel,
                selectedMode = resolvedMode,
                usageSummary = cur.usageSummary.copy(
                    workerStatus = workerHealth.status,
                    workerStatusMessage = workerHealth.message,
                ),
                adminRecentErrors = catalog?.errorLogs ?: cur.adminRecentErrors,
                adminProviderTotals = catalog?.providerTotals ?: cur.adminProviderTotals,
            )
        }
    }

    private suspend fun refreshUsage(uid: String) {
        if (uid.isBlank()) return
        val settings = _state.value.adminSettings
        val local = repository.getLocalUsageSummary(uid, settings, lastWorkerHealth)
        val remote = gatewayClient.fetchUsageSummary(_state.value.gatewayUrl).getOrNull()
        val summary = if (remote != null) {
            local.copy(
                dailyMessagesUsed = maxOf(local.dailyMessagesUsed, remote.dailyMessagesUsed),
                dailyTokensUsed = maxOf(local.dailyTokensUsed, remote.dailyTokensUsed),
                monthlyTokensUsed = maxOf(local.monthlyTokensUsed, remote.monthlyTokensUsed),
            )
        } else {
            local
        }
        _state.update { it.copy(usageSummary = summary) }
    }

    private fun pickDefaultModelFor(
        providerId: AiProviderId,
        models: List<AiModelDescriptor> = _state.value.models,
    ): String {
        val enabled = models.filter {
            it.providerId == providerId &&
                it.isEnabled &&
                !(providerId == AiProviderId.OPENROUTER && !AiFreeRouteGuard.isAllowedFreeOpenRouterModel(it.modelId))
        }
        val pool = enabled.ifEmpty { models.filter { it.providerId == providerId } }
        return pool.firstOrNull { it.isDefault }?.modelId
            ?: pool.firstOrNull()?.modelId
            ?: when (providerId) {
                AiProviderId.OPENROUTER -> OPENROUTER_DEFAULT_MODEL
                AiProviderId.GEMINI -> "gemini-2.5-flash"
                AiProviderId.CHATGPT -> "gpt-4o-mini"
                AiProviderId.CLAUDE -> "claude-sonnet-4-20250514"
                AiProviderId.DEEPSEEK -> "deepseek-chat"
                AiProviderId.GROK -> "grok-3"
                AiProviderId.GROQ -> "llama-3.3-70b-versatile"
                AiProviderId.LLAMA -> "meta-llama/llama-3.3-70b-instruct"
                AiProviderId.QWEN -> "qwen/qwen-2.5-coder-32b-instruct"
                AiProviderId.MISTRAL -> "mistralai/mistral-large-latest"
            }
    }

    fun selectProvider(providerId: AiProviderId) {
        val cur = _state.value
        val previousProvider = cur.selectedProviderId
        val nextModel = pickDefaultModelFor(providerId, cur.models)
        val hasExistingHistory = cur.messages.isNotEmpty()
        val switchNotice = if (hasExistingHistory && previousProvider != providerId) {
            providerId.shortName
        } else {
            null
        }
        _state.update {
            it.copy(
                selectedProviderId = providerId,
                selectedModelId = nextModel,
                lastProviderSwitchNotice = switchNotice,
            )
        }
        val uid = cur.userId
        val convId = cur.activeConversationId
        if (uid.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                if (convId != null) {
                    repository.updateConversationModel(convId, uid, providerId, nextModel)
                }
                repository.saveUserPreferences(uid, providerId, nextModel, cur.selectedMode)
            }
        }
    }

    fun selectModel(modelId: String) {
        val cur = _state.value
        val matchedModel = cur.models.firstOrNull { it.providerId == cur.selectedProviderId && it.modelId == modelId }
            ?: cur.models.firstOrNull { it.modelId == modelId }
        val targetProvider = matchedModel?.providerId ?: cur.selectedProviderId
        _state.update {
            it.copy(
                selectedProviderId = targetProvider,
                selectedModelId = modelId,
            )
        }
        val uid = cur.userId
        val convId = cur.activeConversationId
        if (uid.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                if (convId != null) {
                    repository.updateConversationModel(convId, uid, targetProvider, modelId)
                }
                repository.saveUserPreferences(uid, targetProvider, modelId, cur.selectedMode)
            }
        }
    }

    fun selectMode(mode: WebForgeAiMode) {
        val cur = _state.value
        _state.update { it.copy(selectedMode = mode) }
        val uid = cur.userId
        val convId = cur.activeConversationId
        if (uid.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                if (convId != null) {
                    repository.updateConversationMode(convId, uid, mode)
                }
                repository.saveUserPreferences(uid, cur.selectedProviderId, cur.selectedModelId, mode)
            }
        }
    }

    fun dismissSwitchNotice() {
        _state.update { it.copy(lastProviderSwitchNotice = null) }
    }

    fun createNewConversation(title: String = "WebForge AI") {
        val cur = _state.value
        if (!cur.isSignedIn || cur.userId.isBlank()) return
        scope.launch {
            val conv = withContext(Dispatchers.IO) {
                repository.createConversation(
                    userId = cur.userId,
                    title = title,
                    mode = cur.selectedMode,
                    providerId = cur.selectedProviderId,
                    modelId = cur.selectedModelId,
                    attachedProjectId = cur.attachedProjectId,
                    attachedProjectName = cur.attachedProjectName,
                )
            }
            _state.update { it.copy(activeConversationId = conv.id, lastProviderSwitchNotice = null) }
            observeMessagesFor(conv.id, cur.userId)
        }
    }

    fun selectConversation(conversationId: String) {
        val cur = _state.value
        val target = cur.conversations.firstOrNull { it.id == conversationId } ?: return
        _state.update {
            it.copy(
                activeConversationId = target.id,
                selectedProviderId = target.providerId,
                selectedModelId = target.modelId,
                selectedMode = target.mode,
                attachedProjectId = target.attachedProjectId,
                attachedProjectName = target.attachedProjectName,
                lastProviderSwitchNotice = null,
                streamState = WfAiStreamState.Idle,
            )
        }
        observeMessagesFor(target.id, cur.userId)
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val uid = _state.value.userId
        if (uid.isBlank() || newTitle.isBlank()) return
        scope.launch(Dispatchers.IO) {
            repository.renameConversation(conversationId, uid, newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        val cur = _state.value
        if (cur.userId.isBlank()) return
        if (cur.activeConversationId == conversationId) {
            stopGeneration()
        }
        scope.launch(Dispatchers.IO) {
            repository.deleteConversation(conversationId, cur.userId)
        }
    }

    fun attachActiveWorkspaceProject() {
        val pid = workspaceBridge.getProjectId().takeIf { it > 0L }
        val pname = workspaceBridge.getProjectName().trim().ifBlank { "WebForge Project" }
        attachProject(pid, pname)
    }

    fun attachProject(projectId: Long?, projectName: String) {
        val cur = _state.value
        _state.update {
            it.copy(
                attachedProjectId = projectId,
                attachedProjectName = projectName,
            )
        }
        val uid = cur.userId
        val convId = cur.activeConversationId
        if (uid.isNotBlank() && convId != null) {
            scope.launch(Dispatchers.IO) {
                repository.updateConversationProject(convId, uid, projectId, projectName)
            }
        }
    }

    fun detachProject() {
        attachProject(null, "")
    }

    fun attachImageFromUri(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            val encoded = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream) ?: return@use null
                    val scaled = scaleDownBitmap(bmp, 1024)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }
            }.getOrNull()
            if (!encoded.isNullOrBlank()) {
                _state.update {
                    it.copy(
                        pendingImageBase64 = encoded,
                        pendingImageMimeType = "image/jpeg",
                    )
                }
            }
        }
    }

    fun attachDocumentFromUri(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            val fileName = resolveFileName(uri)
            if (MultiModelPatchCodec.isSensitiveProjectFile(fileName)) {
                workspaceBridge.notifyMessage("Sensitive files (.env, .jks, google-services.json, keys) are blocked from AI context.")
                return@launch
            }
            val snippet = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readNBytes(28_000)
                    bytes.toString(Charsets.UTF_8)
                }
            }.getOrNull().orEmpty()
            if (snippet.isNotBlank()) {
                _state.update {
                    it.copy(
                        pendingFileName = fileName,
                        pendingFileSnippet = snippet.take(14_000),
                    )
                }
            }
        }
    }

    fun clearPendingAttachments() {
        _state.update {
            it.copy(
                pendingImageBase64 = null,
                pendingImageMimeType = null,
                pendingFileName = null,
                pendingFileSnippet = null,
            )
        }
    }

    fun sendMessage(rawPrompt: String, preferArabic: Boolean) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        if (activeStreamJob?.isActive == true) return
        val cur = _state.value

        if (!cur.isSignedIn || cur.userId.isBlank()) {
            _state.update {
                it.copy(
                    streamState = WfAiStreamState.Error(
                        providerId = cur.selectedProviderId,
                        modelId = cur.selectedModelId,
                        message = if (preferArabic) "سجّل الدخول بحساب Google لاستخدام WebForge AI." else "Sign in with Google to use WebForge AI.",
                        code = "AUTH_REQUIRED",
                    ),
                )
            }
            return
        }

        if (cur.adminSettings.emergencyStop || !cur.adminSettings.multiModelEnabled) {
            _state.update {
                it.copy(
                    streamState = WfAiStreamState.Error(
                        providerId = cur.selectedProviderId,
                        modelId = cur.selectedModelId,
                        message = if (preferArabic) "خدمة WebForge AI متوقفة مؤقتاً من لوحة الإدارة." else "WebForge AI is temporarily disabled by Admin.",
                        code = "SERVICE_DISABLED",
                    ),
                )
            }
            return
        }

        val activeProviderCfg = cur.providers.firstOrNull { it.id == cur.selectedProviderId }
        if (activeProviderCfg != null && !activeProviderCfg.isEnabled) {
            _state.update {
                it.copy(
                    streamState = WfAiStreamState.Error(
                        providerId = cur.selectedProviderId,
                        modelId = cur.selectedModelId,
                        message = if (preferArabic) "تم إيقاف مزوّد ${cur.selectedProviderId.shortName} من لوحة الإدارة." else "${cur.selectedProviderId.shortName} is disabled by Admin.",
                        code = "PROVIDER_DISABLED",
                    ),
                )
            }
            return
        }

        if (cur.selectedProviderId != AiProviderId.OPENROUTER &&
            cur.selectedProviderId != AiProviderId.GEMINI &&
            activeProviderCfg?.connectionStatus != ProviderConnectionStatus.CONNECTED
        ) {
            _state.update {
                it.copy(
                    streamState = WfAiStreamState.Error(
                        providerId = cur.selectedProviderId,
                        modelId = cur.selectedModelId,
                        message = if (preferArabic) {
                            "مزوّد ${cur.selectedProviderId.shortName} غير مهيأ أو غير متصل حالياً. استخدم OpenRouter Free أو Google Gemini."
                        } else {
                            "${cur.selectedProviderId.shortName} is not configured/connected yet. Use OpenRouter Free or Google Gemini."
                        },
                        code = "PROVIDER_NOT_CONNECTED",
                    ),
                )
            }
            return
        }

        val chosenModelDesc = cur.models.firstOrNull { it.modelId == cur.selectedModelId && it.providerId == cur.selectedProviderId }
        if (AiFreeRouteGuard.isPaidModelBlockedOnFreeRoute(cur.selectedProviderId, cur.selectedModelId, chosenModelDesc)) {
            _state.update {
                it.copy(
                    streamState = WfAiStreamState.Error(
                        providerId = cur.selectedProviderId,
                        modelId = cur.selectedModelId,
                        message = if (preferArabic) {
                            "لا يُسمح باستخدام نموذج مدفوع (${cur.selectedModelId}) عبر المسار المجاني openrouter/free."
                        } else {
                            "Paid model (${cur.selectedModelId}) is blocked on the free openrouter/free route."
                        },
                        code = "PAID_MODEL_FORBIDDEN",
                    ),
                )
            }
            return
        }

        lastFailedPrompt = prompt
        lastFailedPreferArabic = preferArabic

        activeStreamJob?.cancel()
        activeStreamJob = scope.launch {
            val snapshot = _state.value
            val uid = snapshot.userId
            val chosenProvider = snapshot.selectedProviderId
            val chosenModelId = snapshot.selectedModelId
            val chosenMode = snapshot.selectedMode
            val modelDesc = snapshot.models.firstOrNull { it.modelId == chosenModelId && it.providerId == chosenProvider }

            // Enforce per-user daily/monthly quotas & rapid spam protection before sending any request
            val quotaCheck = withContext(Dispatchers.IO) {
                repository.checkAndReserveQuota(
                    userId = uid,
                    settings = snapshot.adminSettings,
                    promptText = prompt,
                    preferArabic = preferArabic,
                )
            }
            if (!quotaCheck.allowed) {
                withContext(Dispatchers.IO) {
                    repository.recordUsageLog(
                        userId = uid,
                        conversationId = snapshot.activeConversationId,
                        providerId = chosenProvider,
                        modelId = chosenModelId,
                        mode = chosenMode,
                        tokenInput = 0,
                        tokenOutput = 0,
                        estimatedCostUsd = 0.0,
                        latencyMs = 0L,
                        status = if (quotaCheck.code.contains("QUOTA")) "QUOTA_BLOCKED" else "RATE_LIMITED",
                        errorCode = quotaCheck.code,
                        errorSummary = quotaCheck.reason,
                    )
                    refreshUsage(uid)
                }
                _state.update {
                    it.copy(
                        streamState = WfAiStreamState.Error(
                            providerId = chosenProvider,
                            modelId = chosenModelId,
                            message = quotaCheck.reason,
                            code = quotaCheck.code,
                        ),
                    )
                }
                return@launch
            }

            val convId = snapshot.activeConversationId ?: withContext(Dispatchers.IO) {
                val title = prompt.lineSequence().firstOrNull().orEmpty().take(36).ifBlank { "WebForge AI" }
                val created = repository.createConversation(
                    userId = uid,
                    title = title,
                    mode = chosenMode,
                    providerId = chosenProvider,
                    modelId = chosenModelId,
                    attachedProjectId = snapshot.attachedProjectId,
                    attachedProjectName = snapshot.attachedProjectName,
                )
                _state.update { it.copy(activeConversationId = created.id) }
                observeMessagesFor(created.id, uid)
                created.id
            }

            val pendingImg = snapshot.pendingImageBase64
            val pendingMime = snapshot.pendingImageMimeType
            val pendingFile = snapshot.pendingFileName
            val pendingSnippet = snapshot.pendingFileSnippet

            val userMsg = WfAiMessage(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}",
                conversationId = convId,
                userId = uid,
                isUser = true,
                content = prompt,
                providerId = chosenProvider,
                modelId = chosenModelId,
                mode = chosenMode,
                attachedImageBase64 = pendingImg,
                attachedFileName = pendingFile,
                createdAt = System.currentTimeMillis(),
            )
            withContext(Dispatchers.IO) {
                repository.appendMessage(userMsg)
            }
            clearPendingAttachments()

            _state.update {
                it.copy(
                    streamState = WfAiStreamState.Connecting(chosenProvider, chosenModelId),
                )
            }

            val (projHtml, projAssets) = loadAttachedProjectData(snapshot.attachedProjectId, snapshot.attachedProjectName)
            val includeProject = snapshot.attachedProjectName.isNotBlank() || chosenMode == WebForgeAiMode.AI_PROGRAMMER

            val turns = AiContextBridge.convertHistoryForProvider(
                history = snapshot.messages,
                targetProviderId = chosenProvider,
                targetModel = modelDesc,
                newUserMessage = prompt,
                projectHtml = projHtml,
                projectAssets = projAssets,
                includeProjectContext = includeProject,
                pendingImageBase64 = pendingImg,
                pendingImageMimeType = pendingMime,
                pendingFileName = pendingFile,
                pendingFileSnippet = pendingSnippet,
            )

            val systemPrompt = AiContextBridge.buildSystemPrompt(
                mode = chosenMode,
                preferArabic = preferArabic,
                attachedProjectName = snapshot.attachedProjectName,
            )

            val startedMs = System.currentTimeMillis()
            var actualProvider = chosenProvider
            var actualModel = chosenModelId

            if (chosenProvider == AiProviderId.OPENROUTER) {
                try {
                    val result = gatewayClient.sendOpenRouterChat(
                        workerUrl = snapshot.openRouterWorkerUrl,
                        modelId = chosenModelId,
                        systemPrompt = systemPrompt,
                        turns = turns,
                        preferArabic = preferArabic,
                    )
                    result.onSuccess { replyObj ->
                        val raw = replyObj.reply.trim()
                        val displayModelId = if (replyObj.model.isNotBlank() && !replyObj.model.equals(chosenModelId, ignoreCase = true)) {
                            "$chosenModelId → ${replyObj.model}"
                        } else {
                            chosenModelId
                        }
                        val parsed = if (chosenMode == WebForgeAiMode.AI_PROGRAMMER) {
                            AiContextBridge.parseAiProgrammerResponse(raw, preferArabic)
                        } else {
                            ParsedAiOutput(explanation = raw, filePatches = emptyList(), deletePaths = emptyList())
                        }
                        val assistantMsg = WfAiMessage(
                            id = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}",
                            conversationId = convId,
                            userId = uid,
                            isUser = false,
                            content = raw,
                            providerId = AiProviderId.OPENROUTER,
                            modelId = displayModelId,
                            routedModel = replyObj.model,
                            mode = chosenMode,
                            tokenInput = replyObj.inputTokens,
                            tokenOutput = replyObj.outputTokens,
                            estimatedCostUsd = 0.0,
                            filePatches = parsed.filePatches,
                            deletePaths = parsed.deletePaths,
                            status = "COMPLETED",
                            createdAt = System.currentTimeMillis(),
                        )
                        val healthOk = OpenRouterWorkerHealth(
                            ok = true,
                            status = ProviderConnectionStatus.CONNECTED,
                            provider = replyObj.provider,
                            defaultModel = chosenModelId,
                            message = "OpenRouter Worker Online",
                            latencyMs = System.currentTimeMillis() - startedMs,
                        )
                        lastWorkerHealth = healthOk
                        withContext(Dispatchers.IO) {
                            repository.appendMessage(assistantMsg)
                            repository.recordUsageLog(
                                userId = uid,
                                conversationId = convId,
                                providerId = AiProviderId.OPENROUTER,
                                modelId = displayModelId,
                                mode = chosenMode,
                                tokenInput = replyObj.inputTokens,
                                tokenOutput = replyObj.outputTokens,
                                estimatedCostUsd = 0.0,
                                latencyMs = healthOk.latencyMs,
                                status = "OK",
                            )
                            refreshUsage(uid)
                        }
                        lastFailedPrompt = null
                        _state.update { curState ->
                            val updatedProviders = curState.providers.map { p ->
                                if (p.id == AiProviderId.OPENROUTER) {
                                    p.copy(connectionStatus = ProviderConnectionStatus.CONNECTED, lastError = "")
                                } else p
                            }
                            curState.copy(providers = updatedProviders, streamState = WfAiStreamState.Idle)
                        }
                    }.onFailure { err ->
                        val httpErr = err as? OpenRouterHttpException
                        val safeMsg = AiFreeRouteGuard.sanitizeSecretText(err.localizedMessage ?: "OpenRouter request failed")
                        val code = httpErr?.code ?: "OPENROUTER_ERROR"
                        val errHealth = OpenRouterWorkerHealth(
                            ok = false,
                            status = if (httpErr?.httpStatus in listOf(401, 403, 500, 502, 503)) ProviderConnectionStatus.ERROR else ProviderConnectionStatus.CONNECTED,
                            provider = "OpenRouter",
                            defaultModel = chosenModelId,
                            message = safeMsg,
                            latencyMs = System.currentTimeMillis() - startedMs,
                        )
                        lastWorkerHealth = errHealth
                        withContext(Dispatchers.IO) {
                            repository.recordUsageLog(
                                userId = uid,
                                conversationId = convId,
                                providerId = AiProviderId.OPENROUTER,
                                modelId = chosenModelId,
                                mode = chosenMode,
                                tokenInput = 0,
                                tokenOutput = 0,
                                estimatedCostUsd = 0.0,
                                latencyMs = errHealth.latencyMs,
                                status = "ERROR",
                                errorCode = code,
                                errorSummary = safeMsg.take(180),
                            )
                            refreshUsage(uid)
                        }
                        _state.update {
                            it.copy(
                                streamState = WfAiStreamState.Error(
                                    providerId = AiProviderId.OPENROUTER,
                                    modelId = chosenModelId,
                                    message = safeMsg,
                                    code = code,
                                ),
                            )
                        }
                    }
                } catch (_: CancellationException) {
                    _state.update { it.copy(streamState = WfAiStreamState.Idle) }
                } catch (t: Throwable) {
                    val safeMsg = AiFreeRouteGuard.sanitizeSecretText(t.localizedMessage ?: "Request failed")
                    _state.update {
                        it.copy(
                            streamState = WfAiStreamState.Error(
                                providerId = AiProviderId.OPENROUTER,
                                modelId = chosenModelId,
                                message = safeMsg,
                                code = "EXCEPTION",
                            ),
                        )
                    }
                }
                return@launch
            }

            if (chosenProvider == AiProviderId.GEMINI) {
                val resolvedGeminiModel = if (chosenModelId.equals(AUTO_MODEL_ID, ignoreCase = true) || chosenModelId.isBlank()) {
                    pickAutoGeminiModel(snapshot.models, chosenMode)
                } else {
                    chosenModelId.removePrefix("models/")
                }
                val geminiTurns = turns.map { t ->
                    GeminiChatTurn(
                        role = if (t.role == "assistant") "model" else "user",
                        text = t.content,
                        imageBase64 = t.imageBase64,
                        imageMimeType = t.imageMimeType,
                    )
                }
                val accumulatedText = StringBuilder()
                val accumulatedReasoning = StringBuilder()
                var detectedModelVersion = ""
                var inputTok = 0
                var outputTok = 0
                try {
                    GeminiRest.streamConversationWithMeta(
                        turns = geminiTurns,
                        systemInstruction = systemPrompt,
                        maxOutputTokens = modelDesc?.maxOutputTokens ?: 8_192,
                        proxyOverride = GeminiConfig.resolveProxyUrl(context),
                        modelOverride = resolvedGeminiModel,
                    ).collect { ev ->
                        when (ev) {
                            is GeminiStreamEvent.ModelVersion -> {
                                if (ev.modelVersion.isNotBlank()) detectedModelVersion = ev.modelVersion
                            }
                            is GeminiStreamEvent.Reasoning -> {
                                accumulatedReasoning.append(ev.text)
                                _state.update {
                                    it.copy(
                                        streamState = WfAiStreamState.Streaming(
                                            providerId = AiProviderId.GEMINI,
                                            modelId = detectedModelVersion.ifBlank { resolvedGeminiModel },
                                            partialText = accumulatedText.toString(),
                                            partialReasoning = accumulatedReasoning.toString(),
                                        ),
                                    )
                                }
                            }
                            is GeminiStreamEvent.Text -> {
                                accumulatedText.append(ev.delta)
                                _state.update {
                                    it.copy(
                                        streamState = WfAiStreamState.Streaming(
                                            providerId = AiProviderId.GEMINI,
                                            modelId = detectedModelVersion.ifBlank { resolvedGeminiModel },
                                            partialText = accumulatedText.toString(),
                                            partialReasoning = accumulatedReasoning.toString(),
                                        ),
                                    )
                                }
                            }
                            is GeminiStreamEvent.Usage -> {
                                if (ev.promptTokens > 0) inputTok = ev.promptTokens
                                if (ev.outputTokens > 0) outputTok = ev.outputTokens
                            }
                        }
                    }

                    val raw = accumulatedText.toString().trim()
                    if (raw.isEmpty()) {
                        throw IllegalStateException(
                            if (preferArabic) "أعاد Gemini رداً فارغاً. حاول مرة أخرى." else "Gemini returned an empty response.",
                        )
                    }
                    val actualRouted = detectedModelVersion.ifBlank { resolvedGeminiModel }
                    val displayModel = if (!actualRouted.equals(chosenModelId, ignoreCase = true) && chosenModelId != AUTO_MODEL_ID) {
                        "$chosenModelId → $actualRouted"
                    } else if (chosenModelId == AUTO_MODEL_ID) {
                        "Auto → $actualRouted"
                    } else {
                        actualRouted
                    }
                    if (inputTok == 0) inputTok = (turns.sumOf { it.content.length } / 4).coerceAtLeast(1)
                    if (outputTok == 0) outputTok = (raw.length / 4).coerceAtLeast(1)

                    val parsed = if (chosenMode == WebForgeAiMode.AI_PROGRAMMER) {
                        AiContextBridge.parseAiProgrammerResponse(raw, preferArabic)
                    } else {
                        ParsedAiOutput(explanation = raw, filePatches = emptyList(), deletePaths = emptyList())
                    }

                    val assistantMsg = WfAiMessage(
                        id = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}",
                        conversationId = convId,
                        userId = uid,
                        isUser = false,
                        content = raw,
                        reasoningSummary = accumulatedReasoning.toString().trim(),
                        providerId = AiProviderId.GEMINI,
                        modelId = displayModel,
                        routedModel = actualRouted,
                        mode = chosenMode,
                        tokenInput = inputTok,
                        tokenOutput = outputTok,
                        estimatedCostUsd = 0.0,
                        filePatches = parsed.filePatches,
                        deletePaths = parsed.deletePaths,
                        status = "COMPLETED",
                        createdAt = System.currentTimeMillis(),
                    )
                    withContext(Dispatchers.IO) {
                        repository.appendMessage(assistantMsg)
                        repository.recordUsageLog(
                            userId = uid,
                            conversationId = convId,
                            providerId = AiProviderId.GEMINI,
                            modelId = actualRouted,
                            mode = chosenMode,
                            tokenInput = inputTok,
                            tokenOutput = outputTok,
                            estimatedCostUsd = 0.0,
                            latencyMs = System.currentTimeMillis() - startedMs,
                            status = "OK",
                        )
                        refreshUsage(uid)
                    }
                    lastFailedPrompt = null
                    _state.update { curState ->
                        val updatedProviders = curState.providers.map { p ->
                            if (p.id == AiProviderId.GEMINI) {
                                p.copy(
                                    isEnabled = true,
                                    connectionStatus = ProviderConnectionStatus.CONNECTED,
                                    lastTestedAt = System.currentTimeMillis(),
                                    lastError = "",
                                )
                            } else p
                        }
                        curState.copy(providers = updatedProviders, streamState = WfAiStreamState.Idle)
                    }
                } catch (_: CancellationException) {
                    _state.update { it.copy(streamState = WfAiStreamState.Idle) }
                } catch (t: Throwable) {
                    val safeMsg = AiFreeRouteGuard.sanitizeSecretText(t.localizedMessage ?: "Gemini request failed")
                    withContext(Dispatchers.IO) {
                        repository.recordUsageLog(
                            userId = uid,
                            conversationId = convId,
                            providerId = AiProviderId.GEMINI,
                            modelId = resolvedGeminiModel,
                            mode = chosenMode,
                            tokenInput = 0,
                            tokenOutput = 0,
                            estimatedCostUsd = 0.0,
                            latencyMs = System.currentTimeMillis() - startedMs,
                            status = "ERROR",
                            errorCode = "GEMINI_ERROR",
                            errorSummary = safeMsg.take(180),
                        )
                        refreshUsage(uid)
                    }
                    _state.update {
                        it.copy(
                            streamState = WfAiStreamState.Error(
                                providerId = AiProviderId.GEMINI,
                                modelId = resolvedGeminiModel,
                                message = safeMsg,
                                code = "GEMINI_ERROR",
                            ),
                        )
                    }
                }
                return@launch
            }

            val accumulatedText = StringBuilder()
            val accumulatedReasoning = StringBuilder()
            var streamFailed = false

            try {
                gatewayClient.streamChat(
                    gatewayUrl = snapshot.gatewayUrl,
                    conversationId = convId,
                    providerId = chosenProvider,
                    modelId = chosenModelId,
                    mode = chosenMode,
                    systemPrompt = systemPrompt,
                    turns = turns,
                    maxTokens = modelDesc?.maxOutputTokens ?: 8_192,
                ).collect { ev ->
                    when (ev) {
                        is GatewayStreamEvent.Meta -> {
                            actualProvider = ev.providerId
                            actualModel = ev.modelId.ifBlank { chosenModelId }
                        }
                        is GatewayStreamEvent.Reasoning -> {
                            accumulatedReasoning.append(ev.text)
                            _state.update {
                                it.copy(
                                    streamState = WfAiStreamState.Streaming(
                                        providerId = actualProvider,
                                        modelId = actualModel,
                                        partialText = accumulatedText.toString(),
                                        partialReasoning = accumulatedReasoning.toString(),
                                    ),
                                )
                            }
                        }
                        is GatewayStreamEvent.Delta -> {
                            accumulatedText.append(ev.text)
                            _state.update {
                                it.copy(
                                    streamState = WfAiStreamState.Streaming(
                                        providerId = actualProvider,
                                        modelId = actualModel,
                                        partialText = accumulatedText.toString(),
                                        partialReasoning = accumulatedReasoning.toString(),
                                    ),
                                )
                            }
                        }
                        is GatewayStreamEvent.Done -> {
                            val raw = accumulatedText.toString().trim()
                            if (raw.isNotEmpty()) {
                                val parsed = if (chosenMode == WebForgeAiMode.AI_PROGRAMMER) {
                                    AiContextBridge.parseAiProgrammerResponse(raw, preferArabic)
                                } else {
                                    ParsedAiOutput(explanation = raw, filePatches = emptyList(), deletePaths = emptyList())
                                }
                                val assistantMsg = WfAiMessage(
                                    id = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}",
                                    conversationId = convId,
                                    userId = uid,
                                    isUser = false,
                                    content = raw,
                                    reasoningSummary = accumulatedReasoning.toString().trim(),
                                    providerId = actualProvider,
                                    modelId = actualModel,
                                    mode = chosenMode,
                                    tokenInput = ev.inputTokens,
                                    tokenOutput = ev.outputTokens,
                                    estimatedCostUsd = ev.estimatedCostUsd,
                                    filePatches = parsed.filePatches,
                                    deletePaths = parsed.deletePaths,
                                    status = "COMPLETED",
                                    createdAt = System.currentTimeMillis(),
                                )
                                withContext(Dispatchers.IO) {
                                    repository.appendMessage(assistantMsg)
                                    repository.recordUsageLog(
                                        userId = uid,
                                        conversationId = convId,
                                        providerId = actualProvider,
                                        modelId = actualModel,
                                        mode = chosenMode,
                                        tokenInput = ev.inputTokens,
                                        tokenOutput = ev.outputTokens,
                                        estimatedCostUsd = ev.estimatedCostUsd,
                                        latencyMs = System.currentTimeMillis() - startedMs,
                                        status = "OK",
                                    )
                                    refreshUsage(uid)
                                }
                                lastFailedPrompt = null
                            }
                            _state.update { it.copy(streamState = WfAiStreamState.Idle) }
                        }
                        is GatewayStreamEvent.Error -> {
                            streamFailed = true
                            val safeMsg = AiFreeRouteGuard.sanitizeSecretText(ev.message)
                            withContext(Dispatchers.IO) {
                                repository.recordUsageLog(
                                    userId = uid,
                                    conversationId = convId,
                                    providerId = actualProvider,
                                    modelId = actualModel,
                                    mode = chosenMode,
                                    tokenInput = 0,
                                    tokenOutput = 0,
                                    estimatedCostUsd = 0.0,
                                    latencyMs = System.currentTimeMillis() - startedMs,
                                    status = "ERROR",
                                    errorCode = ev.code,
                                    errorSummary = safeMsg.take(180),
                                )
                                refreshUsage(uid)
                            }
                            _state.update {
                                it.copy(
                                    streamState = WfAiStreamState.Error(
                                        providerId = actualProvider,
                                        modelId = actualModel,
                                        message = safeMsg,
                                        code = ev.code,
                                    ),
                                )
                            }
                        }
                    }
                }
                if (!streamFailed && accumulatedText.isNotEmpty() && _state.value.streamState !is WfAiStreamState.Idle) {
                    _state.update { it.copy(streamState = WfAiStreamState.Idle) }
                }
            } catch (_: CancellationException) {
                _state.update { it.copy(streamState = WfAiStreamState.Idle) }
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        streamState = WfAiStreamState.Error(
                            providerId = actualProvider,
                            modelId = actualModel,
                            message = AiFreeRouteGuard.sanitizeSecretText(t.localizedMessage ?: "Request failed"),
                            code = "EXCEPTION",
                        ),
                    )
                }
            }
        }
    }

    fun stopGeneration() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        _state.update { it.copy(streamState = WfAiStreamState.Idle) }
    }

    fun retryLastMessage(preferArabic: Boolean) {
        val last = lastFailedPrompt ?: _state.value.messages.lastOrNull { it.isUser }?.content ?: return
        sendMessage(last, preferArabic)
    }

    fun regenerateLastAssistantTurn(preferArabic: Boolean) {
        val lastUser = _state.value.messages.lastOrNull { it.isUser }?.content ?: return
        sendMessage(lastUser, preferArabic)
    }

    fun clearStreamError() {
        if (_state.value.streamState is WfAiStreamState.Error) {
            _state.update { it.copy(streamState = WfAiStreamState.Idle) }
        }
    }

    // ---- AI PROGRAMMER PATCH & DIFF ENGINE ----

    fun computePatchDiffs(patches: List<AiFilePatch>): Map<String, List<DiffLine>> {
        val currentHtml = workspaceBridge.getHtmlContent()
        val currentAssets = workspaceBridge.getAssets()
        return patches.associate { patch ->
            val cleanPath = patch.path.trim().removePrefix("./").trimStart('/')
            val oldText = if (cleanPath.equals("index.html", ignoreCase = true) || cleanPath.isBlank()) {
                currentHtml
            } else {
                currentAssets.firstOrNull { it.path.equals(cleanPath, ignoreCase = true) }?.textContent.orEmpty()
            }
            cleanPath to CodeLinterAndAudit.computeLineDiff(oldText, patch.content)
        }
    }

    fun applyProgrammerPatches(
        patches: List<AiFilePatch>,
        deletePaths: List<String> = emptyList(),
        confirmedDeletes: Boolean = false,
        preferArabic: Boolean = false,
    ) {
        val safePatches = patches.filter { !MultiModelPatchCodec.isSensitiveProjectFile(it.path) }
        val safeDeletes = if (confirmedDeletes) {
            deletePaths.filter { !MultiModelPatchCodec.isSensitiveProjectFile(it) }
        } else {
            emptyList()
        }
        if (safePatches.isEmpty() && safeDeletes.isEmpty()) return

        scope.launch {
            val activeProjectId = workspaceBridge.getProjectId()
            val prevHtml = workspaceBridge.getHtmlContent()
            val prevAssets = workspaceBridge.getAssets()

            _lastPrePatchBackup.value = PrePatchBackup(
                projectId = activeProjectId,
                htmlContent = prevHtml,
                assets = prevAssets,
            )

            if (activeProjectId > 0L) {
                withContext(Dispatchers.IO) {
                    projectRepo.saveSnapshot(
                        projectId = activeProjectId,
                        label = "Before WebForge AI Patches",
                        htmlContent = prevHtml,
                        assets = prevAssets,
                    )
                }
            }

            var nextHtml = prevHtml
            val mutableAssets = prevAssets.toMutableList()

            safePatches.forEach { patch ->
                val cleanPath = patch.path.trim().removePrefix("./").trimStart('/')
                if (cleanPath.equals("index.html", ignoreCase = true) || cleanPath.isBlank()) {
                    nextHtml = patch.content
                } else {
                    val ext = cleanPath.substringAfterLast('.', "").lowercase(Locale.US)
                    val mime = when (ext) {
                        "css" -> "text/css"
                        "js" -> "application/javascript"
                        "html", "htm" -> "text/html"
                        "json", "webmanifest" -> "application/json"
                        "svg" -> "image/svg+xml"
                        else -> "text/plain"
                    }
                    val bytesLen = patch.content.toByteArray(Charsets.UTF_8).size
                    val idx = mutableAssets.indexOfFirst { it.path.equals(cleanPath, ignoreCase = true) }
                    val updated = ProjectAsset(
                        path = cleanPath,
                        mimeType = mime,
                        textContent = patch.content,
                        sizeBytes = bytesLen,
                    )
                    if (idx >= 0) mutableAssets[idx] = updated else mutableAssets.add(updated)
                }
            }

            safeDeletes.forEach { delPath ->
                val cleanDel = delPath.trim().removePrefix("./").trimStart('/')
                if (!cleanDel.equals("index.html", ignoreCase = true)) {
                    mutableAssets.removeAll { it.path.equals(cleanDel, ignoreCase = true) }
                }
            }

            val totalChanged = safePatches.size + safeDeletes.size
            val msg = if (preferArabic) {
                "تم تطبيق $totalChanged تعديل مع حفظ نسخة احتياطية ✓"
            } else {
                "Applied $totalChanged patch(es) with auto-backup ✓"
            }
            workspaceBridge.applyWorkspaceChanges(nextHtml, mutableAssets, msg)
        }
    }

    fun rollbackLastPatch(preferArabic: Boolean = false) {
        val backup = _lastPrePatchBackup.value ?: return
        _lastPrePatchBackup.value = null
        val msg = if (preferArabic) {
            "تم التراجع واستعادة النسخة الاحتياطية السابقة ✓"
        } else {
            "Rolled back to pre-patch backup ✓"
        }
        workspaceBridge.applyWorkspaceChanges(backup.htmlContent, backup.assets, msg)
    }

    // ---- ADMIN DASHBOARD GATEWAY ACTIONS ----

    suspend fun refreshAdminDashboard(): Result<GatewayCatalogPayload> {
        val res = gatewayClient.fetchAdminConfig(_state.value.gatewayUrl)
        res.onSuccess { payload ->
            _state.update {
                it.copy(
                    adminSettings = payload.settings,
                    providers = payload.providers.ifEmpty { it.providers },
                    models = payload.models.ifEmpty { it.models },
                    adminRecentErrors = payload.errorLogs,
                    adminProviderTotals = payload.providerTotals,
                )
            }
        }
        return res
    }

    suspend fun testProviderConnection(
        providerId: AiProviderId,
        candidateApiKey: String? = null,
    ): GatewayTestResult {
        if (providerId == AiProviderId.OPENROUTER) {
            val h = gatewayClient.checkOpenRouterWorkerHealth(_state.value.openRouterWorkerUrl)
            lastWorkerHealth = h
            val gRes = GatewayTestResult(
                ok = h.ok,
                providerId = AiProviderId.OPENROUTER,
                status = h.status,
                latencyMs = h.latencyMs,
                message = h.message,
            )
            _state.update { cur ->
                val updatedProviders = cur.providers.map { p ->
                    if (p.id == AiProviderId.OPENROUTER) {
                        p.copy(
                            connectionStatus = h.status,
                            lastTestedAt = System.currentTimeMillis(),
                            lastError = if (h.ok) "" else h.message,
                        )
                    } else p
                }
                cur.copy(
                    providers = updatedProviders,
                    usageSummary = cur.usageSummary.copy(
                        workerStatus = h.status,
                        workerStatusMessage = h.message,
                    ),
                )
            }
            return gRes
        }
        if (providerId == AiProviderId.GEMINI && candidateApiKey.isNullOrBlank()) {
            val proxyUrl = GeminiConfig.resolveProxyUrl(context)
            val discovery = withContext(Dispatchers.IO) {
                gatewayClient.checkAndDiscoverGemini(proxyUrl, probeLegacyFallback = true)
            }
            val nowTs = System.currentTimeMillis()
            val gRes = GatewayTestResult(
                ok = discovery.ok,
                providerId = AiProviderId.GEMINI,
                status = discovery.status,
                latencyMs = discovery.latencyMs,
                message = discovery.message,
            )
            _state.update { cur ->
                val nextModels = if (discovery.ok && discovery.models.isNotEmpty()) {
                    cur.models.filterNot { it.providerId == AiProviderId.GEMINI } + discovery.models
                } else {
                    cur.models
                }
                val updatedProviders = cur.providers.map { p ->
                    if (p.id == AiProviderId.GEMINI) {
                        p.copy(
                            isEnabled = discovery.ok || p.isEnabled,
                            connectionStatus = discovery.status,
                            lastTestedAt = nowTs,
                            lastError = if (discovery.ok) "" else discovery.message,
                            discoveredCount = discovery.models.count { !it.isAutoRouter },
                            isLegacyFixedProxy = discovery.isLegacyFixedProxy,
                            proxyDetectedModel = discovery.detectedProxyModel,
                        )
                    } else p
                }
                cur.copy(providers = updatedProviders, models = nextModels)
            }
            return gRes
        }
        val modelId = pickDefaultModelFor(providerId)
        val res = gatewayClient.testProviderConnection(
            gatewayUrl = _state.value.gatewayUrl,
            providerId = providerId,
            modelId = modelId,
            candidateApiKey = candidateApiKey,
        )
        _state.update { cur ->
            val updatedProviders = cur.providers.map { p ->
                if (p.id == providerId) {
                    p.copy(
                        connectionStatus = res.status,
                        lastTestedAt = System.currentTimeMillis(),
                        lastError = if (res.ok) "" else res.message.take(180),
                    )
                } else {
                    p
                }
            }
            cur.copy(providers = updatedProviders)
        }
        return res
    }

    private fun pickAutoGeminiModel(models: List<AiModelDescriptor>, mode: WebForgeAiMode): String {
        val candidates = models.filter {
            it.providerId == AiProviderId.GEMINI && it.isEnabled && !it.isAutoRouter && it.modelId != AUTO_MODEL_ID
        }
        val preferredOrder = if (mode == WebForgeAiMode.AI_PROGRAMMER) {
            listOf("gemini-2.5-pro", "gemini-2.5-flash", "gemini-flash-latest", "gemini-2.5-flash-lite", "gemini-2.0-flash")
        } else {
            listOf("gemini-2.5-flash", "gemini-flash-latest", "gemini-2.5-flash-lite", "gemini-2.0-flash", "gemini-2.5-pro")
        }
        for (target in preferredOrder) {
            val found = candidates.firstOrNull { it.modelId.equals(target, ignoreCase = true) }
            if (found != null) return found.modelId
        }
        return candidates.firstOrNull()?.modelId ?: "gemini-2.5-flash"
    }

    private data class Quad4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    suspend fun saveAdminGatewayConfig(
        gatewayUrlInput: String,
        settings: AiAdminGatewaySettings,
        providers: List<AiProviderConfig>,
        writeOnlyKeys: Map<AiProviderId, String>,
        clearKeyIds: Set<AiProviderId>,
    ): Result<GatewayCatalogPayload> {
        val cleanUrl = gatewayUrlInput.trim().removeSuffix("/")
            .ifBlank { GeminiConfig.DEFAULT_PROXY_URL }
        if (!cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Gateway URL must start with https://"))
        }
        persistGatewayUrl(cleanUrl)
        val mergedSettings = settings.copy(gatewayUrl = cleanUrl)

        val gatewayResult = gatewayClient.saveAdminProviderUpdate(
            gatewayUrl = cleanUrl,
            settings = mergedSettings,
            providers = providers,
            writeOnlyKeys = writeOnlyKeys,
            clearKeyIds = clearKeyIds,
        )

        val nextProviders = gatewayResult.getOrNull()?.providers?.ifEmpty { providers } ?: providers
        val nextModels = gatewayResult.getOrNull()?.models?.ifEmpty { _state.value.models } ?: _state.value.models
        val nextSettings = gatewayResult.getOrNull()?.settings ?: mergedSettings

        val uid = _state.value.userId
        if (uid.isNotBlank()) {
            repository.publishCatalogToFirestore(uid, nextSettings, nextProviders, nextModels)
        }

        _state.update {
            it.copy(
                gatewayUrl = cleanUrl,
                adminSettings = nextSettings,
                providers = nextProviders,
                models = nextModels,
                adminRecentErrors = gatewayResult.getOrNull()?.errorLogs ?: it.adminRecentErrors,
                adminProviderTotals = gatewayResult.getOrNull()?.providerTotals ?: it.adminProviderTotals,
            )
        }
        return gatewayResult
    }

    suspend fun saveAdminModel(model: AiModelDescriptor): Result<Unit> {
        val url = _state.value.gatewayUrl
        val res = gatewayClient.upsertAdminModel(url, model)
        if (res.isSuccess) {
            _state.update { cur ->
                val idx = cur.models.indexOfFirst { it.id == model.id || (it.providerId == model.providerId && it.modelId == model.modelId) }
                val updated = if (idx >= 0) {
                    cur.models.toMutableList().apply { set(idx, model) }
                } else {
                    cur.models + model
                }
                cur.copy(models = updated)
            }
            val cur = _state.value
            if (cur.userId.isNotBlank()) {
                repository.publishCatalogToFirestore(cur.userId, cur.adminSettings, cur.providers, cur.models)
            }
        }
        return res
    }

    private suspend fun loadAttachedProjectData(
        attachedProjectId: Long?,
        attachedProjectName: String,
    ): Pair<String, List<ProjectAsset>> {
        val activeId = workspaceBridge.getProjectId()
        if (attachedProjectId == null || attachedProjectId == activeId) {
            return workspaceBridge.getHtmlContent() to workspaceBridge.getAssets()
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching { projectRepo.loadProject(attachedProjectId) }.getOrNull()
        }
        return if (loaded != null) {
            loaded.htmlContent to loaded.assets
        } else if (attachedProjectName.isNotBlank()) {
            workspaceBridge.getHtmlContent() to workspaceBridge.getAssets()
        } else {
            "" to emptyList()
        }
    }

    private fun resolveFileName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "attachment.txt" } ?: "attachment.txt"
    }

    private fun scaleDownBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}
