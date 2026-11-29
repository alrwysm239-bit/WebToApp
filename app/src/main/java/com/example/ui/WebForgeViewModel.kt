package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiIconRenderer
import com.example.ai.AiQuickAction
import com.example.ai.GeminiConfig
import com.example.ai.GeminiStudioAssistant
import com.example.data.local.AiChatRepository
import com.example.data.local.AiOfflineActionType
import com.example.data.local.CachedAiResponseEntity
import com.example.data.local.PendingAiRequestEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.UserSettings
import com.example.data.local.WebForgeDatabase
import com.example.data.model.AiAssistantSettings
import com.example.data.model.AiChatConversation
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatMode
import com.example.data.model.AiCodeReviewResult
import com.example.data.model.AiExtensionUiState
import com.example.data.model.AiFilePatch
import com.example.data.model.AiIconStyle
import com.example.data.model.AiIdentitySuggestion
import com.example.data.model.AiTaskState
import com.example.data.model.AppExportConfig
import com.example.data.model.AppLanguage
import com.example.data.model.AttachedDocumentPayload
import com.example.data.model.AuditReport
import com.example.data.model.CodeIssue
import com.example.data.model.ConsoleEntry
import com.example.data.model.DeployState
import com.example.data.model.DeviceFrame
import com.example.data.model.EditorTheme
import com.example.data.model.HostingProvider
import com.example.data.model.IdentityNameItem
import com.example.data.model.PendingVisionAttachment
import com.example.data.model.ProjectAsset
import com.example.data.model.ProjectSnapshot
import com.example.data.model.ProjectSummary
import com.example.data.model.SubdomainCheckResult
import com.example.data.model.TemplateItem
import com.example.data.model.ThemeMode
import com.example.data.repository.AiOfflineRepository
import com.example.data.repository.ProjectRepository
import com.example.domain.AssetAndStoreGenerator
import com.example.domain.CodeLinterAndAudit
import com.example.domain.HostingDeployer
import com.example.domain.HtmlToolkit
import com.example.domain.QrCodeGenerator
import com.example.domain.SiteIdentityMetadata
import com.example.domain.WebImporter
import com.example.domain.WebPConversionResult
import com.example.domain.ZipArchiveManager
import com.example.domain.apk.OnDeviceApkBuilder
import com.example.ui.i18n.stringsFor
import com.example.work.AiOfflineSyncWorker
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

data class WebForgeUiState(
    val activeProjectId: Long = 0L,
    val projectName: String = "موقعي الجديد",
    val htmlContent: String = HtmlToolkit.defaultStarterHtml(isArabic = true),
    val assets: List<ProjectAsset> = emptyList(),
    val selectedAssetPath: String? = null,
    val appConfig: AppExportConfig = AppExportConfig(appName = "موقعي الجديد"),
    val isFavorite: Boolean = false,
    val selectedDevice: DeviceFrame = DeviceFrame.PHONE,
    val isLandscapePreview: Boolean = false,
    val publishedUrl: String? = null,
    val lastProvider: HostingProvider? = null,
    val deployState: DeployState = DeployState.Idle,
    val consoleLogs: List<ConsoleEntry> = emptyList(),
    val previewRevision: Int = 0,
    val settings: UserSettings = UserSettings(),
    val isDeviceOnline: Boolean = true,
    val isImporting: Boolean = false,
    val codeIssues: List<CodeIssue> = emptyList(),
    val auditReport: AuditReport? = null,
    val aiTaskState: AiTaskState = AiTaskState.Idle,
    val aiChatHistory: List<AiChatMessage> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val lastWebPResult: WebPConversionResult? = null,
    val isGeneratingStorePack: Boolean = false,
    val isBuildingApk: Boolean = false,
    val pendingVisionAttachment: PendingVisionAttachment? = null,
    val pendingDocumentAttachment: AttachedDocumentPayload? = null,
    val aiExt: AiExtensionUiState = AiExtensionUiState(),
    val isProjectsLoading: Boolean = true,
) {
    val aiIdentitySuggestion: AiIdentitySuggestion? get() = aiExt.aiIdentitySuggestion
    val isGeneratingIdentity: Boolean get() = aiExt.isGeneratingIdentity
    val isGeneratingAiIcon: Boolean get() = aiExt.isGeneratingAiIcon
    val aiGeneratedIconPreviewBase64: String? get() = aiExt.aiGeneratedIconPreviewBase64
    val aiIconOptions: List<String> get() = aiExt.aiIconOptions
    val selectedAiIconIndex: Int get() = aiExt.selectedAiIconIndex
    val aiIconAdaptivePreviewBytes: ByteArray? get() = aiExt.aiIconAdaptivePreviewBytes
    val canUndoWebsiteCustomize: Boolean get() = aiExt.canUndoWebsiteCustomize
    val subdomainChecks: Map<String, SubdomainCheckResult> get() = aiExt.subdomainChecks
    val isCheckingSubdomains: Boolean get() = aiExt.isCheckingSubdomains
    val aiCodeReviewResult: AiCodeReviewResult? get() = aiExt.aiCodeReviewResult
    val isRunningAiReview: Boolean get() = aiExt.isRunningAiReview
    val generatedMarketingCopy: String? get() = aiExt.generatedMarketingCopy
    val generatedLegalHtml: String? get() = aiExt.generatedLegalHtml

    val isEffectiveOffline: Boolean
        get() = settings.offlineMode || !isDeviceOnline

    val currentEditorCode: String
        get() = if (selectedAssetPath == null) {
            htmlContent
        } else {
            assets.firstOrNull { it.path == selectedAssetPath }?.textContent ?: htmlContent
        }

    val effectiveEntryHtml: String
        get() {
            val isDefaultStarter = htmlContent.isBlank() ||
                htmlContent == HtmlToolkit.defaultStarterHtml(true) ||
                htmlContent == HtmlToolkit.defaultStarterHtml(false)
            if (isDefaultStarter) {
                val htmlAsset = assets.firstOrNull {
                    it.isText && !it.textContent.isNullOrBlank() &&
                        (it.path.equals("index.html", ignoreCase = true) ||
                            it.path.endsWith("/index.html", ignoreCase = true))
                } ?: assets.filter {
                    it.isText && !it.textContent.isNullOrBlank() &&
                        (it.path.endsWith(".html", ignoreCase = true) ||
                            it.path.endsWith(".htm", ignoreCase = true))
                }.maxByOrNull { it.sizeBytes }
                if (htmlAsset?.textContent != null) {
                    return htmlAsset.textContent
                }
            }
            return htmlContent
        }

    val previewDisplayUrl: String
        get() = publishedUrl ?: if (appConfig.customDomain.isNotBlank()) {
            "https://${appConfig.customDomain.trim()}"
        } else {
            "https://${HtmlToolkit.slugify(projectName)}.web.app"
        }
}

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data class ShareFile(val file: File, val mimeType: String, val chooserTitle: String) : UiEvent
    data class SaveBytesToSaf(val suggestedName: String, val mimeType: String, val bytes: ByteArray) : UiEvent
}

class WebForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val settingsRepo = SettingsRepository(context)
    private val database = WebForgeDatabase.getInstance(context)
    private val projectRepo = ProjectRepository(database.projectDao())
    private val offlineAiRepo = AiOfflineRepository(database.aiOfflineDao())
    private val aiChatRepo = AiChatRepository(database.aiChatDao())
    private val deployer = HostingDeployer()
    private val geminiAssistant = GeminiStudioAssistant()

    private val _uiState = MutableStateFlow(WebForgeUiState())
    val uiState: StateFlow<WebForgeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val backgroundErrorHandler = CoroutineExceptionHandler { _, err ->
        android.util.Log.e("WebForgeViewModel", "Recovered async error", err)
    }

    val savedProjects: StateFlow<List<ProjectSummary>> = projectRepo.allProjects
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cachedAiResponses: StateFlow<List<CachedAiResponseEntity>> = offlineAiRepo.cachedResponses
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingAiRequests: StateFlow<List<PendingAiRequestEntity>> = offlineAiRepo.pendingRequests
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiConversations: StateFlow<List<AiChatConversation>> = aiChatRepo.conversations
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow(0L)
    val activeConversationId: StateFlow<Long> = _activeConversationId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeHistory: StateFlow<List<ProjectSnapshot>> = _uiState
        .flatMapLatest { state ->
            if (state.activeProjectId > 0L) projectRepo.observeHistory(state.activeProjectId).catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private var websiteCustomizeUndoHtml: String? = null
    private var activeAiJob: Job? = null
    private var activeStreamingText: String = ""
    private var autoSaveJob: Job? = null
    private var lintJob: Job? = null
    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    private sealed interface LastAiRequest {
        data class GenerateSite(val prompt: String, val mobileAppMode: Boolean) : LastAiRequest
        data class QuickAction(val action: AiQuickAction) : LastAiRequest
        data class Chat(
            val message: String,
            val mode: AiChatMode,
            val attachment: PendingVisionAttachment?,
            val doc: AttachedDocumentPayload?,
        ) : LastAiRequest
        data class CustomizeSite(val siteName: String, val domain: String, val colorHex: String, val notes: String) : LastAiRequest
    }
    private var lastAiRequest: LastAiRequest? = null

    init {
        runCatching { GeminiConfig.init(context) }
        observeConnectivity()

        viewModelScope.launch(backgroundErrorHandler) {
            settingsRepo.settingsFlow
                .catch { emit(UserSettings()) }
                .collect { settings ->
                    _uiState.update { it.copy(settings = settings) }
                }
        }

        // Guarantee projects loading banner never blocks UI past 2 seconds
        viewModelScope.launch(backgroundErrorHandler) {
            delay(2000L)
            if (_uiState.value.isProjectsLoading) {
                _uiState.update { it.copy(isProjectsLoading = false) }
            }
        }

        viewModelScope.launch(backgroundErrorHandler) {
            try {
                // Verify/open Room DB strictly off the main thread; auto-recreate on corruption.
                withContext(Dispatchers.IO) {
                    WebForgeDatabase.verifyOrResetOnBackground(context)
                }

                // Load saved projects + last active project + default chat off main thread
                withTimeoutOrNull(2000L) {
                    withContext(Dispatchers.IO) {
                        runCatching { projectRepo.allProjects.first() }
                    }
                }
                _uiState.update { it.copy(isProjectsLoading = false) }

                val initialSettings = withTimeoutOrNull(1500L) {
                    runCatching { settingsRepo.settingsFlow.first() }.getOrNull()
                } ?: UserSettings()

                launch(backgroundErrorHandler) {
                    runCatching {
                        val defaultId = withContext(Dispatchers.IO) {
                            aiChatRepo.getOrCreateDefaultConversation(
                                if (initialSettings.language.isRtl) "المحادثة الرئيسية" else "Main Chat",
                            )
                        }
                        _activeConversationId.value = defaultId
                        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
                        _activeConversationId
                            .flatMapLatest { convId ->
                                if (convId > 0L) aiChatRepo.observeMessages(convId).catch { emit(emptyList()) }
                                else flowOf(emptyList())
                            }
                            .catch { emit(emptyList()) }
                            .collect { messages ->
                                _uiState.update { it.copy(aiChatHistory = messages) }
                            }
                    }
                }

                if (initialSettings.lastProjectId > 0L) {
                    val loaded = withContext(Dispatchers.IO) {
                        runCatching { projectRepo.loadProject(initialSettings.lastProjectId) }.getOrNull()
                    }
                    if (loaded != null) {
                        _uiState.update {
                            it.copy(
                                activeProjectId = loaded.id,
                                projectName = loaded.name,
                                htmlContent = loaded.htmlContent,
                                assets = loaded.assets,
                                appConfig = loaded.appConfig,
                                publishedUrl = loaded.publishedUrl,
                                lastProvider = loaded.lastProvider,
                                isFavorite = loaded.isFavorite,
                                previewRevision = it.previewRevision + 1,
                            )
                        }
                        scheduleLintDetection(loaded.htmlContent)
                        return@launch
                    }
                }

                val starterHtml = HtmlToolkit.defaultStarterHtml(initialSettings.language.isRtl)
                val starterName = if (initialSettings.language.isRtl) "موقعي التفاعلي" else "My Interactive Site"
                _uiState.update {
                    it.copy(
                        projectName = starterName,
                        htmlContent = starterHtml,
                        appConfig = it.appConfig.copy(appName = starterName),
                    )
                }
                scheduleLintDetection(starterHtml)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _uiState.update { it.copy(isProjectsLoading = false) }
            } finally {
                _uiState.update { it.copy(isProjectsLoading = false) }
            }
        }
    }

    private fun observeConnectivity() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val initialOnline = runCatching {
                val activeCap = cm.getNetworkCapabilities(cm.activeNetwork)
                activeCap?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }.getOrDefault(true)
            _uiState.update { it.copy(isDeviceOnline = initialOnline) }
            if (initialOnline) {
                viewModelScope.launch(Dispatchers.IO + backgroundErrorHandler) {
                    delay(1200L)
                    if (_uiState.value.isDeviceOnline && !_uiState.value.settings.offlineMode) {
                        AiOfflineSyncWorker.enqueueSync(context)
                    }
                }
            }

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _uiState.update { it.copy(isDeviceOnline = true) }
                    if (!_uiState.value.settings.offlineMode) {
                        viewModelScope.launch(Dispatchers.IO + backgroundErrorHandler) {
                            AiOfflineSyncWorker.enqueueSync(context)
                        }
                    }
                }

                override fun onLost(network: Network) {
                    val stillOnline = runCatching {
                        val cap = cm.getNetworkCapabilities(cm.activeNetwork)
                        cap?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                    }.getOrDefault(false)
                    _uiState.update { it.copy(isDeviceOnline = stillOnline) }
                }
            }
            connectivityCallback = callback
            runCatching { cm.registerDefaultNetworkCallback(callback) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            connectivityCallback?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        }
    }

    private fun strings() = stringsFor(context, _uiState.value.settings.language)

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingDone(true) }
    }

    fun reopenOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingDone(false) }
    }

    private fun scheduleLintDetection(code: String) {
        lintJob?.cancel()
        lintJob = viewModelScope.launch {
            delay(380)
            val issues = withContext(Dispatchers.Default) {
                CodeLinterAndAudit.detectCodeIssues(code)
            }
            _uiState.update { it.copy(codeIssues = issues) }
        }
    }

    fun updateCode(newCode: String, recordUndo: Boolean = true) {
        val state = _uiState.value
        val previous = state.currentEditorCode
        if (recordUndo && previous != newCode) {
            val maxUndo = if (newCode.length > 80_000) 5 else 25
            while (undoStack.size >= maxUndo) undoStack.removeFirst()
            undoStack.addLast(previous)
            redoStack.clear()
        }

        val selected = state.selectedAssetPath
        if (selected == null) {
            val shouldAutoIdentify = isDefaultPlaceholderName(state.projectName) &&
                newCode != HtmlToolkit.defaultStarterHtml(true) &&
                newCode != HtmlToolkit.defaultStarterHtml(false) &&
                newCode.length > 40
            val detected = if (shouldAutoIdentify) {
                HtmlToolkit.extractSiteMetadata(newCode, state.projectName, state.assets)
            } else null
            val applyDetectedName = detected != null && !isDefaultPlaceholderName(detected.detectedName)
            _uiState.update { st ->
                val nextName = if (applyDetectedName) detected!!.detectedName else st.projectName
                val nextConfig = if (applyDetectedName) {
                    st.appConfig.copy(
                        appName = detected!!.detectedName,
                        packageName = detected.existingPackageName ?: detected.suggestedPackageName,
                        splashTitle = st.appConfig.splashTitle.ifBlank { detected.detectedName },
                        seoDescription = detected.description,
                        themeColorHex = detected.themeColorHex,
                        siteSlug = detected.suggestedDomainSlug,
                        siteLang = detected.lang.ifBlank { st.appConfig.siteLang },
                        siteDir = detected.dir.ifBlank { st.appConfig.siteDir },
                        faviconUrl = detected.iconHref.ifBlank { st.appConfig.faviconUrl },
                    )
                } else st.appConfig
                st.copy(
                    projectName = nextName,
                    appConfig = nextConfig,
                    htmlContent = newCode,
                    previewRevision = st.previewRevision + 1,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                )
            }
            scheduleLintDetection(newCode)
        } else {
            _uiState.update { st ->
                val updatedAssets = st.assets.map { asset ->
                    if (asset.path == selected) {
                        asset.copy(textContent = newCode, sizeBytes = newCode.length)
                    } else asset
                }
                st.copy(
                    assets = updatedAssets,
                    previewRevision = st.previewRevision + 1,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                )
            }
        }
        scheduleAutoSave()
    }

    fun undoCode() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.currentEditorCode
        redoStack.addLast(current)
        val prev = undoStack.removeLast()
        updateCode(prev, recordUndo = false)
    }

    fun redoCode() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.currentEditorCode
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        updateCode(next, recordUndo = false)
    }

    fun selectAssetTab(path: String?) {
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(selectedAssetPath = path, canUndo = false, canRedo = false) }
    }

    // Multi-file manager operations
    fun createProjectFile(pathInput: String) {
        val clean = pathInput.trim().replace("\\", "/").trimStart('/')
        if (clean.isEmpty() || clean.equals("index.html", true)) return
        if (_uiState.value.assets.any { it.path.equals(clean, true) }) return

        val ext = clean.substringAfterLast('.', "").lowercase(Locale.US)
        val starter = when (ext) {
            "css" -> "/* $clean */\nbody {\n  font-family: system-ui, sans-serif;\n}\n"
            "js" -> "// $clean\nconsole.log('$clean loaded');\n"
            "html", "htm" -> HtmlToolkit.defaultStarterHtml(_uiState.value.settings.language.isRtl)
            else -> ""
        }
        val mime = when (ext) {
            "css" -> "text/css"
            "js" -> "application/javascript"
            "html", "htm" -> "text/html"
            "json" -> "application/json"
            else -> "text/plain"
        }
        val newAsset = ProjectAsset(clean, mime, textContent = starter, sizeBytes = starter.toByteArray().size)
        _uiState.update {
            it.copy(
                assets = it.assets + newAsset,
                selectedAssetPath = clean,
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleAutoSave()
    }

    fun renameOrMoveFile(oldPath: String, newPathInput: String) {
        val newPath = newPathInput.trim().replace("\\", "/").trimStart('/')
        if (newPath.isEmpty() || oldPath == newPath) return
        _uiState.update { state ->
            val updated = state.assets.map { if (it.path == oldPath) it.copy(path = newPath) else it }
            state.copy(
                assets = updated,
                selectedAssetPath = if (state.selectedAssetPath == oldPath) newPath else state.selectedAssetPath,
                previewRevision = state.previewRevision + 1,
            )
        }
        scheduleAutoSave()
    }

    fun deleteProjectFile(path: String) {
        _uiState.update { state ->
            state.copy(
                assets = state.assets.filterNot { it.path == path },
                selectedAssetPath = if (state.selectedAssetPath == path) null else state.selectedAssetPath,
                previewRevision = state.previewRevision + 1,
            )
        }
        scheduleAutoSave()
    }

    fun addAssetFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ZipArchiveManager.readAssetFromUri(context, uri) }
            }.onSuccess { asset ->
                _uiState.update { st ->
                    val filtered = st.assets.filterNot { it.path.equals(asset.path, true) }
                    st.copy(assets = filtered + asset, previewRevision = st.previewRevision + 1)
                }
                scheduleAutoSave()
                emitMessage("${asset.path} ✓")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to add file")
            }
        }
    }

    fun updateProjectName(name: String) {
        _uiState.update { state ->
            state.copy(
                projectName = name,
                appConfig = state.appConfig.copy(
                    appName = name.ifBlank { state.appConfig.appName },
                    packageName = HtmlToolkit.generateAutoPackageName(name, "webforge", false),
                    siteSlug = HtmlToolkit.slugify(name),
                ),
            )
        }
        scheduleAutoSave()
    }

    fun pasteHtml(text: String) {
        if (text.isBlank()) {
            emitMessage(strings().clipboardEmptyMsg)
            return
        }
        val meta = HtmlToolkit.extractSiteMetadata(text, _uiState.value.projectName, _uiState.value.assets)
        val hasRealTitle = !isDefaultPlaceholderName(meta.detectedName)
        _uiState.update { state ->
            val updatedConfig = state.appConfig.copy(
                appName = if (hasRealTitle) meta.detectedName else state.appConfig.appName,
                packageName = meta.existingPackageName ?: if (hasRealTitle) meta.suggestedPackageName else state.appConfig.packageName,
                splashTitle = if (hasRealTitle) state.appConfig.splashTitle.ifBlank { meta.detectedName } else state.appConfig.splashTitle,
                seoDescription = meta.description.ifBlank { state.appConfig.seoDescription },
                themeColorHex = meta.themeColorHex.ifBlank { state.appConfig.themeColorHex },
                siteSlug = meta.suggestedDomainSlug.ifBlank { state.appConfig.siteSlug },
                siteLang = meta.lang.ifBlank { state.appConfig.siteLang },
                siteDir = meta.dir.ifBlank { state.appConfig.siteDir },
                faviconUrl = meta.iconHref.ifBlank { state.appConfig.faviconUrl },
            )
            state.copy(
                selectedAssetPath = null,
                htmlContent = text,
                projectName = if (hasRealTitle) meta.detectedName else state.projectName,
                appConfig = updatedConfig,
                previewRevision = state.previewRevision + 1,
            )
        }
        scheduleLintDetection(text)
        emitMessage(strings().pastedMsg)
        scheduleAutoSave()
    }

    fun applyTemplate(template: TemplateItem) {
        val isAr = _uiState.value.settings.language.isRtl
        val name = if (isAr) template.titleAr else template.titleEn
        val pkg = HtmlToolkit.generateAutoPackageName(template.id, "webforge", false)
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = name,
                htmlContent = template.html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                appConfig = AppExportConfig(appName = name, packageName = pkg, siteSlug = HtmlToolkit.slugify(name)),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(template.html)
        scheduleAutoSave()
    }

    fun createBlankNewProject() {
        val isAr = _uiState.value.settings.language.isRtl
        val html = HtmlToolkit.defaultStarterHtml(isAr)
        val name = if (isAr) "مشروع جديد" else "New Project"
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = name,
                htmlContent = html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                appConfig = AppExportConfig(appName = name),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(html)
    }

    fun clearCode() = updateCode("")

    fun importFileFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            runCatching {
                withContext(Dispatchers.IO) { ZipArchiveManager.importFromUri(context, uri) }
            }.onSuccess { imported ->
                val meta = imported.detectedMetadata
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        activeProjectId = 0L,
                        projectName = imported.suggestedName,
                        htmlContent = imported.entryHtml,
                        assets = imported.assets,
                        selectedAssetPath = null,
                        publishedUrl = null,
                        appConfig = it.appConfig.copy(
                            appName = imported.suggestedName,
                            packageName = meta.existingPackageName ?: meta.suggestedPackageName,
                            splashTitle = imported.suggestedName,
                            seoDescription = meta.description.ifBlank { it.appConfig.seoDescription },
                            themeColorHex = meta.themeColorHex.ifBlank { it.appConfig.themeColorHex },
                            siteSlug = meta.suggestedDomainSlug.ifBlank { it.appConfig.siteSlug },
                            siteLang = meta.lang.ifBlank { it.appConfig.siteLang },
                            siteDir = meta.dir.ifBlank { it.appConfig.siteDir },
                            faviconUrl = meta.iconHref.ifBlank { it.appConfig.faviconUrl },
                            customDomain = meta.canonicalUrl
                                .removePrefix("https://").removePrefix("http://").substringBefore('/')
                                .ifBlank { it.appConfig.customDomain },
                        ),
                        previewRevision = it.previewRevision + 1,
                    )
                }
                scheduleLintDetection(imported.entryHtml)
                saveCurrentProjectInternal("Imported file")
                emitMessage("${imported.suggestedName} (${imported.assets.size + 1} ${strings().assetsCountLabel})")
            }.onFailure { err ->
                _uiState.update { it.copy(isImporting = false) }
                emitMessage(err.localizedMessage ?: "Import failed")
            }
        }
    }

    fun importFromUrl(url: String) {
        if (_uiState.value.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            runCatching { WebImporter.importFromUrl(url) }
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            activeProjectId = 0L,
                            projectName = res.suggestedName,
                            htmlContent = res.entryHtml,
                            assets = emptyList(),
                            selectedAssetPath = null,
                            appConfig = it.appConfig.copy(appName = res.suggestedName),
                            previewRevision = it.previewRevision + 1,
                        )
                    }
                    scheduleLintDetection(res.entryHtml)
                    saveCurrentProjectInternal("Imported URL")
                    emitMessage("${res.suggestedName} ✓")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isImporting = false) }
                    emitMessage(err.localizedMessage ?: "URL import failed")
                }
        }
    }

    fun importFromGitHub(owner: String, repo: String, branch: String, token: String) {
        if (_uiState.value.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            runCatching { WebImporter.importFromGitHubRepo(owner, repo, branch, token) }
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            activeProjectId = 0L,
                            projectName = res.suggestedName,
                            htmlContent = res.entryHtml,
                            assets = res.assets,
                            selectedAssetPath = null,
                            appConfig = it.appConfig.copy(appName = res.suggestedName),
                            previewRevision = it.previewRevision + 1,
                        )
                    }
                    scheduleLintDetection(res.entryHtml)
                    saveCurrentProjectInternal("Imported GitHub")
                    emitMessage("${res.suggestedName} (${res.assets.size + 1} ${strings().assetsCountLabel})")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isImporting = false) }
                    emitMessage(err.localizedMessage ?: "GitHub import failed")
                }
        }
    }

    // Code Tools
    fun expandEmmet(abbr: String) {
        val expanded = CodeLinterAndAudit.expandEmmet(abbr)
        if (expanded.isNotBlank()) {
            updateCode(_uiState.value.currentEditorCode + "\n" + expanded)
        }
    }

    fun applyLintFix(fixType: String) {
        val state = _uiState.value
        val fixed = CodeLinterAndAudit.applyCodeFix(state.htmlContent, fixType, state.appConfig.appName)
        _uiState.update {
            it.copy(
                htmlContent = fixed,
                codeIssues = CodeLinterAndAudit.detectCodeIssues(fixed),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleAutoSave()
    }

    fun formatCurrentCode() {
        val state = _uiState.value
        if (state.selectedAssetPath == null) {
            updateCode(HtmlToolkit.formatHtml(state.htmlContent))
        }
        emitMessage(strings().formattedMsg)
    }

    fun minifyProjectCode() {
        val state = _uiState.value
        val result = HtmlToolkit.minifyHtml(state.htmlContent)
        val minifiedAssets = state.assets.map { asset ->
            when {
                asset.path.endsWith(".css", true) && asset.textContent != null -> {
                    val css = HtmlToolkit.minifyCss(asset.textContent)
                    asset.copy(textContent = css, sizeBytes = css.toByteArray().size)
                }
                asset.path.endsWith(".js", true) && asset.textContent != null -> {
                    val js = HtmlToolkit.minifyJs(asset.textContent)
                    asset.copy(textContent = js, sizeBytes = js.toByteArray().size)
                }
                else -> asset
            }
        }
        _uiState.update {
            it.copy(
                htmlContent = result.code,
                assets = minifiedAssets,
                codeIssues = CodeLinterAndAudit.detectCodeIssues(result.code),
                previewRevision = it.previewRevision + 1,
            )
        }
        emitMessage(String.format(strings().bytesSavedMsg, result.savedPercent))
        scheduleAutoSave()
    }

    fun fixRelativeLinks() {
        val state = _uiState.value
        val (fixed, count) = HtmlToolkit.fixRelativeLinks(state.htmlContent, state.assets.map { it.path })
        updateCode(fixed)
        emitMessage(String.format(strings().linksFixedMsg, count))
    }

    fun injectSeoViewportAndIcon() {
        val state = _uiState.value
        val enhanced = HtmlToolkit.injectViewportSeoAndIcon(
            rawHtml = state.htmlContent,
            title = state.appConfig.appName.ifBlank { state.projectName },
            description = state.appConfig.seoDescription,
            themeColorHex = state.appConfig.themeColorHex,
            hasFavicon = true,
        )
        updateCode(enhanced)
        emitMessage(strings().seoAddedMsg)
    }

    fun injectPwaSupport() {
        updateCode(HtmlToolkit.injectPwaLinks(_uiState.value.htmlContent))
        emitMessage(strings().exportedSuccess)
    }

    fun injectTrackingAndCookies(gaId: String, adsenseId: String, includeBanner: Boolean) {
        val updated = CodeLinterAndAudit.injectTrackingAndCookieBanner(
            html = _uiState.value.htmlContent,
            analyticsId = gaId.trim(),
            adsensePubId = adsenseId.trim(),
            includeCookieBanner = includeBanner,
        )
        updateCode(updated)
        emitMessage(strings().savedSuccess)
    }

    fun runSiteAudit() {
        val st = _uiState.value
        val report = CodeLinterAndAudit.auditWebsite(st.htmlContent, st.assets)
        _uiState.update { it.copy(auditReport = report) }
    }

    // Preview
    fun selectDeviceFrame(frame: DeviceFrame) = _uiState.update { it.copy(selectedDevice = frame) }
    fun togglePreviewOrientation() = _uiState.update { it.copy(isLandscapePreview = !it.isLandscapePreview) }
    fun reloadPreview() = _uiState.update { it.copy(consoleLogs = emptyList(), previewRevision = it.previewRevision + 1) }

    fun appendConsoleLog(level: String, message: String) {
        _uiState.update { st -> st.copy(consoleLogs = (st.consoleLogs + ConsoleEntry(level, message)).takeLast(40)) }
    }

    // App Export Configuration
    fun updateAppConfig(transform: (AppExportConfig) -> AppExportConfig) {
        _uiState.update { st -> st.copy(appConfig = transform(st.appConfig)) }
        scheduleAutoSave()
    }

    fun setCustomIconFromUri(uri: Uri) {
        viewModelScope.launch {
            val base64 = withContext(Dispatchers.IO) { ZipArchiveManager.encodeImageUriToBase64Png(context, uri) }
            if (base64 != null) updateAppConfig { it.copy(customIconBase64 = base64) }
        }
    }

    fun resetDefaultIcon() = updateAppConfig { it.copy(customIconBase64 = null) }

    // Exports
    fun exportWebsiteZip(includePwa: Boolean, saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bytes = withContext(Dispatchers.IO) {
                ZipArchiveManager.buildWebsiteZip(context, st.projectName, st.effectiveEntryHtml, st.assets, st.appConfig, includePwa)
            }
            val fileName = "${HtmlToolkit.slugify(st.projectName)}${if (includePwa) "-pwa" else "-website"}.zip"
            dispatchExport(fileName, "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportSingleSelfContainedHtml(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bundled = withContext(Dispatchers.Default) {
                CodeLinterAndAudit.bundleSingleSelfContainedHtml(st.effectiveEntryHtml, st.assets)
            }
            val fileName = "${HtmlToolkit.slugify(st.projectName)}-standalone.html"
            dispatchExport(fileName, "text/html", bundled.toByteArray(Charsets.UTF_8), saveViaSaf)
        }
    }

    fun buildDirectApk(saveViaSaf: Boolean) {
        if (_uiState.value.isBuildingApk) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBuildingApk = true) }
            val st = _uiState.value
            runCatching {
                withContext(Dispatchers.IO) {
                    OnDeviceApkBuilder.buildSignedApk(
                        context = context,
                        projectName = st.projectName,
                        html = st.effectiveEntryHtml,
                        assets = st.assets,
                        config = st.appConfig,
                    )
                }
            }.onSuccess { apkBytes ->
                _uiState.update { it.copy(isBuildingApk = false) }
                val safeFile = HtmlToolkit.safeFileName(st.appConfig.appName.ifBlank { st.projectName })
                dispatchExport("$safeFile.apk", "application/vnd.android.package-archive", apkBytes, saveViaSaf)
                emitMessage(strings().apkBuiltSuccessMsg)
            }.onFailure { err ->
                _uiState.update { it.copy(isBuildingApk = false) }
                emitMessage(err.localizedMessage ?: "APK build failed")
            }
        }
    }

    fun exportIosWebClip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            runCatching {
                withContext(Dispatchers.IO) {
                    OnDeviceApkBuilder.buildIosWebClipMobileConfig(
                        context = context,
                        projectName = st.projectName,
                        html = st.effectiveEntryHtml,
                        assets = st.assets,
                        config = st.appConfig,
                        publishedUrl = st.publishedUrl,
                    )
                }
            }.onSuccess { bytes ->
                val safeFile = HtmlToolkit.safeFileName(st.appConfig.appName.ifBlank { st.projectName })
                dispatchExport("$safeFile-ios-app.mobileconfig", "application/x-apple-aspen-config", bytes, saveViaSaf)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "iOS profile export failed")
            }
        }
    }

    fun exportAndroidWebViewProject(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bytes = withContext(Dispatchers.IO) {
                ZipArchiveManager.buildAndroidWebViewProjectZip(context, st.projectName, st.effectiveEntryHtml, st.assets, st.appConfig)
            }
            val fileName = "${HtmlToolkit.slugify(st.appConfig.appName)}-android-capacitor.zip"
            dispatchExport(fileName, "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportIosIpa(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            runCatching {
                withContext(Dispatchers.IO) {
                    OnDeviceApkBuilder.buildIosIpaArchive(
                        context = context,
                        projectName = st.projectName,
                        html = st.effectiveEntryHtml,
                        assets = st.assets,
                        config = st.appConfig,
                    )
                }
            }.onSuccess { bytes ->
                val safeFile = HtmlToolkit.safeFileName(st.appConfig.appName.ifBlank { st.projectName })
                dispatchExport("$safeFile.ipa", "application/octet-stream", bytes, saveViaSaf)
                emitMessage(strings().exportedSuccess)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "IPA build failed")
            }
        }
    }

    fun exportIosCapacitorZip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bytes = withContext(Dispatchers.IO) {
                AssetAndStoreGenerator.buildIosCapacitorZip(context, st.projectName, st.effectiveEntryHtml, st.assets, st.appConfig)
            }
            dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-ios-xcode-ipa-workflow.zip", "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportElectronDesktopZip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bytes = withContext(Dispatchers.IO) {
                AssetAndStoreGenerator.buildElectronDesktopZip(context, st.projectName, st.effectiveEntryHtml, st.assets, st.appConfig)
            }
            dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-electron-desktop.zip", "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportKeystoreGuideZip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bytes = withContext(Dispatchers.Default) { AssetAndStoreGenerator.generateKeystoreGuideZip(st.appConfig) }
            dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-keystore-setup.zip", "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportIconSplashPackZip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val st = _uiState.value
            val bytes = withContext(Dispatchers.IO) { AssetAndStoreGenerator.generateIconAndSplashPackZip(context, st.appConfig) }
            dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-icons-splash.zip", "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportStorePackZip(includeAiDescriptions: Boolean, saveViaSaf: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingStorePack = true) }
            val st = _uiState.value
            val descriptions = if (includeAiDescriptions && !st.isEffectiveOffline) {
                runCatching {
                    geminiAssistant.generateStoreDescriptions(st.appConfig.appName, st.effectiveEntryHtml)
                }.getOrNull()
            } else null

            val bytes = withContext(Dispatchers.IO) {
                AssetAndStoreGenerator.generateStorePackZip(context, st.appConfig, descriptions)
            }
            _uiState.update { it.copy(isGeneratingStorePack = false) }
            dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-store-pack.zip", "application/zip", bytes, saveViaSaf)
        }
    }

    fun exportQrPng(url: String, saveViaSaf: Boolean) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.Default) { QrCodeGenerator.generatePngBytes(url) }
            dispatchExport("${HtmlToolkit.slugify(_uiState.value.projectName)}-qr.png", "image/png", bytes, saveViaSaf)
        }
    }

    fun compressImageUriToWebP(uri: Uri, quality: Int) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { AssetAndStoreGenerator.compressImageToWebP(context, uri, quality) }
            }.onSuccess { res ->
                _uiState.update { it.copy(lastWebPResult = res) }
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Compression failed")
            }
        }
    }

    fun addLastWebPToProjectAssets() {
        val res = _uiState.value.lastWebPResult ?: return
        val asset = ProjectAsset(
            path = "images/${res.fileName}",
            mimeType = "image/webp",
            base64Content = Base64.encodeToString(res.webpData, Base64.NO_WRAP),
            sizeBytes = res.compressedBytes,
        )
        _uiState.update { st ->
            st.copy(assets = st.assets + asset, previewRevision = st.previewRevision + 1)
        }
        scheduleAutoSave()
        emitMessage("${asset.path} ✓")
    }

    private suspend fun dispatchExport(fileName: String, mimeType: String, bytes: ByteArray, saveViaSaf: Boolean) {
        if (saveViaSaf) {
            _events.emit(UiEvent.SaveBytesToSaf(fileName, mimeType, bytes))
        } else {
            val temp = withContext(Dispatchers.IO) { ZipArchiveManager.saveTempExportFile(context, fileName, bytes) }
            _events.emit(UiEvent.ShareFile(temp, mimeType, fileName))
        }
    }

    // Hosting Deployment (5 Providers)
    fun deployWebsite(
        provider: HostingProvider,
        token: String,
        primaryParam: String,
        secondaryParam: String = "",
        saveTokenLocally: Boolean = true,
    ) {
        val state = _uiState.value
        if (state.isEffectiveOffline) {
            _uiState.update { it.copy(deployState = DeployState.Error(strings().offlineDeployBlocked)) }
            return
        }

        viewModelScope.launch {
            if (saveTokenLocally && token.isNotBlank()) {
                settingsRepo.saveProviderCredentials(provider, token, primaryParam)
            }
            _uiState.update { it.copy(deployState = DeployState.InProgress("Preparing bundle...")) }
            runCatching {
                val entryHtml = state.effectiveEntryHtml
                val fileMap = withContext(Dispatchers.IO) {
                    ZipArchiveManager.buildWebsiteFileMap(
                        context, state.projectName, entryHtml, state.assets, state.appConfig, includePwa = true,
                    )
                }
                when (provider) {
                    HostingProvider.FREE_INSTANT -> {
                        val zipBytes = withContext(Dispatchers.IO) { ZipArchiveManager.zipFileMap(fileMap) }
                        val singleHtml = withContext(Dispatchers.Default) {
                            val bundled = CodeLinterAndAudit.bundleSingleSelfContainedHtml(entryHtml, state.assets)
                            val withSeo = HtmlToolkit.injectViewportSeoAndIcon(
                                rawHtml = bundled,
                                title = state.appConfig.appName.ifBlank { state.projectName },
                                description = state.appConfig.seoDescription,
                                themeColorHex = state.appConfig.themeColorHex,
                                hasFavicon = true,
                            )
                            HtmlToolkit.injectPwaLinks(withSeo)
                        }
                        deployer.deployFreeInstant(
                            singleHtml = singleHtml,
                            zipBytes = zipBytes,
                            onProgress = { s -> _uiState.update { it.copy(deployState = DeployState.InProgress(s)) } },
                        )
                    }
                    HostingProvider.GITHUB_PAGES -> deployer.deployToGitHubPages(
                        token = token,
                        owner = primaryParam,
                        repo = secondaryParam.ifBlank { HtmlToolkit.slugify(state.projectName) },
                        files = fileMap,
                        onProgress = { s -> _uiState.update { it.copy(deployState = DeployState.InProgress(s)) } },
                    )
                    HostingProvider.NETLIFY -> {
                        val zipBytes = withContext(Dispatchers.IO) { ZipArchiveManager.zipFileMap(fileMap) }
                        deployer.deployToNetlify(
                            token = token,
                            siteIdInput = primaryParam,
                            siteName = state.projectName,
                            zipBytes = zipBytes,
                            onProgress = { s -> _uiState.update { it.copy(deployState = DeployState.InProgress(s)) } },
                        )
                    }
                    HostingProvider.VERCEL -> deployer.deployToVercel(
                        token = token,
                        projectName = state.projectName,
                        files = fileMap,
                        onProgress = { s -> _uiState.update { it.copy(deployState = DeployState.InProgress(s)) } },
                    )
                    HostingProvider.CLOUDFLARE_PAGES -> deployer.deployToCloudflarePages(
                        token = token,
                        accountId = primaryParam,
                        projectName = state.projectName,
                        files = fileMap,
                        onProgress = { s -> _uiState.update { it.copy(deployState = DeployState.InProgress(s)) } },
                    )
                    HostingProvider.FIREBASE_HOSTING -> deployer.deployToFirebaseHosting(
                        oauthAccessToken = token,
                        siteId = primaryParam,
                        files = fileMap,
                        onProgress = { s -> _uiState.update { it.copy(deployState = DeployState.InProgress(s)) } },
                    )
                }
            }.onSuccess { liveUrl ->
                _uiState.update {
                    it.copy(
                        publishedUrl = liveUrl,
                        lastProvider = provider,
                        deployState = DeployState.Success(liveUrl, provider),
                    )
                }
                saveCurrentProjectInternal("Published to ${provider.title}")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(deployState = DeployState.Error(err.message ?: "Deployment failed"))
                }
            }
        }
    }

    fun publishFreeWithoutToken() {
        deployWebsite(
            provider = HostingProvider.FREE_INSTANT,
            token = "",
            primaryParam = "",
            secondaryParam = "",
            saveTokenLocally = false,
        )
    }

    fun resetDeployState() = _uiState.update { it.copy(deployState = DeployState.Idle) }

    // Gemini AI Studio Assistant
    fun stopAiGeneration() {
        activeAiJob?.cancel()
        activeAiJob = null
        val partial = activeStreamingText.trim()
        activeStreamingText = ""
        val convId = _activeConversationId.value
        val wasChatStreaming = _uiState.value.aiTaskState is AiTaskState.Streaming
        if (wasChatStreaming && partial.isNotEmpty() && convId > 0L) {
            viewModelScope.launch {
                aiChatRepo.appendMessage(
                    conversationId = convId,
                    msg = AiChatMessage(isUser = false, text = "$partial\n\n⏹"),
                )
            }
        }
        _uiState.update {
            it.copy(
                aiTaskState = AiTaskState.Idle,
                aiExt = it.aiExt.copy(
                    isGeneratingIdentity = false,
                    isGeneratingAiIcon = false,
                    isRunningAiReview = false,
                ),
            )
        }
    }

    fun generateSiteFromPrompt(prompt: String, mobileAppMode: Boolean = false) {
        if (prompt.isBlank()) return
        lastAiRequest = LastAiRequest.GenerateSite(prompt, mobileAppMode)
        if (_uiState.value.isEffectiveOffline) {
            queueOfflineAiRequest(
                actionType = AiOfflineActionType.GENERATE_SITE,
                prompt = prompt,
                mobileAppMode = mobileAppMode,
            )
            return
        }
        val preferAr = _uiState.value.settings.language.isRtl
        activeAiJob?.cancel()
        activeStreamingText = ""
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            try {
                var lastChunk = ""
                geminiAssistant.streamGenerateWebsite(prompt, preferAr, mobileAppMode).collect { partial ->
                    lastChunk = partial
                    activeStreamingText = partial
                    _uiState.update { it.copy(aiTaskState = AiTaskState.Streaming(partial)) }
                }
                activeStreamingText = ""
                val clean = lastChunk.trim()
                    .removePrefix("```html").removePrefix("```").removeSuffix("```").trim()
                if (clean.isNotEmpty()) {
                    val msgText = if (preferAr) {
                        if (mobileAppMode) "تم بناء تطبيق HTML5 بنجاح! اختر المعاينة الحية أو بناء APK مباشرة."
                        else "تم توليد الموقع بنجاح! اختر المعاينة الحية أو تطبيق الكود."
                    } else {
                        if (mobileAppMode) "HTML5 app built! Tap Apply & Preview or Build APK."
                        else "Website generated! Tap Apply to use or preview it."
                    }
                    offlineAiRepo.cacheResponse(
                        requestType = AiOfflineActionType.GENERATE_SITE,
                        promptSummary = prompt,
                        responseText = msgText,
                        proposedCode = clean,
                    )
                    _uiState.update {
                        it.copy(aiTaskState = AiTaskState.Success(text = msgText, proposedCode = clean))
                    }
                } else {
                    _uiState.update { it.copy(aiTaskState = AiTaskState.Error(strings().retryAction)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(aiTaskState = AiTaskState.Error(e.localizedMessage ?: strings().retryAction)) }
            }
        }
    }

    fun runAiQuickAction(action: AiQuickAction) {
        val st = _uiState.value
        lastAiRequest = LastAiRequest.QuickAction(action)
        if (st.isEffectiveOffline) {
            queueOfflineAiRequest(
                actionType = AiOfflineActionType.QUICK_ACTION,
                prompt = action.name,
                extraParam = action.name,
                currentCode = st.currentEditorCode,
            )
            return
        }
        val preferAr = st.settings.language.isRtl
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            runCatching {
                geminiAssistant.runQuickTransform(action, st.currentEditorCode, preferAr)
            }.onSuccess { (summary, proposed) ->
                offlineAiRepo.cacheResponse(
                    requestType = "${AiOfflineActionType.QUICK_ACTION}:${action.name}",
                    promptSummary = action.name,
                    responseText = summary,
                    proposedCode = proposed,
                )
                _uiState.update { it.copy(aiTaskState = AiTaskState.Success(summary, proposed)) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiTaskState = AiTaskState.Error(err.localizedMessage ?: strings().retryAction)) }
            }
        }
    }

    private fun isDefaultPlaceholderName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.isBlank() ||
            trimmed.equals("مشروع جديد", true) ||
            trimmed.equals("موقعي الجديد", true) ||
            trimmed.equals("موقعي التفاعلي", true) ||
            trimmed.equals("New Project", true) ||
            trimmed.equals("My Interactive Site", true) ||
            trimmed.equals("My Web App", true) ||
            trimmed.equals("WebForge", true) ||
            trimmed.equals("WebForge App", true)
    }

    fun autoDetectIdentityFromCode(silent: Boolean = false): SiteIdentityMetadata {
        val st = _uiState.value
        val meta = HtmlToolkit.extractSiteMetadata(
            html = st.effectiveEntryHtml,
            fallbackName = st.projectName,
            assets = st.assets,
        )
        val isAr = st.settings.language.isRtl
        _uiState.update { cur ->
            cur.copy(
                projectName = meta.detectedName,
                appConfig = cur.appConfig.copy(
                    appName = meta.detectedName,
                    packageName = meta.existingPackageName ?: meta.suggestedPackageName,
                    splashTitle = meta.detectedName,
                    seoDescription = meta.description,
                    themeColorHex = meta.themeColorHex,
                    siteSlug = meta.suggestedDomainSlug,
                    siteLang = meta.lang.ifBlank { cur.appConfig.siteLang },
                    siteDir = meta.dir.ifBlank { cur.appConfig.siteDir },
                    faviconUrl = meta.iconHref.ifBlank { cur.appConfig.faviconUrl },
                    customDomain = cur.appConfig.customDomain.ifBlank { meta.freeDomains.firstOrNull().orEmpty() },
                ),
            )
        }
        scheduleAutoSave()
        if (!silent) {
            emitMessage(
                if (isAr) "تم التعرّف تلقائياً: ${meta.detectedName} (${meta.existingPackageName ?: meta.suggestedPackageName})"
                else "Auto-detected: ${meta.detectedName} (${meta.existingPackageName ?: meta.suggestedPackageName})",
            )
        }
        return meta
    }

    fun attachVisionImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val attached = withContext(Dispatchers.IO) {
                AiIconRenderer.encodeVisionImageFromUri(context, uri)
            }
            if (attached != null) {
                _uiState.update { it.copy(pendingVisionAttachment = attached) }
            } else {
                emitMessage(
                    if (_uiState.value.settings.language.isRtl) "تعذر قراءة الصورة المحددة."
                    else "Unable to load selected image.",
                )
            }
        }
    }

    fun attachPreviewBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val attached = withContext(Dispatchers.Default) {
                AiIconRenderer.encodeBitmapForVision(bitmap, "preview://capture")
            }
            if (attached != null) {
                _uiState.update { it.copy(pendingVisionAttachment = attached) }
                emitMessage(
                    if (_uiState.value.settings.language.isRtl) "تم التقاط لقطة من المعاينة وإرفاقها ✓"
                    else "Preview screenshot attached ✓",
                )
            }
        }
    }

    fun attachDocumentFromUri(uri: Uri) {
        viewModelScope.launch {
            val payload = withContext(Dispatchers.IO) {
                AiIconRenderer.extractDocumentAttachment(context, uri)
            }
            if (payload != null) {
                _uiState.update { it.copy(pendingDocumentAttachment = payload) }
                emitMessage("${payload.fileName} ✓")
            } else {
                emitMessage(
                    if (_uiState.value.settings.language.isRtl) "تعذر قراءة الملف المحدد."
                    else "Unable to read selected file.",
                )
            }
        }
    }

    fun clearAttachedVisionImage() {
        _uiState.update { it.copy(pendingVisionAttachment = null) }
    }

    fun clearAllChatAttachments() {
        _uiState.update { it.copy(pendingVisionAttachment = null, pendingDocumentAttachment = null) }
    }

    fun createNewConversation() {
        viewModelScope.launch {
            val isAr = _uiState.value.settings.language.isRtl
            val num = aiConversations.value.size + 1
            val title = if (isAr) "محادثة $num" else "Chat $num"
            val id = aiChatRepo.createConversation(title)
            _activeConversationId.value = id
            _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
        }
    }

    fun switchConversation(conversationId: Long) {
        _activeConversationId.value = conversationId
        _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
    }

    fun renameConversation(conversationId: Long, newTitle: String) {
        viewModelScope.launch { aiChatRepo.renameConversation(conversationId, newTitle) }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            aiChatRepo.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                val isAr = _uiState.value.settings.language.isRtl
                val fallback = aiChatRepo.getOrCreateDefaultConversation(
                    if (isAr) "المحادثة الرئيسية" else "Main Chat",
                )
                _activeConversationId.value = fallback
            }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            aiChatRepo.clearAll()
            val isAr = _uiState.value.settings.language.isRtl
            val id = aiChatRepo.getOrCreateDefaultConversation(if (isAr) "المحادثة الرئيسية" else "Main Chat")
            _activeConversationId.value = id
            _uiState.update {
                it.copy(aiTaskState = AiTaskState.Idle, pendingVisionAttachment = null, pendingDocumentAttachment = null)
            }
        }
    }

    fun clearAiChatHistory() {
        val convId = _activeConversationId.value
        viewModelScope.launch {
            if (convId > 0L) aiChatRepo.clearMessages(convId)
            _uiState.update {
                it.copy(
                    aiChatHistory = emptyList(),
                    aiTaskState = AiTaskState.Idle,
                    pendingVisionAttachment = null,
                    pendingDocumentAttachment = null,
                )
            }
        }
    }

    fun regenerateLastAiMessage() {
        val msgs = _uiState.value.aiChatHistory
        val lastUser = msgs.lastOrNull { it.isUser } ?: return
        val convId = _activeConversationId.value
        viewModelScope.launch {
            if (convId > 0L && lastUser.id > 0L) {
                aiChatRepo.truncateAfter(convId, lastUser.id)
            }
            sendAiChatMessage(
                message = lastUser.text,
                mode = (lastAiRequest as? LastAiRequest.Chat)?.mode ?: AiChatMode.AUTO_SMART,
                appendUserMessage = false,
            )
        }
    }

    fun editAndResendChatMessage(messageId: Long, newText: String) {
        val clean = newText.trim()
        if (clean.isBlank()) return
        val convId = _activeConversationId.value
        viewModelScope.launch {
            if (convId > 0L && messageId > 0L) {
                aiChatRepo.updateMessageText(messageId, clean)
                aiChatRepo.truncateAfter(convId, messageId)
            }
            sendAiChatMessage(
                message = clean,
                mode = (lastAiRequest as? LastAiRequest.Chat)?.mode ?: AiChatMode.AUTO_SMART,
                appendUserMessage = false,
            )
        }
    }

    fun sendAiChatMessage(
        message: String,
        mode: AiChatMode = AiChatMode.AUTO_SMART,
        appendUserMessage: Boolean = true,
    ) {
        val st = _uiState.value
        val activeAttachment = st.pendingVisionAttachment
        val activeDoc = st.pendingDocumentAttachment
        if (message.isBlank() && activeAttachment == null && activeDoc == null) return

        lastAiRequest = LastAiRequest.Chat(message, mode, activeAttachment, activeDoc)
        if (st.isEffectiveOffline) {
            queueOfflineAiRequest(
                actionType = AiOfflineActionType.CHAT,
                prompt = message.trim().ifBlank { activeDoc?.fileName ?: "Vision Inspection" },
                extraParam = mode.name,
                currentCode = st.currentEditorCode,
            )
            return
        }
        val preferAr = st.settings.language.isRtl
        val effectiveUserText = message.trim().ifBlank {
            when {
                activeAttachment != null -> if (preferAr) "فحص هذه الصورة وتشخيص المشكلة وإصلاحها" else "Analyze this screenshot and fix the problem"
                activeDoc != null -> if (preferAr) "تحليل الملف المرفق (${activeDoc.fileName})" else "Analyze attached file (${activeDoc.fileName})"
                else -> ""
            }
        }
        val historySnapshot = st.aiChatHistory

        _uiState.update {
            it.copy(
                pendingVisionAttachment = null,
                pendingDocumentAttachment = null,
                aiTaskState = AiTaskState.Loading,
            )
        }

        activeAiJob?.cancel()
        activeStreamingText = ""
        activeAiJob = viewModelScope.launch {
            val convId = _activeConversationId.value.takeIf { it > 0L }
                ?: aiChatRepo.getOrCreateDefaultConversation(if (preferAr) "المحادثة الرئيسية" else "Main Chat")
                    .also { _activeConversationId.value = it }

            if (appendUserMessage) {
                val autoTitle = if (historySnapshot.isEmpty()) effectiveUserText else null
                aiChatRepo.appendMessage(
                    conversationId = convId,
                    msg = AiChatMessage(
                        isUser = true,
                        text = effectiveUserText,
                        hasImageAttachment = activeAttachment != null || activeDoc?.imageBase64 != null,
                        attachedImagePreviewBase64 = activeAttachment?.base64 ?: activeDoc?.imageBase64,
                        attachedFileName = activeDoc?.fileName,
                    ),
                    autoTitleFromFirstPrompt = autoTitle,
                )
            }

            runCatching {
                geminiAssistant.chatWithGeminiFull(
                    userMessage = effectiveUserText,
                    chatHistory = historySnapshot,
                    currentCode = st.currentEditorCode,
                    mode = mode,
                    attachment = activeAttachment,
                    attachedDocument = activeDoc,
                    projectAssets = st.assets,
                    assistantSettings = st.settings.aiAssistantSettings,
                    preferArabic = preferAr,
                    onStreamingText = { partial ->
                        val previewText = partial
                            .substringBefore("<<<CODE>>>")
                            .substringBefore("<<<FILE:")
                            .trim()
                            .ifBlank { partial.takeLast(1200) }
                        activeStreamingText = previewText
                        _uiState.update { cur -> cur.copy(aiTaskState = AiTaskState.Streaming(previewText)) }
                    },
                )
            }.onSuccess { (reply, proposedCode, filePatches) ->
                activeStreamingText = ""
                val effectiveCode = proposedCode ?: filePatches.firstOrNull {
                    it.path.equals("index.html", true)
                }?.content
                offlineAiRepo.cacheResponse(
                    requestType = AiOfflineActionType.CHAT,
                    promptSummary = effectiveUserText,
                    responseText = reply,
                    proposedCode = effectiveCode,
                )
                aiChatRepo.appendMessage(
                    conversationId = convId,
                    msg = AiChatMessage(
                        isUser = false,
                        text = reply,
                        proposedCode = effectiveCode,
                        filePatches = filePatches,
                    ),
                )
                _uiState.update {
                    it.copy(
                        aiTaskState = if (effectiveCode != null || filePatches.isNotEmpty()) {
                            AiTaskState.Success(reply, effectiveCode, filePatches)
                        } else {
                            AiTaskState.Idle
                        },
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        pendingVisionAttachment = activeAttachment,
                        pendingDocumentAttachment = activeDoc,
                        aiTaskState = AiTaskState.Error(err.localizedMessage ?: strings().retryAction),
                    )
                }
            }
        }
    }

    fun applyFilePatches(patches: List<AiFilePatch>) {
        if (patches.isEmpty()) return
        saveCurrentProject(withSnapshot = true)
        var appliedCount = 0
        patches.forEach { patch ->
            val cleanPath = patch.path.trim().removePrefix("./").trimStart('/')
            if (cleanPath.equals("index.html", ignoreCase = true) || cleanPath.isBlank()) {
                if (_uiState.value.selectedAssetPath != null) selectAssetTab(null)
                updateCode(patch.content)
                appliedCount++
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
                _uiState.update { st ->
                    val exists = st.assets.any { it.path.equals(cleanPath, ignoreCase = true) }
                    val updatedAssets = if (exists) {
                        st.assets.map { a ->
                            if (a.path.equals(cleanPath, ignoreCase = true)) {
                                a.copy(textContent = patch.content, sizeBytes = bytesLen)
                            } else a
                        }
                    } else {
                        st.assets + ProjectAsset(path = cleanPath, mimeType = mime, textContent = patch.content, sizeBytes = bytesLen)
                    }
                    st.copy(assets = updatedAssets, previewRevision = st.previewRevision + 1)
                }
                appliedCount++
            }
        }
        val convId = _activeConversationId.value
        val firstCode = patches.firstOrNull { it.path.equals("index.html", true) }?.content.orEmpty()
        viewModelScope.launch {
            if (convId > 0L) aiChatRepo.markApplied(convId, firstCode)
        }
        _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
        scheduleAutoSave()
        emitMessage(
            if (_uiState.value.settings.language.isRtl) "تم تطبيق تعديل $appliedCount ملف بنجاح ✓"
            else "Applied $appliedCount file patch(es) ✓",
        )
    }

    fun fixConsoleErrorsWithAi(screenshotBitmap: Bitmap? = null) {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        val errors = st.consoleLogs.filter { it.level.equals("ERROR", ignoreCase = true) || it.level.equals("WARN", ignoreCase = true) }
        val logBlock = if (errors.isEmpty()) {
            st.consoleLogs.takeLast(12).joinToString("\n") { "[${it.level}] ${it.message}" }
        } else {
            errors.takeLast(12).joinToString("\n") { "[${it.level}] ${it.message}" }
        }
        viewModelScope.launch {
            if (screenshotBitmap != null) {
                val attached = withContext(Dispatchers.Default) {
                    AiIconRenderer.encodeBitmapForVision(screenshotBitmap, "preview://console-fix")
                }
                if (attached != null) {
                    _uiState.update { it.copy(pendingVisionAttachment = attached) }
                }
            }
            val prompt = if (preferAr) {
                "أصلح أخطاء المعاينة وConsole التالية في المشروع:\n$logBlock"
            } else {
                "Diagnose and fix these preview & JavaScript console errors in the project:\n$logBlock"
            }
            sendAiChatMessage(prompt, AiChatMode.VISION_FIX, appendUserMessage = true)
        }
    }

    fun pinIdentityItem(index: Int) {
        val current = _uiState.value.aiIdentitySuggestion ?: return
        val updatedItems = current.items.mapIndexed { idx, item ->
            if (idx == index) item.copy(isPinned = !item.isPinned) else item
        }
        _uiState.update { it.copy(aiExt = it.aiExt.copy(aiIdentitySuggestion = current.copy(items = updatedItems))) }
    }

    fun suggestIdentityWithAi(hint: String = "", autoApplyFirst: Boolean = false) {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            queueOfflineAiRequest(
                actionType = AiOfflineActionType.SUGGEST_IDENTITY,
                prompt = hint.ifBlank { st.projectName },
                currentCode = st.effectiveEntryHtml,
            )
            return
        }
        if (st.isGeneratingIdentity) return
        val pinned = st.aiIdentitySuggestion?.items?.filter { it.isPinned }.orEmpty()
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiExt = it.aiExt.copy(isGeneratingIdentity = true)) }
            runCatching {
                geminiAssistant.suggestIdentityWithAi(
                    currentCode = st.effectiveEntryHtml,
                    userHint = hint.ifBlank { st.projectName },
                    preferArabic = preferAr,
                    pinnedItems = pinned,
                )
            }.onSuccess { suggestion ->
                offlineAiRepo.cacheResponse(
                    requestType = AiOfflineActionType.SUGGEST_IDENTITY,
                    promptSummary = hint.ifBlank { st.projectName },
                    responseText = "${suggestion.appNames.joinToString(" • ")}\n${suggestion.suggestedPackageName}\n${suggestion.freeDomains.joinToString("\n")}",
                    proposedCode = null,
                )
                _uiState.update { it.copy(aiExt = it.aiExt.copy(isGeneratingIdentity = false, aiIdentitySuggestion = suggestion)) }
                if (autoApplyFirst) {
                    applyIdentitySuggestion(
                        name = suggestion.appNames.firstOrNull().orEmpty(),
                        packageName = suggestion.suggestedPackageName,
                        domain = suggestion.freeDomains.firstOrNull().orEmpty(),
                        themeColorHex = suggestion.themeColorHex,
                        alsoUpdateHtml = false,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiExt = it.aiExt.copy(isGeneratingIdentity = false)) }
                emitMessage(err.localizedMessage ?: strings().retryAction)
            }
        }
    }

    fun generateAutoPackageWithSuffix(developer: String = "webforge", addRandomSuffix: Boolean = true) {
        val st = _uiState.value
        val appName = st.appConfig.appName.ifBlank { st.projectName }
        val pkg = HtmlToolkit.generateAutoPackageName(appName, developer, addRandomSuffix)
        updateAppConfig { it.copy(packageName = pkg) }
    }

    fun applyIdentitySuggestion(
        name: String,
        packageName: String,
        domain: String,
        themeColorHex: String? = null,
        alsoUpdateHtml: Boolean = true,
    ) {
        val st = _uiState.value
        val cleanName = name.trim().ifBlank { st.appConfig.appName.ifBlank { st.projectName } }
        val cleanPkg = HtmlToolkit.normalizePackageName(
            packageName.trim().ifBlank { HtmlToolkit.generateAutoPackageName(cleanName) },
        )
        val cleanDom = domain.trim()
        val cleanColor = themeColorHex?.trim()?.takeIf { Regex("""^#[0-9a-fA-F]{6}$""").matches(it) }
            ?: st.appConfig.themeColorHex

        val nextHtml = if (alsoUpdateHtml && st.selectedAssetPath == null) {
            HtmlToolkit.applySiteIdentityToHtml(
                rawHtml = st.htmlContent,
                siteTitle = cleanName,
                siteUrlOrDomain = cleanDom,
                themeColorHex = cleanColor,
            )
        } else {
            st.htmlContent
        }

        _uiState.update { cur ->
            cur.copy(
                projectName = cleanName,
                htmlContent = nextHtml,
                previewRevision = cur.previewRevision + 1,
                appConfig = cur.appConfig.copy(
                    appName = cleanName,
                    packageName = cleanPkg,
                    customDomain = cleanDom,
                    siteSlug = HtmlToolkit.slugify(cleanName),
                    themeColorHex = cleanColor,
                    splashTitle = cleanName,
                ),
            )
        }
        scheduleAutoSave()
        emitMessage(
            if (st.settings.language.isRtl) "تم تطبيق الهوية: $cleanName ✓"
            else "Identity applied: $cleanName ✓",
        )
    }

    fun generateFourAiIcons(
        style: AiIconStyle = AiIconStyle.GRADIENT,
        primaryColorHex: String? = null,
        stylePrompt: String = "",
        autoApplyFirst: Boolean = false,
    ) {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        val appName = st.appConfig.appName.ifBlank { st.projectName }
        if (st.isGeneratingAiIcon) return

        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiExt = it.aiExt.copy(isGeneratingAiIcon = true)) }
            runCatching {
                if (st.isEffectiveOffline) {
                    withContext(Dispatchers.Default) {
                        AiIconRenderer.generateOfflineFallbackIcons(
                            appName = appName,
                            style = style,
                            primaryColorHex = primaryColorHex ?: st.appConfig.themeColorHex,
                            count = 4,
                        )
                    }
                } else {
                    geminiAssistant.generateFourAiIcons(
                        appName = appName,
                        htmlSnippet = st.effectiveEntryHtml,
                        style = style,
                        primaryColorHex = primaryColorHex,
                        stylePrompt = stylePrompt,
                        preferArabic = preferAr,
                    )
                }
            }.onSuccess { options ->
                val chosen = options.firstOrNull()
                val adaptiveBytes = chosen?.let {
                    withContext(Dispatchers.Default) { AiIconRenderer.renderAdaptiveForegroundPngBytes(it, 512) }
                }
                if (chosen != null) {
                    offlineAiRepo.cacheResponse(
                        requestType = AiOfflineActionType.GENERATE_ICON,
                        promptSummary = "${style.labelEn} • $appName",
                        responseText = "Generated ${options.size} PNG icons (1024x1024)",
                        proposedCode = null,
                    )
                }
                _uiState.update { cur ->
                    cur.copy(
                        aiExt = cur.aiExt.copy(
                            isGeneratingAiIcon = false,
                            aiIconOptions = options,
                            selectedAiIconIndex = 0,
                            aiGeneratedIconPreviewBase64 = chosen,
                            aiIconAdaptivePreviewBytes = adaptiveBytes,
                        ),
                        appConfig = if (autoApplyFirst && chosen != null) {
                            cur.appConfig.copy(customIconBase64 = chosen)
                        } else cur.appConfig,
                    )
                }
                if (autoApplyFirst && chosen != null) {
                    scheduleAutoSave()
                    emitMessage(strings().savedSuccess)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val fallback = withContext(Dispatchers.Default) {
                    AiIconRenderer.generateOfflineFallbackIcons(appName, style, primaryColorHex, 4)
                }
                val chosen = fallback.firstOrNull()
                _uiState.update {
                    it.copy(
                        aiExt = it.aiExt.copy(
                            isGeneratingAiIcon = false,
                            aiIconOptions = fallback,
                            selectedAiIconIndex = 0,
                            aiGeneratedIconPreviewBase64 = chosen,
                        ),
                    )
                }
            }
        }
    }

    fun selectAiIconOption(index: Int, applyNow: Boolean = false) {
        val opts = _uiState.value.aiIconOptions
        val b64 = opts.getOrNull(index) ?: return
        viewModelScope.launch {
            val adaptive = withContext(Dispatchers.Default) {
                AiIconRenderer.renderAdaptiveForegroundPngBytes(b64, 512)
            }
            _uiState.update { st ->
                st.copy(
                    aiExt = st.aiExt.copy(
                        selectedAiIconIndex = index,
                        aiGeneratedIconPreviewBase64 = b64,
                        aiIconAdaptivePreviewBytes = adaptive,
                    ),
                    appConfig = if (applyNow) st.appConfig.copy(customIconBase64 = b64) else st.appConfig,
                )
            }
            if (applyNow) {
                scheduleAutoSave()
                emitMessage(strings().savedSuccess)
            }
        }
    }

    fun generateAiAppIcon(stylePrompt: String = "", autoApply: Boolean = false) {
        generateFourAiIcons(
            style = AiIconStyle.GRADIENT,
            primaryColorHex = _uiState.value.appConfig.themeColorHex,
            stylePrompt = stylePrompt,
            autoApplyFirst = autoApply,
        )
    }

    fun applyGeneratedAiIcon() {
        val b64 = _uiState.value.aiGeneratedIconPreviewBase64 ?: return
        updateAppConfig { it.copy(customIconBase64 = b64) }
        emitMessage(strings().savedSuccess)
    }

    fun autoPickEverythingWithAi() {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        if (st.isGeneratingIdentity || st.isGeneratingAiIcon) return
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiExt = it.aiExt.copy(isGeneratingIdentity = true, isGeneratingAiIcon = true)) }
            runCatching {
                if (st.isEffectiveOffline) {
                    val meta = HtmlToolkit.extractSiteMetadata(st.effectiveEntryHtml, st.projectName, st.assets)
                    val icons = withContext(Dispatchers.Default) {
                        AiIconRenderer.generateOfflineFallbackIcons(meta.detectedName, AiIconStyle.GRADIENT, meta.themeColorHex, 4)
                    }
                    val item = IdentityNameItem(meta.detectedName, meta.description.take(36), meta.description)
                    Triple(
                        AiIdentitySuggestion(
                            items = listOf(item),
                            suggestedPackageName = meta.existingPackageName ?: meta.suggestedPackageName,
                            suggestedDomainSlug = meta.suggestedDomainSlug,
                            freeDomains = meta.freeDomains,
                            tagline = meta.description,
                            themeColorHex = meta.themeColorHex,
                        ),
                        icons,
                        meta.themeColorHex,
                    )
                } else {
                    val res = geminiAssistant.pickEverythingWithAi(
                        currentCode = st.effectiveEntryHtml,
                        userHint = st.projectName,
                        preferArabic = preferAr,
                    )
                    Triple(res.identity, res.iconOptions, res.primaryColorHex)
                }
            }.onSuccess { (suggestion, icons, colorHex) ->
                val chosenName = suggestion.appNames.firstOrNull().orEmpty().ifBlank { st.projectName }
                val chosenDomain = suggestion.freeDomains.firstOrNull().orEmpty()
                val chosenIcon = icons.firstOrNull()
                val adaptive = chosenIcon?.let {
                    withContext(Dispatchers.Default) { AiIconRenderer.renderAdaptiveForegroundPngBytes(it, 512) }
                }
                _uiState.update { cur ->
                    cur.copy(
                        projectName = chosenName,
                        aiExt = cur.aiExt.copy(
                            isGeneratingIdentity = false,
                            isGeneratingAiIcon = false,
                            aiIdentitySuggestion = suggestion,
                            aiIconOptions = icons,
                            selectedAiIconIndex = 0,
                            aiGeneratedIconPreviewBase64 = chosenIcon,
                            aiIconAdaptivePreviewBytes = adaptive,
                        ),
                        appConfig = cur.appConfig.copy(
                            appName = chosenName,
                            packageName = suggestion.suggestedPackageName,
                            customDomain = chosenDomain,
                            siteSlug = suggestion.suggestedDomainSlug,
                            seoDescription = suggestion.tagline.ifBlank { cur.appConfig.seoDescription },
                            themeColorHex = colorHex,
                            splashTitle = chosenName,
                            customIconBase64 = chosenIcon ?: cur.appConfig.customIconBase64,
                        ),
                    )
                }
                scheduleAutoSave()
                emitMessage(
                    if (preferAr) "تم اختيار الاسم والوصف والـ Package والأيقونة والألوان تلقائياً ✓"
                    else "Auto-picked name, package, colors, and icon ✓",
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiExt = it.aiExt.copy(isGeneratingIdentity = false, isGeneratingAiIcon = false)) }
                emitMessage(err.localizedMessage ?: strings().retryAction)
            }
        }
    }

    fun applyFullWebsiteProperties(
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
    ) {
        val st = _uiState.value
        val cleanName = siteName.trim().ifBlank { st.projectName }
        val cleanSlug = HtmlToolkit.slugify(slug.ifBlank { cleanName })
        val cleanTitle = title.trim().ifBlank { cleanName }
        val cleanColor = AiIconRenderer.normalizeHexColor(themeColorHex, st.appConfig.themeColorHex)
        websiteCustomizeUndoHtml = st.htmlContent
        val nextHtml = if (st.selectedAssetPath == null) {
            HtmlToolkit.applyFullWebsiteSettingsToHtml(
                rawHtml = st.htmlContent,
                title = cleanTitle,
                description = description,
                shareImageUrl = shareImageUrl,
                lang = lang,
                dir = dir,
                faviconHref = faviconUrl,
                siteUrlOrDomain = domain,
                themeColorHex = cleanColor,
            )
        } else st.htmlContent

        _uiState.update { cur ->
            cur.copy(
                projectName = cleanName,
                htmlContent = nextHtml,
                aiExt = cur.aiExt.copy(canUndoWebsiteCustomize = true),
                previewRevision = cur.previewRevision + 1,
                appConfig = cur.appConfig.copy(
                    appName = cleanName,
                    siteSlug = cleanSlug,
                    seoDescription = description.trim(),
                    shareImageUrl = shareImageUrl.trim(),
                    siteLang = lang.trim().ifBlank { "ar" },
                    siteDir = dir.trim().ifBlank { "rtl" },
                    faviconUrl = faviconUrl.trim(),
                    customDomain = domain.trim(),
                    themeColorHex = cleanColor,
                ),
            )
        }
        scheduleAutoSave()
        emitMessage(strings().savedSuccess)
    }

    fun undoWebsiteHtmlChange() {
        val prev = websiteCustomizeUndoHtml ?: return
        websiteCustomizeUndoHtml = null
        updateCode(prev, recordUndo = false)
        _uiState.update { it.copy(aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false)) }
        emitMessage(
            if (_uiState.value.settings.language.isRtl) "تم التراجع عن تعديل الصفحة ✓"
            else "Website edit reverted ✓",
        )
    }

    fun checkAllTenSubdomains(domains: List<String>) {
        if (_uiState.value.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        if (domains.isEmpty()) return
        val tokens = _uiState.value.settings.savedTokens
        viewModelScope.launch {
            _uiState.update { it.copy(aiExt = it.aiExt.copy(isCheckingSubdomains = true)) }
            val results = kotlinx.coroutines.coroutineScope {
                domains.take(10).map { host ->
                    async(Dispatchers.IO) {
                        val provider = when {
                            host.endsWith(".github.io", true) -> HostingProvider.GITHUB_PAGES
                            host.endsWith(".netlify.app", true) -> HostingProvider.NETLIFY
                            host.endsWith(".vercel.app", true) -> HostingProvider.VERCEL
                            host.endsWith(".pages.dev", true) -> HostingProvider.CLOUDFLARE_PAGES
                            host.endsWith(".web.app", true) -> HostingProvider.FIREBASE_HOSTING
                            else -> HostingProvider.GITHUB_PAGES
                        }
                        val (tok, extra) = when (provider) {
                            HostingProvider.GITHUB_PAGES -> tokens.githubToken to tokens.githubOwner
                            HostingProvider.NETLIFY -> tokens.netlifyToken to ""
                            HostingProvider.VERCEL -> tokens.vercelToken to ""
                            HostingProvider.CLOUDFLARE_PAGES -> tokens.cloudflareToken to tokens.cloudflareAccountId
                            HostingProvider.FIREBASE_HOSTING -> tokens.firebaseToken to tokens.firebaseSiteId
                            HostingProvider.FREE_INSTANT -> "" to ""
                        }
                        host to deployer.checkSubdomainAvailability(provider, tok, extra, host)
                    }
                }.awaitAll()
            }
            _uiState.update { cur ->
                cur.copy(
                    aiExt = cur.aiExt.copy(
                        isCheckingSubdomains = false,
                        subdomainChecks = cur.subdomainChecks + results.toMap(),
                    ),
                )
            }
        }
    }

    fun customizeWebsiteWithAi(
        newSiteName: String,
        domainOrUrl: String,
        primaryColorHex: String,
        customNotes: String,
    ) {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        lastAiRequest = LastAiRequest.CustomizeSite(newSiteName, domainOrUrl, primaryColorHex, customNotes)
        if (st.isEffectiveOffline) {
            val extra = JSONObject()
                .put("siteName", newSiteName)
                .put("domain", domainOrUrl)
                .put("color", primaryColorHex)
                .toString()
            queueOfflineAiRequest(
                actionType = AiOfflineActionType.CUSTOMIZE_SITE,
                prompt = customNotes.ifBlank { newSiteName },
                extraParam = extra,
                currentCode = st.currentEditorCode,
            )
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            runCatching {
                geminiAssistant.customizeWebsiteWithAi(
                    currentCode = st.currentEditorCode,
                    newSiteName = newSiteName,
                    domainOrUrl = domainOrUrl,
                    primaryColorHex = primaryColorHex,
                    customNotes = customNotes,
                    preferArabic = preferAr,
                )
            }.onSuccess { updatedHtml ->
                websiteCustomizeUndoHtml = st.htmlContent
                val okText = if (preferAr) "تم تخصيص الموقع والهوية بالكامل! راجع الفروقات وطبّقه."
                else "Website & branding customized! Review diff and apply."
                offlineAiRepo.cacheResponse(
                    requestType = AiOfflineActionType.CUSTOMIZE_SITE,
                    promptSummary = newSiteName.ifBlank { customNotes },
                    responseText = okText,
                    proposedCode = updatedHtml,
                )
                applyIdentitySuggestion(
                    name = newSiteName.ifBlank { st.projectName },
                    packageName = st.appConfig.packageName,
                    domain = domainOrUrl.ifBlank { st.appConfig.customDomain },
                    themeColorHex = primaryColorHex,
                    alsoUpdateHtml = false,
                )
                _uiState.update {
                    it.copy(
                        aiExt = it.aiExt.copy(canUndoWebsiteCustomize = true),
                        aiTaskState = AiTaskState.Success(
                            text = okText,
                            proposedCode = updatedHtml,
                        ),
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Error(err.localizedMessage ?: strings().retryAction))
                }
            }
        }
    }

    // Group 9 Pro AI Features
    fun runAiDeepReview(includeAutoFix: Boolean = false) {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineAiDisabledMsg)
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiExt = it.aiExt.copy(isRunningAiReview = true)) }
            runCatching {
                geminiAssistant.runAiCodeAudit(
                    currentCode = st.effectiveEntryHtml,
                    preferArabic = preferAr,
                    includeFixedCode = includeAutoFix,
                )
            }.onSuccess { res ->
                _uiState.update { cur ->
                    cur.copy(
                        aiExt = cur.aiExt.copy(
                            isRunningAiReview = false,
                            aiCodeReviewResult = res,
                        ),
                        aiTaskState = if (res.proposedFixedHtml != null) {
                            AiTaskState.Success(
                                text = if (preferAr) "تم تجهيز إصلاح الكود من المراجعة (${res.score}/100)" else "Audit fix ready (${res.score}/100)",
                                proposedCode = res.proposedFixedHtml,
                            )
                        } else cur.aiTaskState,
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiExt = it.aiExt.copy(isRunningAiReview = false)) }
                emitMessage(err.localizedMessage ?: strings().retryAction)
            }
        }
    }

    fun generatePageWithAi(description: String) {
        if (description.isBlank()) return
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            queueOfflineAiRequest(AiOfflineActionType.GENERATE_SITE, description, mobileAppMode = false)
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            runCatching {
                geminiAssistant.generatePageFromDescription(description, st.appConfig.themeColorHex, preferAr)
            }.onSuccess { html ->
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Success(
                            text = if (preferAr) "تم إنشاء الصفحة من الوصف بنجاح ✓" else "Page generated from description ✓",
                            proposedCode = html,
                        ),
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiTaskState = AiTaskState.Error(err.localizedMessage ?: strings().retryAction)) }
            }
        }
    }

    fun screenshotToHtmlWithAi(uri: Uri, notes: String = "") {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineAiDisabledMsg)
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            val attachment = withContext(Dispatchers.IO) { AiIconRenderer.encodeVisionImageFromUri(context, uri) }
            if (attachment == null) {
                _uiState.update { it.copy(aiTaskState = AiTaskState.Error(if (preferAr) "تعذر قراءة الصورة." else "Cannot read image.")) }
                return@launch
            }
            runCatching {
                geminiAssistant.screenshotToHtml(attachment, notes, preferAr)
            }.onSuccess { html ->
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Success(
                            text = if (preferAr) "تم تحويل الصورة إلى صفحة HTML تفاعلية ✓" else "Screenshot converted to HTML ✓",
                            proposedCode = html,
                        ),
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiTaskState = AiTaskState.Error(err.localizedMessage ?: strings().retryAction)) }
            }
        }
    }

    fun generateMarketingCopyWithAi(extraNotes: String = "") {
        val st = _uiState.value
        val preferAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineAiDisabledMsg)
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            runCatching {
                geminiAssistant.generateMarketingAndAdsCopy(
                    appName = st.appConfig.appName.ifBlank { st.projectName },
                    description = extraNotes.ifBlank { st.appConfig.seoDescription },
                    htmlSnippet = st.effectiveEntryHtml,
                    preferArabic = preferAr,
                )
            }.onSuccess { copy ->
                _uiState.update { it.copy(aiTaskState = AiTaskState.Idle, aiExt = it.aiExt.copy(generatedMarketingCopy = copy)) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(aiTaskState = AiTaskState.Error(err.localizedMessage ?: strings().retryAction)) }
            }
        }
    }

    fun generateMultiLangLegalDocs(
        docType: String,
        targetLangCode: String,
        contactEmail: String,
        customNotes: String = "",
    ) {
        val st = _uiState.value
        val appName = st.appConfig.appName.ifBlank { st.projectName }
        viewModelScope.launch {
            if (customNotes.isNotBlank() && !st.isEffectiveOffline) {
                _uiState.update { it.copy(aiTaskState = AiTaskState.Loading) }
            }
            val html = runCatching {
                geminiAssistant.generateLegalPolicyMultiLang(
                    appName = appName,
                    docType = docType,
                    targetLangCode = targetLangCode,
                    contactEmail = contactEmail.ifBlank { "support@${HtmlToolkit.slugify(appName)}.com" },
                    customNotes = if (st.isEffectiveOffline) "" else customNotes,
                )
            }.getOrElse {
                if (docType == "terms") AssetAndStoreGenerator.buildTermsHtml(appName, targetLangCode, contactEmail)
                else AssetAndStoreGenerator.buildPrivacyPolicyHtml(appName, targetLangCode, contactEmail)
            }
            _uiState.update { it.copy(aiTaskState = AiTaskState.Idle, aiExt = it.aiExt.copy(generatedLegalHtml = html)) }
        }
    }

    fun addGeneratedLegalPageToAssets(fileName: String, html: String) {
        val cleanName = fileName.trim().ifBlank { "privacy.html" }
        val bytes = html.toByteArray(Charsets.UTF_8)
        _uiState.update { st ->
            val filtered = st.assets.filterNot { it.path.equals(cleanName, ignoreCase = true) }
            st.copy(
                assets = filtered + ProjectAsset(cleanName, "text/html", textContent = html, sizeBytes = bytes.size),
                previewRevision = st.previewRevision + 1,
            )
        }
        scheduleAutoSave()
        emitMessage("$cleanName ✓")
    }

    fun queueOfflineAiRequest(
        actionType: String,
        prompt: String,
        extraParam: String = "",
        mobileAppMode: Boolean = false,
        currentCode: String = _uiState.value.currentEditorCode,
    ) {
        val preferAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            offlineAiRepo.enqueueRequest(
                actionType = actionType,
                prompt = prompt,
                extraParam = extraParam,
                mobileAppMode = mobileAppMode,
                preferArabic = preferAr,
                currentCode = currentCode,
            )
            if (!_uiState.value.settings.offlineMode) {
                AiOfflineSyncWorker.enqueueSync(context)
            }
            _uiState.update { it.copy(aiTaskState = AiTaskState.Error(strings().requestQueuedMsg)) }
            emitMessage(strings().requestQueuedMsg)
        }
    }

    fun syncPendingAiRequestsNow() {
        if (_uiState.value.isEffectiveOffline) {
            emitMessage(strings().offlineAiDisabledMsg)
            return
        }
        AiOfflineSyncWorker.enqueueSync(context)
        emitMessage(strings().syncNowBtn)
    }

    fun deletePendingAiRequest(id: Long) {
        viewModelScope.launch { offlineAiRepo.deletePendingRequest(id) }
    }

    fun clearCachedAiResponses() {
        viewModelScope.launch { offlineAiRepo.clearCachedResponses() }
    }

    fun applyCachedAiResponse(item: CachedAiResponseEntity) {
        val code = item.proposedCode?.takeIf { it.isNotBlank() } ?: return
        applyAiProposedCode(code)
    }

    fun retryLastAiAction() {
        when (val req = lastAiRequest) {
            is LastAiRequest.GenerateSite -> generateSiteFromPrompt(req.prompt, req.mobileAppMode)
            is LastAiRequest.QuickAction -> runAiQuickAction(req.action)
            is LastAiRequest.Chat -> {
                if (req.attachment != null) _uiState.update { it.copy(pendingVisionAttachment = req.attachment) }
                if (req.doc != null) _uiState.update { it.copy(pendingDocumentAttachment = req.doc) }
                sendAiChatMessage(req.message, req.mode, appendUserMessage = false)
            }
            is LastAiRequest.CustomizeSite -> customizeWebsiteWithAi(req.siteName, req.domain, req.colorHex, req.notes)
            null -> _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
        }
    }

    fun applyAiProposedCode(proposedCode: String) {
        saveCurrentProject(withSnapshot = true)
        websiteCustomizeUndoHtml = _uiState.value.htmlContent
        updateCode(proposedCode)
        val curName = _uiState.value.projectName
        if (isDefaultPlaceholderName(curName)) {
            autoDetectIdentityFromCode(silent = true)
        }
        val convId = _activeConversationId.value
        viewModelScope.launch {
            if (convId > 0L) aiChatRepo.markApplied(convId, proposedCode)
        }
        _uiState.update { st ->
            st.copy(
                aiExt = st.aiExt.copy(canUndoWebsiteCustomize = true),
                aiChatHistory = st.aiChatHistory.map { msg ->
                    if (msg.proposedCode == proposedCode) msg.copy(isApplied = true) else msg
                },
                aiTaskState = AiTaskState.Idle,
            )
        }
        emitMessage(strings().savedSuccess)
    }

    fun discardAiTask() {
        _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
    }

    // Projects & Backup
    fun saveCurrentProject(withSnapshot: Boolean = false) {
        viewModelScope.launch {
            saveCurrentProjectInternal(if (withSnapshot) "Snapshot" else null)
            emitMessage(strings().savedSuccess)
        }
    }

    private fun scheduleAutoSave() {
        if (!_uiState.value.settings.autoSave) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1200)
            saveCurrentProjectInternal(null)
        }
    }

    private suspend fun saveCurrentProjectInternal(snapshotLabel: String?) {
        val st = _uiState.value
        val savedId = projectRepo.saveProject(
            id = st.activeProjectId,
            name = st.projectName,
            htmlContent = st.htmlContent,
            assets = st.assets,
            config = st.appConfig,
            publishedUrl = st.publishedUrl,
            lastProvider = st.lastProvider,
            isFavorite = st.isFavorite,
        )
        if (savedId != st.activeProjectId) {
            _uiState.update { it.copy(activeProjectId = savedId) }
            settingsRepo.setLastProjectId(savedId)
        }
        if (snapshotLabel != null) {
            projectRepo.saveSnapshot(savedId, snapshotLabel, st.htmlContent, st.assets)
        }
    }

    fun reopenProject(projectId: Long) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { projectRepo.loadProject(projectId) } ?: return@launch
            _uiState.update {
                it.copy(
                    activeProjectId = loaded.id,
                    projectName = loaded.name,
                    htmlContent = loaded.htmlContent,
                    assets = loaded.assets,
                    selectedAssetPath = null,
                    appConfig = loaded.appConfig,
                    publishedUrl = loaded.publishedUrl,
                    lastProvider = loaded.lastProvider,
                    isFavorite = loaded.isFavorite,
                    previewRevision = it.previewRevision + 1,
                )
            }
            scheduleLintDetection(loaded.htmlContent)
            settingsRepo.setLastProjectId(loaded.id)
        }
    }

    fun toggleFavoriteProject(projectId: Long, currentFav: Boolean) {
        viewModelScope.launch {
            projectRepo.toggleFavorite(projectId, !currentFav)
            if (_uiState.value.activeProjectId == projectId) {
                _uiState.update { it.copy(isFavorite = !currentFav) }
            }
        }
    }

    fun restoreSnapshot(snapshotId: Long) {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { projectRepo.restoreSnapshot(snapshotId) } ?: return@launch
            _uiState.update {
                it.copy(
                    htmlContent = restored.first,
                    assets = restored.second,
                    selectedAssetPath = null,
                    previewRevision = it.previewRevision + 1,
                )
            }
            scheduleLintDetection(restored.first)
            scheduleAutoSave()
        }
    }

    fun duplicateProject(projectId: Long) {
        viewModelScope.launch { projectRepo.duplicateProject(projectId) }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            projectRepo.deleteProject(projectId)
            if (_uiState.value.activeProjectId == projectId) {
                _uiState.update { it.copy(activeProjectId = 0L) }
                settingsRepo.setLastProjectId(0L)
            }
        }
    }

    fun exportFullBackup(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { projectRepo.exportBackupJson() }
            dispatchExport("webforge-backup.json", "application/json", json.toByteArray(Charsets.UTF_8), saveViaSaf)
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: error("Unable to read backup file")
                }
                projectRepo.importBackupJson(text)
            }.onSuccess { count ->
                emitMessage("Imported $count projects ✓")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Backup import failed")
            }
        }
    }

    // Settings
    fun setLanguage(language: AppLanguage) { viewModelScope.launch { settingsRepo.setLanguage(language) } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { settingsRepo.setThemeMode(mode) } }
    fun setAccentPresetIndex(index: Int) { viewModelScope.launch { settingsRepo.setAccentPresetIndex(index) } }
    fun setCustomAccentArgb(argb: Long?) { viewModelScope.launch { settingsRepo.setCustomAccentArgb(argb) } }
    fun setUseDynamicColor(enabled: Boolean) { viewModelScope.launch { settingsRepo.setUseDynamicColor(enabled) } }
    fun setAppFontScale(scale: Float) { viewModelScope.launch { settingsRepo.setAppFontScale(scale) } }
    fun setAutoSave(enabled: Boolean) { viewModelScope.launch { settingsRepo.setAutoSave(enabled) } }
    fun setOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setOfflineMode(enabled)
            if (!enabled) {
                AiOfflineSyncWorker.enqueueSync(context)
            }
        }
    }
    fun setEditorFontSize(size: Int) { viewModelScope.launch { settingsRepo.setEditorFontSize(size) } }
    fun setEditorTheme(theme: EditorTheme) { viewModelScope.launch { settingsRepo.setEditorTheme(theme) } }
    fun updateAiAssistantSettings(aiSettings: AiAssistantSettings) {
        viewModelScope.launch { settingsRepo.setAiAssistantSettings(aiSettings) }
    }
    fun clearSavedTokens() {
        viewModelScope.launch {
            settingsRepo.clearSavedTokens()
            emitMessage(strings().savedSuccess)
        }
    }
    fun clearAllData() {
        viewModelScope.launch {
            projectRepo.clearAllProjects()
            settingsRepo.clearAll()
            GeminiConfig.resetCustomSettings(context)
            createBlankNewProject()
            emitMessage(strings().savedSuccess)
        }
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage(text)) }
    }
}
