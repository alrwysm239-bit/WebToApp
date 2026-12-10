package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.gateway.AiProviderId
import com.example.ai.gateway.ProviderConnectionStatus
import com.example.ai.gateway.WebForgeAiMode
import com.example.ai.gateway.WebForgeAiWorkspaceState
import com.example.ai.gateway.WfAiStreamState
import com.example.data.model.AiFilePatch
import com.example.data.model.DiffLine
import com.example.data.model.ProjectSummary
import com.example.ui.components.AiProgrammerPanelSheet
import com.example.ui.components.ProviderColorAccent
import com.example.ui.components.ProviderStatusLabel
import com.example.ui.components.WfAiMessageActions
import com.example.ui.components.WfAiMessageBubble
import com.example.ui.components.WfAiQuotaBanner
import com.example.ui.components.WfConversationsBottomSheet
import com.example.ui.components.WfConversationsListPanel
import com.example.ui.components.WfProjectAttachDialog
import com.example.ui.components.WfUsageDetailsDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors

@Immutable
data class WebForgeAiScreenActions(
    val onBack: () -> Unit,
    val onSignInGoogle: () -> Unit,
    val onSelectProvider: (AiProviderId) -> Unit,
    val onSelectModel: (String) -> Unit,
    val onSelectMode: (WebForgeAiMode) -> Unit,
    val onDismissSwitchNotice: () -> Unit,
    val onNewConversation: () -> Unit,
    val onSelectConversation: (String) -> Unit,
    val onRenameConversation: (String, String) -> Unit,
    val onDeleteConversation: (String) -> Unit,
    val onAttachActiveProject: () -> Unit,
    val onAttachSavedProject: (Long, String) -> Unit,
    val onDetachProject: () -> Unit,
    val onSendMessage: (String) -> Unit,
    val onStopGeneration: () -> Unit,
    val onRetryLast: () -> Unit,
    val onRegenerateLast: () -> Unit,
    val onPickGalleryImage: () -> Unit,
    val onTakeCameraPhoto: () -> Unit,
    val onPickDocument: () -> Unit,
    val onStartVoiceInput: ((String) -> Unit) -> Unit,
    val onClearAttachments: () -> Unit,
    val onCopyText: (String) -> Unit,
    val onSaveCodeSnippet: (lang: String, code: String) -> Unit,
    val onToggleReadAloud: (msgId: String, text: String) -> Unit,
    val onComputeDiffs: (List<AiFilePatch>) -> Map<String, List<DiffLine>>,
    val onApplyPatches: (patches: List<AiFilePatch>, deletes: List<String>) -> Unit,
    val onRollbackLastPatch: () -> Unit,
    val onOpenAdminDashboard: () -> Unit,
    val onRefreshWorkerStatus: () -> Unit = {},
)

