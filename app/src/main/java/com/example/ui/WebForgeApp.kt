package com.example.ui

import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.credentials.CredentialManager
import com.example.ui.components.AiAdminDashboardDialog
import com.example.ui.screens.WebForgeAiScreen
import com.example.ui.screens.WebForgeAiScreenActions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.AdminConfigRepository
import com.example.ai.GoogleAuthHelper
import com.example.ai.configureAppCheck
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.ads.AdBannerSlot
import com.example.domain.ads.AdsManager
import com.example.domain.security.BiometricAuthHelper
import com.example.ui.theme.DisplayFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.components.AiChatFullScreenDialog
import com.example.ui.components.AiOfflineHistorySheet
import com.example.ui.components.AiStudioSheetCoreActions
import com.example.ui.components.AiStudioSheetProActions
import com.example.ui.components.ConversionApkActions
import com.example.ui.components.ConversionCenterSheet
import com.example.ui.components.ConversionLinkActions
import com.example.ui.components.ConversionPipelineActions
import com.example.ui.components.DeveloperToolboxSheet
import com.example.ui.components.ExportPreviewConfirmDialog
import com.example.ui.components.FileManagerSheet
import com.example.ui.components.GeminiAiStudioSheet
import com.example.ui.components.GeneratedAppSettingsSheet
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.PdfOpenWithSheet
import com.example.ui.components.PdfReaderDialog
import com.example.ui.components.ProToolkitSheet
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.TemplatesBrowserSheet
import com.example.ui.components.ToolsHubSheet
import com.example.ui.components.UrlGithubImportDialog
import com.example.ui.components.VisualAppBuilderDialog
import com.example.ui.components.WebForgeTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.ProjectListActions
import com.example.ui.screens.ProjectSettingsActions
import com.example.ui.screens.ProjectsSettingsScreen
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.WebForgePrimary
import com.example.ui.theme.WebForgeTheme
import java.io.File
import java.util.Locale

