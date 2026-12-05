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
import com.example.data.model.AppAdsConfig
import com.example.data.model.AppExportConfig
import com.example.data.model.AppLanguage
import com.example.data.model.AppSourceMode
import com.example.data.model.AttachedDocumentPayload
import com.example.data.model.AuditReport
import com.example.data.model.BuildVersionRecord
import com.example.data.model.CodeIssue
import com.example.data.model.ConsoleEntry
import com.example.data.model.DeployState
import com.example.data.model.DeviceFrame
import com.example.data.model.DiffLine
import com.example.data.model.EditorTheme
import com.example.data.model.ExportKind
import com.example.data.model.HostingProvider
import com.example.data.model.IdentityNameItem
import com.example.data.model.PendingExportConfirmation
import com.example.data.model.PendingVisionAttachment
import com.example.data.model.ProjectAsset
import com.example.data.model.ProjectSnapshot
import com.example.data.model.ProjectSummary
import com.example.data.model.ProjectType
import com.example.data.model.RecentPdfItem
import com.example.data.model.SubdomainCheckResult
import com.example.data.model.TemplateItem
import com.example.data.model.ThemeMode
import com.example.data.repository.AiOfflineRepository
import com.example.data.repository.ProjectRepository
import com.example.domain.AssetAndStoreGenerator
import com.example.domain.CodeLinterAndAudit
import com.example.domain.ExportIntegrityVerifier
import com.example.domain.ExportReadinessChecker
import com.example.domain.ExportReadinessReport
import com.example.domain.HostingDeployer
import com.example.domain.HtmlToolkit
import com.example.domain.ProToolkit
import com.example.domain.ProjectThumbnailGenerator
import com.example.domain.QrCodeGenerator
import com.example.domain.ReadinessFixType
import com.example.domain.SiteIdentityMetadata
import com.example.domain.WebImporter
import com.example.domain.WebPConversionResult
import com.example.domain.ZipArchiveManager
import com.example.domain.ads.AdsManager
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.WebAdHtmlInjector
import com.example.domain.ads.WebAdProvider
import com.example.domain.apk.CustomKeystoreManager
import com.example.domain.apk.OnDeviceApkBuilder
import com.example.domain.converter.ApkConversionMode
import com.example.domain.converter.ApkInspectionResult
import com.example.domain.converter.ApkToHtmlEngine
import com.example.domain.converter.AppLinkConverter
import com.example.domain.converter.AppLinkMetadata
import com.example.domain.pdf.ExternalPdfOpener
import com.example.domain.pdf.PdfTextExtractor
import com.example.domain.pdf.WebOfficePdfConverter
import com.example.domain.security.PinSecurityHelper
import com.example.ui.components.ActivePdfDocument
import com.example.ui.i18n.stringsFor
import com.example.work.AiOfflineSyncWorker
import java.io.File
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

data class GeneratedAppSettingsTarget(
    val projectId: Long,
    val projectName: String,
    val appConfig: AppExportConfig,
    val assets: List<ProjectAsset>,
    val htmlContent: String,
)

data class ConversionJobState(
    val isRunning: Boolean = false,
    val stageLabel: String = "",
    val progress: Float = 0f,
    val error: String? = null,
    val lastSummary: String? = null,
)

data class ApkToHtmlUiState(
    val result: ApkInspectionResult? = null,
    val selectedMode: ApkConversionMode = ApkConversionMode.UI_RECREATION,
    val screenshotAttachment: PendingVisionAttachment? = null,
    val notes: String = "",
    val isWorking: Boolean = false,
    val error: String? = null,
)

data class AppLinkUiState(
    val urlInput: String = "",
    val metadata: AppLinkMetadata? = null,
    val previewHtml: String? = null,
    val isWorking: Boolean = false,
    val error: String? = null,
)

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
    val pendingExportConfirmation: PendingExportConfirmation? = null,
    val keystoreInfo: CustomKeystoreManager.SavedKeystoreInfo = CustomKeystoreManager.SavedKeystoreInfo(),
    val unusedAssetPaths: Set<String> = emptySet(),
    val isFixingAuditWithAi: Boolean = false,
    val activePdfDocument: ActivePdfDocument? = null,
    val openWithPdfDocument: ActivePdfDocument? = null,
    val isSecurityReady: Boolean = false,
    val isAppLocked: Boolean = false,
    val isProjectDirty: Boolean = false,
    val buildStatusMessage: String? = null,
    val lastBuildError: String? = null,
    val isExplainingBuildError: Boolean = false,
    val generatedAppSettingsTarget: GeneratedAppSettingsTarget? = null,
    val conversionJob: ConversionJobState = ConversionJobState(),
    val apkToHtml: ApkToHtmlUiState = ApkToHtmlUiState(),
    val appLinkState: AppLinkUiState = AppLinkUiState(),
) {
    fun readinessReport(): ExportReadinessReport = ExportReadinessChecker.evaluate(
        projectName = projectName,
        html = effectiveEntryHtml,
        assets = assets,
        config = appConfig,
        keystoreInfo = keystoreInfo,
    )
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
    data class ShowUndoDelete(
        val projectId: Long = 0L,
        val projectIds: Set<Long> = emptySet(),
        val text: String,
        val actionLabel: String,
    ) : UiEvent
    data class ShareFile(val file: File, val mimeType: String, val chooserTitle: String) : UiEvent
    data class SaveBytesToSaf(val suggestedName: String, val mimeType: String, val bytes: ByteArray) : UiEvent
}

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data object NotConfigured : PinVerifyResult
    data class Invalid(val attemptsLeft: Int) : PinVerifyResult
    data class LockedOut(val remainingSeconds: Int) : PinVerifyResult
}

class WebForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val settingsRepo = SettingsRepository(context)
    private val database = WebForgeDatabase.getInstance(context)
    private val projectRepo = ProjectRepository(database.projectDao(), context)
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

    val trashedProjects: StateFlow<List<ProjectSummary>> = projectRepo.trashedProjects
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

    private val undoStacksByFile = mutableMapOf<String, ArrayDeque<String>>()
    private val redoStacksByFile = mutableMapOf<String, ArrayDeque<String>>()
    private var websiteCustomizeUndoHtml: String? = null
    private var activeAiJob: Job? = null
    private var activeStreamingText: String = ""
    private var autoSaveJob: Job? = null
    private var thumbnailJob: Job? = null
    private val lastThumbnailHashByProjectId = mutableMapOf<Long, Int>()
    private var lintJob: Job? = null
    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null
    private var projectEpoch: Long = 0L
    private val saveMutex = Mutex()

    private var hasEvaluatedInitialLock = false
    private var lastBackgroundedAtMs: Long = 0L
    private var lastInteractionAtMs: Long = System.currentTimeMillis()
    private var suppressNextBackgroundLockFlag: Boolean = false
    private var isBiometricPromptActiveFlag: Boolean = false
    private var failedPinAttempts: Int = 0
    private var pinLockoutUntilMs: Long = 0L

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
        refreshKeystoreInfo()

        viewModelScope.launch(backgroundErrorHandler) {
            settingsRepo.settingsFlow
                .catch { emit(UserSettings()) }
                .collect { settings ->
                    _uiState.update { cur ->
                        hasEvaluatedInitialLock = true
                        cur.copy(
                            settings = settings,
                            isSecurityReady = true,
                            isAppLocked = false,
                        )
                    }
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

                val initEpoch = projectEpoch

                if (initialSettings.lastProjectId > 0L) {
                    val loaded = withContext(Dispatchers.IO) {
                        runCatching { projectRepo.loadProject(initialSettings.lastProjectId) }.getOrNull()
                    }
                    if (projectEpoch != initEpoch) return@launch
                    if (loaded != null) {
                        clearAllUndoRedoStacks()
                        websiteCustomizeUndoHtml = null
                        _uiState.update {
                            if (projectEpoch != initEpoch) return@update it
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
                                canUndo = false,
                                canRedo = false,
                                previewRevision = it.previewRevision + 1,
                            )
                        }
                        scheduleLintDetection(loaded.htmlContent)
                        if (ProjectThumbnailGenerator.existingThumbnailPath(context, loaded.id) == null) {
                            scheduleThumbnailRender(loaded.id, loaded.htmlContent)
                        }
                        return@launch
                    }
                }

                if (projectEpoch != initEpoch) return@launch
                val starterHtml = HtmlToolkit.defaultStarterHtml(initialSettings.language.isRtl)
                val starterName = if (initialSettings.language.isRtl) "موقعي التفاعلي" else "My Interactive Site"
                _uiState.update { cur ->
                    val untouched = cur.activeProjectId == 0L &&
                        cur.assets.isEmpty() &&
                        (cur.htmlContent == HtmlToolkit.defaultStarterHtml(true) ||
                            cur.htmlContent == HtmlToolkit.defaultStarterHtml(false))
                    if (projectEpoch != initEpoch || !untouched) cur
                    else cur.copy(
                        projectName = starterName,
                        htmlContent = starterHtml,
                        appConfig = cur.appConfig.copy(appName = starterName),
                    )
                }
                if (projectEpoch == initEpoch) {
                    scheduleLintDetection(_uiState.value.htmlContent)
                }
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

    private fun scheduleLintDetection(code: String, filePath: String? = _uiState.value.selectedAssetPath) {
        lintJob?.cancel()
        lintJob = viewModelScope.launch {
            delay(380)
            val issues = withContext(Dispatchers.Default) {
                CodeLinterAndAudit.detectCodeIssues(code, filePath)
            }
            _uiState.update { it.copy(codeIssues = issues) }
        }
    }

    private fun fileUndoKey(selectedAssetPath: String?): String = selectedAssetPath ?: "__entry__"

    private fun clearAllUndoRedoStacks() {
        undoStacksByFile.clear()
        redoStacksByFile.clear()
    }

    fun updateCode(newCode: String, recordUndo: Boolean = true) {
        val state = _uiState.value
        val key = fileUndoKey(state.selectedAssetPath)
        val fileUndo = undoStacksByFile.getOrPut(key) { ArrayDeque() }
        val fileRedo = redoStacksByFile.getOrPut(key) { ArrayDeque() }
        val previous = state.currentEditorCode
        if (recordUndo && previous != newCode) {
            fileUndo.addLast(previous)
            fileRedo.clear()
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
                    isProjectDirty = true,
                    previewRevision = st.previewRevision + 1,
                    canUndo = fileUndo.isNotEmpty(),
                    canRedo = fileRedo.isNotEmpty(),
                )
            }
            scheduleLintDetection(newCode, null)
        } else {
            _uiState.update { st ->
                val updatedAssets = st.assets.map { asset ->
                    if (asset.path == selected) {
                        asset.copy(textContent = newCode, sizeBytes = newCode.length)
                    } else asset
                }
                st.copy(
                    assets = updatedAssets,
                    isProjectDirty = true,
                    previewRevision = st.previewRevision + 1,
                    canUndo = fileUndo.isNotEmpty(),
                    canRedo = fileRedo.isNotEmpty(),
                )
            }
            scheduleLintDetection(newCode, selected)
        }
        scheduleAutoSave()
    }

    fun undoCode() {
        val key = fileUndoKey(_uiState.value.selectedAssetPath)
        val fileUndo = undoStacksByFile[key] ?: return
        if (fileUndo.isEmpty()) return
        val fileRedo = redoStacksByFile.getOrPut(key) { ArrayDeque() }
        val current = _uiState.value.currentEditorCode
        fileRedo.addLast(current)
        val prev = fileUndo.removeLast()
        updateCode(prev, recordUndo = false)
    }

    fun redoCode() {
        val key = fileUndoKey(_uiState.value.selectedAssetPath)
        val fileRedo = redoStacksByFile[key] ?: return
        if (fileRedo.isEmpty()) return
        val fileUndo = undoStacksByFile.getOrPut(key) { ArrayDeque() }
        val current = _uiState.value.currentEditorCode
        fileUndo.addLast(current)
        val next = fileRedo.removeLast()
        updateCode(next, recordUndo = false)
    }

    fun selectAssetTab(path: String?) {
        val key = fileUndoKey(path)
        _uiState.update {
            it.copy(
                selectedAssetPath = path,
                canUndo = !undoStacksByFile[key].isNullOrEmpty(),
                canRedo = !redoStacksByFile[key].isNullOrEmpty(),
            )
        }
        scheduleLintDetection(_uiState.value.currentEditorCode, path)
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

    fun addAssetFromUri(uri: Uri, folderPrefix: String = "") {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ZipArchiveManager.readAssetFromUri(context, uri, folderPrefix) }
            }.onSuccess { asset ->
                _uiState.update { st ->
                    val filtered = st.assets.filterNot { it.path.equals(asset.path, true) }
                    st.copy(
                        assets = filtered + asset,
                        unusedAssetPaths = emptySet(),
                        previewRevision = st.previewRevision + 1,
                    )
                }
                scheduleAutoSave()
                emitMessage("${asset.path} ✓")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to add file")
            }
        }
    }

    fun detectUnusedAssets() {
        val st = _uiState.value
        val unused = ZipArchiveManager.findUnusedAssetPaths(st.effectiveEntryHtml, st.assets)
        _uiState.update { it.copy(unusedAssetPaths = unused) }
        val isAr = st.settings.language.isRtl
        emitMessage(
            if (unused.isEmpty()) {
                if (isAr) "جميع الملفات مستخدمة ✓" else "All project assets are referenced ✓"
            } else {
                if (isAr) "تم اكتشاف ${unused.size} ملف غير مستخدم" else "Found ${unused.size} unused asset(s)"
            },
        )
    }

    fun deleteUnusedAssets() {
        val st = _uiState.value
        val unused = st.unusedAssetPaths.ifEmpty {
            ZipArchiveManager.findUnusedAssetPaths(st.effectiveEntryHtml, st.assets)
        }
        if (unused.isEmpty()) return
        _uiState.update { cur ->
            val nextSelected = if (cur.selectedAssetPath in unused) null else cur.selectedAssetPath
            cur.copy(
                assets = cur.assets.filterNot { it.path in unused },
                unusedAssetPaths = emptySet(),
                selectedAssetPath = nextSelected,
                previewRevision = cur.previewRevision + 1,
            )
        }
        scheduleAutoSave()
        val isAr = st.settings.language.isRtl
        emitMessage(if (isAr) "تم حذف ${unused.size} ملف غير مستخدم ✓" else "Deleted ${unused.size} unused asset(s) ✓")
    }

    fun compressProjectAssetToWebP(assetPath: String, quality: Int = 80) {
        viewModelScope.launch {
            val st = _uiState.value
            val target = st.assets.firstOrNull { it.path == assetPath } ?: return@launch
            val conversion = withContext(Dispatchers.Default) {
                ZipArchiveManager.compressProjectAssetToWebP(target, quality)
            }
            if (conversion == null) {
                emitMessage(if (st.settings.language.isRtl) "تعذر تحويل هذا الملف إلى WebP" else "Cannot convert this asset to WebP")
                return@launch
            }
            val (rewrittenHtml, rewrittenAssets) = withContext(Dispatchers.Default) {
                val swapped = st.assets.map { a ->
                    if (a.path == conversion.oldPath) conversion.newAsset else a
                }.distinctBy { it.path.lowercase(Locale.US) }
                ZipArchiveManager.rewriteAssetPathReferences(
                    entryHtml = st.htmlContent,
                    assets = swapped,
                    oldPath = conversion.oldPath,
                    newPath = conversion.newAsset.path,
                )
            }
            _uiState.update { cur ->
                cur.copy(
                    htmlContent = rewrittenHtml,
                    assets = rewrittenAssets,
                    unusedAssetPaths = emptySet(),
                    previewRevision = cur.previewRevision + 1,
                )
            }
            scheduleAutoSave()
            val savedPct = ((conversion.originalBytes - conversion.compressedBytes).coerceAtLeast(0) * 100) /
                conversion.originalBytes.coerceAtLeast(1)
            emitMessage("${conversion.newAsset.path} (-$savedPct%) ✓")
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
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null
        val isAr = prev.settings.language.isRtl
        val name = if (isAr) template.titleAr else template.titleEn
        val prefix = prev.settings.defaultPackagePrefix.trim().ifBlank { "com.webforge" }
        val pkgSlug = HtmlToolkit.slugify(template.id).replace("-", "").ifBlank { "app" }
        val pkg = "$prefix.$pkgSlug"
        val defaultDir = prev.settings.defaultSiteDir.trim()
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = name,
                htmlContent = template.html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                isProjectDirty = false,
                canUndo = false,
                canRedo = false,
                aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false),
                pendingExportConfirmation = null,
                appConfig = AppExportConfig(
                    appName = name,
                    packageName = pkg,
                    siteSlug = HtmlToolkit.slugify(name),
                    siteDir = defaultDir,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(template.html, null)
        val switchEpoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == switchEpoch) {
                flushProjectToRoom("Template: $name")
            }
        }
    }

    fun createBlankNewProject() {
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null
        val isAr = prev.settings.language.isRtl
        val defaultDir = prev.settings.defaultSiteDir.trim()
        val effectiveRtlHtml = when (defaultDir) {
            "ltr" -> false
            "rtl" -> true
            else -> isAr
        }
        val html = HtmlToolkit.defaultStarterHtml(effectiveRtlHtml)
        val name = if (isAr) "مشروع جديد" else "New Project"
        val prefix = prev.settings.defaultPackagePrefix.trim().ifBlank { "com.webforge" }
        val pkg = "$prefix.mywebapp"
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = name,
                htmlContent = html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                isProjectDirty = false,
                canUndo = false,
                canRedo = false,
                aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false),
                pendingExportConfirmation = null,
                appConfig = AppExportConfig(
                    appName = name,
                    packageName = pkg,
                    siteDir = defaultDir,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(html, null)
    }

    fun clearCode() = updateCode("")

    fun importFileFromUri(uri: Uri) {
        viewModelScope.launch {
            flushPreviousStateBeforeSwitch(_uiState.value)
            _uiState.update { it.copy(isImporting = true) }
            runCatching {
                withContext(Dispatchers.IO) { ZipArchiveManager.importFromUri(context, uri) }
            }.onSuccess { imported ->
                projectEpoch++
                autoSaveJob?.cancel()
                clearAllUndoRedoStacks()
                websiteCustomizeUndoHtml = null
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
                        isFavorite = false,
                        canUndo = false,
                        canRedo = false,
                        aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false),
                        pendingExportConfirmation = null,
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
                flushProjectToRoom("Imported file")
                val importedPdf = imported.assets.firstOrNull {
                    it.path.endsWith(".pdf", ignoreCase = true) ||
                        it.mimeType.equals("application/pdf", ignoreCase = true)
                }
                if (importedPdf != null) {
                    openPdfAsset(importedPdf.path)
                } else {
                    emitMessage("${imported.suggestedName} (${imported.assets.size + 1} ${strings().assetsCountLabel})")
                }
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
            flushPreviousStateBeforeSwitch(_uiState.value)
            _uiState.update { it.copy(isImporting = true) }
            runCatching { WebImporter.importFromUrl(url) }
                .onSuccess { res ->
                    projectEpoch++
                    autoSaveJob?.cancel()
                    clearAllUndoRedoStacks()
                    websiteCustomizeUndoHtml = null
                    val meta = HtmlToolkit.extractSiteMetadata(res.entryHtml, res.suggestedName)
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            activeProjectId = 0L,
                            projectName = res.suggestedName,
                            htmlContent = res.entryHtml,
                            assets = emptyList(),
                            selectedAssetPath = null,
                            publishedUrl = null,
                            isFavorite = false,
                            canUndo = false,
                            canRedo = false,
                            aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false),
                            pendingExportConfirmation = null,
                            appConfig = it.appConfig.copy(
                                appName = res.suggestedName,
                                packageName = meta.existingPackageName ?: meta.suggestedPackageName,
                                splashTitle = res.suggestedName,
                                seoDescription = meta.description.ifBlank { it.appConfig.seoDescription },
                                themeColorHex = meta.themeColorHex.ifBlank { it.appConfig.themeColorHex },
                                siteSlug = meta.suggestedDomainSlug.ifBlank { it.appConfig.siteSlug },
                            ),
                            previewRevision = it.previewRevision + 1,
                        )
                    }
                    scheduleLintDetection(res.entryHtml)
                    flushProjectToRoom("Imported URL")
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
            flushPreviousStateBeforeSwitch(_uiState.value)
            _uiState.update { it.copy(isImporting = true) }
            runCatching { WebImporter.importFromGitHubRepo(owner, repo, branch, token) }
                .onSuccess { res ->
                    projectEpoch++
                    autoSaveJob?.cancel()
                    clearAllUndoRedoStacks()
                    websiteCustomizeUndoHtml = null
                    val meta = HtmlToolkit.extractSiteMetadata(res.entryHtml, res.suggestedName, res.assets)
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            activeProjectId = 0L,
                            projectName = res.suggestedName,
                            htmlContent = res.entryHtml,
                            assets = res.assets,
                            selectedAssetPath = null,
                            publishedUrl = null,
                            isFavorite = false,
                            canUndo = false,
                            canRedo = false,
                            aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false),
                            pendingExportConfirmation = null,
                            appConfig = it.appConfig.copy(
                                appName = res.suggestedName,
                                packageName = meta.existingPackageName ?: meta.suggestedPackageName,
                                splashTitle = res.suggestedName,
                                seoDescription = meta.description.ifBlank { it.appConfig.seoDescription },
                                themeColorHex = meta.themeColorHex.ifBlank { it.appConfig.themeColorHex },
                                siteSlug = meta.suggestedDomainSlug.ifBlank { it.appConfig.siteSlug },
                            ),
                            previewRevision = it.previewRevision + 1,
                        )
                    }
                    scheduleLintDetection(res.entryHtml)
                    flushProjectToRoom("Imported GitHub")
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

    fun fixAuditIssuesWithAi() {
        val st = _uiState.value
        if (st.isFixingAuditWithAi) return
        val currentHtml = st.effectiveEntryHtml
        val currentReport = st.auditReport ?: CodeLinterAndAudit.auditWebsite(currentHtml, st.assets)
        val failingSummary = currentReport.findings.filter { !it.passed }
            .joinToString("\n") { "- [${it.category}] ${it.titleEn}: ${it.detailEn}" }
        val appName = st.appConfig.appName.ifBlank { st.projectName }
        val preferAr = st.settings.language.isRtl

        viewModelScope.launch {
            _uiState.update { it.copy(isFixingAuditWithAi = true) }
            val fixedHtml = runCatching {
                val deterministic = withContext(Dispatchers.Default) {
                    CodeLinterAndAudit.applyAllDeterministicAuditFixes(
                        rawHtml = currentHtml,
                        appName = appName,
                        assets = st.assets,
                        themeColorHex = st.appConfig.themeColorHex,
                        seoDescription = st.appConfig.seoDescription,
                    )
                }
                if (!st.isEffectiveOffline && failingSummary.isNotBlank()) {
                    val aiResult = runCatching {
                        geminiAssistant.fixAuditIssuesWithAi(
                            currentCode = deterministic,
                            findingsSummary = failingSummary,
                            appName = appName,
                            preferArabic = preferAr,
                        )
                    }.getOrNull()
                    if (!aiResult.isNullOrBlank() && aiResult.contains("<html", ignoreCase = true)) {
                        aiResult
                    } else {
                        deterministic
                    }
                } else {
                    deterministic
                }
            }.getOrElse {
                CodeLinterAndAudit.applyAllDeterministicAuditFixes(
                    rawHtml = currentHtml,
                    appName = appName,
                    assets = st.assets,
                    themeColorHex = st.appConfig.themeColorHex,
                    seoDescription = st.appConfig.seoDescription,
                )
            }

            if (fixedHtml.isNotBlank()) {
                commitAiGeneratedHtml(fixedHtml, "Audit Fixed", preferNameUpdate = false)
            }
            val nextReport = CodeLinterAndAudit.auditWebsite(_uiState.value.htmlContent, _uiState.value.assets)
            _uiState.update { it.copy(isFixingAuditWithAi = false, auditReport = nextReport) }
            emitMessage(
                if (preferAr) "تم إصلاح مشاكل الفحص (${nextReport.overallScore}/100) ✓"
                else "Audit issues fixed (${nextReport.overallScore}/100) ✓",
            )
        }
    }

    fun replaceAcrossAllFiles(find: String, replace: String, ignoreCase: Boolean): Int {
        if (find.isEmpty()) return 0
        val st = _uiState.value
        val (nextEntry, nextAssets, totalCount) = CodeLinterAndAudit.replaceAcrossFiles(
            entryHtml = st.htmlContent,
            assets = st.assets,
            find = find,
            replace = replace,
            ignoreCase = ignoreCase,
        )
        if (totalCount == 0) {
            emitMessage(if (st.settings.language.isRtl) "لا توجد نتائج مطابقة" else "No matches found")
            return 0
        }
        if (nextEntry != st.htmlContent) {
            val undo = undoStacksByFile.getOrPut(fileUndoKey(null)) { ArrayDeque() }
            undo.addLast(st.htmlContent)
            redoStacksByFile[fileUndoKey(null)]?.clear()
        }
        st.assets.zip(nextAssets).forEach { (oldAsset, newAsset) ->
            if (oldAsset.textContent != null && newAsset.textContent != oldAsset.textContent) {
                val undo = undoStacksByFile.getOrPut(fileUndoKey(oldAsset.path)) { ArrayDeque() }
                undo.addLast(oldAsset.textContent)
                redoStacksByFile[fileUndoKey(oldAsset.path)]?.clear()
            }
        }
        val activeKey = fileUndoKey(st.selectedAssetPath)
        _uiState.update { cur ->
            cur.copy(
                htmlContent = nextEntry,
                assets = nextAssets,
                previewRevision = cur.previewRevision + 1,
                canUndo = !undoStacksByFile[activeKey].isNullOrEmpty(),
                canRedo = !redoStacksByFile[activeKey].isNullOrEmpty(),
            )
        }
        scheduleLintDetection(nextEntry)
        scheduleAutoSave()
        val isAr = st.settings.language.isRtl
        emitMessage(
            if (isAr) "تم استبدال $totalCount موضع عبر جميع الملفات ✓"
            else "Replaced $totalCount match(es) across project files ✓",
        )
        return totalCount
    }

    fun applyReadinessFix(fixType: ReadinessFixType) {
        val st = _uiState.value
        val isAr = st.settings.language.isRtl
        when (fixType) {
            ReadinessFixType.FIX_APP_NAME -> {
                val meta = HtmlToolkit.extractSiteMetadata(st.effectiveEntryHtml, st.projectName, st.assets)
                val clean = if (!isDefaultPlaceholderName(meta.detectedName)) {
                    meta.detectedName
                } else {
                    if (isAr) "تطبيق الويب" else "WebApp Studio"
                }
                updateProjectName(clean)
                emitMessage("$clean ✓")
            }
            ReadinessFixType.FIX_PACKAGE_NAME -> {
                val pkg = HtmlToolkit.generateAutoPackageName(
                    st.appConfig.appName.ifBlank { st.projectName },
                    "webforge",
                    false,
                )
                updateAppConfig { it.copy(packageName = pkg) }
                emitMessage("$pkg ✓")
            }
            ReadinessFixType.FIX_VERSION -> {
                updateAppConfig { cfg ->
                    cfg.copy(
                        versionName = cfg.versionName.ifBlank { "1.0.0" },
                        versionCode = cfg.versionCode.coerceAtLeast(1),
                    )
                }
            }
            ReadinessFixType.FIX_VIEWPORT_SEO -> injectSeoViewportAndIcon()
            ReadinessFixType.FIX_HTTPS -> {
                val upgraded = CodeLinterAndAudit.applyCodeFix(
                    st.htmlContent,
                    "UPGRADE_HTTPS",
                    st.appConfig.appName,
                )
                updateCode(upgraded)
                emitMessage(if (isAr) "تم ترقية الروابط إلى HTTPS ✓" else "Upgraded HTTP links to HTTPS ✓")
            }
            ReadinessFixType.OPEN_ICON_PICKER, ReadinessFixType.NONE -> Unit
        }
    }

    fun applyAllReadinessFixes() {
        val report = _uiState.value.readinessReport()
        report.items.forEach { item ->
            if (item.fixType != ReadinessFixType.NONE && item.fixType != ReadinessFixType.OPEN_ICON_PICKER) {
                applyReadinessFix(item.fixType)
            }
        }
    }

    // Custom Keystore Vault (Feature 2)
    fun refreshKeystoreInfo() {
        viewModelScope.launch(backgroundErrorHandler) {
            val info = withContext(Dispatchers.IO) { CustomKeystoreManager.getStatusInfo(context) }
            _uiState.update { it.copy(keystoreInfo = info) }
        }
    }

    fun importCustomKeystoreBytes(
        bytes: ByteArray,
        storePassword: String,
        alias: String,
        keyPassword: String,
    ) {
        viewModelScope.launch {
            val isAr = _uiState.value.settings.language.isRtl
            withContext(Dispatchers.IO) {
                CustomKeystoreManager.importAndSaveKeystore(
                    context = context,
                    keystoreBytes = bytes,
                    storePassword = storePassword,
                    requestedAlias = alias.trim().takeIf { it.isNotEmpty() },
                    keyPassword = keyPassword.ifEmpty { storePassword },
                    enableImmediately = true,
                )
            }.onSuccess { info ->
                _uiState.update { it.copy(keystoreInfo = info) }
                emitMessage(
                    if (isAr) "تم استيراد مفتاح التوقيع (${info.alias}) وحفظه بأمان ✓"
                    else "Custom keystore (${info.alias}) imported & encrypted ✓",
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Invalid keystore or password")
            }
        }
    }

    fun generateCustomJks(
        alias: String,
        commonName: String,
        organization: String,
        country: String,
        validityYears: Int,
        storePassword: String,
        keyPassword: String,
    ) {
        viewModelScope.launch {
            val isAr = _uiState.value.settings.language.isRtl
            withContext(Dispatchers.IO) {
                CustomKeystoreManager.generateAndSaveNewJks(
                    context = context,
                    alias = alias,
                    commonName = commonName,
                    organization = organization,
                    country = country,
                    validityYears = validityYears,
                    storePassword = storePassword,
                    keyPassword = keyPassword,
                )
            }.onSuccess { (info, jksBytes) ->
                _uiState.update { it.copy(keystoreInfo = info) }
                emitMessage(
                    if (isAr) "تم إنشاء وتفعيل شهادة JKS (${info.alias}) ✓"
                    else "Generated & activated JKS (${info.alias}) ✓",
                )
                dispatchExport(
                    fileName = "${HtmlToolkit.slugify(alias.ifBlank { "release" })}.jks",
                    mimeType = "application/octet-stream",
                    bytes = jksBytes,
                    saveViaSaf = true,
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Keystore generation failed")
            }
        }
    }

    fun toggleUseCustomSigning(enabled: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                CustomKeystoreManager.setUseCustomSigning(context, enabled)
            }.onSuccess { info ->
                _uiState.update { it.copy(keystoreInfo = info) }
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to update signing setting")
            }
        }
    }

    fun clearCustomKeystore() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { CustomKeystoreManager.clearCustomKeystore(context) }
            _uiState.update { it.copy(keystoreInfo = info) }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تمت إزالة المفتاح المخصص والعودة للمفتاح الافتراضي" else "Custom keystore removed")
        }
    }

    fun exportCustomJks(saveViaSaf: Boolean) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { CustomKeystoreManager.exportSavedKeystoreBytes(context) }
            if (bytes == null) {
                val isAr = _uiState.value.settings.language.isRtl
                emitMessage(if (isAr) "لا يوجد مفتاح JKS محفوظ للتنزيل" else "No custom keystore saved")
                return@launch
            }
            val alias = _uiState.value.keystoreInfo.alias.ifBlank { "release" }
            dispatchExport("$alias.jks", "application/octet-stream", bytes, saveViaSaf)
        }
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

    // Pre-Export Preview & Confirmation
    fun requestExportWebsiteZip(includePwa: Boolean, saveViaSaf: Boolean) {
        requestExportWithPreview(if (includePwa) ExportKind.PWA_ZIP else ExportKind.WEBSITE_ZIP, saveViaSaf)
    }

    fun requestExportSingleHtml(saveViaSaf: Boolean) {
        requestExportWithPreview(ExportKind.SINGLE_HTML, saveViaSaf)
    }

    fun requestBuildDirectApk(saveViaSaf: Boolean) {
        if (_uiState.value.isBuildingApk) return
        requestExportWithPreview(ExportKind.DIRECT_APK, saveViaSaf)
    }

    fun requestExportAndroidWebViewProject(saveViaSaf: Boolean) {
        requestExportWithPreview(ExportKind.ANDROID_CAPACITOR_ZIP, saveViaSaf)
    }

    fun requestExportIosIpa(saveViaSaf: Boolean) {
        requestExportWithPreview(ExportKind.IOS_IPA, saveViaSaf)
    }

    fun requestExportIosWebClip(saveViaSaf: Boolean) {
        requestExportWithPreview(ExportKind.IOS_WEBCLIP, saveViaSaf)
    }

    fun requestExportIosCapacitorZip(saveViaSaf: Boolean) {
        requestExportWithPreview(ExportKind.IOS_XCODE_ZIP, saveViaSaf)
    }

    fun requestExportElectronDesktopZip(saveViaSaf: Boolean) {
        requestExportWithPreview(ExportKind.ELECTRON_DESKTOP_ZIP, saveViaSaf)
    }

    fun requestExportWithPreview(kind: ExportKind, saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            buildPendingExportConfirmation(kind, saveViaSaf)
                .onSuccess { pending ->
                    _uiState.update { it.copy(pendingExportConfirmation = pending) }
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "لا يمكن تجهيز التصدير لمشروع فارغ")
                }
        }
    }

    fun dismissPendingExport() {
        _uiState.update { it.copy(pendingExportConfirmation = null) }
    }

    fun confirmPendingExport() {
        val pending = _uiState.value.pendingExportConfirmation ?: return
        _uiState.update { it.copy(pendingExportConfirmation = null) }
        when (pending.kind) {
            ExportKind.WEBSITE_ZIP -> exportWebsiteZip(includePwa = false, saveViaSaf = pending.saveViaSaf)
            ExportKind.PWA_ZIP -> exportWebsiteZip(includePwa = true, saveViaSaf = pending.saveViaSaf)
            ExportKind.SINGLE_HTML -> exportSingleSelfContainedHtml(saveViaSaf = pending.saveViaSaf)
            ExportKind.DIRECT_APK -> buildDirectApk(saveViaSaf = pending.saveViaSaf)
            ExportKind.ANDROID_CAPACITOR_ZIP -> exportAndroidWebViewProject(saveViaSaf = pending.saveViaSaf)
            ExportKind.IOS_IPA -> exportIosIpa(saveViaSaf = pending.saveViaSaf)
            ExportKind.IOS_WEBCLIP -> exportIosWebClip(saveViaSaf = pending.saveViaSaf)
            ExportKind.IOS_XCODE_ZIP -> exportIosCapacitorZip(saveViaSaf = pending.saveViaSaf)
            ExportKind.ELECTRON_DESKTOP_ZIP -> exportElectronDesktopZip(saveViaSaf = pending.saveViaSaf)
        }
    }

    private suspend fun buildPendingExportConfirmation(
        kind: ExportKind,
        saveViaSaf: Boolean,
    ): Result<PendingExportConfirmation> = withContext(Dispatchers.Default) {
        runCatching {
            val st = _uiState.value
            val isAr = st.settings.language.isRtl
            val displayProjectName = st.appConfig.appName.ifBlank { st.projectName }.trim().ifBlank { st.projectName }
            val formatLabel = when (kind) {
                ExportKind.WEBSITE_ZIP -> if (isAr) "ملف موقع (.zip)" else "Website (.zip)"
                ExportKind.PWA_ZIP -> if (isAr) "حزمة PWA (.zip)" else "PWA Bundle (.zip)"
                ExportKind.SINGLE_HTML -> if (isAr) "ملف HTML واحد" else "Single HTML"
                ExportKind.DIRECT_APK -> if (isAr) "تطبيق أندرويد APK" else "Android APK"
                ExportKind.ANDROID_CAPACITOR_ZIP -> if (isAr) "مشروع أندرويد Capacitor (.zip)" else "Android Capacitor (.zip)"
                ExportKind.IOS_IPA -> if (isAr) "حزمة iOS (.ipa)" else "iOS (.ipa)"
                ExportKind.IOS_WEBCLIP -> if (isAr) "ملف تثبيت iOS (.mobileconfig)" else "iOS WebClip (.mobileconfig)"
                ExportKind.IOS_XCODE_ZIP -> if (isAr) "مشروع Xcode iOS (.zip)" else "iOS Xcode (.zip)"
                ExportKind.ELECTRON_DESKTOP_ZIP -> if (isAr) "تطبيق سطح مكتب Electron (.zip)" else "Electron Desktop (.zip)"
            }
            val supportsUrlMode = kind == ExportKind.DIRECT_APK ||
                kind == ExportKind.IOS_IPA ||
                kind == ExportKind.IOS_WEBCLIP ||
                kind == ExportKind.IOS_XCODE_ZIP
            val isUrlMode = supportsUrlMode &&
                st.appConfig.sourceMode == AppSourceMode.URL &&
                st.appConfig.sourceUrl.isNotBlank()

            if (isUrlMode) {
                val cleanUrl = st.appConfig.sourceUrl.trim().let {
                    if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                }
                PendingExportConfirmation(
                    kind = kind,
                    saveViaSaf = saveViaSaf,
                    projectName = displayProjectName,
                    formatLabel = formatLabel,
                    entryHtmlSizeBytes = 0,
                    entryHtmlPreview80 = cleanUrl.take(80),
                    entryHtmlSha256 = ExportIntegrityVerifier.sha256Hex(cleanUrl),
                    isUrlMode = true,
                    sourceUrl = cleanUrl,
                )
            } else {
                val entryHtml = st.effectiveEntryHtml
                require(entryHtml.isNotBlank()) { "لا يمكن التصدير لمشروع فارغ بدون محتوى HTML." }
                val preparedHtml = when (kind) {
                    ExportKind.WEBSITE_ZIP -> ZipArchiveManager.prepareWebsiteEntryHtml(st.projectName, entryHtml, st.appConfig, includePwa = false)
                    ExportKind.PWA_ZIP -> ZipArchiveManager.prepareWebsiteEntryHtml(st.projectName, entryHtml, st.appConfig, includePwa = true)
                    ExportKind.SINGLE_HTML -> CodeLinterAndAudit.bundleSingleSelfContainedHtml(entryHtml, st.assets)
                    ExportKind.DIRECT_APK -> OnDeviceApkBuilder.prepareApkEntryHtml(st.projectName, entryHtml, st.appConfig)
                    ExportKind.ANDROID_CAPACITOR_ZIP -> ZipArchiveManager.prepareAndroidCapacitorEntryHtml(st.projectName, entryHtml, st.appConfig)
                    ExportKind.IOS_IPA -> OnDeviceApkBuilder.prepareIosEntryHtml(st.projectName, entryHtml, st.appConfig)
                    ExportKind.IOS_WEBCLIP -> CodeLinterAndAudit.bundleSingleSelfContainedHtml(entryHtml, st.assets)
                    ExportKind.IOS_XCODE_ZIP -> AssetAndStoreGenerator.prepareIosCapacitorEntryHtml(st.projectName, entryHtml, st.appConfig)
                    ExportKind.ELECTRON_DESKTOP_ZIP -> entryHtml
                }
                val preparedBytes = preparedHtml.toByteArray(Charsets.UTF_8)
                PendingExportConfirmation(
                    kind = kind,
                    saveViaSaf = saveViaSaf,
                    projectName = displayProjectName,
                    formatLabel = formatLabel,
                    entryHtmlSizeBytes = preparedBytes.size,
                    entryHtmlPreview80 = preparedHtml.replace(Regex("\\s+"), " ").trim().take(80),
                    entryHtmlSha256 = ExportIntegrityVerifier.sha256Hex(preparedBytes),
                )
            }
        }
    }

    // Exports
    fun exportWebsiteZip(includePwa: Boolean, saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                val expectedHtml = ZipArchiveManager.prepareWebsiteEntryHtml(
                    st.projectName, entryHtml, st.appConfig, includePwa,
                )
                val bytes = withContext(Dispatchers.IO) {
                    ZipArchiveManager.buildWebsiteZip(context, st.projectName, entryHtml, st.assets, st.appConfig, includePwa)
                }
                withContext(Dispatchers.Default) {
                    ExportIntegrityVerifier.verifyArchiveEntrySha256(
                        bytes,
                        "index.html",
                        expectedHtml,
                        if (includePwa) "PWA ZIP" else "Website ZIP",
                    ).getOrThrow()
                }
                bytes
            }.onSuccess { bytes ->
                val fileName = "${HtmlToolkit.slugify(st.projectName)}${if (includePwa) "-pwa" else "-website"}.zip"
                val fmt = if (includePwa) "PWA ZIP" else "Website ZIP"
                recordProjectBuildOutcome(fmt, st.appConfig.versionName, st.appConfig.versionCode, bytes.size, true)
                dispatchExport(fileName, "application/zip", bytes, saveViaSaf)
            }.onFailure { err ->
                val fmt = if (includePwa) "PWA ZIP" else "Website ZIP"
                recordProjectBuildOutcome(fmt, st.appConfig.versionName, st.appConfig.versionCode, 0, false, err.localizedMessage)
                emitMessage(err.localizedMessage ?: "Website export failed")
            }
        }
    }

    fun exportSingleSelfContainedHtml(saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                require(entryHtml.isNotBlank()) { "لا يمكن تصدير ملف HTML لمشروع فارغ." }
                val bundled = withContext(Dispatchers.Default) {
                    CodeLinterAndAudit.bundleSingleSelfContainedHtml(entryHtml, st.assets)
                }
                val outBytes = bundled.toByteArray(Charsets.UTF_8)
                val expectedHash = ExportIntegrityVerifier.sha256Hex(bundled)
                val actualHash = ExportIntegrityVerifier.sha256Hex(outBytes)
                require(expectedHash == actualHash && outBytes.isNotEmpty()) {
                    "فشل التحقق من SHA-256 لملف HTML المُصدَّر."
                }
                outBytes
            }.onSuccess { bytes ->
                val fileName = "${HtmlToolkit.slugify(st.projectName)}-standalone.html"
                recordProjectBuildOutcome("Single HTML", st.appConfig.versionName, st.appConfig.versionCode, bytes.size, true)
                dispatchExport(fileName, "text/html", bytes, saveViaSaf)
            }.onFailure { err ->
                recordProjectBuildOutcome("Single HTML", st.appConfig.versionName, st.appConfig.versionCode, 0, false, err.localizedMessage)
                emitMessage(err.localizedMessage ?: "HTML export failed")
            }
        }
    }

    fun buildDirectApk(saveViaSaf: Boolean) {
        if (_uiState.value.isBuildingApk) return
        viewModelScope.launch {
            val isAr = _uiState.value.settings.language.isRtl
            _uiState.update {
                it.copy(
                    isBuildingApk = true,
                    lastBuildError = null,
                    buildStatusMessage = if (isAr) "جاري تجهيز الموارد وبناء APK..." else "Packaging assets & building APK...",
                )
            }
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                _uiState.update {
                    it.copy(buildStatusMessage = if (isAr) "تجميع وتوقيع ملف APK..." else "Compiling & signing APK...")
                }
                val apkBytes = withContext(Dispatchers.IO) {
                    OnDeviceApkBuilder.buildSignedApk(
                        context = context,
                        projectName = st.projectName,
                        html = entryHtml,
                        assets = st.assets,
                        config = st.appConfig,
                    )
                }
                _uiState.update {
                    it.copy(buildStatusMessage = if (isAr) "التحقق من سلامة الملف..." else "Verifying archive integrity...")
                }
                withContext(Dispatchers.Default) {
                    if (st.appConfig.sourceMode == AppSourceMode.HTML) {
                        val expectedHtml = OnDeviceApkBuilder.prepareApkEntryHtml(st.projectName, entryHtml, st.appConfig)
                        ExportIntegrityVerifier.verifyArchiveEntrySha256(
                            apkBytes,
                            "assets/www/index.html",
                            expectedHtml,
                            "APK",
                        ).getOrThrow()
                    } else {
                        val cleanUrl = st.appConfig.sourceUrl.trim().let {
                            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                        }
                        ExportIntegrityVerifier.verifyApkUrlConfig(apkBytes, cleanUrl).getOrThrow()
                    }
                }
                apkBytes
            }.onSuccess { apkBytes ->
                _uiState.update {
                    it.copy(
                        isBuildingApk = false,
                        buildStatusMessage = null,
                        lastBuildError = null,
                    )
                }
                recordProjectBuildOutcome("APK", st.appConfig.versionName, st.appConfig.versionCode, apkBytes.size, true)
                val safeFile = HtmlToolkit.safeFileName(st.appConfig.appName.ifBlank { st.projectName })
                dispatchExport("$safeFile.apk", "application/vnd.android.package-archive", apkBytes, saveViaSaf)
                emitMessage(strings().apkBuiltSuccessMsg)
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
                _uiState.update {
                    it.copy(
                        isBuildingApk = false,
                        buildStatusMessage = null,
                        lastBuildError = msg,
                    )
                }
                recordProjectBuildOutcome("APK", st.appConfig.versionName, st.appConfig.versionCode, 0, false, msg)
                emitMessage(msg)
            }
        }
    }

    fun exportIosWebClip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                if (st.appConfig.sourceMode != AppSourceMode.URL || st.appConfig.sourceUrl.isBlank()) {
                    require(entryHtml.isNotBlank()) { "لا يمكن تصدير iOS WebClip لمشروع فارغ." }
                }
                withContext(Dispatchers.IO) {
                    OnDeviceApkBuilder.buildIosWebClipMobileConfig(
                        context = context,
                        projectName = st.projectName,
                        html = entryHtml,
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
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                val expectedHtml = ZipArchiveManager.prepareAndroidCapacitorEntryHtml(
                    st.projectName, entryHtml, st.appConfig,
                )
                val bytes = withContext(Dispatchers.IO) {
                    ZipArchiveManager.buildAndroidWebViewProjectZip(context, st.projectName, entryHtml, st.assets, st.appConfig)
                }
                withContext(Dispatchers.Default) {
                    ExportIntegrityVerifier.verifyArchiveEntrySha256(
                        bytes,
                        "app/src/main/assets/www/index.html",
                        expectedHtml,
                        "Android Capacitor ZIP",
                    ).getOrThrow()
                }
                bytes
            }.onSuccess { bytes ->
                val fileName = "${HtmlToolkit.slugify(st.appConfig.appName)}-android-capacitor.zip"
                recordProjectBuildOutcome("Android ZIP", st.appConfig.versionName, st.appConfig.versionCode, bytes.size, true)
                dispatchExport(fileName, "application/zip", bytes, saveViaSaf)
            }.onFailure { err ->
                recordProjectBuildOutcome("Android ZIP", st.appConfig.versionName, st.appConfig.versionCode, 0, false, err.localizedMessage)
                emitMessage(err.localizedMessage ?: "Android project export failed")
            }
        }
    }

    fun exportIosIpa(saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                val safeName = st.appConfig.appName.ifBlank { st.projectName }.trim().ifBlank { "WebForge App" }
                val appSlug = HtmlToolkit.slugify(safeName).replace("-", "").ifBlank { "WebForgeApp" }
                val expectedHtml = OnDeviceApkBuilder.prepareIosEntryHtml(st.projectName, entryHtml, st.appConfig)
                val bytes = withContext(Dispatchers.IO) {
                    OnDeviceApkBuilder.buildIosIpaArchive(
                        context = context,
                        projectName = st.projectName,
                        html = entryHtml,
                        assets = st.assets,
                        config = st.appConfig,
                    )
                }
                withContext(Dispatchers.Default) {
                    ExportIntegrityVerifier.verifyArchiveEntrySha256(
                        bytes,
                        "Payload/$appSlug.app/www/index.html",
                        expectedHtml,
                        "iOS IPA",
                    ).getOrThrow()
                }
                bytes
            }.onSuccess { bytes ->
                val safeFile = HtmlToolkit.safeFileName(st.appConfig.appName.ifBlank { st.projectName })
                recordProjectBuildOutcome("iOS IPA", st.appConfig.versionName, st.appConfig.versionCode, bytes.size, true)
                dispatchExport("$safeFile.ipa", "application/octet-stream", bytes, saveViaSaf)
                emitMessage(strings().exportedSuccess)
            }.onFailure { err ->
                recordProjectBuildOutcome("iOS IPA", st.appConfig.versionName, st.appConfig.versionCode, 0, false, err.localizedMessage)
                emitMessage(err.localizedMessage ?: "IPA build failed")
            }
        }
    }

    fun exportIosCapacitorZip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                val safeName = st.appConfig.appName.ifBlank { st.projectName }.trim().ifBlank { "WebForgeApp" }
                val expectedHtml = AssetAndStoreGenerator.prepareIosCapacitorEntryHtml(safeName, entryHtml, st.appConfig)
                val bytes = withContext(Dispatchers.IO) {
                    AssetAndStoreGenerator.buildIosCapacitorZip(context, st.projectName, entryHtml, st.assets, st.appConfig)
                }
                withContext(Dispatchers.Default) {
                    ExportIntegrityVerifier.verifyArchiveEntrySha256(
                        bytes,
                        "www/index.html",
                        expectedHtml,
                        "iOS Xcode ZIP",
                    ).getOrThrow()
                }
                bytes
            }.onSuccess { bytes ->
                dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-ios-xcode-ipa-workflow.zip", "application/zip", bytes, saveViaSaf)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "iOS Xcode export failed")
            }
        }
    }

    fun exportElectronDesktopZip(saveViaSaf: Boolean) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val st = _uiState.value
            val entryHtml = st.effectiveEntryHtml
            runCatching {
                require(entryHtml.isNotBlank()) { "لا يمكن تصدير تطبيق سطح مكتب لمشروع فارغ." }
                val bytes = withContext(Dispatchers.IO) {
                    AssetAndStoreGenerator.buildElectronDesktopZip(context, st.projectName, entryHtml, st.assets, st.appConfig)
                }
                withContext(Dispatchers.Default) {
                    ExportIntegrityVerifier.verifyArchiveEntrySha256(
                        bytes,
                        "www/index.html",
                        entryHtml,
                        "Electron Desktop ZIP",
                    ).getOrThrow()
                }
                bytes
            }.onSuccess { bytes ->
                dispatchExport("${HtmlToolkit.slugify(st.appConfig.appName)}-electron-desktop.zip", "application/zip", bytes, saveViaSaf)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Electron export failed")
            }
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
            flushProjectToRoom(null, renderThumbnail = false)
            val freshState = _uiState.value
            _uiState.update { it.copy(deployState = DeployState.InProgress("Preparing bundle...")) }
            runCatching {
                val entryHtml = freshState.effectiveEntryHtml
                require(entryHtml.isNotBlank()) { "لا يمكن نشر مشروع فارغ بدون محتوى HTML." }
                val expectedEntry = ZipArchiveManager.prepareWebsiteEntryHtml(
                    freshState.projectName, entryHtml, freshState.appConfig, includePwa = true,
                )
                val fileMap = withContext(Dispatchers.IO) {
                    ZipArchiveManager.buildWebsiteFileMap(
                        context, freshState.projectName, entryHtml, freshState.assets, freshState.appConfig, includePwa = true,
                    )
                }
                val mapEntryBytes = fileMap["index.html"] ?: error("index.html missing from deploy bundle")
                require(ExportIntegrityVerifier.sha256Hex(mapEntryBytes) == ExportIntegrityVerifier.sha256Hex(expectedEntry)) {
                    "فشل التحقق من تطابق SHA-256 لملف النشر."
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
                    commitAiGeneratedHtml(clean, "AI Generated")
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
                if (!proposed.isNullOrBlank()) {
                    commitAiGeneratedHtml(proposed, "AI ${action.name}", preferNameUpdate = false)
                }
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
        viewModelScope.launch {
            flushProjectToRoom("Before AI Patches", renderThumbnail = false)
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
            if (convId > 0L) aiChatRepo.markApplied(convId, firstCode)
            _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
            flushProjectToRoom("AI Patches")
            emitMessage(
                if (_uiState.value.settings.language.isRtl) "تم تطبيق تعديل $appliedCount ملف بنجاح ✓"
                else "Applied $appliedCount file patch(es) ✓",
            )
        }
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
                val okText = if (preferAr) "تم تخصيص الموقع والهوية بالكامل وتطبيقه بنجاح ✓"
                else "Website & branding customized and applied ✓"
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
                commitAiGeneratedHtml(updatedHtml, "AI Customized", preferNameUpdate = false)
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
                commitAiGeneratedHtml(html, "AI Page")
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
                commitAiGeneratedHtml(html, "AI Screenshot")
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

    private suspend fun commitAiGeneratedHtml(
        newHtml: String,
        snapshotLabel: String,
        preferNameUpdate: Boolean = true,
    ) {
        if (newHtml.isBlank()) return
        val st = _uiState.value
        val prevHtml = st.htmlContent
        if (prevHtml != newHtml) {
            websiteCustomizeUndoHtml = prevHtml
            val entryKey = fileUndoKey(null)
            val entryUndo = undoStacksByFile.getOrPut(entryKey) { ArrayDeque() }
            entryUndo.addLast(prevHtml)
            redoStacksByFile[entryKey]?.clear()
        }
        val shouldAutoIdentify = preferNameUpdate && isDefaultPlaceholderName(st.projectName)
        val detected = if (shouldAutoIdentify) {
            HtmlToolkit.extractSiteMetadata(newHtml, st.projectName, st.assets)
        } else null
        val applyDetectedName = detected != null && !isDefaultPlaceholderName(detected.detectedName)
        val entryHasUndo = !undoStacksByFile[fileUndoKey(null)].isNullOrEmpty()
        _uiState.update { cur ->
            val nextName = if (applyDetectedName) detected!!.detectedName else cur.projectName
            val nextConfig = if (applyDetectedName) {
                cur.appConfig.copy(
                    appName = detected!!.detectedName,
                    packageName = detected.existingPackageName ?: detected.suggestedPackageName,
                    splashTitle = cur.appConfig.splashTitle.ifBlank { detected.detectedName },
                    seoDescription = detected.description.ifBlank { cur.appConfig.seoDescription },
                    themeColorHex = detected.themeColorHex.ifBlank { cur.appConfig.themeColorHex },
                    siteSlug = detected.suggestedDomainSlug.ifBlank { cur.appConfig.siteSlug },
                    siteLang = detected.lang.ifBlank { cur.appConfig.siteLang },
                    siteDir = detected.dir.ifBlank { cur.appConfig.siteDir },
                    faviconUrl = detected.iconHref.ifBlank { cur.appConfig.faviconUrl },
                )
            } else cur.appConfig
            cur.copy(
                projectName = nextName,
                appConfig = nextConfig,
                selectedAssetPath = null,
                htmlContent = newHtml,
                previewRevision = cur.previewRevision + 1,
                canUndo = entryHasUndo,
                canRedo = false,
                aiExt = cur.aiExt.copy(canUndoWebsiteCustomize = true),
            )
        }
        scheduleLintDetection(newHtml)
        flushProjectToRoom(snapshotLabel)
    }

    fun applyAiProposedCode(proposedCode: String) {
        viewModelScope.launch {
            commitAiGeneratedHtml(proposedCode, "AI Applied")
            val convId = _activeConversationId.value
            if (convId > 0L) aiChatRepo.markApplied(convId, proposedCode)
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
    }

    fun discardAiTask() {
        _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
    }

    // Projects & Backup
    fun saveCurrentProject(withSnapshot: Boolean = false) {
        viewModelScope.launch {
            flushProjectToRoom(if (withSnapshot) "Snapshot" else null)
            emitMessage(strings().savedSuccess)
        }
    }

    private fun flushPreviousStateBeforeSwitch(prev: WebForgeUiState) {
        val hasContentToPreserve = prev.activeProjectId > 0L ||
            (prev.htmlContent.isNotBlank() &&
                prev.htmlContent != HtmlToolkit.defaultStarterHtml(true) &&
                prev.htmlContent != HtmlToolkit.defaultStarterHtml(false))
        if (!hasContentToPreserve) return
        viewModelScope.launch(backgroundErrorHandler) {
            saveMutex.withLock {
                withContext(Dispatchers.IO) {
                    projectRepo.saveProject(
                        id = prev.activeProjectId,
                        name = prev.projectName,
                        htmlContent = prev.htmlContent,
                        assets = prev.assets,
                        config = prev.appConfig,
                        publishedUrl = prev.publishedUrl,
                        lastProvider = prev.lastProvider,
                        isFavorite = prev.isFavorite,
                    )
                }
            }
        }
    }

    private fun scheduleAutoSave() {
        if (!_uiState.value.settings.autoSave) return
        autoSaveJob?.cancel()
        val scheduledEpoch = projectEpoch
        autoSaveJob = viewModelScope.launch {
            delay(1200)
            if (projectEpoch == scheduledEpoch) {
                flushProjectToRoom(null)
            }
        }
    }

    private fun scheduleThumbnailRender(projectId: Long, html: String) {
        if (projectId <= 0L || html.isBlank()) return
        thumbnailJob?.cancel()
        thumbnailJob = viewModelScope.launch(backgroundErrorHandler) {
            ProjectThumbnailGenerator.renderAndSaveThumbnail(context, projectId, html)
        }
    }

    private suspend fun saveCurrentProjectInternal(snapshotLabel: String?) {
        flushProjectToRoom(snapshotLabel)
    }

    private suspend fun flushProjectToRoom(
        snapshotLabel: String? = null,
        renderThumbnail: Boolean = true,
    ): Long {
        autoSaveJob?.cancel()
        return saveMutex.withLock {
            val epochBefore = projectEpoch
            val st = _uiState.value
            val savedId = withContext(Dispatchers.IO) {
                projectRepo.saveProject(
                    id = st.activeProjectId,
                    name = st.projectName,
                    htmlContent = st.htmlContent,
                    assets = st.assets,
                    config = st.appConfig,
                    publishedUrl = st.publishedUrl,
                    lastProvider = st.lastProvider,
                    isFavorite = st.isFavorite,
                )
            }
            if (projectEpoch == epochBefore && savedId > 0L) {
                _uiState.update { cur ->
                    if (projectEpoch == epochBefore) {
                        cur.copy(
                            activeProjectId = if (savedId != cur.activeProjectId) savedId else cur.activeProjectId,
                            isProjectDirty = false,
                        )
                    } else {
                        cur
                    }
                }
                if (savedId != st.activeProjectId) {
                    settingsRepo.setLastProjectId(savedId)
                }
                if (snapshotLabel != null) {
                    withContext(Dispatchers.IO) {
                        projectRepo.saveSnapshot(savedId, snapshotLabel, st.htmlContent, st.assets)
                    }
                }
                val entryHtml = st.effectiveEntryHtml
                val entryHash = entryHtml.hashCode()
                val shouldRenderThumb = entryHtml.isNotBlank() && (
                    renderThumbnail ||
                        lastThumbnailHashByProjectId[savedId] != entryHash ||
                        ProjectThumbnailGenerator.existingThumbnailPath(context, savedId) == null
                    )
                if (shouldRenderThumb) {
                    lastThumbnailHashByProjectId[savedId] = entryHash
                    scheduleThumbnailRender(savedId, entryHtml)
                }
            }
            savedId
        }
    }

    fun reopenProject(projectId: Long) {
        viewModelScope.launch {
            if (_uiState.value.activeProjectId > 0L && _uiState.value.activeProjectId != projectId) {
                flushProjectToRoom(null, renderThumbnail = false)
            }
            projectEpoch++
            val reopenEpoch = projectEpoch
            autoSaveJob?.cancel()
            val loaded = withContext(Dispatchers.IO) { projectRepo.loadProject(projectId) } ?: return@launch
            if (projectEpoch != reopenEpoch) return@launch
            clearAllUndoRedoStacks()
            websiteCustomizeUndoHtml = null
            _uiState.update {
                if (projectEpoch != reopenEpoch) return@update it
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
                    isProjectDirty = false,
                    canUndo = false,
                    canRedo = false,
                    unusedAssetPaths = emptySet(),
                    aiExt = it.aiExt.copy(canUndoWebsiteCustomize = false),
                    pendingExportConfirmation = null,
                    previewRevision = it.previewRevision + 1,
                )
            }
            scheduleLintDetection(loaded.htmlContent, null)
            settingsRepo.setLastProjectId(loaded.id)
            if (ProjectThumbnailGenerator.existingThumbnailPath(context, loaded.id) == null) {
                scheduleThumbnailRender(loaded.id, loaded.htmlContent)
            }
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

    suspend fun loadSnapshotDiff(snapshotId: Long): Pair<String, List<DiffLine>>? = withContext(Dispatchers.IO) {
        val snap = projectRepo.getSnapshotEntity(snapshotId) ?: return@withContext null
        val diff = CodeLinterAndAudit.computeLineDiff(
            oldText = snap.htmlContent,
            newText = _uiState.value.effectiveEntryHtml,
        )
        snap.label to diff
    }

    fun restoreSnapshot(snapshotId: Long) {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { projectRepo.restoreSnapshot(snapshotId) } ?: return@launch
            clearAllUndoRedoStacks()
            websiteCustomizeUndoHtml = null
            _uiState.update {
                it.copy(
                    htmlContent = restored.first,
                    assets = restored.second,
                    selectedAssetPath = null,
                    canUndo = false,
                    canRedo = false,
                    previewRevision = it.previewRevision + 1,
                )
            }
            scheduleLintDetection(restored.first)
            flushProjectToRoom(null)
        }
    }

    fun duplicateProject(projectId: Long) {
        viewModelScope.launch {
            val dupId = withContext(Dispatchers.IO) { projectRepo.duplicateProject(projectId) }
            if (dupId != null) {
                val loaded = withContext(Dispatchers.IO) { projectRepo.loadProject(dupId) }
                if (loaded != null && loaded.htmlContent.isNotBlank()) {
                    scheduleThumbnailRender(loaded.id, loaded.htmlContent)
                }
            }
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            val deletingActive = _uiState.value.activeProjectId == projectId
            if (deletingActive) {
                projectEpoch++
                autoSaveJob?.cancel()
            }
            projectRepo.deleteProject(projectId)
            if (deletingActive) {
                _uiState.update { it.copy(activeProjectId = 0L, pendingExportConfirmation = null, isProjectDirty = false) }
                settingsRepo.setLastProjectId(0L)
            }
        }
    }

    fun renameProject(projectId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            projectRepo.renameProject(projectId, clean)
            if (_uiState.value.activeProjectId == projectId) {
                _uiState.update { st ->
                    st.copy(
                        projectName = clean,
                        appConfig = st.appConfig.copy(appName = clean),
                    )
                }
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم تغيير اسم المشروع إلى $clean ✓" else "Project renamed to $clean ✓")
        }
    }

    fun softDeleteProject(projectId: Long) {
        viewModelScope.launch {
            val deletingActive = _uiState.value.activeProjectId == projectId
            if (deletingActive) {
                projectEpoch++
                autoSaveJob?.cancel()
            }
            projectRepo.softDeleteProject(projectId)
            if (deletingActive) {
                _uiState.update { it.copy(activeProjectId = 0L, pendingExportConfirmation = null, isProjectDirty = false) }
                settingsRepo.setLastProjectId(0L)
            }
            val s = stringsFor(context, _uiState.value.settings.language)
            _events.emit(
                UiEvent.ShowUndoDelete(
                    projectId = projectId,
                    text = s.projectMovedToTrash,
                    actionLabel = s.undoAction,
                ),
            )
        }
    }

    fun softDeleteProjects(projectIds: Set<Long>) {
        if (projectIds.isEmpty()) return
        viewModelScope.launch {
            val deletingActive = _uiState.value.activeProjectId in projectIds
            if (deletingActive) {
                projectEpoch++
                autoSaveJob?.cancel()
            }
            projectRepo.softDeleteProjects(projectIds)
            if (deletingActive) {
                _uiState.update { it.copy(activeProjectId = 0L, pendingExportConfirmation = null, isProjectDirty = false) }
                settingsRepo.setLastProjectId(0L)
            }
            val s = stringsFor(context, _uiState.value.settings.language)
            _events.emit(
                UiEvent.ShowUndoDelete(
                    projectIds = projectIds,
                    text = "${projectIds.size} ${s.projectMovedToTrash}",
                    actionLabel = s.undoAction,
                ),
            )
        }
    }

    fun restoreTrashedProject(projectId: Long) {
        viewModelScope.launch {
            projectRepo.restoreProject(projectId)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تمت استعادة المشروع بنجاح ✓" else "Project restored ✓")
        }
    }

    fun restoreTrashedProjects(projectIds: Set<Long>) {
        if (projectIds.isEmpty()) return
        viewModelScope.launch {
            projectRepo.restoreProjects(projectIds)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تمت استعادة المشاريع المحددة ✓" else "Selected projects restored ✓")
        }
    }

    fun permanentlyDeleteProject(projectId: Long) {
        deleteProject(projectId)
        val isAr = _uiState.value.settings.language.isRtl
        emitMessage(if (isAr) "تم حذف المشروع نهائياً" else "Project permanently deleted")
    }

    fun emptyTrash() {
        viewModelScope.launch {
            projectRepo.emptyTrash()
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم تفريغ سلة المحذوفات ✓" else "Trash emptied ✓")
        }
    }

    // Monetization Studio & AdMob / Web Ads
    fun setMonetizationConfig(config: GlobalMonetizationConfig) {
        viewModelScope.launch {
            settingsRepo.setMonetizationConfig(config)
            AdsManager.initializeIfNeeded(context, config)
        }
    }

    fun syncProjectAdsFromGlobal() {
        val g = _uiState.value.settings.monetization
        updateAppConfig { cur ->
            cur.copy(
                ads = cur.ads.copy(
                    adsEnabled = g.adsEnabled,
                    admobEnabled = g.admobEnabled,
                    admobAppId = g.admobAppId,
                    admobBannerId = g.admobBannerId,
                    admobInterstitialId = g.admobInterstitialId,
                    admobRewardedId = g.admobRewardedId,
                    admobNativeId = g.admobNativeId,
                    admobAppOpenId = g.admobAppOpenId,
                    bannerEnabled = g.bannerEnabled,
                    interstitialEnabled = g.interstitialEnabled,
                    rewardedEnabled = g.rewardedEnabled,
                    nativeEnabled = g.nativeEnabled,
                    appOpenEnabled = g.appOpenEnabled,
                    useTestAds = g.useTestAds,
                    interstitialCooldownSec = g.interstitialCooldownSec,
                    webAdsEnabled = g.webAdsEnabled,
                    webAdProvider = g.webAdProvider.key,
                    customHtmlAdScript = g.webAdCode,
                    adPlacementBottomBanner = g.bannerEnabled,
                ),
            )
        }
        val isAr = _uiState.value.settings.language.isRtl
        emitMessage(if (isAr) "تمت مزامنة إعدادات الإعلانات للمشروع ✓" else "Synced global ad settings to project ✓")
    }

    fun saveProjectAdsToGlobal() {
        val st = _uiState.value
        val a = st.appConfig.ads
        val g = GlobalMonetizationConfig(
            adsEnabled = a.adsEnabled,
            admobEnabled = a.admobEnabled,
            admobAppId = a.admobAppId,
            admobBannerId = a.admobBannerId,
            admobInterstitialId = a.admobInterstitialId,
            admobRewardedId = a.admobRewardedId,
            admobNativeId = a.admobNativeId,
            admobAppOpenId = a.admobAppOpenId,
            bannerEnabled = a.bannerEnabled,
            interstitialEnabled = a.interstitialEnabled,
            rewardedEnabled = a.rewardedEnabled,
            nativeEnabled = a.nativeEnabled,
            appOpenEnabled = a.appOpenEnabled,
            useTestAds = a.useTestAds,
            interstitialCooldownSec = a.interstitialCooldownSec,
            interstitialActionThreshold = st.settings.monetization.interstitialActionThreshold,
            webAdsEnabled = a.webAdsEnabled,
            webAdProvider = WebAdProvider.fromKey(a.webAdProvider),
            webAdCode = a.customHtmlAdScript,
        )
        setMonetizationConfig(g)
        val isAr = st.settings.language.isRtl
        emitMessage(if (isAr) "تم حفظ إعدادات الإعلانات كإعدادات عامة ✓" else "Saved project ad settings as global defaults ✓")
    }

    fun injectWebAdIntoProjectHtml(provider: WebAdProvider, code: String) {
        val st = _uiState.value
        val baseHtml = st.effectiveEntryHtml
        val updated = WebAdHtmlInjector.injectIntoHtml(baseHtml, provider, code)
        if (updated == baseHtml && code.isBlank()) {
            emitMessage(if (st.settings.language.isRtl) "أدخل كود الإعلان أولاً" else "Enter ad HTML/JS code first")
            return
        }
        _uiState.update { cur ->
            cur.copy(
                htmlContent = updated,
                selectedAssetPath = null,
                isProjectDirty = true,
                previewRevision = cur.previewRevision + 1,
            )
        }
        scheduleLintDetection(updated, null)
        scheduleAutoSave()
        val isAr = st.settings.language.isRtl
        emitMessage(if (isAr) "تم حقن كود إعلانات ${provider.labelAr} داخل HTML ✓" else "Injected ${provider.labelEn} script into HTML ✓")
    }

    // Build Defaults & Pro Toolkit Studio
    fun setBuildDefaults(packagePrefix: String, siteDir: String) {
        viewModelScope.launch {
            settingsRepo.setBuildDefaults(packagePrefix, siteDir)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم حفظ الإعدادات الافتراضية للبناء ✓" else "Build defaults saved ✓")
        }
    }

    fun togglePlugin(pluginId: String, enabled: Boolean) {
        val next = if (enabled) {
            _uiState.value.settings.enabledPlugins + pluginId
        } else {
            _uiState.value.settings.enabledPlugins - pluginId
        }
        viewModelScope.launch {
            settingsRepo.setEnabledPlugins(next)
        }
    }

    fun applyEnabledPluginsToProject() {
        val st = _uiState.value
        val updated = ProToolkit.applyPluginsToHtml(
            html = st.effectiveEntryHtml,
            enabledIds = st.settings.enabledPlugins,
            isRtl = st.settings.language.isRtl,
        )
        _uiState.update { cur ->
            cur.copy(
                htmlContent = updated,
                selectedAssetPath = null,
                isProjectDirty = true,
                previewRevision = cur.previewRevision + 1,
            )
        }
        scheduleLintDetection(updated, null)
        scheduleAutoSave()
        val isAr = st.settings.language.isRtl
        emitMessage(if (isAr) "تم تطبيق الإضافات المفعّلة على المشروع ✓" else "Applied enabled plugins to project ✓")
    }

    fun insertCssIntoProject(cssRule: String) {
        val st = _uiState.value
        val updated = ProToolkit.injectCssIntoProjectHtml(st.effectiveEntryHtml, cssRule)
        _uiState.update { cur ->
            cur.copy(
                htmlContent = updated,
                selectedAssetPath = null,
                isProjectDirty = true,
                previewRevision = cur.previewRevision + 1,
            )
        }
        scheduleLintDetection(updated, null)
        scheduleAutoSave()
        val isAr = st.settings.language.isRtl
        emitMessage(if (isAr) "تم إدراج كود CSS في المشروع ✓" else "Inserted CSS rule into project ✓")
    }

    fun insertHtmlComponentIntoProject(snippet: String) {
        val st = _uiState.value
        val updated = ProToolkit.insertHtmlSnippetBeforeBodyEnd(st.effectiveEntryHtml, snippet)
        _uiState.update { cur ->
            cur.copy(
                htmlContent = updated,
                selectedAssetPath = null,
                isProjectDirty = true,
                previewRevision = cur.previewRevision + 1,
            )
        }
        scheduleLintDetection(updated, null)
        scheduleAutoSave()
        val isAr = st.settings.language.isRtl
        emitMessage(if (isAr) "تمت إضافة المكون إلى الصفحة ✓" else "Component inserted into HTML ✓")
    }

    fun clearLastBuildError() {
        _uiState.update { it.copy(lastBuildError = null) }
    }

    fun explainBuildErrorWithAi(errorText: String) {
        if (errorText.isBlank() || _uiState.value.isExplainingBuildError) return
        val st = _uiState.value
        val isAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(if (isAr) "يتطلب شرح الخطأ اتصالاً بالإنترنت" else "Internet connection required for AI error explanation")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExplainingBuildError = true) }
            runCatching {
                geminiAssistant.explainBuildError(
                    errorText = errorText,
                    projectName = st.projectName,
                    packageName = st.appConfig.packageName,
                    preferArabic = isAr,
                )
            }.onSuccess { explanation ->
                _uiState.update { cur ->
                    val prefix = if (isAr) "✨ تشخيص الذكاء الاصطناعي:" else "✨ AI Diagnosis:"
                    cur.copy(
                        isExplainingBuildError = false,
                        lastBuildError = if (explanation.isNotBlank()) {
                            "$errorText\n\n$prefix\n$explanation"
                        } else {
                            cur.lastBuildError
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isExplainingBuildError = false) }
                emitMessage(err.localizedMessage ?: "AI diagnosis failed")
            }
        }
    }

    fun exportFullBackup(saveViaSaf: Boolean, asZip: Boolean = true) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            if (asZip) {
                val zipBytes = withContext(Dispatchers.IO) { projectRepo.exportBackupZipBytes() }
                dispatchExport("webforge-backup.zip", "application/zip", zipBytes, saveViaSaf)
            } else {
                val json = withContext(Dispatchers.IO) { projectRepo.exportBackupJson() }
                dispatchExport("webforge-backup.json", "application/json", json.toByteArray(Charsets.UTF_8), saveViaSaf)
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Unable to read backup file")
                }
                val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
                if (isZip) {
                    withContext(Dispatchers.IO) { projectRepo.importBackupZipBytes(bytes) }
                } else {
                    withContext(Dispatchers.IO) { projectRepo.importBackupJson(bytes.toString(Charsets.UTF_8)) }
                }
            }.onSuccess { count ->
                val isAr = _uiState.value.settings.language.isRtl
                emitMessage(
                    if (isAr) "تم استيراد $count مشروع ✓" else "Imported $count project(s) ✓",
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Backup import failed")
            }
        }
    }

    fun shareSingleProjectZip(projectId: Long, saveViaSaf: Boolean = false) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val pair = withContext(Dispatchers.IO) { projectRepo.exportSingleProjectShareZip(projectId) }
            if (pair == null) {
                emitMessage("Project not found")
                return@launch
            }
            val fileName = "${HtmlToolkit.slugify(pair.first)}-webforge-share.zip"
            dispatchExport(fileName, "application/zip", pair.second, saveViaSaf)
        }
    }

    fun exportSelectedProjectsZip(projectIds: Set<Long>, saveViaSaf: Boolean = false) {
        if (projectIds.isEmpty()) return
        if (projectIds.size == 1) {
            shareSingleProjectZip(projectIds.first(), saveViaSaf = saveViaSaf)
            return
        }
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val zipBytes = withContext(Dispatchers.IO) { projectRepo.exportSelectedProjectsZipBytes(projectIds) }
            if (zipBytes == null) {
                emitMessage("No projects selected")
                return@launch
            }
            dispatchExport("webforge-selected-${projectIds.size}.zip", "application/zip", zipBytes, saveViaSaf)
        }
    }

    fun copySingleProjectShareLink(projectId: Long, onLinkReady: (String) -> Unit) {
        viewModelScope.launch {
            flushProjectToRoom(null, renderThumbnail = false)
            val link = withContext(Dispatchers.IO) { projectRepo.buildShareLinkForProject(projectId) }
            if (link == null) {
                emitMessage("Project not found")
                return@launch
            }
            onLinkReady(link)
        }
    }

    fun importProjectFromShareUri(uri: Uri) {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.Default) {
                ZipArchiveManager.decodeProjectShareUri(uri)
            } ?: return@launch
            val newId = withContext(Dispatchers.IO) {
                projectRepo.importSharedProject(restored)
            }
            reopenProject(newId)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(
                if (isAr) "تم استيراد المشروع المشارك: ${restored.name} ✓"
                else "Imported shared project: ${restored.name} ✓",
            )
        }
    }

    fun duplicateProjectAsset(path: String) {
        val asset = _uiState.value.assets.firstOrNull { it.path == path } ?: return
        val existing = _uiState.value.assets.map { it.path.lowercase(Locale.US) }.toSet()
        val extPart = if (asset.path.contains('.')) ".${asset.path.substringAfterLast('.')}" else ""
        val basePart = if (asset.path.contains('.')) asset.path.substringBeforeLast('.') else asset.path
        var idx = 1
        var candidate = "${basePart}_copy$extPart"
        while (candidate.lowercase(Locale.US) in existing && idx < 99) {
            idx++
            candidate = "${basePart}_copy$idx$extPart"
        }
        _uiState.update { st ->
            st.copy(
                assets = st.assets + asset.copy(path = candidate),
                previewRevision = st.previewRevision + 1,
            )
        }
        scheduleAutoSave()
        emitMessage("$candidate ✓")
    }

    // PDF Support (Internal Reader + External Open With / WPS Office)
    fun openPdfAsset(assetPath: String, forceOpenWithSheet: Boolean = false) {
        val asset = _uiState.value.assets.firstOrNull { it.path.equals(assetPath, ignoreCase = true) } ?: return
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                val key = PdfTextExtractor.computePdfKey(asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = key,
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            }
            if (doc == null) {
                emitMessage(if (_uiState.value.settings.language.isRtl) "تعذر قراءة ملف PDF" else "Unable to read PDF file")
                return@launch
            }
            dispatchPdfOpen(doc, forceOpenWithSheet)
        }
    }

    fun openExternalPdfUri(uri: Uri, forceOpenWithSheet: Boolean = false) {
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                runCatching {
                    val asset = ZipArchiveManager.readAssetFromUri(context, uri, "")
                    val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@runCatching null
                    val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                    val key = PdfTextExtractor.computePdfKey(asset.path, bytes)
                    ActivePdfDocument(
                        fileName = asset.path,
                        assetPath = null,
                        pdfKey = key,
                        cacheFile = cacheFile,
                        sizeBytes = bytes.size,
                    )
                }.getOrNull()
            }
            if (doc == null) {
                emitMessage(if (_uiState.value.settings.language.isRtl) "تعذر فتح ملف PDF المحدد" else "Unable to open selected PDF")
                return@launch
            }
            dispatchPdfOpen(doc, forceOpenWithSheet)
        }
    }

    private fun dispatchPdfOpen(doc: ActivePdfDocument, forceOpenWithSheet: Boolean) {
        viewModelScope.launch {
            val uriValue = doc.assetPath ?: doc.cacheFile.absolutePath
            settingsRepo.recordRecentPdf(
                RecentPdfItem(
                    uriString = uriValue,
                    fileName = doc.fileName.substringAfterLast('/'),
                    sizeBytes = doc.sizeBytes,
                    lastOpenedAt = System.currentTimeMillis(),
                ),
            )
        }
        if (forceOpenWithSheet) {
            _uiState.update { it.copy(openWithPdfDocument = doc) }
            return
        }
        val preferred = _uiState.value.settings.defaultPdfViewerPackage
        if (!preferred.isNullOrBlank() && preferred != "internal" && ExternalPdfOpener.isPackageInstalled(context, preferred)) {
            suppressNextBackgroundLock()
            val res = ExternalPdfOpener.openPdfExternal(context, doc.cacheFile, preferred)
            if (res.isSuccess) return
            suppressNextBackgroundLockFlag = false
        }
        _uiState.update { it.copy(activePdfDocument = doc) }
    }

    fun openRecentPdf(item: RecentPdfItem) {
        val raw = item.uriString.trim()
        if (raw.isEmpty()) return
        val existingAsset = _uiState.value.assets.firstOrNull {
            it.path.equals(raw, ignoreCase = true)
        }
        if (existingAsset != null) {
            openPdfAsset(existingAsset.path)
            return
        }
        val localFile = File(raw)
        if (localFile.exists() && localFile.isFile) {
            viewModelScope.launch {
                val doc = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = localFile.readBytes()
                        ActivePdfDocument(
                            fileName = item.fileName.ifBlank { localFile.name },
                            assetPath = null,
                            pdfKey = PdfTextExtractor.computePdfKey(item.fileName, bytes),
                            cacheFile = localFile,
                            sizeBytes = bytes.size,
                        )
                    }.getOrNull()
                }
                if (doc != null) {
                    dispatchPdfOpen(doc, forceOpenWithSheet = false)
                } else {
                    emitMessage(if (_uiState.value.settings.language.isRtl) "تعذر قراءة ملف PDF" else "Unable to read PDF file")
                }
            }
            return
        }
        if (raw.startsWith("content://") || raw.startsWith("file://")) {
            openExternalPdfUri(Uri.parse(raw))
            return
        }
        emitMessage(
            if (_uiState.value.settings.language.isRtl) "انتهت صلاحية رابط الملف أو نُقل من مكانه"
            else "PDF file is no longer available",
        )
    }

    fun clearRecentPdfs() {
        viewModelScope.launch {
            settingsRepo.clearRecentPdfs()
        }
    }

    fun embedPdfAssetIntoProject(assetPath: String) {
        val asset = _uiState.value.assets.firstOrNull { it.path.equals(assetPath, ignoreCase = true) } ?: return
        insertPdfEmbedIntoHtml(asset.path)
    }

    fun embedActivePdfIntoProject(doc: ActivePdfDocument) {
        val existingPath = doc.assetPath
        if (!existingPath.isNullOrBlank() &&
            _uiState.value.assets.any { it.path.equals(existingPath, ignoreCase = true) }
        ) {
            insertPdfEmbedIntoHtml(existingPath)
            return
        }
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { doc.cacheFile.readBytes() }.getOrNull()
            }
            if (bytes == null || bytes.isEmpty()) {
                emitMessage(if (_uiState.value.settings.language.isRtl) "تعذر قراءة ملف PDF" else "Unable to read PDF file")
                return@launch
            }
            val cleanName = doc.fileName.substringAfterLast('/')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
            val targetPath = "docs/$cleanName"
            val newAsset = ProjectAsset(
                path = targetPath,
                mimeType = "application/pdf",
                base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                sizeBytes = bytes.size,
            )
            _uiState.update { cur ->
                val filtered = cur.assets.filterNot { it.path.equals(targetPath, ignoreCase = true) }
                cur.copy(assets = filtered + newAsset)
            }
            insertPdfEmbedIntoHtml(targetPath)
        }
    }

    private fun insertPdfEmbedIntoHtml(assetPath: String) {
        val cleanPath = assetPath.trimStart('/')
        val displayTitle = HtmlToolkit.escapeHtml(cleanPath.substringAfterLast('/'))
        val escapedPath = HtmlToolkit.escapeHtml(cleanPath)
        val isAr = _uiState.value.settings.language.isRtl
        val openLabel = if (isAr) "📄 فتح ملف PDF" else "📄 Open PDF"
        val downloadLabel = if (isAr) "تنزيل PDF" else "Download PDF"
        val embedSection = """
            <section class="wf-pdf-embed" style="margin:16px auto;padding:16px;border-radius:16px;border:1px solid rgba(124,92,255,0.35);background:rgba(15,23,42,0.08);max-width:720px;">
              <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:10px;">
                <strong>$displayTitle</strong>
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                  <a href="$escapedPath" onclick="if(window.WebForgeNative&&WebForgeNative.openPdf){WebForgeNative.openPdf('$escapedPath');return false;}" style="padding:8px 14px;border-radius:10px;background:#5B3DF5;color:#fff;text-decoration:none;font-weight:700;">$openLabel</a>
                  <a href="$escapedPath" download="$displayTitle" style="padding:8px 14px;border-radius:10px;border:1px solid #5B3DF5;color:#5B3DF5;text-decoration:none;font-weight:600;">$downloadLabel</a>
                </div>
              </div>
              <object data="$escapedPath" type="application/pdf" width="100%" height="420" style="border-radius:12px;border:1px solid rgba(148,163,184,0.35);">
                <iframe src="$escapedPath" width="100%" height="420" style="border:0;border-radius:12px;"></iframe>
              </object>
            </section>
        """.trimIndent()
        val curHtml = _uiState.value.htmlContent
        val nextHtml = if (curHtml.contains("</body>", ignoreCase = true)) {
            Regex("</body>", RegexOption.IGNORE_CASE).replaceFirst(curHtml, "$embedSection\n</body>")
        } else {
            "$curHtml\n$embedSection"
        }
        updateCode(nextHtml, recordUndo = true)
        _uiState.update { it.copy(previewRevision = it.previewRevision + 1) }
        scheduleAutoSave()
        emitMessage(strings().pdfEmbeddedMsg)
    }

    fun openPdfInInternalReader(doc: ActivePdfDocument) {
        _uiState.update { it.copy(openWithPdfDocument = null, activePdfDocument = doc) }
    }

    fun openPdfWithExternalApp(doc: ActivePdfDocument, packageName: String?, setAsDefault: Boolean) {
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            if (setAsDefault) {
                settingsRepo.setDefaultPdfViewerPackage(packageName ?: "internal")
            }
        }
        if (packageName == "internal") {
            _uiState.update { it.copy(openWithPdfDocument = null, activePdfDocument = doc) }
            return
        }
        _uiState.update { it.copy(openWithPdfDocument = null) }
        suppressNextBackgroundLock()
        val res = ExternalPdfOpener.openPdfExternal(
            context = context,
            pdfFile = doc.cacheFile,
            packageName = packageName,
            chooserTitle = if (isAr) "فتح ملف PDF باستخدام" else "Open PDF With",
        )
        if (res.isFailure) {
            suppressNextBackgroundLockFlag = false
            emitMessage(
                if (isAr) "التطبيق المحدد غير متاح، تم الفتح بالعارض الداخلي" else "Selected PDF app unavailable, opening in internal reader",
            )
            _uiState.update { it.copy(activePdfDocument = doc) }
        }
    }

    fun sharePdfAsset(assetPath: String) {
        val asset = _uiState.value.assets.firstOrNull { it.path.equals(assetPath, ignoreCase = true) } ?: return
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            sharePdfDocument(doc)
        }
    }

    fun sharePdfDocument(doc: ActivePdfDocument) {
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            _events.emit(
                UiEvent.ShareFile(
                    file = doc.cacheFile,
                    mimeType = "application/pdf",
                    chooserTitle = if (isAr) "مشاركة ملف PDF" else "Share PDF",
                ),
            )
        }
    }

    fun saveCopyPdfDocument(doc: ActivePdfDocument) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { doc.cacheFile.readBytes() }.getOrNull()
            } ?: return@launch
            val name = doc.fileName.substringAfterLast('/').ifBlank { "document.pdf" }
            _events.emit(UiEvent.SaveBytesToSaf(name, "application/pdf", bytes))
        }
    }

    fun savePdfLastPage(pdfKey: String, pageIndex: Int) {
        viewModelScope.launch { settingsRepo.setPdfLastPage(pdfKey, pageIndex) }
    }

    fun setDefaultPdfViewerPackage(packageName: String?) {
        viewModelScope.launch { settingsRepo.setDefaultPdfViewerPackage(packageName) }
    }

    fun dismissPdfReader() {
        _uiState.update { it.copy(activePdfDocument = null) }
    }

    fun dismissPdfOpenWithPicker() {
        _uiState.update { it.copy(openWithPdfDocument = null) }
    }

    // Biometric & App Lock Lifecycle
    fun suppressNextBackgroundLock() {
        suppressNextBackgroundLockFlag = true
    }

    fun setBiometricPromptActive(active: Boolean) {
        isBiometricPromptActiveFlag = active
    }

    fun recordUserInteraction(nowMs: Long = System.currentTimeMillis()) {
        lastInteractionAtMs = nowMs
    }

    fun onAppBackgrounded(nowMs: Long = System.currentTimeMillis()) {
        if (isBiometricPromptActiveFlag) return
        if (suppressNextBackgroundLockFlag) {
            lastBackgroundedAtMs = 0L
            return
        }
        lastBackgroundedAtMs = nowMs
    }

    fun onAppForegrounded(nowMs: Long = System.currentTimeMillis()) {
        suppressNextBackgroundLockFlag = false
        lastInteractionAtMs = nowMs
        lastBackgroundedAtMs = 0L
        if (_uiState.value.isAppLocked) {
            _uiState.update { it.copy(isAppLocked = false) }
        }
    }

    fun checkForegroundInactivity(nowMs: Long = System.currentTimeMillis()) {
        // Biometric locking is exclusively configured per-project for Generated Apps.
    }

    fun lockAppNow() {
        // No-op for WebForge Studio itself; generated app biometric lock is per-project.
    }

    fun unlockApp() {
        failedPinAttempts = 0
        pinLockoutUntilMs = 0L
        lastBackgroundedAtMs = 0L
        lastInteractionAtMs = System.currentTimeMillis()
        _uiState.update { it.copy(isAppLocked = false) }
    }

    fun getPinLockoutRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        val diff = pinLockoutUntilMs - nowMs
        return if (diff <= 0L) 0 else ((diff + 999L) / 1000L).toInt()
    }

    fun verifyBackupPinAndUnlock(pin: String, nowMs: Long = System.currentTimeMillis()): PinVerifyResult {
        val settings = _uiState.value.settings
        if (!settings.hasBackupPin) return PinVerifyResult.NotConfigured
        val remaining = getPinLockoutRemainingSeconds(nowMs)
        if (remaining > 0) return PinVerifyResult.LockedOut(remaining)

        val matched = PinSecurityHelper.verifyPin(pin, settings.backupPinHash, settings.backupPinSalt)
        return if (matched) {
            unlockApp()
            PinVerifyResult.Success
        } else {
            failedPinAttempts++
            if (failedPinAttempts >= PinSecurityHelper.MAX_FAILED_ATTEMPTS) {
                failedPinAttempts = 0
                pinLockoutUntilMs = nowMs + PinSecurityHelper.LOCKOUT_COOLDOWN_MS
                PinVerifyResult.LockedOut((PinSecurityHelper.LOCKOUT_COOLDOWN_MS / 1000L).toInt())
            } else {
                PinVerifyResult.Invalid(PinSecurityHelper.MAX_FAILED_ATTEMPTS - failedPinAttempts)
            }
        }
    }

    fun verifyBackupPinOnly(pin: String): Boolean {
        val settings = _uiState.value.settings
        return PinSecurityHelper.verifyPin(pin, settings.backupPinHash, settings.backupPinSalt)
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setBiometricLockConfig(enabled = enabled)
            lastInteractionAtMs = System.currentTimeMillis()
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(
                if (enabled) {
                    if (isAr) "تم تفعيل قفل التطبيق بالبصمة ✓" else "Biometric App Lock enabled ✓"
                } else {
                    if (isAr) "تم تعطيل قفل التطبيق بالبصمة" else "Biometric App Lock disabled"
                },
            )
        }
    }

    fun setLockOnBackground(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBiometricLockConfig(lockOnBackground = enabled) }
    }

    fun setInactivityLockMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepo.setBiometricLockConfig(inactivityMinutes = minutes) }
    }

    fun setAllowDeviceCredentialFallback(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBiometricLockConfig(allowDeviceCredential = enabled) }
    }

    fun saveBackupPin(pin: String) {
        viewModelScope.launch {
            settingsRepo.setBackupPin(pin)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم حفظ رمز PIN الاحتياطي بأمان ✓" else "Backup PIN saved securely ✓")
        }
    }

    fun removeBackupPin() {
        viewModelScope.launch {
            settingsRepo.setBackupPin(null)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم حذف رمز PIN الاحتياطي" else "Backup PIN removed")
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

    // Per-Project Build History Persistence
    private fun recordProjectBuildOutcome(
        format: String,
        versionName: String,
        versionCode: Int,
        sizeBytes: Int,
        success: Boolean,
        errorMessage: String? = null,
    ) {
        val now = System.currentTimeMillis()
        val rec = BuildVersionRecord(
            id = "${format.lowercase(Locale.US).replace(" ", "_")}_$now",
            timestamp = now,
            format = format,
            versionName = versionName.ifBlank { "1.0.0" },
            versionCode = versionCode.coerceAtLeast(1),
            sizeBytes = sizeBytes,
            success = success,
            errorMessage = errorMessage,
        )
        _uiState.update { st ->
            val nextHistory = (listOf(rec) + st.appConfig.buildHistory).take(25)
            st.copy(appConfig = st.appConfig.copy(buildHistory = nextHistory))
        }
        viewModelScope.launch {
            val pid = _uiState.value.activeProjectId.takeIf { it > 0L }
                ?: flushProjectToRoom(null, renderThumbnail = false)
            if (pid > 0L) {
                withContext(Dispatchers.IO) {
                    val cur = _uiState.value
                    projectRepo.saveProject(
                        id = pid,
                        name = cur.projectName,
                        htmlContent = cur.htmlContent,
                        assets = cur.assets,
                        config = cur.appConfig,
                        publishedUrl = cur.publishedUrl,
                        lastProvider = cur.lastProvider,
                        isFavorite = cur.isFavorite,
                    )
                    projectRepo.recordBuildStatus(
                        projectId = pid,
                        status = if (success) "SUCCESS" else "FAILED",
                        format = format,
                        at = now,
                    )
                }
            }
        }
    }

    // Per-Project Generated App Settings & Web Office PDF Suite
    fun openGeneratedAppSettings(projectId: Long = _uiState.value.activeProjectId) {
        viewModelScope.launch {
            val st = _uiState.value
            val target = if (projectId <= 0L || projectId == st.activeProjectId) {
                GeneratedAppSettingsTarget(
                    projectId = st.activeProjectId,
                    projectName = st.projectName,
                    appConfig = st.appConfig,
                    assets = st.assets,
                    htmlContent = st.effectiveEntryHtml,
                )
            } else {
                val loaded = withContext(Dispatchers.IO) { projectRepo.loadProject(projectId) }
                if (loaded != null) {
                    GeneratedAppSettingsTarget(
                        projectId = loaded.id,
                        projectName = loaded.name,
                        appConfig = loaded.appConfig,
                        assets = loaded.assets,
                        htmlContent = loaded.htmlContent,
                    )
                } else null
            }
            if (target != null) {
                _uiState.update { it.copy(generatedAppSettingsTarget = target) }
            }
        }
    }

    fun closeGeneratedAppSettings() {
        _uiState.update { it.copy(generatedAppSettingsTarget = null) }
    }

    fun updateGeneratedAppConfig(updatedConfig: AppExportConfig) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val nextTarget = target.copy(appConfig = updatedConfig)
        _uiState.update { cur ->
            cur.copy(
                generatedAppSettingsTarget = nextTarget,
                appConfig = if (cur.activeProjectId == target.projectId) updatedConfig else cur.appConfig,
                isProjectDirty = if (cur.activeProjectId == target.projectId) true else cur.isProjectDirty,
            )
        }
        viewModelScope.launch {
            if (target.projectId > 0L) {
                withContext(Dispatchers.IO) {
                    val loaded = projectRepo.loadProject(target.projectId)
                    if (loaded != null) {
                        projectRepo.saveProject(
                            id = loaded.id,
                            name = loaded.name,
                            htmlContent = loaded.htmlContent,
                            assets = target.assets,
                            config = updatedConfig,
                            publishedUrl = loaded.publishedUrl,
                            lastProvider = loaded.lastProvider,
                            isFavorite = loaded.isFavorite,
                        )
                    }
                }
            } else {
                scheduleAutoSave()
            }
        }
    }

    fun convertGeneratedProjectHtmlToPdf(saveToAssets: Boolean) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                WebOfficePdfConverter.convertHtmlToPdf(
                    title = target.appConfig.appName.ifBlank { target.projectName },
                    html = target.htmlContent.ifBlank { _uiState.value.effectiveEntryHtml },
                    isRtl = isAr,
                )
            }
            handleGeneratedPdfResult(target, res.fileName, res.bytes, saveToAssets)
        }
    }

    fun createCustomPdfForGeneratedProject(title: String, body: String, saveToAssets: Boolean) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                WebOfficePdfConverter.convertTextToPdf(
                    title = title,
                    bodyText = body,
                    isRtl = isAr,
                )
            }
            handleGeneratedPdfResult(target, res.fileName, res.bytes, saveToAssets)
        }
    }

    fun importPdfIntoGeneratedProject(uri: Uri) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ZipArchiveManager.readAssetFromUri(context, uri, "docs") }
            }.onSuccess { asset ->
                val nextAssets = target.assets.filterNot { it.path.equals(asset.path, true) } + asset
                persistGeneratedProjectAssets(target, nextAssets)
                emitMessage(
                    if (isAr) "تمت إضافة ${asset.path} إلى المشروع ✓"
                    else "Added ${asset.path} to project ✓",
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "PDF import failed")
            }
        }
    }

    fun openGeneratedProjectPdfAsset(asset: ProjectAsset) {
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            dispatchPdfOpen(doc, forceOpenWithSheet = false)
        }
    }

    fun openPdfAssetInWebOffice(asset: ProjectAsset) {
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            val wpsPkg = ExternalPdfOpener.queryInstalledPdfApps(context)
                .firstOrNull { it.packageName.contains("wps", true) || it.packageName.contains("moffice", true) }
                ?.packageName
            if (wpsPkg != null) {
                val res = ExternalPdfOpener.openPdfExternal(context, doc.cacheFile, wpsPkg)
                if (res.isFailure) {
                    _uiState.update { it.copy(openWithPdfDocument = doc) }
                }
            } else {
                val anyExternal = ExternalPdfOpener.openPdfExternal(
                    context = context,
                    pdfFile = doc.cacheFile,
                    packageName = null,
                    chooserTitle = if (isAr) "فتح عبر WPS Office / عارض PDF" else "Open in WPS Office / PDF Viewer",
                )
                if (anyExternal.isFailure) {
                    _uiState.update { it.copy(activePdfDocument = doc) }
                }
            }
        }
    }

    fun shareGeneratedProjectPdfAsset(asset: ProjectAsset) {
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            sharePdfDocument(doc)
        }
    }

    fun deleteGeneratedProjectAsset(path: String) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val nextAssets = target.assets.filterNot { it.path == path }
        viewModelScope.launch {
            persistGeneratedProjectAssets(target, nextAssets)
        }
    }

    private suspend fun handleGeneratedPdfResult(
        target: GeneratedAppSettingsTarget,
        fileName: String,
        bytes: ByteArray,
        saveToAssets: Boolean,
    ) {
        val isAr = _uiState.value.settings.language.isRtl
        if (saveToAssets) {
            val assetPath = "docs/$fileName"
            val asset = ProjectAsset(
                path = assetPath,
                mimeType = "application/pdf",
                base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                sizeBytes = bytes.size,
            )
            val nextAssets = target.assets.filterNot { it.path.equals(assetPath, true) } + asset
            persistGeneratedProjectAssets(target, nextAssets)
            emitMessage(if (isAr) "تم إنشاء وحفظ $assetPath ✓" else "Saved $assetPath ✓")
            openGeneratedProjectPdfAsset(asset)
        } else {
            _events.emit(UiEvent.SaveBytesToSaf(fileName, "application/pdf", bytes))
        }
    }

    private suspend fun persistGeneratedProjectAssets(
        target: GeneratedAppSettingsTarget,
        nextAssets: List<ProjectAsset>,
    ) {
        val nextTarget = target.copy(assets = nextAssets)
        _uiState.update { cur ->
            cur.copy(
                generatedAppSettingsTarget = nextTarget,
                assets = if (cur.activeProjectId == target.projectId) nextAssets else cur.assets,
                previewRevision = if (cur.activeProjectId == target.projectId) cur.previewRevision + 1 else cur.previewRevision,
            )
        }
        if (target.projectId > 0L) {
            withContext(Dispatchers.IO) {
                val loaded = projectRepo.loadProject(target.projectId)
                if (loaded != null) {
                    projectRepo.saveProject(
                        id = loaded.id,
                        name = loaded.name,
                        htmlContent = loaded.htmlContent,
                        assets = nextAssets,
                        config = target.appConfig,
                        publishedUrl = loaded.publishedUrl,
                        lastProvider = loaded.lastProvider,
                        isFavorite = loaded.isFavorite,
                    )
                }
            }
        } else {
            scheduleAutoSave()
        }
    }

    // Visual App & Site Builder
    fun createProjectFromVisualBuilder(name: String, projectType: ProjectType, html: String) {
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null
        val cleanName = name.trim().ifBlank { "Visual App" }
        val prefix = prev.settings.defaultPackagePrefix.trim().ifBlank { "com.webforge" }
        val pkg = "$prefix.${HtmlToolkit.toSafePackageSegment(cleanName)}"
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = cleanName,
                htmlContent = html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                isProjectDirty = false,
                canUndo = false,
                canRedo = false,
                appConfig = AppExportConfig(
                    appName = cleanName,
                    packageName = pkg,
                    siteSlug = HtmlToolkit.slugify(cleanName),
                    projectType = projectType,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(html, null)
        val epoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == epoch) {
                flushProjectToRoom("Visual Builder: $cleanName")
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم إنشاء المشروع من المنشئ المرئي ✓" else "Created project from Visual Builder ✓")
        }
    }

    fun applyVisualBuilderToCurrent(name: String, projectType: ProjectType, html: String) {
        val cleanName = name.trim()
        _uiState.update { cur ->
            val nextName = cleanName.ifBlank { cur.projectName }
            cur.copy(
                projectName = nextName,
                appConfig = cur.appConfig.copy(
                    appName = nextName,
                    projectType = projectType,
                ),
            )
        }
        viewModelScope.launch {
            commitAiGeneratedHtml(html, "Visual Builder Update", preferNameUpdate = false)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم تطبيق تصميم المنشئ المرئي على المشروع الحالي ✓" else "Applied Visual Builder to current project ✓")
        }
    }

    // APK -> HTML & Universal Conversion Center
    fun inspectApkUri(
        uri: Uri,
        mode: ApkConversionMode = _uiState.value.apkToHtml.selectedMode,
    ) {
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkToHtml = it.apkToHtml.copy(isWorking = true, selectedMode = mode, error = null),
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "جاري فحص أرشيف APK واستخراج Manifest..." else "Inspecting APK archive & manifest...",
                        progress = 0.45f,
                    ),
                )
            }
            val res = withContext(Dispatchers.IO) {
                ApkToHtmlEngine.inspectAndConvertApk(context, uri, mode, isAr)
            }
            res.onSuccess { inspected ->
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(
                            result = inspected,
                            selectedMode = mode,
                            isWorking = false,
                            error = null,
                        ),
                        conversionJob = ConversionJobState(
                            isRunning = false,
                            stageLabel = if (isAr) "اكتمل التحليل (${inspected.framework})" else "Analyzed (${inspected.framework})",
                            progress = 1f,
                            lastSummary = "${inspected.appName} (${inspected.extractedAssetCount} assets)",
                        ),
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "APK inspection failed"
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(isWorking = false, error = msg),
                        conversionJob = ConversionJobState(isRunning = false, error = msg),
                    )
                }
                emitMessage(msg)
            }
        }
    }

    fun selectApkConversionMode(mode: ApkConversionMode) {
        val isAr = _uiState.value.settings.language.isRtl
        val current = _uiState.value.apkToHtml.result
        if (current == null) {
            _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(selectedMode = mode)) }
            return
        }
        val switched = ApkToHtmlEngine.switchConversionMode(current, mode, isRtl = isAr)
        _uiState.update {
            it.copy(apkToHtml = it.apkToHtml.copy(result = switched, selectedMode = mode))
        }
    }

    fun attachApkScreenshotUri(uri: Uri) {
        viewModelScope.launch {
            val attachment = withContext(Dispatchers.IO) { AiIconRenderer.encodeVisionImageFromUri(context, uri) }
            if (attachment != null) {
                _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(screenshotAttachment = attachment)) }
            }
        }
    }

    fun clearApkScreenshot() {
        _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(screenshotAttachment = null)) }
    }

    fun updateApkRebuildNotes(notes: String) {
        _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(notes = notes)) }
    }

    fun rebuildApkUiWithAi() {
        val st = _uiState.value
        val inspected = st.apkToHtml.result ?: return
        val isAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineAiDisabledMsg)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkToHtml = it.apkToHtml.copy(isWorking = true, error = null),
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "إعادة بناء الواجهة بالذكاء الاصطناعي..." else "Rebuilding responsive UI with AI...",
                        progress = 0.6f,
                    ),
                )
            }
            val notesBlock = buildString {
                appendLine("App Name: ${inspected.appName}")
                appendLine("Package: ${inspected.packageName}")
                appendLine("Framework: ${inspected.framework}")
                if (inspected.activities.isNotEmpty()) appendLine("Screens: ${inspected.activities.joinToString(", ")}")
                if (inspected.permissions.isNotEmpty()) appendLine("Permissions: ${inspected.permissions.joinToString(", ")}")
                if (st.apkToHtml.notes.isNotBlank()) appendLine("User notes: ${st.apkToHtml.notes}")
            }
            val aiResult = runCatching {
                val shot = st.apkToHtml.screenshotAttachment
                if (shot != null) {
                    geminiAssistant.screenshotToHtml(shot, notesBlock, isAr)
                } else {
                    geminiAssistant.generatePageFromDescription(
                        description = "Build a polished clean responsive HTML5 mobile web app recreating the UI of '${inspected.appName}' (${inspected.framework}). Include interactive navigation across its screens (${inspected.activities.take(5).joinToString()}). Context:\n$notesBlock",
                        themeColorHex = st.appConfig.themeColorHex,
                        preferArabic = isAr,
                    )
                }
            }
            aiResult.onSuccess { html ->
                val updated = ApkToHtmlEngine.switchConversionMode(
                    current = inspected,
                    newMode = st.apkToHtml.selectedMode,
                    customAiHtml = html,
                    isRtl = isAr,
                )
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(result = updated, isWorking = false),
                        conversionJob = ConversionJobState(
                            isRunning = false,
                            progress = 1f,
                            lastSummary = if (isAr) "تمت إعادة بناء الواجهة بالذكاء الاصطناعي ✓" else "AI UI reconstruction ready ✓",
                        ),
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "AI UI rebuild failed"
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(isWorking = false, error = msg),
                        conversionJob = ConversionJobState(isRunning = false, error = msg),
                    )
                }
            }
        }
    }

    fun applyApkConversionToNewProject(
        targetProjectType: ProjectType = ProjectType.WEBSITE,
        onApplied: () -> Unit = {},
    ) {
        val inspected = _uiState.value.apkToHtml.result ?: return
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null

        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = inspected.appName,
                htmlContent = inspected.entryHtml,
                assets = inspected.extractedAssets,
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                isProjectDirty = false,
                canUndo = false,
                canRedo = false,
                appConfig = AppExportConfig(
                    appName = inspected.appName,
                    packageName = inspected.packageName.ifBlank { "com.webforge.${HtmlToolkit.toSafePackageSegment(inspected.appName)}" },
                    versionName = inspected.versionName,
                    versionCode = inspected.versionCode,
                    customIconBase64 = inspected.iconBase64,
                    siteSlug = HtmlToolkit.slugify(inspected.appName),
                    projectType = targetProjectType,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(inspected.entryHtml, null)
        val epoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == epoch) {
                flushProjectToRoom("APK -> HTML: ${inspected.appName}")
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم فتح مشروع ${inspected.appName} في المحرر ✓" else "Opened ${inspected.appName} in Editor ✓")
            onApplied()
        }
    }

    // App Link -> HTML
    fun updateAppLinkUrlInput(url: String) {
        _uiState.update { it.copy(appLinkState = it.appLinkState.copy(urlInput = url, error = null)) }
    }

    fun analyzeAppLinkUrl(rawUrl: String = _uiState.value.appLinkState.urlInput) {
        val st = _uiState.value
        val isAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appLinkState = it.appLinkState.copy(urlInput = rawUrl, isWorking = true, error = null),
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "جاري تحليل رابط التطبيق واستخراج البيانات..." else "Analyzing app URL metadata...",
                        progress = 0.5f,
                    ),
                )
            }
            val res = AppLinkConverter.fetchAndAnalyzeAppLink(rawUrl, isAr)
            res.onSuccess { meta ->
                val preview = AppLinkConverter.buildShowcaseWebsiteHtml(meta, isAr)
                _uiState.update {
                    it.copy(
                        appLinkState = it.appLinkState.copy(
                            metadata = meta,
                            previewHtml = preview,
                            isWorking = false,
                            error = null,
                        ),
                        conversionJob = ConversionJobState(
                            isRunning = false,
                            progress = 1f,
                            lastSummary = meta.appName,
                        ),
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "App link analysis failed"
                _uiState.update {
                    it.copy(
                        appLinkState = it.appLinkState.copy(isWorking = false, error = msg),
                        conversionJob = ConversionJobState(isRunning = false, error = msg),
                    )
                }
            }
        }
    }

    fun convertAppLinkToProject(onApplied: () -> Unit = {}) {
        val meta = _uiState.value.appLinkState.metadata ?: return
        val html = _uiState.value.appLinkState.previewHtml ?: return
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null

        val pkg = meta.packageId.ifBlank {
            "com.webforge.${HtmlToolkit.toSafePackageSegment(meta.appName)}"
        }
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = meta.appName,
                htmlContent = html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                canUndo = false,
                canRedo = false,
                appConfig = AppExportConfig(
                    appName = meta.appName,
                    packageName = pkg,
                    seoDescription = meta.description,
                    sourceUrl = meta.normalizedUrl,
                    siteSlug = HtmlToolkit.slugify(meta.appName),
                    projectType = ProjectType.WEBSITE,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(html, null)
        val epoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == epoch) {
                flushProjectToRoom("App Link -> HTML: ${meta.appName}")
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم تحويل الرابط إلى مشروع HTML ✓" else "App link converted to HTML project ✓")
            onApplied()
        }
    }

    fun convertWebsiteUrlInCenter(url: String, onSuccess: () -> Unit = {}) {
        if (_uiState.value.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "استيراد وتحليل الموقع..." else "Importing website HTML & metadata...",
                        progress = 0.55f,
                    ),
                )
            }
            runCatching { WebImporter.importFromUrl(url) }
                .onSuccess { res ->
                    flushPreviousStateBeforeSwitch(_uiState.value)
                    projectEpoch++
                    autoSaveJob?.cancel()
                    clearAllUndoRedoStacks()
                    websiteCustomizeUndoHtml = null
                    val meta = HtmlToolkit.extractSiteMetadata(res.entryHtml, res.suggestedName)
                    _uiState.update {
                        it.copy(
                            activeProjectId = 0L,
                            projectName = res.suggestedName,
                            htmlContent = res.entryHtml,
                            assets = emptyList(),
                            selectedAssetPath = null,
                            publishedUrl = null,
                            canUndo = false,
                            canRedo = false,
                            appConfig = it.appConfig.copy(
                                appName = res.suggestedName,
                                packageName = meta.existingPackageName ?: meta.suggestedPackageName,
                                seoDescription = meta.description.ifBlank { it.appConfig.seoDescription },
                                siteSlug = meta.suggestedDomainSlug.ifBlank { it.appConfig.siteSlug },
                                projectType = ProjectType.WEBSITE,
                            ),
                            conversionJob = ConversionJobState(
                                isRunning = false,
                                progress = 1f,
                                lastSummary = res.suggestedName,
                            ),
                            previewRevision = it.previewRevision + 1,
                        )
                    }
                    scheduleLintDetection(res.entryHtml, null)
                    flushProjectToRoom("URL -> HTML: ${res.suggestedName}")
                    emitMessage("${res.suggestedName} ✓")
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Import failed"
                    _uiState.update {
                        it.copy(conversionJob = ConversionJobState(isRunning = false, error = msg))
                    }
                    emitMessage(msg)
                }
        }
    }

    fun insertToolboxCodeIntoEditor(snippet: String) {
        if (snippet.isBlank()) return
        val cur = _uiState.value.currentEditorCode
        updateCode(if (cur.isBlank()) snippet else "$cur\n$snippet")
        val isAr = _uiState.value.settings.language.isRtl
        emitMessage(if (isAr) "تم إدراج المخرج في المحرر ✓" else "Inserted output into editor ✓")
    }

    fun saveToolboxAssetFile(path: String, mimeType: String, content: String) {
        val clean = path.trim().replace("\\", "/").trimStart('/')
        if (clean.isBlank()) return
        val asset = ProjectAsset(
            path = clean,
            mimeType = mimeType,
            textContent = content,
            sizeBytes = content.toByteArray(Charsets.UTF_8).size,
        )
        _uiState.update { st ->
            st.copy(
                assets = st.assets.filterNot { it.path.equals(clean, true) } + asset,
                selectedAssetPath = clean,
                previewRevision = st.previewRevision + 1,
            )
        }
        scheduleAutoSave()
        emitMessage("$clean ✓")
    }

    // Per-Project Build History Persistence
    private fun recordProjectBuildOutcome(
        format: String,
        versionName: String,
        versionCode: Int,
        sizeBytes: Int,
        success: Boolean,
        errorMessage: String? = null,
    ) {
        val now = System.currentTimeMillis()
        val rec = BuildVersionRecord(
            id = "${format.lowercase(Locale.US).replace(" ", "_")}_$now",
            timestamp = now,
            format = format,
            versionName = versionName.ifBlank { "1.0.0" },
            versionCode = versionCode.coerceAtLeast(1),
            sizeBytes = sizeBytes,
            success = success,
            errorMessage = errorMessage,
        )
        _uiState.update { st ->
            val nextHistory = (listOf(rec) + st.appConfig.buildHistory).take(25)
            st.copy(appConfig = st.appConfig.copy(buildHistory = nextHistory))
        }
        viewModelScope.launch {
            val pid = _uiState.value.activeProjectId.takeIf { it > 0L }
                ?: flushProjectToRoom(null, renderThumbnail = false)
            if (pid > 0L) {
                withContext(Dispatchers.IO) {
                    val cur = _uiState.value
                    projectRepo.saveProject(
                        id = pid,
                        name = cur.projectName,
                        htmlContent = cur.htmlContent,
                        assets = cur.assets,
                        config = cur.appConfig,
                        publishedUrl = cur.publishedUrl,
                        lastProvider = cur.lastProvider,
                        isFavorite = cur.isFavorite,
                    )
                    projectRepo.recordBuildStatus(
                        projectId = pid,
                        status = if (success) "SUCCESS" else "FAILED",
                        format = format,
                        at = now,
                    )
                }
            }
        }
    }

    // Per-Project Generated App Settings & Web Office PDF Suite
    fun openGeneratedAppSettings(projectId: Long = _uiState.value.activeProjectId) {
        viewModelScope.launch {
            val st = _uiState.value
            val target = if (projectId <= 0L || projectId == st.activeProjectId) {
                GeneratedAppSettingsTarget(
                    projectId = st.activeProjectId,
                    projectName = st.projectName,
                    appConfig = st.appConfig,
                    assets = st.assets,
                    htmlContent = st.effectiveEntryHtml,
                )
            } else {
                val loaded = withContext(Dispatchers.IO) { projectRepo.loadProject(projectId) }
                if (loaded != null) {
                    GeneratedAppSettingsTarget(
                        projectId = loaded.id,
                        projectName = loaded.name,
                        appConfig = loaded.appConfig,
                        assets = loaded.assets,
                        htmlContent = loaded.htmlContent,
                    )
                } else null
            }
            if (target != null) {
                _uiState.update { it.copy(generatedAppSettingsTarget = target) }
            }
        }
    }

    fun closeGeneratedAppSettings() {
        _uiState.update { it.copy(generatedAppSettingsTarget = null) }
    }

    fun updateGeneratedAppConfig(updatedConfig: AppExportConfig) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val nextTarget = target.copy(appConfig = updatedConfig)
        _uiState.update { cur ->
            cur.copy(
                generatedAppSettingsTarget = nextTarget,
                appConfig = if (cur.activeProjectId == target.projectId) updatedConfig else cur.appConfig,
                isProjectDirty = if (cur.activeProjectId == target.projectId) true else cur.isProjectDirty,
            )
        }
        viewModelScope.launch {
            if (target.projectId > 0L) {
                withContext(Dispatchers.IO) {
                    val loaded = projectRepo.loadProject(target.projectId)
                    if (loaded != null) {
                        projectRepo.saveProject(
                            id = loaded.id,
                            name = loaded.name,
                            htmlContent = loaded.htmlContent,
                            assets = target.assets,
                            config = updatedConfig,
                            publishedUrl = loaded.publishedUrl,
                            lastProvider = loaded.lastProvider,
                            isFavorite = loaded.isFavorite,
                        )
                    }
                }
            } else {
                scheduleAutoSave()
            }
        }
    }

    fun convertGeneratedProjectHtmlToPdf(saveToAssets: Boolean) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                WebOfficePdfConverter.convertHtmlToPdf(
                    title = target.appConfig.appName.ifBlank { target.projectName },
                    html = target.htmlContent.ifBlank { _uiState.value.effectiveEntryHtml },
                    isRtl = isAr,
                )
            }
            handleGeneratedPdfResult(target, res.fileName, res.bytes, saveToAssets)
        }
    }

    fun createCustomPdfForGeneratedProject(title: String, body: String, saveToAssets: Boolean) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                WebOfficePdfConverter.convertTextToPdf(
                    title = title,
                    bodyText = body,
                    isRtl = isAr,
                )
            }
            handleGeneratedPdfResult(target, res.fileName, res.bytes, saveToAssets)
        }
    }

    fun importPdfIntoGeneratedProject(uri: Uri) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ZipArchiveManager.readAssetFromUri(context, uri, "docs") }
            }.onSuccess { asset ->
                val nextAssets = target.assets.filterNot { it.path.equals(asset.path, true) } + asset
                persistGeneratedProjectAssets(target, nextAssets)
                emitMessage(
                    if (isAr) "تمت إضافة ${asset.path} إلى المشروع ✓"
                    else "Added ${asset.path} to project ✓",
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "PDF import failed")
            }
        }
    }

    fun openGeneratedProjectPdfAsset(asset: ProjectAsset) {
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            dispatchPdfOpen(doc, forceOpenWithSheet = false)
        }
    }

    fun openPdfAssetInWebOffice(asset: ProjectAsset) {
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            val wpsPkg = ExternalPdfOpener.queryInstalledPdfApps(context)
                .firstOrNull { it.packageName.contains("wps", true) || it.packageName.contains("moffice", true) }
                ?.packageName
            if (wpsPkg != null) {
                val res = ExternalPdfOpener.openPdfExternal(context, doc.cacheFile, wpsPkg)
                if (res.isFailure) {
                    _uiState.update { it.copy(openWithPdfDocument = doc) }
                }
            } else {
                val anyExternal = ExternalPdfOpener.openPdfExternal(
                    context = context,
                    pdfFile = doc.cacheFile,
                    packageName = null,
                    chooserTitle = if (isAr) "فتح عبر WPS Office / عارض PDF" else "Open in WPS Office / PDF Viewer",
                )
                if (anyExternal.isFailure) {
                    _uiState.update { it.copy(activePdfDocument = doc) }
                }
            }
        }
    }

    fun shareGeneratedProjectPdfAsset(asset: ProjectAsset) {
        viewModelScope.launch {
            val doc = withContext(Dispatchers.IO) {
                val bytes = ZipArchiveManager.assetToBytes(asset) ?: return@withContext null
                val cacheFile = ExternalPdfOpener.writePdfToCacheFile(context, asset.path, bytes)
                ActivePdfDocument(
                    fileName = asset.path,
                    assetPath = asset.path,
                    pdfKey = PdfTextExtractor.computePdfKey(asset.path, bytes),
                    cacheFile = cacheFile,
                    sizeBytes = bytes.size,
                )
            } ?: return@launch
            sharePdfDocument(doc)
        }
    }

    fun deleteGeneratedProjectAsset(path: String) {
        val target = _uiState.value.generatedAppSettingsTarget ?: return
        val nextAssets = target.assets.filterNot { it.path == path }
        viewModelScope.launch {
            persistGeneratedProjectAssets(target, nextAssets)
        }
    }

    private suspend fun handleGeneratedPdfResult(
        target: GeneratedAppSettingsTarget,
        fileName: String,
        bytes: ByteArray,
        saveToAssets: Boolean,
    ) {
        val isAr = _uiState.value.settings.language.isRtl
        if (saveToAssets) {
            val assetPath = "docs/$fileName"
            val asset = ProjectAsset(
                path = assetPath,
                mimeType = "application/pdf",
                base64Content = Base64.encodeToString(bytes, Base64.NO_WRAP),
                sizeBytes = bytes.size,
            )
            val nextAssets = target.assets.filterNot { it.path.equals(assetPath, true) } + asset
            persistGeneratedProjectAssets(target, nextAssets)
            emitMessage(if (isAr) "تم إنشاء وحفظ $assetPath ✓" else "Saved $assetPath ✓")
            openGeneratedProjectPdfAsset(asset)
        } else {
            _events.emit(UiEvent.SaveBytesToSaf(fileName, "application/pdf", bytes))
        }
    }

    private suspend fun persistGeneratedProjectAssets(
        target: GeneratedAppSettingsTarget,
        nextAssets: List<ProjectAsset>,
    ) {
        val nextTarget = target.copy(assets = nextAssets)
        _uiState.update { cur ->
            cur.copy(
                generatedAppSettingsTarget = nextTarget,
                assets = if (cur.activeProjectId == target.projectId) nextAssets else cur.assets,
                previewRevision = if (cur.activeProjectId == target.projectId) cur.previewRevision + 1 else cur.previewRevision,
            )
        }
        if (target.projectId > 0L) {
            withContext(Dispatchers.IO) {
                val loaded = projectRepo.loadProject(target.projectId)
                if (loaded != null) {
                    projectRepo.saveProject(
                        id = loaded.id,
                        name = loaded.name,
                        htmlContent = loaded.htmlContent,
                        assets = nextAssets,
                        config = target.appConfig,
                        publishedUrl = loaded.publishedUrl,
                        lastProvider = loaded.lastProvider,
                        isFavorite = loaded.isFavorite,
                    )
                }
            }
        } else {
            scheduleAutoSave()
        }
    }

    // Visual App & Site Builder
    fun createProjectFromVisualBuilder(name: String, projectType: ProjectType, html: String) {
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null
        val cleanName = name.trim().ifBlank { "Visual App" }
        val prefix = prev.settings.defaultPackagePrefix.trim().ifBlank { "com.webforge" }
        val pkg = "$prefix.${HtmlToolkit.toSafePackageSegment(cleanName)}"
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = cleanName,
                htmlContent = html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                isProjectDirty = false,
                canUndo = false,
                canRedo = false,
                appConfig = AppExportConfig(
                    appName = cleanName,
                    packageName = pkg,
                    siteSlug = HtmlToolkit.slugify(cleanName),
                    projectType = projectType,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(html, null)
        val epoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == epoch) {
                flushProjectToRoom("Visual Builder: $cleanName")
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم إنشاء المشروع من المنشئ المرئي ✓" else "Created project from Visual Builder ✓")
        }
    }

    fun applyVisualBuilderToCurrent(name: String, projectType: ProjectType, html: String) {
        val cleanName = name.trim()
        _uiState.update { cur ->
            val nextName = cleanName.ifBlank { cur.projectName }
            cur.copy(
                projectName = nextName,
                appConfig = cur.appConfig.copy(
                    appName = nextName,
                    projectType = projectType,
                ),
            )
        }
        viewModelScope.launch {
            commitAiGeneratedHtml(html, "Visual Builder Update", preferNameUpdate = false)
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم تطبيق تصميم المنشئ المرئي على المشروع الحالي ✓" else "Applied Visual Builder to current project ✓")
        }
    }

    // APK -> HTML & Universal Conversion Center
    fun inspectApkUri(
        uri: Uri,
        mode: ApkConversionMode = _uiState.value.apkToHtml.selectedMode,
    ) {
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkToHtml = it.apkToHtml.copy(isWorking = true, selectedMode = mode, error = null),
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "جاري فحص أرشيف APK واستخراج Manifest..." else "Inspecting APK archive & manifest...",
                        progress = 0.45f,
                    ),
                )
            }
            val res = withContext(Dispatchers.IO) {
                ApkToHtmlEngine.inspectAndConvertApk(context, uri, mode, isAr)
            }
            res.onSuccess { inspected ->
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(
                            result = inspected,
                            selectedMode = mode,
                            isWorking = false,
                            error = null,
                        ),
                        conversionJob = ConversionJobState(
                            isRunning = false,
                            stageLabel = if (isAr) "اكتمل التحليل (${inspected.framework})" else "Analyzed (${inspected.framework})",
                            progress = 1f,
                            lastSummary = "${inspected.appName} (${inspected.extractedAssetCount} assets)",
                        ),
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "APK inspection failed"
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(isWorking = false, error = msg),
                        conversionJob = ConversionJobState(isRunning = false, error = msg),
                    )
                }
                emitMessage(msg)
            }
        }
    }

    fun selectApkConversionMode(mode: ApkConversionMode) {
        val isAr = _uiState.value.settings.language.isRtl
        val current = _uiState.value.apkToHtml.result
        if (current == null) {
            _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(selectedMode = mode)) }
            return
        }
        val switched = ApkToHtmlEngine.switchConversionMode(current, mode, isRtl = isAr)
        _uiState.update {
            it.copy(apkToHtml = it.apkToHtml.copy(result = switched, selectedMode = mode))
        }
    }

    fun attachApkScreenshotUri(uri: Uri) {
        viewModelScope.launch {
            val attachment = withContext(Dispatchers.IO) { AiIconRenderer.encodeVisionImageFromUri(context, uri) }
            if (attachment != null) {
                _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(screenshotAttachment = attachment)) }
            }
        }
    }

    fun clearApkScreenshot() {
        _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(screenshotAttachment = null)) }
    }

    fun updateApkRebuildNotes(notes: String) {
        _uiState.update { it.copy(apkToHtml = it.apkToHtml.copy(notes = notes)) }
    }

    fun rebuildApkUiWithAi() {
        val st = _uiState.value
        val inspected = st.apkToHtml.result ?: return
        val isAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineAiDisabledMsg)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkToHtml = it.apkToHtml.copy(isWorking = true, error = null),
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "إعادة بناء الواجهة بالذكاء الاصطناعي..." else "Rebuilding responsive UI with AI...",
                        progress = 0.6f,
                    ),
                )
            }
            val notesBlock = buildString {
                appendLine("App Name: ${inspected.appName}")
                appendLine("Package: ${inspected.packageName}")
                appendLine("Framework: ${inspected.framework}")
                if (inspected.activities.isNotEmpty()) appendLine("Screens: ${inspected.activities.joinToString(", ")}")
                if (inspected.permissions.isNotEmpty()) appendLine("Permissions: ${inspected.permissions.joinToString(", ")}")
                if (st.apkToHtml.notes.isNotBlank()) appendLine("User notes: ${st.apkToHtml.notes}")
            }
            val aiResult = runCatching {
                val shot = st.apkToHtml.screenshotAttachment
                if (shot != null) {
                    geminiAssistant.screenshotToHtml(shot, notesBlock, isAr)
                } else {
                    geminiAssistant.generatePageFromDescription(
                        description = "Build a polished clean responsive HTML5 mobile web app recreating the UI of '${inspected.appName}' (${inspected.framework}). Include interactive navigation across its screens (${inspected.activities.take(5).joinToString()}). Context:\n$notesBlock",
                        themeColorHex = st.appConfig.themeColorHex,
                        preferArabic = isAr,
                    )
                }
            }
            aiResult.onSuccess { html ->
                val updated = ApkToHtmlEngine.switchConversionMode(
                    current = inspected,
                    newMode = st.apkToHtml.selectedMode,
                    customAiHtml = html,
                    isRtl = isAr,
                )
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(result = updated, isWorking = false),
                        conversionJob = ConversionJobState(
                            isRunning = false,
                            progress = 1f,
                            lastSummary = if (isAr) "تمت إعادة بناء الواجهة بالذكاء الاصطناعي ✓" else "AI UI reconstruction ready ✓",
                        ),
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "AI UI rebuild failed"
                _uiState.update {
                    it.copy(
                        apkToHtml = it.apkToHtml.copy(isWorking = false, error = msg),
                        conversionJob = ConversionJobState(isRunning = false, error = msg),
                    )
                }
            }
        }
    }

    fun applyApkConversionToNewProject(
        targetProjectType: ProjectType = ProjectType.WEBSITE,
        onApplied: () -> Unit = {},
    ) {
        val inspected = _uiState.value.apkToHtml.result ?: return
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null

        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = inspected.appName,
                htmlContent = inspected.entryHtml,
                assets = inspected.extractedAssets,
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                isProjectDirty = false,
                canUndo = false,
                canRedo = false,
                appConfig = AppExportConfig(
                    appName = inspected.appName,
                    packageName = inspected.packageName.ifBlank { "com.webforge.${HtmlToolkit.toSafePackageSegment(inspected.appName)}" },
                    versionName = inspected.versionName,
                    versionCode = inspected.versionCode,
                    customIconBase64 = inspected.iconBase64,
                    siteSlug = HtmlToolkit.slugify(inspected.appName),
                    projectType = targetProjectType,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(inspected.entryHtml, null)
        val epoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == epoch) {
                flushProjectToRoom("APK -> HTML: ${inspected.appName}")
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم فتح مشروع ${inspected.appName} في المحرر ✓" else "Opened ${inspected.appName} in Editor ✓")
            onApplied()
        }
    }

    // App Link -> HTML
    fun updateAppLinkUrlInput(url: String) {
        _uiState.update { it.copy(appLinkState = it.appLinkState.copy(urlInput = url, error = null)) }
    }

    fun analyzeAppLinkUrl(rawUrl: String = _uiState.value.appLinkState.urlInput) {
        val st = _uiState.value
        val isAr = st.settings.language.isRtl
        if (st.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appLinkState = it.appLinkState.copy(urlInput = rawUrl, isWorking = true, error = null),
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "جاري تحليل رابط التطبيق واستخراج البيانات..." else "Analyzing app URL metadata...",
                        progress = 0.5f,
                    ),
                )
            }
            val res = AppLinkConverter.fetchAndAnalyzeAppLink(rawUrl, isAr)
            res.onSuccess { meta ->
                val preview = AppLinkConverter.buildShowcaseWebsiteHtml(meta, isAr)
                _uiState.update {
                    it.copy(
                        appLinkState = it.appLinkState.copy(
                            metadata = meta,
                            previewHtml = preview,
                            isWorking = false,
                            error = null,
                        ),
                        conversionJob = ConversionJobState(
                            isRunning = false,
                            progress = 1f,
                            lastSummary = meta.appName,
                        ),
                    )
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "App link analysis failed"
                _uiState.update {
                    it.copy(
                        appLinkState = it.appLinkState.copy(isWorking = false, error = msg),
                        conversionJob = ConversionJobState(isRunning = false, error = msg),
                    )
                }
            }
        }
    }

    fun convertAppLinkToProject(onApplied: () -> Unit = {}) {
        val meta = _uiState.value.appLinkState.metadata ?: return
        val html = _uiState.value.appLinkState.previewHtml ?: return
        val prev = _uiState.value
        flushPreviousStateBeforeSwitch(prev)
        projectEpoch++
        autoSaveJob?.cancel()
        clearAllUndoRedoStacks()
        websiteCustomizeUndoHtml = null

        val pkg = meta.packageId.ifBlank {
            "com.webforge.${HtmlToolkit.toSafePackageSegment(meta.appName)}"
        }
        _uiState.update {
            it.copy(
                activeProjectId = 0L,
                projectName = meta.appName,
                htmlContent = html,
                assets = emptyList(),
                selectedAssetPath = null,
                publishedUrl = null,
                isFavorite = false,
                canUndo = false,
                canRedo = false,
                appConfig = AppExportConfig(
                    appName = meta.appName,
                    packageName = pkg,
                    seoDescription = meta.description,
                    sourceUrl = meta.normalizedUrl,
                    siteSlug = HtmlToolkit.slugify(meta.appName),
                    projectType = ProjectType.WEBSITE,
                ),
                previewRevision = it.previewRevision + 1,
            )
        }
        scheduleLintDetection(html, null)
        val epoch = projectEpoch
        viewModelScope.launch {
            if (projectEpoch == epoch) {
                flushProjectToRoom("App Link -> HTML: ${meta.appName}")
            }
            val isAr = _uiState.value.settings.language.isRtl
            emitMessage(if (isAr) "تم تحويل الرابط إلى مشروع HTML ✓" else "App link converted to HTML project ✓")
            onApplied()
        }
    }

    fun convertWebsiteUrlInCenter(url: String, onSuccess: () -> Unit = {}) {
        if (_uiState.value.isEffectiveOffline) {
            emitMessage(strings().offlineDeployBlocked)
            return
        }
        val isAr = _uiState.value.settings.language.isRtl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    conversionJob = ConversionJobState(
                        isRunning = true,
                        stageLabel = if (isAr) "استيراد وتحليل الموقع..." else "Importing website HTML & metadata...",
                        progress = 0.55f,
                    ),
                )
            }
            runCatching { WebImporter.importFromUrl(url) }
                .onSuccess { res ->
                    flushPreviousStateBeforeSwitch(_uiState.value)
                    projectEpoch++
                    autoSaveJob?.cancel()
                    clearAllUndoRedoStacks()
                    websiteCustomizeUndoHtml = null
                    val meta = HtmlToolkit.extractSiteMetadata(res.entryHtml, res.suggestedName)
                    _uiState.update {
                        it.copy(
                            activeProjectId = 0L,
                            projectName = res.suggestedName,
                            htmlContent = res.entryHtml,
                            assets = emptyList(),
                            selectedAssetPath = null,
                            publishedUrl = null,
                            canUndo = false,
                            canRedo = false,
                            appConfig = it.appConfig.copy(
                                appName = res.suggestedName,
                                packageName = meta.existingPackageName ?: meta.suggestedPackageName,
                                seoDescription = meta.description.ifBlank { it.appConfig.seoDescription },
                                siteSlug = meta.suggestedDomainSlug.ifBlank { it.appConfig.siteSlug },
                                projectType = ProjectType.WEBSITE,
                            ),
                            conversionJob = ConversionJobState(
                                isRunning = false,
                                progress = 1f,
                                lastSummary = res.suggestedName,
                            ),
                            previewRevision = it.previewRevision + 1,
                        )
                    }
                    scheduleLintDetection(res.entryHtml, null)
                    flushProjectToRoom("URL -> HTML: ${res.suggestedName}")
                    emitMessage("${res.suggestedName} ✓")
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Import failed"
                    _uiState.update {
                        it.copy(conversionJob = ConversionJobState(isRunning = false, error = msg))
                    }
                    emitMessage(msg)
                }
        }
    }

    fun insertToolboxCodeIntoEditor(snippet: String) {
        if (snippet.isBlank()) return
        val cur = _uiState.value.currentEditorCode
        updateCode(if (cur.isBlank()) snippet else "$cur\n$snippet")
        val isAr = _uiState.value.settings.language.isRtl
        emitMessage(if (isAr) "تم إدراج المخرج في المحرر ✓" else "Inserted output into editor ✓")
    }

    fun saveToolboxAssetFile(path: String, mimeType: String, content: String) {
        val clean = path.trim().replace("\\", "/").trimStart('/')
        if (clean.isBlank()) return
        val asset = ProjectAsset(
            path = clean,
            mimeType = mimeType,
            textContent = content,
            sizeBytes = content.toByteArray(Charsets.UTF_8).size,
        )
        _uiState.update { st ->
            st.copy(
                assets = st.assets.filterNot { it.path.equals(clean, true) } + asset,
                selectedAssetPath = clean,
                previewRevision = st.previewRevision + 1,
            )
        }
        scheduleAutoSave()
        emitMessage("$clean ✓")
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage(text)) }
    }

    companion object {
        internal fun computeShouldLockOnResume(
            biometricLockEnabled: Boolean,
            lockOnBackground: Boolean,
            inactivityLockMinutes: Int,
            lastBackgroundedAtMs: Long,
            nowMs: Long,
            wasSuppressed: Boolean,
        ): Boolean {
            if (!biometricLockEnabled || wasSuppressed) return false
            if (lockOnBackground && lastBackgroundedAtMs > 0L) return true
            if (inactivityLockMinutes > 0 && lastBackgroundedAtMs > 0L) {
                val elapsedMs = (nowMs - lastBackgroundedAtMs).coerceAtLeast(0L)
                if (elapsedMs >= inactivityLockMinutes * 60_000L) return true
            }
            return false
        }

        internal fun computeShouldLockOnInactivity(
            biometricLockEnabled: Boolean,
            inactivityLockMinutes: Int,
            lastInteractionAtMs: Long,
            nowMs: Long,
            isAlreadyLocked: Boolean,
            isPromptActive: Boolean,
        ): Boolean {
            if (!biometricLockEnabled || isAlreadyLocked || isPromptActive) return false
            if (inactivityLockMinutes <= 0 || lastInteractionAtMs <= 0L) return false
            return (nowMs - lastInteractionAtMs) >= inactivityLockMinutes * 60_000L
        }
    }
}