@Composable
fun WebForgeAiScreen(
    state: WebForgeAiWorkspaceState,
    activeProjectName: String,
    activeProjectHtml: String,
    savedProjects: List<ProjectSummary>,
    hasPrePatchBackup: Boolean,
    speakingMessageId: String?,
    actions: WebForgeAiScreenActions,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val listState = rememberLazyListState()

    var inputDraft by remember { mutableStateOf("") }
    var showConversationsSheet by remember { mutableStateOf(false) }
    var showProjectAttachDialog by remember { mutableStateOf(false) }
    var showUsageDetailsDialog by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var programmerReviewPair by remember { mutableStateOf<Pair<List<AiFilePatch>, List<String>>?>(null) }

    val availableProviders = remember(state.providers) {
        state.availableProvidersForUser()
    }
    val activeModels = remember(state.models, state.providers, state.selectedProviderId) {
        state.availableModelsForProvider(state.selectedProviderId)
    }
    val activeModelObj = remember(activeModels, state.selectedModelId) {
        activeModels.firstOrNull { it.modelId == state.selectedModelId } ?: activeModels.firstOrNull()
    }
    val activeProviderCfg = remember(state.providers, state.selectedProviderId) {
        state.providers.firstOrNull { it.id == state.selectedProviderId }
    }
    val isBusy = state.streamState is WfAiStreamState.Connecting || state.streamState is WfAiStreamState.Streaming

    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isKeyboardOpen = imeBottomPx > 0

    LaunchedEffect(state.messages.size, state.streamState, imeBottomPx) {
        val totalItems = listState.layoutInfo.totalItemsCount
        if (totalItems > 0 && (state.messages.isNotEmpty() || isBusy)) {
            runCatching {
                val targetIdx = (totalItems - 1).coerceAtLeast(0)
                if (state.streamState is WfAiStreamState.Streaming || isKeyboardOpen) {
                    listState.scrollToItem(targetIdx)
                } else {
                    listState.animateScrollToItem(targetIdx)
                }
            }
        }
    }

    val messageActions = remember(actions) {
        WfAiMessageActions(
            onCopyText = actions.onCopyText,
            onSaveCodeSnippet = actions.onSaveCodeSnippet,
            onToggleReadAloud = actions.onToggleReadAloud,
            onOpenProgrammerPatches = { patches, deletes ->
                programmerReviewPair = patches to deletes
            },
            onRegenerateLast = actions.onRegenerateLast,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        val showDesktopSidebar = maxWidth >= 720.dp && state.isSignedIn

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showDesktopSidebar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(270.dp).fillMaxHeight(),
                ) {
                    WfConversationsListPanel(
                        conversations = state.conversations,
                        activeConversationId = state.activeConversationId,
                        onSelect = actions.onSelectConversation,
                        onNewChat = actions.onNewConversation,
                        onRename = actions.onRenameConversation,
                        onDelete = actions.onDeleteConversation,
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = actions.onBack,
                            modifier = Modifier.testTag("wf_ai_back_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.close)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.webforgeAiTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val convTitle = state.conversations.firstOrNull { it.id == state.activeConversationId }?.title
                                ?: strings.webforgeAiSubtitle
                            Text(
                                text = convTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val (statusLabel, statusColor) = ProviderStatusLabel(
                            activeProviderCfg?.connectionStatus ?: state.usageSummary.workerStatus,
                            strings,
                        )
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .clickable(onClick = actions.onRefreshWorkerStatus)
                                .testTag("wf_ai_worker_status_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Surface(color = statusColor, shape = CircleShape, modifier = Modifier.size(7.dp)) {}
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (!showDesktopSidebar) {
                            IconButton(
                                onClick = actions.onNewConversation,
                                modifier = Modifier.testTag("wf_ai_new_chat_top_btn"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = strings.aiNewConversation)
                            }
                            IconButton(
                                onClick = { showConversationsSheet = true },
                                modifier = Modifier.testTag("wf_ai_conversations_btn"),
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = strings.aiConversationsTitle)
                            }
                        }
                        if (state.isAdmin) {
                            IconButton(
                                onClick = actions.onOpenAdminDashboard,
                                modifier = Modifier.testTag("wf_ai_admin_gear_btn"),
                            ) {
                                Icon(
                                    Icons.Rounded.AdminPanelSettings,
                                    contentDescription = strings.aiAdminDashboardTitle,
                                    tint = ext.accent,
                                )
                            }
                        }
                    }
                }

                // Live Connected Provider Chips ONLY (offline/unconfigured providers are hidden)
                AnimatedVisibility(visible = !isKeyboardOpen || availableProviders.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        availableProviders.forEach { cfg ->
                            val pid = cfg.id
                            val selected = state.selectedProviderId == pid
                            val pColor = ProviderColorAccent(pid)
                            val (_, statusColor) = ProviderStatusLabel(cfg.connectionStatus, strings)
                            FilterChip(
                                selected = selected,
                                onClick = { actions.onSelectProvider(pid) },
                                leadingIcon = {
                                    Surface(
                                        color = statusColor,
                                        shape = CircleShape,
                                        modifier = Modifier.size(8.dp),
                                    ) {}
                                },
                                label = {
                                    Text(
                                        text = if (cfg.isFreeRoute) "${pid.shortName} (${strings.aiFreeRouteBadge})" else pid.shortName,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = pColor.copy(alpha = 0.2f),
                                    selectedLabelColor = pColor,
                                ),
                                modifier = Modifier.testTag("wf_provider_chip_${pid.id}"),
                            )
                        }
                    }
                }

                // Model Dropdown + Mode Toggle + Attach Project Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { showModelMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 40.dp).testTag("wf_model_selector_btn"),
                        ) {
                            Text(
                                text = "اختر نموذج الذكاء الاصطناعي: ${activeModelObj?.displayName ?: state.selectedModelId}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.ExpandMore, null, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(
                            expanded = showModelMenu,
                            onDismissRequest = { showModelMenu = false },
                        ) {
                            activeModels.forEach { m ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(m.displayName, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${m.modelId} • ${(m.contextWindow / 1000)}k",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    onClick = {
                                        actions.onSelectModel(m.modelId)
                                        showModelMenu = false
                                    },
                                )
                            }
                        }
                    }

                    FilterChip(
                        selected = state.selectedMode == WebForgeAiMode.GENERAL_CHAT,
                        onClick = { actions.onSelectMode(WebForgeAiMode.GENERAL_CHAT) },
                        leadingIcon = { Icon(Icons.Rounded.Forum, null, modifier = Modifier.size(15.dp)) },
                        label = { Text(strings.aiModeGeneral) },
                        modifier = Modifier.testTag("wf_mode_general_chip"),
                    )
                    FilterChip(
                        selected = state.selectedMode == WebForgeAiMode.AI_PROGRAMMER,
                        onClick = { actions.onSelectMode(WebForgeAiMode.AI_PROGRAMMER) },
                        leadingIcon = { Icon(Icons.Rounded.Code, null, modifier = Modifier.size(15.dp)) },
                        label = { Text(strings.aiModeProgrammer) },
                        modifier = Modifier.testTag("wf_mode_programmer_chip"),
                    )
                    FilterChip(
                        selected = state.attachedProjectName.isNotBlank(),
                        onClick = { showProjectAttachDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(15.dp)) },
                        label = {
                            Text(
                                text = if (state.attachedProjectName.isNotBlank()) {
                                    "${strings.aiAttachedProjectPrefix}: ${state.attachedProjectName}"
                                } else {
                                    strings.aiAttachProjectBtn
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.testTag("wf_attach_project_chip"),
                    )
                }

                // Honest error status strip if active Worker/provider had a check failure
                activeProviderCfg?.let { cfg ->
                    if (cfg.connectionStatus == ProviderConnectionStatus.ERROR && cfg.lastError.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${cfg.displayName}: ${cfg.lastError}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = actions.onRefreshWorkerStatus) {
                                Text(strings.retryAction, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = !state.lastProviderSwitchNotice.isNullOrBlank()) {
                    Surface(
                        color = ext.accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ext.accent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${state.lastProviderSwitchNotice.orEmpty()}: ${strings.aiSwitchedProviderNotice}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.accent,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = actions.onDismissSwitchNotice, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                if (!state.isSignedIn) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = ext.accent, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(strings.aiSignInPromptTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.aiSignInPromptSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = actions.onSignInGoogle,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("wf_ai_google_signin_btn"),
                            ) {
                                Icon(Icons.Rounded.Login, null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.adminGoogleSignIn)
                            }
                        }
                    }
                } else {
                    AnimatedVisibility(visible = !isKeyboardOpen) {
                        WfAiQuotaBanner(
                            usage = state.usageSummary,
                            onOpenUsageDetails = { showUsageDetailsDialog = true },
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                        if (state.messages.isEmpty() && !isBusy) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(strings.aiEmptyWelcomeTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = strings.aiEmptyWelcomeSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        val lastAssistantId = state.messages.lastOrNull { !it.isUser }?.id
                        itemsIndexed(state.messages, key = { _, m -> m.id }) { _, msg ->
                            WfAiMessageBubble(
                                message = msg,
                                isLastAssistant = msg.id == lastAssistantId && !isBusy,
                                isSpeaking = speakingMessageId == msg.id,
                                actions = messageActions,
                            )
                        }

                        when (val s = state.streamState) {
                            is WfAiStreamState.Connecting, is WfAiStreamState.Streaming -> {
                                item {
                                    val partial = (s as? WfAiStreamState.Streaming)?.partialText.orEmpty()
                                    val pid = if (s is WfAiStreamState.Streaming) s.providerId else state.selectedProviderId
                                    val mid = if (s is WfAiStreamState.Streaming) s.modelId else state.selectedModelId
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, ProviderColorAccent(pid).copy(alpha = 0.55f)),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth(0.94f),
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ProviderColorAccent(pid))
                                                Text(
                                                    text = "${pid.shortName} • $mid",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ProviderColorAccent(pid),
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            if (partial.isNotBlank()) {
                                                Text(partial, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }
                            }
                            is WfAiStreamState.Error -> {
                                item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("wf_ai_error_banner"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                            Text(
                                                text = s.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = actions.onRetryLast, modifier = Modifier.testTag("wf_ai_retry_btn")) {
                                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.retryAction)
                                            }
                                        }
                                    }
                                }
                            }
                            WfAiStreamState.Idle -> Unit
                        }

                        item(key = "wf_chat_bottom_anchor") {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    // Bottom Docked Input Panel (always pinned cleanly above keyboard)
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // Pending attachment preview
                            AnimatedVisibility(visible = !state.pendingImageBase64.isNullOrBlank() || !state.pendingFileName.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        state.pendingImageBase64?.let { b64 ->
                                            val thumb = remember(b64) {
                                                runCatching {
                                                    val raw = Base64.decode(b64, Base64.DEFAULT)
                                                    BitmapFactory.decodeByteArray(raw, 0, raw.size)
                                                }.getOrNull()
                                            }
                                            thumb?.let {
                                                Image(
                                                    bitmap = it.asImageBitmap(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                                                )
                                            }
                                        }
                                        Text(
                                            text = state.pendingFileName ?: "Image",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IconButton(onClick = actions.onClearAttachments, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            // Attachment + Rollback toolbar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = actions.onPickGalleryImage, modifier = Modifier.size(48.dp).testTag("wf_attach_image_btn")) {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Gallery", tint = ext.accent)
                                    }
                                    IconButton(onClick = actions.onTakeCameraPhoto, modifier = Modifier.size(48.dp).testTag("wf_attach_camera_btn")) {
                                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "Camera", tint = ext.accent)
                                    }
                                    IconButton(onClick = actions.onPickDocument, modifier = Modifier.size(48.dp).testTag("wf_attach_file_btn")) {
                                        Icon(Icons.Rounded.AttachFile, contentDescription = "File", tint = ext.softViolet)
                                    }
                                    IconButton(
                                        onClick = {
                                            actions.onStartVoiceInput { spoken ->
                                                inputDraft = if (inputDraft.isBlank()) spoken else "$inputDraft $spoken"
                                            }
                                        },
                                        modifier = Modifier.size(48.dp).testTag("wf_voice_input_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Mic, contentDescription = "Voice", tint = ext.success)
                                    }
                                }

                                if (hasPrePatchBackup) {
                                    TextButton(
                                        onClick = actions.onRollbackLastPatch,
                                        modifier = Modifier.testTag("wf_quick_rollback_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Undo, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.aiRollbackBackupBtn, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            // Composer Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = inputDraft,
                                    onValueChange = { inputDraft = it },
                                    placeholder = { Text(strings.aiPromptPlaceholder) },
                                    maxLines = 4,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).testTag("wf_ai_prompt_input"),
                                )

                                Surface(
                                    onClick = {
                                        if (isBusy) {
                                            actions.onStopGeneration()
                                        } else if (inputDraft.isNotBlank()) {
                                            val toSend = inputDraft
                                            inputDraft = ""
                                            actions.onSendMessage(toSend)
                                        }
                                    },
                                    enabled = isBusy || inputDraft.isNotBlank(),
                                    color = if (isBusy) MaterialTheme.colorScheme.error else ext.accent,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.size(52.dp).testTag("wf_ai_send_stop_btn"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isBusy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = if (isBusy) strings.aiStopGeneratingBtn else strings.aiGenerateHint,
                                            tint = if (isBusy) Color.White else Color(0xFF0C0A20),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConversationsSheet) {
        WfConversationsBottomSheet(
            conversations = state.conversations,
            activeConversationId = state.activeConversationId,
            onSelect = actions.onSelectConversation,
            onNewChat = actions.onNewConversation,
            onRename = actions.onRenameConversation,
            onDelete = actions.onDeleteConversation,
            onDismiss = { showConversationsSheet = false },
        )
    }

    if (showProjectAttachDialog) {
        WfProjectAttachDialog(
            activeProjectName = activeProjectName,
            attachedProjectName = state.attachedProjectName,
            savedProjects = savedProjects,
            onAttachActive = actions.onAttachActiveProject,
            onAttachSaved = actions.onAttachSavedProject,
            onDetach = actions.onDetachProject,
            onDismiss = { showProjectAttachDialog = false },
        )
    }

    if (showUsageDetailsDialog) {
        WfUsageDetailsDialog(
            usage = state.usageSummary,
            onRefreshStatus = actions.onRefreshWorkerStatus,
            onDismiss = { showUsageDetailsDialog = false },
        )
    }

    programmerReviewPair?.let { (patches, deletes) ->
        val diffs = remember(patches) { actions.onComputeDiffs(patches) }
        AiProgrammerPanelSheet(
            patches = patches,
            deletePaths = deletes,
            diffsByPath = diffs,
            canRollback = hasPrePatchBackup,
            fallbackHtmlPreview = activeProjectHtml,
            onApplyPatches = actions.onApplyPatches,
            onRollback = actions.onRollbackLastPatch,
            onDismiss = { programmerReviewPair = null },
        )
    }
}
