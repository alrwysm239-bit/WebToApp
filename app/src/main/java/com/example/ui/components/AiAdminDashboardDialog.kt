package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.gateway.AiModelDescriptor
import com.example.ai.gateway.AiProviderConfig
import com.example.ai.gateway.AiProviderId
import com.example.ai.gateway.GatewayTestResult
import com.example.ai.gateway.WebForgeAiController
import com.example.ai.gateway.WebForgeAiWorkspaceState
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalWebForgeColors
import kotlinx.coroutines.launch

@Composable
fun AiAdminDashboardDialog(
    state: WebForgeAiWorkspaceState,
    controller: WebForgeAiController,
    onNotifyMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val ext = LocalWebForgeColors.current
    val scope = rememberCoroutineScope()

    var gatewayUrlInput by remember(state.gatewayUrl) { mutableStateOf(state.gatewayUrl) }
    var draftSettings by remember(state.adminSettings) { mutableStateOf(state.adminSettings) }
    val draftProviders = remember(state.providers) {
        mutableStateMapOf<AiProviderId, AiProviderConfig>().apply {
            state.providers.forEach { put(it.id, it) }
        }
    }
    val writeOnlyKeys = remember { mutableStateMapOf<AiProviderId, String>() }
    val testResults = remember { mutableStateMapOf<AiProviderId, GatewayTestResult>() }
    var testingProvider by remember { mutableStateOf<AiProviderId?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showAddModelFor by remember { mutableStateOf<AiProviderId?>(null) }

    LaunchedEffect(Unit) {
        controller.refreshAdminDashboard()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AdminPanelSettings, null, tint = ext.accent)
                Text(strings.aiAdminDashboardTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = draftSettings.openRouterWorkerUrl,
                    onValueChange = { },
                    readOnly = true,
                    label = { Text(strings.aiAdminWorkerUrlLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_admin_openrouter_worker_url"),
                )

                OutlinedTextField(
                    value = gatewayUrlInput,
                    onValueChange = { gatewayUrlInput = it },
                    label = { Text(strings.aiAdminGatewayUrlLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_admin_gateway_url_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.aiAdminGlobalEnable, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = draftSettings.multiModelEnabled,
                        onCheckedChange = { draftSettings = draftSettings.copy(multiModelEnabled = it) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.aiAdminEmergencyStop, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = draftSettings.emergencyStop,
                        onCheckedChange = { draftSettings = draftSettings.copy(emergencyStop = it) },
                    )
                }

                HorizontalDivider(color = ext.cardBorder)

                // Provider cards (ChatGPT, Claude, DeepSeek, Grok)
                AiProviderId.entries.forEach { pid ->
                    val cfg = draftProviders[pid] ?: AiProviderConfig(pid, pid.shortName, pid.vendorName)
                    val (statusLabel, statusColor) = ProviderStatusLabel(cfg.connectionStatus, strings)
                    val provModels = state.models.filter { it.providerId == pid }

                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cfg.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                                Switch(
                                    checked = cfg.isEnabled,
                                    onCheckedChange = { draftProviders[pid] = cfg.copy(isEnabled = it) },
                                )
                            }

                            if (pid == AiProviderId.CHATGPT) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(strings.aiAdminResponsesApiLabel, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = cfg.useResponsesApi,
                                        onCheckedChange = { draftProviders[pid] = cfg.copy(useResponsesApi = it) },
                                    )
                                }
                            }

                            if (cfg.maskedApiKey.isNotBlank()) {
                                Text(
                                    text = "${strings.aiAdminStoredKeyPrefix}: ${cfg.maskedApiKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!cfg.isFreeRoute) {
                                OutlinedTextField(
                                    value = writeOnlyKeys[pid].orEmpty(),
                                    onValueChange = { writeOnlyKeys[pid] = it },
                                    label = { Text(strings.aiAdminWriteOnlyKeyLabel) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_admin_key_input_${pid.id}"),
                                )
                            } else {
                                Text(
                                    text = "${strings.aiFreeRouteBadge}: openrouter/free (Cloudflare Worker)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.accent,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        testingProvider = pid
                                        scope.launch {
                                            val res = controller.testProviderConnection(pid, writeOnlyKeys[pid])
                                            testResults[pid] = res
                                            testingProvider = null
                                        }
                                    },
                                    enabled = testingProvider != pid,
                                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                ) {
                                    if (testingProvider == pid) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.NetworkCheck, null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.aiAdminTestProviderBtn, style = MaterialTheme.typography.labelSmall)
                                }

                                OutlinedButton(
                                    onClick = { showAddModelFor = pid },
                                    modifier = Modifier.heightIn(min = 42.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.aiAdminAddModelBtn, style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            testResults[pid]?.let { tRes ->
                                Text(
                                    text = "${tRes.message} (${tRes.latencyMs}ms)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tRes.ok) ext.success else MaterialTheme.colorScheme.error,
                                )
                            }

                            provModels.forEach { mdl ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${mdl.displayName} (${mdl.modelId})",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Checkbox(
                                        checked = mdl.isEnabled,
                                        onCheckedChange = { checked ->
                                            scope.launch {
                                                controller.saveAdminModel(mdl.copy(isEnabled = checked))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ext.cardBorder)
                Text(strings.aiAdminQuotasTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftSettings.dailyUserMessageLimit.toString(),
                        onValueChange = { v -> v.toIntOrNull()?.let { draftSettings = draftSettings.copy(dailyUserMessageLimit = it.coerceAtLeast(1)) } },
                        label = { Text(strings.aiAdminDailyMsgLimit) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = draftSettings.rateLimitPerMinute.toString(),
                        onValueChange = { v -> v.toIntOrNull()?.let { draftSettings = draftSettings.copy(rateLimitPerMinute = it.coerceAtLeast(1)) } },
                        label = { Text(strings.aiAdminRateLimitPerMin) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftSettings.dailyUserTokenLimit.toString(),
                        onValueChange = { v -> v.toIntOrNull()?.let { draftSettings = draftSettings.copy(dailyUserTokenLimit = it.coerceAtLeast(100)) } },
                        label = { Text(strings.aiAdminDailyTokLimit) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = draftSettings.monthlyUserTokenLimit.toString(),
                        onValueChange = { v -> v.toIntOrNull()?.let { draftSettings = draftSettings.copy(monthlyUserTokenLimit = it.coerceAtLeast(1000)) } },
                        label = { Text(strings.aiAdminMonthlyTokLimit) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = draftSettings.monthlyUserMessageLimit.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { draftSettings = draftSettings.copy(monthlyUserMessageLimit = it.coerceAtLeast(1)) } },
                    label = { Text(strings.aiAdminMonthlyMsgLimit) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.adminProviderTotals.isNotEmpty() || state.adminRecentErrors.isNotEmpty()) {
                    HorizontalDivider(color = ext.cardBorder)
                    Text(strings.aiAdminUsageLogsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    state.adminProviderTotals.forEach { bucket ->
                        Text(
                            text = "• ${bucket.providerId}: ${bucket.requests} req / ${bucket.tokens} tok / ${bucket.errors} err",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    state.adminRecentErrors.take(4).forEach { err ->
                        Text(
                            text = "⚠ ${err.providerId} [${err.errorCode}]: ${err.errorSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    saving = true
                    scope.launch {
                        val res = controller.saveAdminGatewayConfig(
                            gatewayUrlInput = gatewayUrlInput,
                            settings = draftSettings,
                            providers = draftProviders.values.sortedBy { it.priorityOrder },
                            writeOnlyKeys = writeOnlyKeys.toMap(),
                            clearKeyIds = emptySet(),
                        )
                        saving = false
                        writeOnlyKeys.clear()
                        if (res.isSuccess) {
                            onNotifyMessage(strings.savedSuccess)
                        } else {
                            onNotifyMessage(res.exceptionOrNull()?.localizedMessage ?: strings.savedSuccess)
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.testTag("ai_admin_save_gateway_btn"),
            ) {
                if (saving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Rounded.CloudDone, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.aiAdminSaveGatewayBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.close)
            }
        },
    )

    showAddModelFor?.let { pid ->
        var newModelId by remember { mutableStateOf("") }
        var newDisplayName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddModelFor = null },
            title = { Text("${strings.aiAdminAddModelBtn} (${pid.shortName})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newModelId,
                        onValueChange = { newModelId = it },
                        label = { Text(strings.aiAdminModelIdLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newDisplayName,
                        onValueChange = { newDisplayName = it },
                        label = { Text(strings.aiAdminModelNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newModelId.isNotBlank(),
                    onClick = {
                        val m = AiModelDescriptor(
                            id = "${pid.id}:${newModelId.trim()}",
                            providerId = pid,
                            modelId = newModelId.trim(),
                            displayName = newDisplayName.trim().ifBlank { newModelId.trim() },
                            isEnabled = true,
                        )
                        showAddModelFor = null
                        scope.launch {
                            controller.saveAdminModel(m)
                        }
                    },
                ) {
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddModelFor = null }) { Text(strings.cancel) }
            },
        )
    }
}