const val ROUTE_HOME = "home"
const val ROUTE_EDITOR = "editor"
const val ROUTE_PREVIEW = "preview"
const val ROUTE_EXPORT = "export"
const val ROUTE_PROJECTS = "projects"
const val ROUTE_WEBFORGE_AI = "webforge_ai"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun WebForgeApp(
    viewModel: WebForgeViewModel = viewModel(),
    launchIntent: Intent? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val trashedProjects by viewModel.trashedProjects.collectAsStateWithLifecycle()
    val historySnapshots by viewModel.activeHistory.collectAsStateWithLifecycle()
    val cachedAiResponses by viewModel.cachedAiResponses.collectAsStateWithLifecycle()
    val pendingAiRequests by viewModel.pendingAiRequests.collectAsStateWithLifecycle()
    val aiConversations by viewModel.aiConversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val wfAiState by viewModel.webForgeAiState.collectAsStateWithLifecycle()
    val wfAiBackup by viewModel.webForgeAiPrePatchBackup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }

    val strings = remember(context, state.settings.language) {
        stringsFor(context, state.settings.language)
    }
    val layoutDirection = if (state.settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingSafSave by remember { mutableStateOf<UiEvent.SaveBytesToSaf?>(null) }
    var pendingWebPQuality by remember { mutableIntStateOf(80) }

    // Global Modal Sheet / Dialog States
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showFileManagerSheet by remember { mutableStateOf(false) }
    var showUrlGithubDialog by remember { mutableStateOf(false) }
    var showAiStudioSheet by remember { mutableStateOf(false) }
    var showFullGeminiChat by remember { mutableStateOf(false) }
    var aiInitialPrompt by remember { mutableStateOf<String?>(null) }
    var showOfflineHistorySheet by remember { mutableStateOf(false) }
    var offlineHistoryInitialTab by remember { mutableIntStateOf(0) }
    var showToolsHubSheet by remember { mutableStateOf(false) }
    var showProToolkitSheet by remember { mutableStateOf(false) }
    var showVisualBuilderDialog by remember { mutableStateOf(false) }
    var showConversionCenterSheet by remember { mutableStateOf(false) }
    var conversionCenterInitialTab by remember { mutableIntStateOf(0) }
    var showDevToolboxSheet by remember { mutableStateOf(false) }
    var showPreviewQrDialog by remember { mutableStateOf(false) }
    var pendingAutoFreeDeploy by remember { mutableStateOf(false) }
    var pendingAutoApkBuilder by remember { mutableStateOf(false) }
    var pendingAutoIosBuilder by remember { mutableStateOf(false) }
    var speakingMessageId by remember { mutableStateOf<Long?>(null) }
    var wfSpeakingMsgId by remember { mutableStateOf<String?>(null) }
    var showMultiModelAdminDialog by remember { mutableStateOf(false) }
    var cameraForWebForgeAi by remember { mutableStateOf(false) }
    var cameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVoiceCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    var postFirstFrameReady by remember { mutableStateOf(false) }
    var handledDeepLinkStr by remember { mutableStateOf<String?>(null) }
    var pendingImportKeystoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingImportKeystoreName by remember { mutableStateOf("") }
    var savedTabRoute by rememberSaveable { mutableStateOf(ROUTE_HOME) }
    var currentRouteForLifecycle by remember { mutableStateOf(ROUTE_HOME) }
    var showDirtyLeaveDialog by remember { mutableStateOf(false) }
    var pendingLeaveTargetRoute by remember { mutableStateOf<String?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val tabHistory = remember { mutableStateListOf<String>() }
    val appScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                Lifecycle.Event.ON_RESUME -> {
                    val cur = viewModel.uiState.value
                    if (cur.settings.monetization.adsEnabled &&
                        !cur.isAppLocked &&
                        cur.activePdfDocument == null &&
                        currentRouteForLifecycle != ROUTE_EDITOR
                    ) {
                        AdsManager.maybeShowAppOpenOnForeground(
                            activity = BiometricAuthHelper.findFragmentActivity(context),
                            config = cur.settings.monetization,
                            isLocked = cur.isAppLocked,
                            hasOpenPdf = cur.activePdfDocument != null,
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(
        state.settings.biometricLockEnabled,
        state.settings.inactivityLockMinutes,
        state.isAppLocked,
    ) {
        if (!state.settings.biometricLockEnabled || state.settings.inactivityLockMinutes <= 0 || state.isAppLocked) {
            return@LaunchedEffect
        }
        while (true) {
            delay(10_000L)
            viewModel.checkForegroundInactivity()
        }
    }

    LaunchedEffect(Unit) {
        // Wait until first UI frame is rendered before initializing optional Firebase/AppCheck/TTS.
        withFrameNanos { }
        postFirstFrameReady = true
        delay(250L)
        withContext(Dispatchers.IO) {
            runCatching { configureAppCheck(context.applicationContext, launchIntent) }
        }
    }

    LaunchedEffect(postFirstFrameReady, state.settings.monetization) {
        if (postFirstFrameReady && state.settings.monetization.adsEnabled) {
            AdsManager.initializeIfNeeded(context.applicationContext, state.settings.monetization)
        }
    }

    DisposableEffect(context, postFirstFrameReady) {
        if (!postFirstFrameReady) return@DisposableEffect onDispose { }
        var createdTts: TextToSpeech? = null
        runCatching {
            createdTts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    createdTts?.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit
                            override fun onDone(utteranceId: String?) {
                                speakingMessageId = null
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                speakingMessageId = null
                            }
                        },
                    )
                }
            }
            ttsInstance = createdTts
        }
        onDispose {
            runCatching {
                createdTts?.stop()
                createdTts?.shutdown()
            }
            ttsInstance = null
        }
    }

    val authUser by remember(postFirstFrameReady) {
        if (postFirstFrameReady) {
            runCatching { GoogleAuthHelper.authStateFlow() }.getOrElse { flowOf(null) }
        } else {
            flowOf(null)
        }
    }.collectAsStateWithLifecycle(initialValue = null)

    val adminRepo = remember(context, postFirstFrameReady) {
        if (postFirstFrameReady) {
            runCatching { AdminConfigRepository(context.applicationContext) }.getOrNull()
        } else {
            null
        }
    }

    LaunchedEffect(postFirstFrameReady, authUser?.uid) {
        if (!postFirstFrameReady) return@LaunchedEffect
        val repo = adminRepo ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching { repo.syncSignedInPublicRuntime(context.applicationContext) }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.importFileFromUri(uri) },
    )

    val attachAssetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.addAssetFromUri(uri) },
    )

    val attachImageAssetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) viewModel.addAssetFromUri(uri, "images") },
    )

    val attachFontAssetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.addAssetFromUri(uri, "fonts") },
    )

    val attachPdfAssetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.addAssetFromUri(uri, "docs") },
    )

    val openDevicePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.openExternalPdfUri(uri) },
    )

    val pickKeystoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                appScope.launch {
                    val loaded = withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            if (bytes != null && bytes.isNotEmpty()) {
                                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "keystore.jks"
                                bytes to name
                            } else null
                        }.getOrNull()
                    }
                    if (loaded != null) {
                        pendingImportKeystoreBytes = loaded.first
                        pendingImportKeystoreName = loaded.second
                    } else {
                        viewModel.emitMessage(
                            if (state.settings.language.isRtl) "تعذر قراءة ملف التوقيع" else "Unable to read keystore file",
                        )
                    }
                }
            }
        },
    )

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.importBackupFromUri(uri) },
    )

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
        onResult = { uri ->
            val payload = pendingSafSave
            pendingSafSave = null
            if (uri != null && payload != null) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.bytes)
                    }
                }.onSuccess {
                    viewModel.emitMessage(strings.exportedSuccess)
                    AdsManager.recordMajorActionAndMaybeShowInterstitial(
                        activity = BiometricAuthHelper.findFragmentActivity(context),
                        config = state.settings.monetization,
                        route = currentRouteForLifecycle,
                        hasOpenPdf = state.activePdfDocument != null,
                        isLocked = state.isAppLocked,
                    )
                }.onFailure { err ->
                    viewModel.emitMessage(err.localizedMessage ?: "Export failed")
                }
            }
        },
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) viewModel.setCustomIconFromUri(uri) },
    )

    val webpPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) viewModel.compressImageUriToWebP(uri, pendingWebPQuality) },
    )

    val aiVisionPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) viewModel.attachVisionImageFromUri(uri) },
    )

    val wfGalleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) viewModel.webForgeAi.attachImageFromUri(uri) },
    )

    val wfDocPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.webForgeAi.attachDocumentFromUri(uri) },
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val target = cameraCaptureUri
            val forWfAi = cameraForWebForgeAi
            cameraForWebForgeAi = false
            if (success && target != null) {
                if (forWfAi) {
                    viewModel.webForgeAi.attachImageFromUri(target)
                } else {
                    viewModel.attachVisionImageFromUri(target)
                }
            }
        },
    )

    val chatDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.attachDocumentFromUri(uri) },
    )

    val screenshotToHtmlPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) viewModel.screenshotToHtmlWithAi(uri) },
    )

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.inspectApkUri(uri) },
    )

    val apkScreenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5),
        onResult = { uris -> if (uris.isNotEmpty()) viewModel.attachApkScreenshots(uris) },
    )

    val generatedAppPdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) viewModel.importPdfIntoGeneratedProject(uri) },
    )

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                pendingVoiceCallback?.invoke(spoken)
            }
            pendingVoiceCallback = null
        },
    )

    fun launchCameraCapture() {
        runCatching {
            val camDir = File(context.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(camDir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            cameraCaptureUri = uri
            viewModel.suppressNextBackgroundLock()
            cameraLauncher.launch(uri)
        }.onFailure {
            viewModel.emitMessage(
                if (state.settings.language.isRtl) "تعذر فتح تطبيق الكاميرا." else "Unable to launch camera.",
            )
        }
    }

    fun launchVoiceInput(onText: (String) -> Unit) {
        pendingVoiceCallback = onText
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (state.settings.language.isRtl) "ar-SA" else Locale.getDefault().toLanguageTag(),
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (state.settings.language.isRtl) "تحدث الآن..." else "Speak now...",
            )
        }
        runCatching {
            viewModel.suppressNextBackgroundLock()
            voiceInputLauncher.launch(intent)
        }.onFailure {
            pendingVoiceCallback = null
            viewModel.emitMessage(
                if (state.settings.language.isRtl) "الإدخال الصوتي غير مدعوم على هذا الجهاز." else "Voice recognition unavailable.",
            )
        }
    }

    fun toggleReadAloud(messageId: Long, text: String) {
        val tts = ttsInstance
        if (tts == null) {
            viewModel.emitMessage(
                if (state.settings.language.isRtl) "محرك النطق غير متوفر." else "Text-to-speech unavailable.",
            )
            return
        }
        if (speakingMessageId == messageId) {
            runCatching { tts.stop() }
            speakingMessageId = null
            return
        }
        val cleanText = text
            .replace(Regex("""```[\s\S]*?```"""), "")
            .replace(Regex("""[#*`>]"""), " ")
            .trim()
        if (cleanText.isBlank()) return
        runCatching {
            tts.language = state.settings.language.toJavaLocale()
            speakingMessageId = messageId
            tts.speak(cleanText.take(3500), TextToSpeech.QUEUE_FLUSH, null, "msg_$messageId")
        }.onFailure {
            speakingMessageId = null
        }
    }

    fun toggleWfReadAloud(messageId: String, text: String) {
        val tts = ttsInstance ?: return
        if (wfSpeakingMsgId == messageId) {
            runCatching { tts.stop() }
            wfSpeakingMsgId = null
            return
        }
        val cleanText = text
            .replace(Regex("""```[\s\S]*?```"""), "")
            .replace(Regex("""[#*`>]"""), " ")
            .trim()
        if (cleanText.isBlank()) return
        runCatching {
            tts.language = state.settings.language.toJavaLocale()
            wfSpeakingMsgId = messageId
            tts.speak(cleanText.take(3500), TextToSpeech.QUEUE_FLUSH, null, "wf_$messageId")
        }.onFailure {
            wfSpeakingMsgId = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.ShowUndoDelete -> {
                    val res = snackbarHostState.showSnackbar(
                        message = event.text,
                        actionLabel = event.actionLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        if (event.projectIds.isNotEmpty()) {
                            viewModel.restoreTrashedProjects(event.projectIds)
                        } else if (event.projectId > 0L) {
                            viewModel.restoreTrashedProject(event.projectId)
                        }
                    }
                }
                is UiEvent.SaveBytesToSaf -> {
                    pendingSafSave = event
                    viewModel.suppressNextBackgroundLock()
                    createDocumentLauncher.launch(event.suggestedName)
                }
                is UiEvent.ShareFile -> {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        event.file,
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    viewModel.suppressNextBackgroundLock()
                    context.startActivity(Intent.createChooser(shareIntent, event.chooserTitle))
                }
            }
        }
    }

    WebForgeTheme(
        themeMode = state.settings.themeMode,
        accentPresetIndex = state.settings.accentPresetIndex,
        customAccentArgb = state.settings.customAccentArgb,
        useDynamicColor = state.settings.useDynamicColor,
        appFontScale = state.settings.appFontScale,
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides layoutDirection,
            LocalStrings provides strings,
        ) {
            if (!state.isSecurityReady) {
                SecuritySplashShield()
                return@CompositionLocalProvider
            }

            if (!state.settings.hasCompletedOnboarding) {
                OnboardingScreen(
                    isRtl = state.settings.language.isRtl,
                    onComplete = viewModel::completeOnboarding,
                )
                return@CompositionLocalProvider
            }

            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: savedTabRoute
            LaunchedEffect(currentRoute) {
                savedTabRoute = currentRoute
                currentRouteForLifecycle = currentRoute
            }

            val tabs = listOf(
                NavTab(ROUTE_HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
                NavTab(ROUTE_EDITOR, strings.navEditor, Icons.Rounded.Code, Icons.Outlined.Code, "nav_editor"),
                NavTab(ROUTE_PREVIEW, strings.navPreview, Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle, "nav_preview"),
                NavTab(ROUTE_EXPORT, strings.navExport, Icons.Rounded.RocketLaunch, Icons.Outlined.RocketLaunch, "nav_export"),
                NavTab(ROUTE_PROJECTS, strings.navProjects, Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy, "nav_projects"),
            )

            fun navigateToTab(route: String, pushHistory: Boolean = true) {
                if (pushHistory && route != currentRoute) {
                    if (tabHistory.lastOrNull() != currentRoute) {
                        tabHistory.add(currentRoute)
                        if (tabHistory.size > 10) tabHistory.removeAt(0)
                    }
                }
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BackHandler(
                enabled = !showTemplatesSheet &&
                    !showFileManagerSheet &&
                    !showUrlGithubDialog &&
                    !showAiStudioSheet &&
                    !showFullGeminiChat &&
                    !showOfflineHistorySheet &&
                    !showToolsHubSheet &&
                    !showProToolkitSheet &&
                    !showVisualBuilderDialog &&
                    !showConversionCenterSheet &&
                    !showDevToolboxSheet &&
                    !showPreviewQrDialog &&
                    !showDirtyLeaveDialog &&
                    !showMultiModelAdminDialog &&
                    state.generatedAppSettingsTarget == null &&
                    state.pendingExportConfirmation == null &&
                    pendingImportKeystoreBytes == null &&
                    state.activePdfDocument == null &&
                    state.openWithPdfDocument == null,
            ) {
                when {
                    currentRoute == ROUTE_EDITOR && state.isProjectDirty -> {
                        pendingLeaveTargetRoute = tabHistory.removeLastOrNull() ?: ROUTE_HOME
                        showDirtyLeaveDialog = true
                    }
                    currentRoute != ROUTE_HOME -> {
                        val prev = tabHistory.removeLastOrNull() ?: ROUTE_HOME
                        navigateToTab(prev, pushHistory = false)
                    }
                    else -> {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressMs <= 2000L) {
                            BiometricAuthHelper.findFragmentActivity(context)?.finish()
                        } else {
                            lastBackPressMs = now
                            viewModel.emitMessage(
                                if (state.settings.language.isRtl) "اضغط رجوع مرة أخرى للخروج من التطبيق"
                                else "Press back again to exit",
                            )
                        }
                    }
                }
            }

            LaunchedEffect(launchIntent) {
                val data = launchIntent?.data ?: return@LaunchedEffect
                val raw = data.toString()
                if (raw == handledDeepLinkStr) return@LaunchedEffect
                if (!data.getQueryParameter("wf_import").isNullOrBlank()) {
                    handledDeepLinkStr = raw
                    viewModel.importProjectFromShareUri(data)
                    navigateToTab(ROUTE_EDITOR)
                }
            }

            val ext = LocalWebForgeColors.current
            val ambientBackground = if (ext.isAmoled) {
                Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
            } else if (ext.isDark) {
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF120F2E),
                        MaterialTheme.colorScheme.background,
                    ),
                )
            } else {
                Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ambientBackground)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                viewModel.recordUserInteraction()
                            }
                        }
                    },
            ) {
                val useRail = maxWidth >= 680.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useRail && currentRoute != ROUTE_WEBFORGE_AI) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AdBannerSlot(
                                    config = state.settings.monetization,
                                    currentRoute = currentRoute,
                                    hasOpenPdf = state.activePdfDocument != null,
                                    isLocked = state.isAppLocked,
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ext.accent,
                                                selectedTextColor = ext.accent,
                                                indicatorColor = WebForgePrimary.copy(alpha = 0.25f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            modifier = Modifier.testTag(tab.testTag),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding(),
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                tabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = ext.accent,
                                            selectedTextColor = ext.accent,
                                            indicatorColor = WebForgePrimary.copy(alpha = 0.25f),
                                        ),
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                                val aiSelected = currentRoute == ROUTE_WEBFORGE_AI
                                NavigationRailItem(
                                    selected = aiSelected,
                                    onClick = { navigateToTab(ROUTE_WEBFORGE_AI) },
                                    icon = {
                                        Icon(
                                            imageVector = if (aiSelected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                            contentDescription = strings.webforgeAiTitle,
                                        )
                                    },
                                    label = { Text(strings.webforgeAiTitle) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ext.accent,
                                        selectedTextColor = ext.accent,
                                        indicatorColor = WebForgePrimary.copy(alpha = 0.25f),
                                    ),
                                    modifier = Modifier.testTag("nav_rail_webforge_ai"),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (currentRoute != ROUTE_WEBFORGE_AI) {
                                WebForgeTopBar(
                                    projectName = state.projectName,
                                    isOffline = state.isEffectiveOffline,
                                    onLogoClick = { navigateToTab(ROUTE_HOME) },
                                    onOpenWebForgeAi = { navigateToTab(ROUTE_WEBFORGE_AI) },
                                    isWebForgeAiActive = currentRoute == ROUTE_WEBFORGE_AI,
                                )
                            }

                            AnimatedVisibility(visible = state.isEffectiveOffline) {
                                OfflineModeBanner(
                                    pendingCount = pendingAiRequests.size,
                                    cachedCount = cachedAiResponses.size,
                                    onOpenOfflineCache = {
                                        offlineHistoryInitialTab = if (pendingAiRequests.isNotEmpty()) 0 else 1
                                        showOfflineHistorySheet = true
                                    },
                                )
                            }

                            NavHost(
                                navController = navController,
                                startDestination = savedTabRoute,
                                enterTransition = { fadeIn() },
                                exitTransition = { fadeOut() },
                                modifier = Modifier.weight(1f),
                            ) {
                                composable(ROUTE_HOME) {
                                    HomeScreen(
                                        state = state,
                                        savedProjects = savedProjects,
                                        onNewBlankProject = {
                                            viewModel.createBlankNewProject()
                                            navigateToTab(ROUTE_EDITOR)
                                        },
                                        onContinueEditor = { navigateToTab(ROUTE_EDITOR) },
                                        onPublishFreeClick = {
                                            pendingAutoFreeDeploy = true
                                            navigateToTab(ROUTE_EXPORT)
                                        },
                                        onOpenApkBuilder = {
                                            pendingAutoApkBuilder = true
                                            navigateToTab(ROUTE_EXPORT)
                                        },
                                        onOpenIosBuilder = {
                                            pendingAutoIosBuilder = true
                                            navigateToTab(ROUTE_EXPORT)
                                        },
                                        onOpenProjects = { navigateToTab(ROUTE_PROJECTS) },
                                        onOpenTemplates = { showTemplatesSheet = true },
                                        onOpenToolsHub = { showToolsHubSheet = true },
                                        onOpenAiStudio = { prompt ->
                                            aiInitialPrompt = prompt
                                            showAiStudioSheet = true
                                        },
                                        onOpenImportDialog = { showUrlGithubDialog = true },
                                        onReopenProject = { id ->
                                            viewModel.reopenProject(id)
                                            navigateToTab(ROUTE_EDITOR)
                                        },
                                        onOpenVisualBuilder = { showVisualBuilderDialog = true },
                                        onOpenConversionCenter = { tab ->
                                            conversionCenterInitialTab = tab
                                            showConversionCenterSheet = true
                                        },
                                        onOpenDevToolbox = { showDevToolboxSheet = true },
                                        onOpenUrl = { url ->
                                            viewModel.suppressNextBackgroundLock()
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                                        },
                                        onOpenWebForgeAi = { navigateToTab(ROUTE_WEBFORGE_AI) },
                                    )
                                }

                                composable(ROUTE_EDITOR) {
                                    EditorScreen(
                                        state = state,
                                        onProjectNameChange = viewModel::updateProjectName,
                                        onCodeChange = { code -> viewModel.updateCode(code, recordUndo = true) },
                                        onUndo = viewModel::undoCode,
                                        onRedo = viewModel::redoCode,
                                        onSelectAssetTab = viewModel::selectAssetTab,
                                        onOpenFileManager = { showFileManagerSheet = true },
                                        onOpenTemplates = { showTemplatesSheet = true },
                                        onOpenUrlGithubImport = { showUrlGithubDialog = true },
                                        onOpenAiStudio = {
                                            aiInitialPrompt = null
                                            showAiStudioSheet = true
                                        },
                                        onOpenWebForgeAi = { navigateToTab(ROUTE_WEBFORGE_AI) },
                                        onPasteHtml = viewModel::pasteHtml,
                                        onUploadClick = {
                                            viewModel.suppressNextBackgroundLock()
                                            openDocumentLauncher.launch(
                                                arrayOf("text/html", "application/zip", "application/x-zip-compressed", "*/*"),
                                            )
                                        },
                                        onConvertClick = {
                                            viewModel.reloadPreview()
                                            navigateToTab(ROUTE_PREVIEW)
                                        },
                                        onPublishFreeClick = {
                                            pendingAutoFreeDeploy = true
                                            navigateToTab(ROUTE_EXPORT)
                                        },
                                        onFormatClick = viewModel::formatCurrentCode,
                                        onMinifyClick = viewModel::minifyProjectCode,
                                        onFixLinksClick = viewModel::fixRelativeLinks,
                                        onAutoSeoClick = viewModel::injectSeoViewportAndIcon,
                                        onApplyLintFix = viewModel::applyLintFix,
                                        onExpandEmmet = viewModel::expandEmmet,
                                        onLoadStarter = viewModel::createBlankNewProject,
                                        onClearCode = viewModel::clearCode,
                                        onSaveProject = { viewModel.saveCurrentProject(withSnapshot = true) },
                                        onOpenProToolkit = { showProToolkitSheet = true },
                                        onOpenDevToolbox = { showDevToolboxSheet = true },
                                        onConsoleLog = viewModel::appendConsoleLog,
                                        onCopiedFeedback = { viewModel.emitMessage(strings.copiedSuccess) },
                                        onReplaceAllAcrossProject = { find, replace, ignoreCase ->
                                            viewModel.replaceAcrossAllFiles(find, replace, ignoreCase)
                                        },
                                    )
                                }

                                composable(ROUTE_PREVIEW) {
                                    PreviewScreen(
                                        state = state,
                                        onSelectDevice = viewModel::selectDeviceFrame,
                                        onToggleOrientation = viewModel::togglePreviewOrientation,
                                        onReload = viewModel::reloadPreview,
                                        onConsoleLog = viewModel::appendConsoleLog,
                                        onShowQr = { showPreviewQrDialog = true },
                                        onPublishClick = { navigateToTab(ROUTE_EXPORT) },
                                        onCaptureScreenshotToAi = { bmp ->
                                            viewModel.attachPreviewBitmap(bmp)
                                            showFullGeminiChat = true
                                        },
                                        onFixConsoleErrorsWithAi = { bmp ->
                                            viewModel.fixConsoleErrorsWithAi(bmp)
                                            showFullGeminiChat = true
                                        },
                                        onOpenPdfAsset = { path -> viewModel.openPdfAsset(path) },
                                    )
                                }

                                composable(ROUTE_EXPORT) {
                                    ExportScreen(
                                        state = state,
                                        autoOpenFreeDeploy = pendingAutoFreeDeploy,
                                        onConsumeAutoOpenFreeDeploy = { pendingAutoFreeDeploy = false },
                                        autoOpenApkBuilder = pendingAutoApkBuilder,
                                        onConsumeAutoOpenApkBuilder = { pendingAutoApkBuilder = false },
                                        autoOpenIosBuilder = pendingAutoIosBuilder,
                                        onConsumeAutoOpenIosBuilder = { pendingAutoIosBuilder = false },
                                        onPublishFreeNow = viewModel::publishFreeWithoutToken,
                                        onExportWebsiteZip = viewModel::requestExportWebsiteZip,
                                        onExportSingleHtml = viewModel::requestExportSingleHtml,
                                        onBuildDirectApk = viewModel::requestBuildDirectApk,
                                        onExportAndroidZip = viewModel::requestExportAndroidWebViewProject,
                                        onExportKeystoreGuide = viewModel::exportKeystoreGuideZip,
                                        onExportIosIpa = viewModel::requestExportIosIpa,
                                        onExportIosWebClip = viewModel::requestExportIosWebClip,
                                        onExportIosZip = viewModel::requestExportIosCapacitorZip,
                                        onExportElectronZip = viewModel::requestExportElectronDesktopZip,
                                        onExportStorePack = viewModel::exportStorePackZip,
                                        onExportQrPng = viewModel::exportQrPng,
                                        onInjectPwa = viewModel::injectPwaSupport,
                                        onDeploy = viewModel::deployWebsite,
                                        onResetDeployState = viewModel::resetDeployState,
                                        onUpdateAppConfig = viewModel::updateAppConfig,
                                        onUpdateSiteName = viewModel::updateProjectName,
                                        onAutoDetectIdentity = { viewModel.autoDetectIdentityFromCode() },
                                        onSuggestIdentityWithAi = { viewModel.suggestIdentityWithAi() },
                                        onGenerateAiIcon = { viewModel.generateAiAppIcon(autoApply = true) },
                                        onOpenAiIdentityStudio = {
                                            aiInitialPrompt = null
                                            showAiStudioSheet = true
                                        },
                                        onCheckSubdomains = viewModel::checkAllTenSubdomains,
                                        onPickCustomIcon = {
                                            viewModel.suppressNextBackgroundLock()
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                        onResetDefaultIcon = viewModel::resetDefaultIcon,
                                        onFixReadiness = viewModel::applyReadinessFix,
                                        onFixAllReadiness = viewModel::applyAllReadinessFixes,
                                        onPickKeystoreFile = {
                                            viewModel.suppressNextBackgroundLock()
                                            pickKeystoreLauncher.launch(arrayOf("*/*"))
                                        },
                                        onGenerateNewJks = viewModel::generateCustomJks,
                                        onToggleCustomSigning = viewModel::toggleUseCustomSigning,
                                        onClearCustomKeystore = viewModel::clearCustomKeystore,
                                        onExportCustomJks = viewModel::exportCustomJks,
                                        onStatusMessage = viewModel::emitMessage,
                                        onInjectWebAdIntoProject = viewModel::injectWebAdIntoProjectHtml,
                                        onSyncGlobalAds = viewModel::syncProjectAdsFromGlobal,
                                        onSaveAdsToGlobal = viewModel::saveProjectAdsToGlobal,
                                        onExplainBuildError = viewModel::explainBuildErrorWithAi,
                                        onClearBuildError = viewModel::clearLastBuildError,
                                        onOpenGeneratedAppSettings = { viewModel.openGeneratedAppSettings() },
                                        onOpenUrl = { url ->
                                            viewModel.suppressNextBackgroundLock()
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                                        },
                                        onCopiedFeedback = { viewModel.emitMessage(strings.copiedSuccess) },
                                    )
                                }

                                composable(ROUTE_PROJECTS) {
                                    ProjectsSettingsScreen(
                                        state = state,
                                        savedProjects = savedProjects,
                                        trashedProjects = trashedProjects,
                                        historySnapshots = historySnapshots,
                                        pendingOfflineCount = pendingAiRequests.size,
                                        cachedOfflineCount = cachedAiResponses.size,
                                        projectActions = ProjectListActions(
                                            onNewProject = {
                                                viewModel.createBlankNewProject()
                                                navigateToTab(ROUTE_EDITOR)
                                            },
                                            onOpenAppImporter = {
                                                conversionCenterInitialTab = 0
                                                showConversionCenterSheet = true
                                            },
                                            onSaveProjectNow = { viewModel.saveCurrentProject(withSnapshot = false) },
                                            onSaveSnapshot = { viewModel.saveCurrentProject(withSnapshot = true) },
                                            onReopenProject = { id ->
                                                viewModel.reopenProject(id)
                                                navigateToTab(ROUTE_EDITOR)
                                            },
                                            onRenameProject = viewModel::renameProject,
                                            onToggleFavorite = viewModel::toggleFavoriteProject,
                                            onDuplicateProject = viewModel::duplicateProject,
                                            onDeleteProject = viewModel::softDeleteProject,
                                            onDeleteProjects = viewModel::softDeleteProjects,
                                            onRestoreTrashedProject = viewModel::restoreTrashedProject,
                                            onPermanentDeleteProject = viewModel::permanentlyDeleteProject,
                                            onEmptyTrash = viewModel::emptyTrash,
                                            onRestoreSnapshot = { snapId ->
                                                viewModel.restoreSnapshot(snapId)
                                                navigateToTab(ROUTE_EDITOR)
                                            },
                                            onExportBackup = { save -> viewModel.exportFullBackup(save, asZip = false) },
                                            onExportBackupZip = { save -> viewModel.exportFullBackup(save, asZip = true) },
                                            onExportSelectedZip = { ids -> viewModel.exportSelectedProjectsZip(ids, saveViaSaf = false) },
                                            onImportBackup = {
                                                viewModel.suppressNextBackgroundLock()
                                                importBackupLauncher.launch(
                                                    arrayOf("application/zip", "application/json", "*/*"),
                                                )
                                            },
                                            onOpenDevicePdf = {
                                                viewModel.suppressNextBackgroundLock()
                                                openDevicePdfLauncher.launch(arrayOf("application/pdf"))
                                            },
                                            onOpenRecentPdf = viewModel::openRecentPdf,
                                            onClearRecentPdfs = viewModel::clearRecentPdfs,
                                            onShareProjectZip = { pid -> viewModel.shareSingleProjectZip(pid, saveViaSaf = false) },
                                            onCopyProjectShareLink = { pid ->
                                                viewModel.copySingleProjectShareLink(pid) { link ->
                                                    clipboard.setText(AnnotatedString(link))
                                                    viewModel.emitMessage(strings.copiedSuccess)
                                                }
                                            },
                                            onLoadSnapshotDiff = viewModel::loadSnapshotDiff,
                                        ),
                                        settingsActions = ProjectSettingsActions(
                                            onOpenOfflineHistory = { tab ->
                                                offlineHistoryInitialTab = tab
                                                showOfflineHistorySheet = true
                                            },
                                            onLanguageChange = viewModel::setLanguage,
                                            onThemeModeChange = viewModel::setThemeMode,
                                            onAccentPresetChange = viewModel::setAccentPresetIndex,
                                            onCustomAccentChange = viewModel::setCustomAccentArgb,
                                            onDynamicColorChange = viewModel::setUseDynamicColor,
                                            onAppFontScaleChange = viewModel::setAppFontScale,
                                            onEditorFontSizeChange = viewModel::setEditorFontSize,
                                            onEditorThemeChange = viewModel::setEditorTheme,
                                            onAutoSaveChange = viewModel::setAutoSave,
                                            onOfflineModeChange = viewModel::setOfflineMode,
                                            onDefaultPdfViewerChange = viewModel::setDefaultPdfViewerPackage,
                                            onSetMonetizationConfig = viewModel::setMonetizationConfig,
                                            onInjectWebAdIntoProject = viewModel::injectWebAdIntoProjectHtml,
                                            onSetBuildDefaults = viewModel::setBuildDefaults,
                                            onSetBiometricLockEnabled = viewModel::setBiometricLockEnabled,
                                            onSetLockOnBackground = viewModel::setLockOnBackground,
                                            onSetInactivityLockMinutes = viewModel::setInactivityLockMinutes,
                                            onSetAllowDeviceCredential = viewModel::setAllowDeviceCredentialFallback,
                                            onSaveBackupPin = viewModel::saveBackupPin,
                                            onRemoveBackupPin = viewModel::removeBackupPin,
                                            onVerifyBackupPinOnly = viewModel::verifyBackupPinOnly,
                                            onBiometricPromptActiveChanged = viewModel::setBiometricPromptActive,
                                            onLockAppNow = viewModel::lockAppNow,
                                            onOpenDeviceSecuritySettings = {
                                                viewModel.suppressNextBackgroundLock()
                                                BiometricAuthHelper.openBiometricEnrollSettings(context)
                                            },
                                            onClearTokens = viewModel::clearSavedTokens,
                                            onClearAllData = viewModel::clearAllData,
                                            onReopenOnboarding = viewModel::reopenOnboarding,
                                            onOpenGeneratedAppSettings = viewModel::openGeneratedAppSettings,
                                            onNotifyMessage = viewModel::emitMessage,
                                            onOpenUrl = { url ->
                                                viewModel.suppressNextBackgroundLock()
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                                            },
                                            onOpenMultiModelAdmin = { showMultiModelAdminDialog = true },
                                        ),
                                    )
                                }

                                composable(ROUTE_WEBFORGE_AI) {
                                    val isRtl = state.settings.language.isRtl
                                    val wfActions = remember(viewModel, isRtl, credentialManager) {
                                        WebForgeAiScreenActions(
                                            onBack = {
                                                val prev = tabHistory.removeLastOrNull() ?: ROUTE_HOME
                                                navigateToTab(prev, pushHistory = false)
                                            },
                                            onSignInGoogle = {
                                                GoogleAuthHelper.onGoogleSignInClicked(
                                                    context = context,
                                                    credentialManager = credentialManager,
                                                    onAuthSuccess = {
                                                        viewModel.emitMessage(strings.savedSuccess)
                                                    },
                                                    onAuthError = { msg -> viewModel.emitMessage(msg) },
                                                    scope = appScope,
                                                    onAuthCancelled = {},
                                                )
                                            },
                                            onSelectProvider = viewModel.webForgeAi::selectProvider,
                                            onSelectModel = viewModel.webForgeAi::selectModel,
                                            onSelectMode = viewModel.webForgeAi::selectMode,
                                            onDismissSwitchNotice = viewModel.webForgeAi::dismissSwitchNotice,
                                            onNewConversation = {
                                                viewModel.webForgeAi.createNewConversation(strings.webforgeAiTitle)
                                            },
                                            onSelectConversation = viewModel.webForgeAi::selectConversation,
                                            onRenameConversation = viewModel.webForgeAi::renameConversation,
                                            onDeleteConversation = viewModel.webForgeAi::deleteConversation,
                                            onAttachActiveProject = viewModel.webForgeAi::attachActiveWorkspaceProject,
                                            onAttachSavedProject = { pid, pname ->
                                                viewModel.webForgeAi.attachProject(pid, pname)
                                            },
                                            onDetachProject = viewModel.webForgeAi::detachProject,
                                            onSendMessage = { prompt ->
                                                viewModel.webForgeAi.sendMessage(prompt, isRtl)
                                            },
                                            onStopGeneration = viewModel.webForgeAi::stopGeneration,
                                            onRetryLast = { viewModel.webForgeAi.retryLastMessage(isRtl) },
                                            onRegenerateLast = { viewModel.webForgeAi.regenerateLastAssistantTurn(isRtl) },
                                            onPickGalleryImage = {
                                                viewModel.suppressNextBackgroundLock()
                                                wfGalleryPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            onTakeCameraPhoto = {
                                                cameraForWebForgeAi = true
                                                launchCameraCapture()
                                            },
                                            onPickDocument = {
                                                viewModel.suppressNextBackgroundLock()
                                                wfDocPickerLauncher.launch(arrayOf("*/*"))
                                            },
                                            onStartVoiceInput = ::launchVoiceInput,
                                            onClearAttachments = viewModel.webForgeAi::clearPendingAttachments,
                                            onCopyText = { txt ->
                                                clipboard.setText(AnnotatedString(txt))
                                                viewModel.emitMessage(strings.copiedSuccess)
                                            },
                                            onSaveCodeSnippet = { lang, code ->
                                                val extName = when (lang.lowercase(Locale.US)) {
                                                    "html", "htm" -> "html"
                                                    "css" -> "css"
                                                    "javascript", "js" -> "js"
                                                    "json" -> "json"
                                                    "kotlin", "kt" -> "kt"
                                                    else -> "txt"
                                                }
                                                viewModel.saveToolboxAssetFile(
                                                    path = "ai_snippet_${System.currentTimeMillis() % 10000}.$extName",
                                                    mimeType = "text/plain",
                                                    content = code,
                                                )
                                            },
                                            onToggleReadAloud = ::toggleWfReadAloud,
                                            onComputeDiffs = viewModel.webForgeAi::computePatchDiffs,
                                            onApplyPatches = { patches, deletes ->
                                                viewModel.webForgeAi.applyProgrammerPatches(
                                                    patches = patches,
                                                    deletePaths = deletes,
                                                    confirmedDeletes = deletes.isNotEmpty(),
                                                    preferArabic = isRtl,
                                                )
                                            },
                                            onRollbackLastPatch = {
                                                viewModel.webForgeAi.rollbackLastPatch(isRtl)
                                            },
                                            onOpenAdminDashboard = { showMultiModelAdminDialog = true },
                                            onRefreshWorkerStatus = viewModel.webForgeAi::refreshOpenRouterStatus,
                                        )
                                    }
                                    WebForgeAiScreen(
                                        state = wfAiState,
                                        activeProjectName = state.projectName,
                                        activeProjectHtml = state.htmlContent,
                                        savedProjects = savedProjects,
                                        hasPrePatchBackup = wfAiBackup != null,
                                        speakingMessageId = wfSpeakingMsgId,
                                        actions = wfActions,
                                    )
                                }
                            }

                            if (useRail) {
                                AdBannerSlot(
                                    config = state.settings.monetization,
                                    currentRoute = currentRoute,
                                    hasOpenPdf = state.activePdfDocument != null,
                                    isLocked = state.isAppLocked,
                                )
                            }
                        }
                    }
                }
            }

            if (showTemplatesSheet) {
                TemplatesBrowserSheet(
                    isRtl = state.settings.language.isRtl,
                    onSelectTemplate = { tpl ->
                        viewModel.applyTemplate(tpl)
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onDismiss = { showTemplatesSheet = false },
                )
            }

            if (showFileManagerSheet) {
                FileManagerSheet(
                    assets = state.assets,
                    selectedPath = state.selectedAssetPath,
                    unusedAssetPaths = state.unusedAssetPaths,
                    isRtl = state.settings.language.isRtl,
                    onSelectFile = viewModel::selectAssetTab,
                    onCreateFile = viewModel::createProjectFile,
                    onRenameFile = viewModel::renameOrMoveFile,
                    onDeleteFile = viewModel::deleteProjectFile,
                    onAttachLocalFile = {
                        viewModel.suppressNextBackgroundLock()
                        attachAssetLauncher.launch(arrayOf("*/*"))
                    },
                    onAttachImageFile = {
                        viewModel.suppressNextBackgroundLock()
                        attachImageAssetLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onAttachFontFile = {
                        viewModel.suppressNextBackgroundLock()
                        attachFontAssetLauncher.launch(arrayOf("*/*"))
                    },
                    onAttachPdfFile = {
                        viewModel.suppressNextBackgroundLock()
                        attachPdfAssetLauncher.launch(arrayOf("application/pdf"))
                    },
                    onOpenPdfFile = { path -> viewModel.openPdfAsset(path) },
                    onOpenPdfWith = { path -> viewModel.openPdfAsset(path, forceOpenWithSheet = true) },
                    onSharePdfFile = viewModel::sharePdfAsset,
                    onDuplicateFile = viewModel::duplicateProjectAsset,
                    onDetectUnused = viewModel::detectUnusedAssets,
                    onDeleteUnused = viewModel::deleteUnusedAssets,
                    onCompressAssetWebP = { path -> viewModel.compressProjectAssetToWebP(path, 80) },
                    onDismiss = { showFileManagerSheet = false },
                )
            }

            if (showUrlGithubDialog) {
                UrlGithubImportDialog(
                    onImportUrl = { url ->
                        viewModel.importFromUrl(url)
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onImportGitHub = { owner, repo, branch, token ->
                        viewModel.importFromGitHub(owner, repo, branch, token)
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onDismiss = { showUrlGithubDialog = false },
                )
            }

            if (showAiStudioSheet) {
                GeminiAiStudioSheet(
                    initialPrompt = aiInitialPrompt,
                    initialMobileAppMode = true,
                    state = state,
                    coreActions = AiStudioSheetCoreActions(
                        onGenerateSite = { prompt, mobileAppMode ->
                            viewModel.generateSiteFromPrompt(prompt, mobileAppMode)
                        },
                        onQuickAction = viewModel::runAiQuickAction,
                        onPickVisionImage = {
                            viewModel.suppressNextBackgroundLock()
                            aiVisionPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onClearVisionImage = viewModel::clearAttachedVisionImage,
                        onSendChat = { msg, mode -> viewModel.sendAiChatMessage(msg, mode) },
                        onClearChat = viewModel::clearAiChatHistory,
                        onApplyProposedCode = { code ->
                            viewModel.applyAiProposedCode(code)
                            showAiStudioSheet = false
                            navigateToTab(ROUTE_EDITOR)
                        },
                        onApplyAndPreview = { code ->
                            viewModel.applyAiProposedCode(code)
                            viewModel.reloadPreview()
                            showAiStudioSheet = false
                            navigateToTab(ROUTE_PREVIEW)
                        },
                        onApplyAndBuildApk = { code ->
                            viewModel.applyAiProposedCode(code)
                            showAiStudioSheet = false
                            pendingAutoApkBuilder = true
                            navigateToTab(ROUTE_EXPORT)
                        },
                        onApplyFilePatches = { patches ->
                            viewModel.applyFilePatches(patches)
                            showAiStudioSheet = false
                            navigateToTab(ROUTE_EDITOR)
                        },
                        onOpenFullGeminiChat = {
                            showAiStudioSheet = false
                            showFullGeminiChat = true
                        },
                        onOpenOfflineHistory = {
                            offlineHistoryInitialTab = 1
                            showOfflineHistorySheet = true
                        },
                        onStopAi = viewModel::stopAiGeneration,
                        onRetryLastAction = viewModel::retryLastAiAction,
                        onDiscardTask = viewModel::discardAiTask,
                        onCopiedFeedback = { viewModel.emitMessage(strings.copiedSuccess) },
                    ),
                    proActions = AiStudioSheetProActions(
                        onAutoDetectIdentity = { viewModel.autoDetectIdentityFromCode() },
                        onSuggestIdentityWithAi = { hint -> viewModel.suggestIdentityWithAi(hint) },
                        onPinIdentityItem = viewModel::pinIdentityItem,
                        onAutoPickEverything = viewModel::autoPickEverythingWithAi,
                        onGenerateSuffixPackage = { viewModel.generateAutoPackageWithSuffix() },
                        onApplyIdentity = { name, pkg, dom, color, updateHtml ->
                            viewModel.applyIdentitySuggestion(name, pkg, dom, color, updateHtml)
                        },
                        onGenerateAiIcon = { style -> viewModel.generateAiAppIcon(stylePrompt = style, autoApply = false) },
                        onGenerateFourIcons = { style, colorHex, stylePrompt ->
                            viewModel.generateFourAiIcons(style, colorHex, stylePrompt)
                        },
                        onSelectAiIconOption = { idx -> viewModel.selectAiIconOption(idx) },
                        onApplyAiIcon = viewModel::applyGeneratedAiIcon,
                        onExportFullIconPack = { viewModel.exportIconSplashPackZip(saveViaSaf = true) },
                        onApplyFullWebsiteProps = viewModel::applyFullWebsiteProperties,
                        onUndoWebsiteCustomize = viewModel::undoWebsiteHtmlChange,
                        onCheckSubdomains = viewModel::checkAllTenSubdomains,
                        onCustomizeWebsiteWithAi = viewModel::customizeWebsiteWithAi,
                        onRunDeepReview = viewModel::runAiDeepReview,
                        onGeneratePage = viewModel::generatePageWithAi,
                        onPickScreenshotToHtml = {
                            viewModel.suppressNextBackgroundLock()
                            screenshotToHtmlPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onGenerateMarketingCopy = viewModel::generateMarketingCopyWithAi,
                        onGenerateMultiLangLegal = viewModel::generateMultiLangLegalDocs,
                        onAddLegalPageToAssets = viewModel::addGeneratedLegalPageToAssets,
                    ),
                    onDismiss = { showAiStudioSheet = false },
                )
            }

            if (showFullGeminiChat) {
                AiChatFullScreenDialog(
                    conversations = aiConversations,
                    activeConversationId = activeConversationId,
                    chatHistory = state.aiChatHistory,
                    aiTaskState = state.aiTaskState,
                    pendingVisionAttachment = state.pendingVisionAttachment,
                    pendingDocumentAttachment = state.pendingDocumentAttachment,
                    assistantSettings = state.settings.aiAssistantSettings,
                    isOffline = state.isEffectiveOffline,
                    isRtl = state.settings.language.isRtl,
                    speakingMessageId = speakingMessageId,
                    onSelectConversation = viewModel::switchConversation,
                    onNewConversation = viewModel::createNewConversation,
                    onRenameConversation = viewModel::renameConversation,
                    onDeleteConversation = viewModel::deleteConversation,
                    onClearAllConversations = viewModel::clearAllConversations,
                    onClearCurrentChat = viewModel::clearAiChatHistory,
                    onUpdateAssistantSettings = viewModel::updateAiAssistantSettings,
                    onSendChat = { msg, mode -> viewModel.sendAiChatMessage(msg, mode) },
                    onStopGeneration = viewModel::stopAiGeneration,
                    onRegenerateLast = viewModel::regenerateLastAiMessage,
                    onEditAndResend = viewModel::editAndResendChatMessage,
                    onRetryLast = viewModel::retryLastAiAction,
                    onPickGalleryImage = {
                        viewModel.suppressNextBackgroundLock()
                        aiVisionPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onTakeCameraPhoto = ::launchCameraCapture,
                    onPickDocument = {
                        viewModel.suppressNextBackgroundLock()
                        chatDocumentLauncher.launch(arrayOf("*/*"))
                    },
                    onStartVoiceInput = ::launchVoiceInput,
                    onClearAttachments = viewModel::clearAllChatAttachments,
                    onApplyProposedCode = { code ->
                        viewModel.applyAiProposedCode(code)
                        showFullGeminiChat = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onApplyAndPreview = { code ->
                        viewModel.applyAiProposedCode(code)
                        viewModel.reloadPreview()
                        showFullGeminiChat = false
                        navigateToTab(ROUTE_PREVIEW)
                    },
                    onApplyFilePatches = { patches ->
                        viewModel.applyFilePatches(patches)
                        showFullGeminiChat = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onToggleReadAloud = ::toggleReadAloud,
                    onCopiedFeedback = { viewModel.emitMessage(strings.copiedSuccess) },
                    onDismiss = {
                        runCatching { ttsInstance?.stop() }
                        speakingMessageId = null
                        showFullGeminiChat = false
                    },
                )
            }

            if (showOfflineHistorySheet) {
                AiOfflineHistorySheet(
                    pendingRequests = pendingAiRequests,
                    cachedResponses = cachedAiResponses,
                    isOffline = state.isEffectiveOffline,
                    initialTab = offlineHistoryInitialTab,
                    onSyncNow = viewModel::syncPendingAiRequestsNow,
                    onDeletePending = viewModel::deletePendingAiRequest,
                    onClearCache = viewModel::clearCachedAiResponses,
                    onApplyCachedCode = { item ->
                        viewModel.applyCachedAiResponse(item)
                        showOfflineHistorySheet = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onCopiedFeedback = { viewModel.emitMessage(strings.copiedSuccess) },
                    onDismiss = { showOfflineHistorySheet = false },
                )
            }

            if (showToolsHubSheet) {
                ToolsHubSheet(
                    isRtl = state.settings.language.isRtl,
                    auditReport = state.auditReport,
                    lastWebPResult = state.lastWebPResult,
                    isFixingAuditWithAi = state.isFixingAuditWithAi,
                    onRunAudit = viewModel::runSiteAudit,
                    onFixAuditWithAi = viewModel::fixAuditIssuesWithAi,
                    onPickImageForWebP = { quality ->
                        pendingWebPQuality = quality
                        viewModel.suppressNextBackgroundLock()
                        webpPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onAddWebPToAssets = viewModel::addLastWebPToProjectAssets,
                    onExportIconSplashPack = viewModel::exportIconSplashPackZip,
                    onExportSingleHtml = viewModel::requestExportSingleHtml,
                    onInjectTrackingAndCookies = viewModel::injectTrackingAndCookies,
                    onOpenProToolkit = { showProToolkitSheet = true },
                    onDismiss = { showToolsHubSheet = false },
                )
            }

            if (showProToolkitSheet) {
                ProToolkitSheet(
                    isRtl = state.settings.language.isRtl,
                    assets = state.assets,
                    enabledPlugins = state.settings.enabledPlugins,
                    onTogglePlugin = viewModel::togglePlugin,
                    onApplyPluginsToProject = viewModel::applyEnabledPluginsToProject,
                    onInsertCssBlock = viewModel::insertCssIntoProject,
                    onInsertHtmlComponent = viewModel::insertHtmlComponentIntoProject,
                    onInsertSvgIcon = viewModel::insertHtmlComponentIntoProject,
                    onImportFontFile = {
                        viewModel.suppressNextBackgroundLock()
                        attachFontAssetLauncher.launch(arrayOf("*/*"))
                    },
                    onInsertFontFaceCss = viewModel::insertCssIntoProject,
                    onDismiss = { showProToolkitSheet = false },
                )
            }

            if (showDirtyLeaveDialog) {
                val isAr = state.settings.language.isRtl
                AlertDialog(
                    onDismissRequest = { showDirtyLeaveDialog = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = {
                        Text(
                            text = if (isAr) "تعديلات غير محفوظة" else "Unsaved Changes",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    text = {
                        Text(
                            if (isAr) "هل تريد حفظ تعديلات المحرر قبل المغادرة؟"
                            else "Save your recent edits before leaving the editor?",
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val target = pendingLeaveTargetRoute ?: ROUTE_HOME
                                showDirtyLeaveDialog = false
                                pendingLeaveTargetRoute = null
                                viewModel.saveCurrentProject(withSnapshot = false)
                                navigateToTab(target, pushHistory = false)
                            },
                            modifier = Modifier.testTag("dirty_save_leave_btn"),
                        ) {
                            Text(if (isAr) "حفظ ومغادرة" else "Save & Leave", fontWeight = FontWeight.Bold, color = ext.accent)
                        }
                    },
                    dismissButton = {
                        Row {
                            TextButton(
                                onClick = {
                                    val target = pendingLeaveTargetRoute ?: ROUTE_HOME
                                    showDirtyLeaveDialog = false
                                    pendingLeaveTargetRoute = null
                                    navigateToTab(target, pushHistory = false)
                                },
                            ) {
                                Text(if (isAr) "تجاهل" else "Discard")
                            }
                            TextButton(onClick = { showDirtyLeaveDialog = false }) {
                                Text(strings.cancel)
                            }
                        }
                    },
                )
            }

            if (showPreviewQrDialog) {
                QrCodeDialog(
                    initialUrl = state.previewDisplayUrl,
                    onCopyUrl = { url ->
                        clipboard.setText(AnnotatedString(url))
                        viewModel.emitMessage(strings.copiedSuccess)
                    },
                    onExportQr = viewModel::exportQrPng,
                    onDismiss = { showPreviewQrDialog = false },
                )
            }

            state.pendingExportConfirmation?.let { pending ->
                ExportPreviewConfirmDialog(
                    pending = pending,
                    isRtl = state.settings.language.isRtl,
                    onConfirm = viewModel::confirmPendingExport,
                    onDismiss = viewModel::dismissPendingExport,
                )
            }

            pendingImportKeystoreBytes?.let { ksBytes ->
                ImportKeystorePasswordDialog(
                    fileName = pendingImportKeystoreName,
                    isRtl = state.settings.language.isRtl,
                    onConfirm = { storePass, alias, keyPass ->
                        pendingImportKeystoreBytes = null
                        viewModel.importCustomKeystoreBytes(ksBytes, storePass, alias, keyPass)
                    },
                    onDismiss = { pendingImportKeystoreBytes = null },
                )
            }

            state.activePdfDocument?.let { activePdf ->
                val savedPage = state.settings.pdfLastPages[activePdf.pdfKey] ?: 0
                PdfReaderDialog(
                    document = activePdf,
                    initialPage = savedPage,
                    isRtl = state.settings.language.isRtl,
                    defaultViewerPackage = state.settings.defaultPdfViewerPackage,
                    onPageChanged = viewModel::savePdfLastPage,
                    onSharePdf = viewModel::sharePdfDocument,
                    onSaveCopyPdf = viewModel::saveCopyPdfDocument,
                    onOpenWithExternal = viewModel::openPdfWithExternalApp,
                    onDismiss = viewModel::dismissPdfReader,
                )
            }

            if (showVisualBuilderDialog) {
                VisualAppBuilderDialog(
                    isRtl = state.settings.language.isRtl,
                    onDismiss = { showVisualBuilderDialog = false },
                    onCreateNewProject = { name, type, html ->
                        viewModel.createProjectFromVisualBuilder(name, type, html)
                        showVisualBuilderDialog = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onApplyToCurrentProject = { name, type, html ->
                        viewModel.applyVisualBuilderToCurrent(name, type, html)
                        showVisualBuilderDialog = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                )
            }

            if (showConversionCenterSheet) {
                val apkActions = remember(viewModel, apkPickerLauncher, apkScreenshotLauncher) {
                    ConversionApkActions(
                        onPickApkClick = {
                            viewModel.suppressNextBackgroundLock()
                            apkPickerLauncher.launch(
                                arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"),
                            )
                        },
                        onLoadInstalledApps = viewModel::loadInstalledApps,
                        onInspectInstalledApp = { pkg -> viewModel.inspectInstalledApp(pkg) },
                        onSetOwnership = viewModel::setImportOwnership,
                        onSelectApkMode = viewModel::selectApkConversionMode,
                        onPickApkScreenshotsClick = {
                            viewModel.suppressNextBackgroundLock()
                            apkScreenshotLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onRemoveApkScreenshotAt = viewModel::removeApkScreenshotAt,
                        onClearApkScreenshots = viewModel::clearApkScreenshot,
                        onUpdateApkNotes = viewModel::updateApkRebuildNotes,
                        onRebuildApkUiWithAi = viewModel::rebuildApkUiWithAi,
                        onApplyApkToEditor = { type ->
                            viewModel.applyApkConversionToNewProject(type) {
                                showConversionCenterSheet = false
                                navigateToTab(ROUTE_EDITOR)
                            }
                        },
                        onApplyApkAndPreview = {
                            viewModel.applyApkConversionToNewProject {
                                showConversionCenterSheet = false
                                navigateToTab(ROUTE_PREVIEW)
                            }
                        },
                    )
                }
                val linkActions = remember(viewModel) {
                    ConversionLinkActions(
                        onUpdateAppLinkUrl = viewModel::updateAppLinkUrlInput,
                        onToggleAdvancedMode = viewModel::setAppLinkAdvancedMode,
                        onSelectCrawlPages = viewModel::setAppLinkCrawlPages,
                        onAnalyzeAppLink = viewModel::analyzeAppLinkUrl,
                        onConvertAppLinkToProject = {
                            viewModel.convertAppLinkToProject {
                                showConversionCenterSheet = false
                                navigateToTab(ROUTE_EDITOR)
                            }
                        },
                        onConvertWebsiteUrl = { url, useAdvanced ->
                            viewModel.convertWebsiteUrlInCenter(url, useAdvanced) {
                                showConversionCenterSheet = false
                                navigateToTab(ROUTE_EDITOR)
                            }
                        },
                    )
                }
                val pipelineActions = remember(viewModel, openDocumentLauncher) {
                    ConversionPipelineActions(
                        onQuickExportSingleHtml = {
                            showConversionCenterSheet = false
                            viewModel.requestExportSingleHtml(true)
                        },
                        onQuickExportZip = {
                            showConversionCenterSheet = false
                            viewModel.requestExportWebsiteZip(false, true)
                        },
                        onQuickExportPwa = {
                            showConversionCenterSheet = false
                            viewModel.requestExportWebsiteZip(true, true)
                        },
                        onQuickBuildApk = {
                            showConversionCenterSheet = false
                            pendingAutoApkBuilder = true
                            navigateToTab(ROUTE_EXPORT)
                        },
                        onQuickPublishSite = {
                            showConversionCenterSheet = false
                            pendingAutoFreeDeploy = true
                            navigateToTab(ROUTE_EXPORT)
                        },
                        onImportZipClick = {
                            showConversionCenterSheet = false
                            viewModel.suppressNextBackgroundLock()
                            openDocumentLauncher.launch(
                                arrayOf("text/html", "application/zip", "application/x-zip-compressed", "*/*"),
                            )
                        },
                        onExportProjectZipClick = {
                            showConversionCenterSheet = false
                            viewModel.requestExportWebsiteZip(true, true)
                        },
                    )
                }
                ConversionCenterSheet(
                    initialTab = conversionCenterInitialTab,
                    isRtl = state.settings.language.isRtl,
                    connectivityStatus = state.connectivityStatus,
                    manualOfflineMode = state.settings.offlineMode,
                    apkState = state.apkToHtml,
                    appLinkState = state.appLinkState,
                    conversionJob = state.conversionJob,
                    projectName = state.projectName,
                    apkActions = apkActions,
                    linkActions = linkActions,
                    pipelineActions = pipelineActions,
                    onDismiss = { showConversionCenterSheet = false },
                    onCopyText = { txt ->
                        clipboard.setText(AnnotatedString(txt))
                        viewModel.emitMessage(strings.copiedSuccess)
                    },
                )
            }

            if (showDevToolboxSheet) {
                DeveloperToolboxSheet(
                    isRtl = state.settings.language.isRtl,
                    isOffline = state.isEffectiveOffline,
                    currentEditorCode = state.currentEditorCode,
                    projectName = state.projectName,
                    onDismiss = { showDevToolboxSheet = false },
                    onCopyOutput = { txt ->
                        clipboard.setText(AnnotatedString(txt))
                        viewModel.emitMessage(strings.copiedSuccess)
                    },
                    onInsertIntoEditor = { code ->
                        viewModel.insertToolboxCodeIntoEditor(code)
                        showDevToolboxSheet = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                    onSaveAsFile = { path, mime, content ->
                        viewModel.saveToolboxAssetFile(path, mime, content)
                        showDevToolboxSheet = false
                        navigateToTab(ROUTE_EDITOR)
                    },
                )
            }

            state.generatedAppSettingsTarget?.let { target ->
                GeneratedAppSettingsSheet(
                    projectName = target.projectName,
                    appConfig = target.appConfig,
                    assets = target.assets,
                    isRtl = state.settings.language.isRtl,
                    onDismiss = viewModel::closeGeneratedAppSettings,
                    onUpdateConfig = viewModel::updateGeneratedAppConfig,
                    onOpenPdfAsset = viewModel::openGeneratedProjectPdfAsset,
                    onOpenPdfInWebOffice = viewModel::openPdfAssetInWebOffice,
                    onSharePdfAsset = viewModel::shareGeneratedProjectPdfAsset,
                    onDeleteAsset = viewModel::deleteGeneratedProjectAsset,
                    onImportPdfClick = {
                        viewModel.suppressNextBackgroundLock()
                        generatedAppPdfPickerLauncher.launch(arrayOf("application/pdf"))
                    },
                    onConvertProjectHtmlToPdf = viewModel::convertGeneratedProjectHtmlToPdf,
                    onCreateCustomPdf = viewModel::createCustomPdfForGeneratedProject,
                    onOpenFullExportConfig = {
                        viewModel.closeGeneratedAppSettings()
                        navigateToTab(ROUTE_EXPORT)
                    },
                    onNotifyMessage = viewModel::emitMessage,
                )
            }

            state.openWithPdfDocument?.let { targetPdf ->
                PdfOpenWithSheet(
                    fileName = targetPdf.fileName,
                    sizeBytes = targetPdf.sizeBytes,
                    isRtl = state.settings.language.isRtl,
                    currentDefaultPackage = state.settings.defaultPdfViewerPackage,
                    onSelectInternal = { setAsDefault ->
                        if (setAsDefault) viewModel.setDefaultPdfViewerPackage("internal")
                        viewModel.openPdfInInternalReader(targetPdf)
                    },
                    onSelectExternalApp = { app, setAsDefault ->
                        viewModel.openPdfWithExternalApp(targetPdf, app?.packageName, setAsDefault)
                    },
                    onDismiss = viewModel::dismissPdfOpenWithPicker,
                )
            }

            if (showMultiModelAdminDialog) {
                AiAdminDashboardDialog(
                    state = wfAiState,
                    controller = viewModel.webForgeAi,
                    onNotifyMessage = viewModel::emitMessage,
                    onDismiss = { showMultiModelAdminDialog = false },
                )
            }
        }
    }
}

@Composable
private fun ImportKeystorePasswordDialog(
    fileName: String,
    isRtl: Boolean,
    onConfirm: (storePassword: String, alias: String, keyPassword: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var storePass by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var keyPass by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isRtl) "فك قفل ملف التوقيع ($fileName)" else "Unlock Keystore ($fileName)",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = storePass,
                    onValueChange = { storePass = it },
                    label = { Text(if (isRtl) "كلمة مرور المتجر (Store Password)" else "Store Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("import_jks_store_pass_input"),
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text(if (isRtl) "الاسم المستعار (اختياري)" else "Key Alias (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = keyPass,
                    onValueChange = { keyPass = it },
                    label = { Text(if (isRtl) "كلمة مرور المفتاح (اتركه فارغاً للتطابق)" else "Key Password (blank = same)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = storePass.isNotEmpty(),
                onClick = { onConfirm(storePass, alias, keyPass) },
                modifier = Modifier.testTag("import_jks_confirm_btn"),
            ) {
                Text(if (isRtl) "استيراد وتفعيل" else "Import & Activate", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isRtl) "إلغاء" else "Cancel")
            }
        },
    )
}

@Composable
private fun SecuritySplashShield() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A081C), Color(0xFF17103C), Color(0xFF0C0A20)),
                ),
            )
            .testTag("security_splash_shield"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.webforge_icon_default),
                contentDescription = "WebForge",
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "WebForge",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(
                color = WebForgePrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
