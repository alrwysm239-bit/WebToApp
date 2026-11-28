package com.example.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.ai.AiQuickAction
import com.example.ai.GeminiConfig
import com.example.ai.GeminiStudioAssistant
import com.example.data.local.AiOfflineActionType
import com.example.data.local.PendingAiStatus
import com.example.data.local.WebForgeDatabase
import com.example.data.model.AiChatMode
import com.example.data.repository.AiOfflineRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/**
 * Background WorkManager worker that executes queued offline AI requests once network connectivity
 * is restored and persists responses in Room (keeping the latest 20 cached entries).
 */
class AiOfflineSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCatching { GeminiConfig.init(applicationContext) }
        val db = runCatching { WebForgeDatabase.verifyOrResetOnBackground(applicationContext) }
            .getOrElse { return Result.retry() }
        val dao = db.aiOfflineDao()
        val offlineRepo = AiOfflineRepository(dao)
        val assistant = GeminiStudioAssistant()

        val pending = runCatching { offlineRepo.getPendingRequestsSync() }.getOrElse { return Result.retry() }
        if (pending.isEmpty()) return Result.success()

        var anyTransientFailure = false
        for (req in pending) {
            offlineRepo.markStatus(req.id, PendingAiStatus.RUNNING, null)
            try {
                when (req.actionType) {
                    AiOfflineActionType.GENERATE_SITE -> {
                        var latest = ""
                        assistant.streamGenerateWebsite(
                            description = req.prompt,
                            preferArabic = req.preferArabic,
                            isMobileAppMode = req.mobileAppMode,
                        ).collect { latest = it }
                        offlineRepo.cacheResponse(
                            requestType = req.actionType,
                            promptSummary = req.prompt,
                            responseText = latest.take(1200),
                            proposedCode = latest,
                        )
                    }

                    AiOfflineActionType.QUICK_ACTION -> {
                        val action = runCatching { AiQuickAction.valueOf(req.extraParam) }
                            .getOrDefault(AiQuickAction.FIX_BUGS)
                        val (summary, code) = assistant.runQuickTransform(
                            action = action,
                            currentCode = req.currentCode,
                            preferArabic = req.preferArabic,
                        )
                        offlineRepo.cacheResponse(
                            requestType = "${req.actionType}:${action.name}",
                            promptSummary = req.prompt.ifBlank { action.name },
                            responseText = summary,
                            proposedCode = code,
                        )
                    }

                    AiOfflineActionType.CHAT -> {
                        val mode = runCatching { AiChatMode.valueOf(req.extraParam) }
                            .getOrDefault(AiChatMode.AUTO_SMART)
                        val (reply, code) = assistant.chatWithGemini(
                            userMessage = req.prompt,
                            chatHistory = emptyList(),
                            currentCode = req.currentCode,
                            mode = mode,
                            attachment = null,
                            preferArabic = req.preferArabic,
                        )
                        offlineRepo.cacheResponse(
                            requestType = req.actionType,
                            promptSummary = req.prompt,
                            responseText = reply,
                            proposedCode = code,
                        )
                    }

                    AiOfflineActionType.SUGGEST_IDENTITY -> {
                        val suggestion = assistant.suggestIdentityWithAi(
                            currentCode = req.currentCode,
                            userHint = req.prompt,
                            preferArabic = req.preferArabic,
                        )
                        val formatted = buildString {
                            appendLine(suggestion.appNames.joinToString(" • "))
                            appendLine(suggestion.suggestedPackageName)
                            appendLine(suggestion.freeDomains.joinToString("\n"))
                            appendLine(suggestion.tagline)
                        }.trim()
                        offlineRepo.cacheResponse(
                            requestType = req.actionType,
                            promptSummary = req.prompt.ifBlank { suggestion.appNames.firstOrNull().orEmpty() },
                            responseText = formatted,
                            proposedCode = null,
                        )
                    }

                    AiOfflineActionType.CUSTOMIZE_SITE -> {
                        val meta = runCatching { JSONObject(req.extraParam) }.getOrNull()
                        val newName = meta?.optString("siteName").orEmpty()
                        val domain = meta?.optString("domain").orEmpty()
                        val color = meta?.optString("color").orEmpty()
                        val updatedHtml = assistant.customizeWebsiteWithAi(
                            currentCode = req.currentCode,
                            newSiteName = newName,
                            domainOrUrl = domain,
                            primaryColorHex = color,
                            customNotes = req.prompt,
                            preferArabic = req.preferArabic,
                        )
                        offlineRepo.cacheResponse(
                            requestType = req.actionType,
                            promptSummary = newName.ifBlank { req.prompt },
                            responseText = updatedHtml.take(800),
                            proposedCode = updatedHtml,
                        )
                    }

                    AiOfflineActionType.GENERATE_ICON -> {
                        val base64Png = assistant.generateAiAppIcon(
                            appName = req.extraParam.ifBlank { "WebForge" },
                            htmlSnippet = req.currentCode,
                            stylePrompt = req.prompt,
                            preferArabic = req.preferArabic,
                        )
                        offlineRepo.cacheResponse(
                            requestType = req.actionType,
                            promptSummary = req.prompt.ifBlank { req.extraParam },
                            responseText = "data:image/png;base64,$base64Png",
                            proposedCode = null,
                        )
                    }
                }
                offlineRepo.deletePendingRequest(req.id)
            } catch (e: CancellationException) {
                offlineRepo.markStatus(req.id, PendingAiStatus.PENDING, null)
                throw e
            } catch (e: IOException) {
                anyTransientFailure = true
                offlineRepo.markStatus(
                    req.id,
                    PendingAiStatus.PENDING,
                    e.localizedMessage ?: "Network unavailable",
                )
            } catch (e: Throwable) {
                val msg = e.localizedMessage ?: "Failed"
                val retryable = msg.contains("429") ||
                    msg.contains("50") ||
                    msg.contains("timeout", ignoreCase = true) ||
                    msg.contains("اتصال")
                if (retryable) {
                    anyTransientFailure = true
                    offlineRepo.markStatus(req.id, PendingAiStatus.PENDING, msg)
                } else {
                    offlineRepo.markStatus(req.id, PendingAiStatus.FAILED, msg)
                }
            }
        }

        return if (anyTransientFailure) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "webforge_ai_offline_sync"

        fun enqueueSync(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = OneTimeWorkRequestBuilder<AiOfflineSyncWorker>()
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            }
        }
    }
}
