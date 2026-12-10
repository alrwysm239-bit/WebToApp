package com.example.ai.gateway

import android.content.Context
import com.example.ai.OperationType
import com.example.ai.handleFirestoreError
import com.example.data.local.MultiModelAiDao
import com.example.data.local.WfAiConversationEntity
import com.example.data.local.WfAiMessageEntity
import com.example.data.local.WfAiUsageLogEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

class MultiModelAiRepository(
    private val context: Context,
    private val dao: MultiModelAiDao,
) {
    private val db: FirebaseFirestore? by lazy {
        runCatching {
            val appCtx = context.applicationContext ?: context
            val resId = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
            val dbId = if (resId != 0) appCtx.getString(resId).trim() else ""
            if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else null
        }.getOrNull()
    }

    private val auth: FirebaseAuth? by lazy {
        runCatching { Firebase.auth }.getOrNull()
    }

    fun observeConversations(userId: String): Flow<List<WfAiConversation>> =
        dao.observeConversationsForUser(userId).map { rows ->
            rows.map { r ->
                WfAiConversation(
                    id = r.id,
                    userId = r.userId,
                    title = r.title,
                    mode = WebForgeAiMode.fromWire(r.mode),
                    providerId = AiProviderId.fromId(r.providerId),
                    modelId = r.modelId,
                    attachedProjectId = r.attachedProjectId,
                    attachedProjectName = r.attachedProjectName,
                    createdAt = r.createdAt,
                    updatedAt = r.updatedAt,
                )
            }
        }

    fun observeMessages(conversationId: String, userId: String): Flow<List<WfAiMessage>> =
        dao.observeMessages(conversationId, userId).map { rows ->
            rows.map { r ->
                val (patches, deletes) = MultiModelPatchCodec.decodePatches(r.filePatchesJson)
                WfAiMessage(
                    id = r.id,
                    conversationId = r.conversationId,
                    userId = r.userId,
                    isUser = r.role == "user",
                    content = r.content,
                    providerId = AiProviderId.fromId(r.providerId),
                    modelId = r.modelId,
                    mode = WebForgeAiMode.fromWire(r.mode),
                    tokenInput = r.tokenInput,
                    tokenOutput = r.tokenOutput,
                    estimatedCostUsd = r.estimatedCostUsd,
                    filePatches = patches,
                    deletePaths = deletes,
                    attachedImageBase64 = r.attachedImageBase64,
                    attachedFileName = r.attachedFileName,
                    status = r.status,
                    errorMessage = r.errorMessage,
                    createdAt = r.createdAt,
                )
            }
        }

    data class QuotaCheckResult(
        val allowed: Boolean,
        val code: String = "",
        val reason: String = "",
        val summary: AiUserUsageSummary,
    )

    suspend fun checkAndReserveQuota(
        userId: String,
        settings: AiAdminGatewaySettings,
        promptText: String,
        preferArabic: Boolean,
    ): QuotaCheckResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val summary = getLocalUsageSummary(userId, settings)
        val recentLogs = dao.getUsageSince(userId, now - 60_000L)

        // 1. Rapid spam cooldown (< 2 seconds between requests)
        val latestAt = recentLogs.maxOfOrNull { it.createdAt } ?: 0L
        if (latestAt > 0L && (now - latestAt) < 2_000L) {
            return@withContext QuotaCheckResult(
                allowed = false,
                code = "COOLDOWN_SPAM",
                reason = if (preferArabic) {
                    "الرجاء الانتظار ثانية قبل إرسال طلب جديد (حماية من التكرار)."
                } else {
                    "Please wait a moment before sending another request."
                },
                summary = summary,
            )
        }

        // 2. Requests per minute rate limit
        val requestsLastMin = recentLogs.size
        if (requestsLastMin >= settings.rateLimitPerMinute) {
            return@withContext QuotaCheckResult(
                allowed = false,
                code = "RATE_LIMITED",
                reason = if (preferArabic) {
                    "تم تجاوز حد الطلبات في الدقيقة (${settings.rateLimitPerMinute}/دقيقة). حاول بعد قليل."
                } else {
                    "Too many requests (${settings.rateLimitPerMinute}/min). Please wait a minute."
                },
                summary = summary,
            )
        }

        // 3. Daily & monthly local request caps
        if (summary.dailyMessagesUsed >= settings.dailyUserMessageLimit) {
            return@withContext QuotaCheckResult(
                allowed = false,
                code = "DAILY_QUOTA_EXCEEDED",
                reason = if (preferArabic) {
                    "انتهت حصتك اليومية (${summary.dailyMessagesUsed}/${settings.dailyUserMessageLimit} طلب). تتجدد الحصة غداً."
                } else {
                    "Daily request quota reached (${summary.dailyMessagesUsed}/${settings.dailyUserMessageLimit}). Resets tomorrow."
                },
                summary = summary,
            )
        }
        if (summary.monthlyRequestsUsed >= settings.monthlyUserMessageLimit) {
            return@withContext QuotaCheckResult(
                allowed = false,
                code = "MONTHLY_QUOTA_EXCEEDED",
                reason = if (preferArabic) {
                    "انتهت حصتك الشهرية (${summary.monthlyRequestsUsed}/${settings.monthlyUserMessageLimit} طلب)."
                } else {
                    "Monthly request quota reached (${summary.monthlyRequestsUsed}/${settings.monthlyUserMessageLimit})."
                },
                summary = summary,
            )
        }

        // 4. Trusted server-side Firestore transaction enforcement (validated by firestore.rules)
        val firestore = db
        if (firestore != null && auth?.currentUser?.uid == userId) {
            val dayKey = formatUtcDate(now)
            val monthKey = dayKey.substring(0, 7)
            val quotaRef = firestore.collection("ai_user_quotas").document(userId)
            val txRes = runCatching {
                firestore.runTransaction { tx ->
                    val snap = tx.get(quotaRef)
                    val prevDay = snap.getString("dayKey") ?: ""
                    val prevMonth = snap.getString("monthKey") ?: ""
                    val prevDaily = if (prevDay == dayKey) (snap.getLong("dailyRequestsUsed")?.toInt() ?: 0) else 0
                    val prevMonthly = if (prevMonth == monthKey) (snap.getLong("monthlyRequestsUsed")?.toInt() ?: 0) else 0

                    if (prevDaily >= settings.dailyUserMessageLimit) {
                        throw IllegalStateException("DAILY_QUOTA_EXCEEDED")
                    }
                    if (prevMonthly >= settings.monthlyUserMessageLimit) {
                        throw IllegalStateException("MONTHLY_QUOTA_EXCEEDED")
                    }
                    val payload = hashMapOf<String, Any>(
                        "userId" to userId,
                        "dayKey" to dayKey,
                        "monthKey" to monthKey,
                        "dailyRequestsUsed" to (prevDaily + 1),
                        "dailyRequestsLimit" to settings.dailyUserMessageLimit,
                        "monthlyRequestsUsed" to (prevMonthly + 1),
                        "monthlyRequestsLimit" to settings.monthlyUserMessageLimit,
                        "lastPromptLength" to promptText.length,
                        "lastRequestAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.set(quotaRef, payload)
                    Unit
                }.await()
            }
            val errMsg = txRes.exceptionOrNull()?.message.orEmpty()
            if (errMsg.contains("DAILY_QUOTA_EXCEEDED")) {
                return@withContext QuotaCheckResult(
                    allowed = false,
                    code = "DAILY_QUOTA_EXCEEDED",
                    reason = if (preferArabic) {
                        "انتهت حصتك اليومية على الخادم (${settings.dailyUserMessageLimit} طلب يومياً)."
                    } else {
                        "Server daily quota exceeded (${settings.dailyUserMessageLimit} requests/day)."
                    },
                    summary = summary,
                )
            }
            if (errMsg.contains("MONTHLY_QUOTA_EXCEEDED")) {
                return@withContext QuotaCheckResult(
                    allowed = false,
                    code = "MONTHLY_QUOTA_EXCEEDED",
                    reason = if (preferArabic) {
                        "انتهت حصتك الشهرية على الخادم (${settings.monthlyUserMessageLimit} طلب شهرياً)."
                    } else {
                        "Server monthly quota exceeded (${settings.monthlyUserMessageLimit} requests/month)."
                    },
                    summary = summary,
                )
            }
        }

        QuotaCheckResult(allowed = true, summary = summary)
    }

    private fun formatUtcDate(millis: Long): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = millis
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    suspend fun getLocalUsageSummary(
        userId: String,
        settings: AiAdminGatewaySettings,
        workerHealth: OpenRouterWorkerHealth? = null,
    ): AiUserUsageSummary =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val dayAgo = now - 86_400_000L
            val monthAgo = now - 30L * 86_400_000L
            val allMonth = dao.getUsageSince(userId, monthAgo)
            val okLogs = allMonth.filter { it.status == "OK" }
            val daily = okLogs.filter { it.createdAt >= dayAgo }
            val dailyMsgs = daily.size
            val monthlyMsgs = okLogs.size
            val dailyTok = daily.sumOf { it.tokenInput + it.tokenOutput }
            val monthlyTok = okLogs.sumOf { it.tokenInput + it.tokenOutput }

            val latestLog = allMonth.maxByOrNull { it.createdAt }
            val byProv = okLogs.groupBy { it.providerId }.map { (pid, items) ->
                ProviderUsageBucket(
                    providerId = pid,
                    requests = items.size,
                    errors = allMonth.count { it.providerId == pid && it.status != "OK" },
                    tokens = items.sumOf { (it.tokenInput + it.tokenOutput).toLong() },
                    costUsd = items.sumOf { it.estimatedCostUsd },
                )
            }

            val recentItems = allMonth.take(15).map { row ->
                WfUsageLogItem(
                    id = row.id,
                    providerId = row.providerId,
                    modelId = row.modelId,
                    mode = row.mode,
                    tokenInput = row.tokenInput,
                    tokenOutput = row.tokenOutput,
                    latencyMs = row.latencyMs,
                    status = row.status,
                    errorCode = row.errorCode,
                    errorSummary = row.errorSummary,
                    createdAt = row.createdAt,
                )
            }

            val pctMsg = if (settings.dailyUserMessageLimit > 0) (dailyMsgs * 100) / settings.dailyUserMessageLimit else 0
            val pctMonth = if (settings.monthlyUserMessageLimit > 0) (monthlyMsgs * 100) / settings.monthlyUserMessageLimit else 0
            val pctTok = if (settings.dailyUserTokenLimit > 0) (dailyTok * 100) / settings.dailyUserTokenLimit else 0

            AiUserUsageSummary(
                dailyMessagesUsed = dailyMsgs,
                dailyMessagesLimit = settings.dailyUserMessageLimit,
                monthlyRequestsUsed = monthlyMsgs,
                monthlyRequestsLimit = settings.monthlyUserMessageLimit,
                dailyTokensUsed = dailyTok,
                dailyTokensLimit = settings.dailyUserTokenLimit,
                monthlyTokensUsed = monthlyTok,
                monthlyTokensLimit = settings.monthlyUserTokenLimit,
                warningThresholdReached = maxOf(pctMsg, pctMonth, pctTok) >= settings.quotaWarningPercent,
                lastRequestAt = latestLog?.createdAt,
                lastUsedModel = latestLog?.modelId.orEmpty(),
                workerStatus = workerHealth?.status ?: ProviderConnectionStatus.UNTESTED,
                workerStatusMessage = workerHealth?.message.orEmpty(),
                byProvider = byProv,
                recentLogs = recentItems,
            )
        }

    suspend fun createConversation(
        userId: String,
        title: String,
        mode: WebForgeAiMode,
        providerId: AiProviderId,
        modelId: String,
        attachedProjectId: Long? = null,
        attachedProjectName: String = "",
    ): WfAiConversation {
        val now = System.currentTimeMillis()
        val conv = WfAiConversation(
            id = "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}",
            userId = userId,
            title = title.trim().ifBlank { "WebForge AI" }.take(100),
            mode = mode,
            providerId = providerId,
            modelId = modelId,
            attachedProjectId = attachedProjectId,
            attachedProjectName = attachedProjectName,
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertConversation(
            WfAiConversationEntity(
                id = conv.id,
                userId = conv.userId,
                title = conv.title,
                mode = conv.mode.wireValue,
                providerId = conv.providerId.id,
                modelId = conv.modelId,
                attachedProjectId = conv.attachedProjectId,
                attachedProjectName = conv.attachedProjectName,
                createdAt = now,
                updatedAt = now,
            ),
        )
        syncConversationToFirestore(conv)
        return conv
    }

    suspend fun renameConversation(convId: String, userId: String, newTitle: String) {
        val clean = newTitle.trim().take(100)
        if (clean.isBlank()) return
        val now = System.currentTimeMillis()
        dao.renameConversation(convId, userId, clean, now)
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            firestore.collection("ai_conversations").document(convId)
                .update(mapOf("title" to clean, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }.onFailure { err ->
            if (err !is CancellationException) handleFirestoreError(err, OperationType.UPDATE, "ai_conversations/$convId")
        }
    }

    suspend fun updateConversationModel(
        convId: String,
        userId: String,
        providerId: AiProviderId,
        modelId: String,
    ) {
        val now = System.currentTimeMillis()
        dao.updateConversationModel(convId, userId, providerId.id, modelId, now)
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            firestore.collection("ai_conversations").document(convId)
                .update(
                    mapOf(
                        "providerId" to providerId.id,
                        "modelId" to modelId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
        }
    }

    suspend fun updateConversationMode(convId: String, userId: String, mode: WebForgeAiMode) {
        val now = System.currentTimeMillis()
        dao.updateConversationMode(convId, userId, mode.wireValue, now)
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            firestore.collection("ai_conversations").document(convId)
                .update(mapOf("mode" to mode.wireValue, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }
    }

    suspend fun updateConversationProject(
        convId: String,
        userId: String,
        projectId: Long?,
        projectName: String,
    ) {
        val now = System.currentTimeMillis()
        dao.updateAttachedProject(convId, userId, projectId, projectName, now)
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            firestore.collection("ai_conversations").document(convId)
                .update(
                    mapOf(
                        "attachedProjectId" to (projectId ?: 0L),
                        "attachedProjectName" to projectName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
        }
    }

    suspend fun deleteConversation(convId: String, userId: String) {
        dao.deleteConversation(convId, userId)
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            firestore.collection("ai_conversations").document(convId).delete().await()
        }
    }

    suspend fun appendMessage(msg: WfAiMessage) {
        val encodedPatches = MultiModelPatchCodec.encodePatches(msg.filePatches, msg.deletePaths)
        dao.appendMessageAndTouch(
            WfAiMessageEntity(
                id = msg.id,
                conversationId = msg.conversationId,
                userId = msg.userId,
                role = if (msg.isUser) "user" else "assistant",
                content = msg.content,
                providerId = msg.providerId.id,
                modelId = msg.modelId,
                mode = msg.mode.wireValue,
                tokenInput = msg.tokenInput,
                tokenOutput = msg.tokenOutput,
                estimatedCostUsd = msg.estimatedCostUsd,
                filePatchesJson = encodedPatches,
                attachedImageBase64 = msg.attachedImageBase64,
                attachedFileName = msg.attachedFileName,
                status = msg.status,
                errorMessage = msg.errorMessage,
                createdAt = msg.createdAt,
            ),
        )
        val firestore = db ?: return
        if (auth?.currentUser?.uid != msg.userId) return
        runCatching {
            val payload = hashMapOf<String, Any>(
                "id" to msg.id,
                "conversationId" to msg.conversationId,
                "userId" to msg.userId,
                "role" to (if (msg.isUser) "user" else "assistant"),
                "content" to msg.content.take(195_000),
                "providerId" to msg.providerId.id,
                "modelId" to msg.modelId,
                "mode" to msg.mode.wireValue,
                "tokenInput" to msg.tokenInput,
                "tokenOutput" to msg.tokenOutput,
                "estimatedCostUsd" to msg.estimatedCostUsd,
                "hasImageAttachment" to (!msg.attachedImageBase64.isNullOrBlank()),
                "filePatchesJson" to encodedPatches,
                "status" to msg.status,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (!msg.attachedFileName.isNullOrBlank()) {
                payload["attachedFileName"] = msg.attachedFileName
            }
            firestore.collection("ai_conversations").document(msg.conversationId)
                .collection("messages").document(msg.id)
                .set(payload)
                .await()
        }.onFailure { err ->
            if (err !is CancellationException) {
                handleFirestoreError(err, OperationType.WRITE, "ai_conversations/${msg.conversationId}/messages/${msg.id}")
            }
        }
    }

    suspend fun recordUsageLog(
        userId: String,
        conversationId: String?,
        providerId: AiProviderId,
        modelId: String,
        mode: WebForgeAiMode,
        tokenInput: Int,
        tokenOutput: Int,
        estimatedCostUsd: Double,
        latencyMs: Long,
        status: String,
        errorCode: String? = null,
        errorSummary: String? = null,
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val now = System.currentTimeMillis()
        dao.insertUsageLog(
            WfAiUsageLogEntity(
                id = logId,
                userId = userId,
                conversationId = conversationId,
                providerId = providerId.id,
                modelId = modelId,
                mode = mode.wireValue,
                tokenInput = tokenInput,
                tokenOutput = tokenOutput,
                estimatedCostUsd = estimatedCostUsd,
                latencyMs = latencyMs,
                status = status,
                errorCode = errorCode,
                errorSummary = errorSummary,
                createdAt = now,
            ),
        )
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            val payload = hashMapOf<String, Any>(
                "id" to logId,
                "userId" to userId,
                "providerId" to providerId.id,
                "modelId" to modelId,
                "mode" to mode.wireValue,
                "tokenInput" to tokenInput,
                "tokenOutput" to tokenOutput,
                "estimatedCostUsd" to estimatedCostUsd,
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (!conversationId.isNullOrBlank()) payload["conversationId"] = conversationId
            if (!errorCode.isNullOrBlank()) payload["errorCode"] = errorCode
            firestore.collection("ai_usage_logs").document(logId).set(payload).await()
        }
    }

    suspend fun saveUserPreferences(
        userId: String,
        providerId: AiProviderId,
        modelId: String,
        mode: WebForgeAiMode,
    ) {
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            firestore.collection("ai_user_preferences").document(userId)
                .set(
                    mapOf(
                        "userId" to userId,
                        "preferredProviderId" to providerId.id,
                        "preferredModelId" to modelId,
                        "preferredMode" to mode.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
        }
    }

    suspend fun loadUserPreferences(userId: String): Triple<AiProviderId, String, WebForgeAiMode>? {
        val firestore = db ?: return null
        if (auth?.currentUser?.uid != userId) return null
        return runCatching {
            val snap = firestore.collection("ai_user_preferences").document(userId).get().await()
            if (!snap.exists()) return null
            val p = AiProviderId.fromId(snap.getString("preferredProviderId"))
            val m = snap.getString("preferredModelId").orEmpty().ifBlank { "gpt-4o-mini" }
            val mode = WebForgeAiMode.fromWire(snap.getString("preferredMode"))
            Triple(p, m, mode)
        }.getOrNull()
    }

    suspend fun syncConversationsFromFirestore(userId: String) {
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            val convSnaps = firestore.collection("ai_conversations")
                .whereEqualTo("userId", userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(40)
                .get()
                .await()
            for (doc in convSnaps.documents) {
                val id = doc.getString("id") ?: doc.id
                val createdMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                val updatedMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: createdMs
                dao.upsertConversation(
                    WfAiConversationEntity(
                        id = id,
                        userId = userId,
                        title = doc.getString("title") ?: "WebForge AI",
                        mode = doc.getString("mode") ?: "GENERAL_CHAT",
                        providerId = doc.getString("providerId") ?: "chatgpt",
                        modelId = doc.getString("modelId") ?: "gpt-4o-mini",
                        attachedProjectId = doc.getLong("attachedProjectId")?.takeIf { it > 0L },
                        attachedProjectName = doc.getString("attachedProjectName") ?: "",
                        createdAt = createdMs,
                        updatedAt = updatedMs,
                    ),
                )
            }
        }.onFailure { err ->
            if (err !is CancellationException) {
                handleFirestoreError(err, OperationType.LIST, "ai_conversations")
            }
        }
    }

    suspend fun syncMessagesFromFirestore(convId: String, userId: String) {
        val firestore = db ?: return
        if (auth?.currentUser?.uid != userId) return
        runCatching {
            val snaps = firestore.collection("ai_conversations").document(convId)
                .collection("messages")
                .whereEqualTo("userId", userId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .get()
                .await()
            for (doc in snaps.documents) {
                val createdMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                dao.insertMessage(
                    WfAiMessageEntity(
                        id = doc.getString("id") ?: doc.id,
                        conversationId = convId,
                        userId = userId,
                        role = doc.getString("role") ?: "assistant",
                        content = doc.getString("content") ?: "",
                        providerId = doc.getString("providerId") ?: "chatgpt",
                        modelId = doc.getString("modelId") ?: "gpt-4o-mini",
                        mode = doc.getString("mode") ?: "GENERAL_CHAT",
                        tokenInput = doc.getLong("tokenInput")?.toInt() ?: 0,
                        tokenOutput = doc.getLong("tokenOutput")?.toInt() ?: 0,
                        estimatedCostUsd = doc.getDouble("estimatedCostUsd") ?: 0.0,
                        filePatchesJson = doc.getString("filePatchesJson") ?: "[]",
                        attachedFileName = doc.getString("attachedFileName"),
                        status = doc.getString("status") ?: "COMPLETED",
                        createdAt = createdMs,
                    ),
                )
            }
        }.onFailure { err ->
            if (err !is CancellationException) {
                handleFirestoreError(err, OperationType.LIST, "ai_conversations/$convId/messages")
            }
        }
    }

    suspend fun publishCatalogToFirestore(
        adminUid: String,
        settings: AiAdminGatewaySettings,
        providers: List<AiProviderConfig>,
        models: List<AiModelDescriptor>,
    ): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (auth?.currentUser?.uid != adminUid) return Result.failure(IllegalStateException("Admin sign-in mismatch"))
        return runCatching {
            firestore.collection("ai_admin_settings").document("global").set(
                mapOf(
                    "multiModelEnabled" to settings.multiModelEnabled,
                    "emergencyStop" to settings.emergencyStop,
                    "gatewayUrl" to settings.gatewayUrl,
                    "defaultProviderId" to settings.defaultProviderId.id,
                    "defaultModelId" to settings.defaultModelId,
                    "dailyUserMessageLimit" to settings.dailyUserMessageLimit,
                    "dailyUserTokenLimit" to settings.dailyUserTokenLimit,
                    "monthlyUserTokenLimit" to settings.monthlyUserTokenLimit,
                    "globalDailyTokenLimit" to settings.globalDailyTokenLimit,
                    "quotaWarningPercent" to settings.quotaWarningPercent,
                    "rateLimitPerMinute" to settings.rateLimitPerMinute,
                    "updatedBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            for (p in providers) {
                firestore.collection("ai_providers").document(p.id.id).set(
                    mapOf(
                        "id" to p.id.id,
                        "displayName" to p.displayName,
                        "vendorName" to p.vendorName,
                        "isEnabled" to p.isEnabled,
                        "useResponsesApi" to p.useResponsesApi,
                        "hasApiKey" to p.hasApiKey,
                        "maskedApiKey" to p.maskedApiKey,
                        "connectionStatus" to p.connectionStatus.wireValue,
                        "lastError" to p.lastError.take(200),
                        "priorityOrder" to p.priorityOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }

            for (m in models) {
                val docId = m.id.replace(':', '_').replace('/', '_')
                firestore.collection("ai_models").document(docId).set(
                    mapOf(
                        "id" to m.id,
                        "providerId" to m.providerId.id,
                        "modelId" to m.modelId,
                        "displayName" to m.displayName,
                        "isEnabled" to m.isEnabled,
                        "isDefault" to m.isDefault,
                        "supportsStreaming" to m.supportsStreaming,
                        "supportsVision" to m.supportsVision,
                        "supportsCodeTools" to m.supportsCodeTools,
                        "supportsReasoning" to m.supportsReasoning,
                        "useResponsesApi" to m.useResponsesApi,
                        "contextWindow" to m.contextWindow,
                        "maxOutputTokens" to m.maxOutputTokens,
                        "inputCostPer1M" to m.inputCostPer1M,
                        "outputCostPer1M" to m.outputCostPer1M,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }

            firestore.collection("public_ai_config").document("multimodel").set(
                mapOf(
                    "aiEnabled" to settings.multiModelEnabled,
                    "defaultModel" to settings.defaultModelId,
                    "gatewayUrl" to settings.gatewayUrl,
                    "multiModelEnabled" to (settings.multiModelEnabled && !settings.emergencyStop),
                    "updatedBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Unit
        }
    }

    suspend fun loadSignedInMultiModelCatalogFromFirestore(): GatewayCatalogPayload? {
        val firestore = db ?: return null
        if (auth?.currentUser == null) return null
        return runCatching {
            val publicDoc = firestore.collection("public_ai_config").document("multimodel").get().await()
            val gatewayUrl = publicDoc.getString("gatewayUrl")
                ?.takeIf { it.startsWith("https://") }
                ?: com.example.ai.GeminiConfig.DEFAULT_PROXY_URL
            val provDocs = firestore.collection("ai_providers").get().await()
            val modelDocs = firestore.collection("ai_models").get().await()

            val providers = provDocs.documents.mapNotNull { d ->
                val rawId = d.getString("id") ?: return@mapNotNull null
                val pid = AiProviderId.fromId(rawId)
                AiProviderConfig(
                    id = pid,
                    displayName = d.getString("displayName") ?: rawId,
                    vendorName = d.getString("vendorName") ?: "",
                    isEnabled = d.getBoolean("isEnabled") ?: true,
                    useResponsesApi = d.getBoolean("useResponsesApi") ?: false,
                    hasApiKey = d.getBoolean("hasApiKey") ?: false,
                    maskedApiKey = d.getString("maskedApiKey") ?: "",
                    connectionStatus = ProviderConnectionStatus.fromWire(d.getString("connectionStatus")),
                    lastError = d.getString("lastError") ?: "",
                    priorityOrder = d.getLong("priorityOrder")?.toInt() ?: 0,
                    isFreeRoute = pid == AiProviderId.OPENROUTER,
                )
            }.sortedBy { it.priorityOrder }

            val models = modelDocs.documents.mapNotNull { d ->
                val mid = d.getString("modelId") ?: return@mapNotNull null
                val pid = AiProviderId.fromId(d.getString("providerId"))
                AiModelDescriptor(
                    id = d.getString("id") ?: "${pid.id}:$mid",
                    providerId = pid,
                    modelId = mid,
                    displayName = d.getString("displayName") ?: mid,
                    isEnabled = d.getBoolean("isEnabled") ?: true,
                    isDefault = d.getBoolean("isDefault") ?: false,
                    isFreeTier = pid == AiProviderId.OPENROUTER && AiFreeRouteGuard.isAllowedFreeOpenRouterModel(mid),
                    supportsStreaming = d.getBoolean("supportsStreaming") ?: true,
                    supportsVision = d.getBoolean("supportsVision") ?: false,
                    supportsCodeTools = d.getBoolean("supportsCodeTools") ?: true,
                    supportsReasoning = d.getBoolean("supportsReasoning") ?: false,
                    useResponsesApi = d.getBoolean("useResponsesApi") ?: false,
                    contextWindow = d.getLong("contextWindow")?.toInt() ?: 128_000,
                    maxOutputTokens = d.getLong("maxOutputTokens")?.toInt() ?: 8_192,
                    inputCostPer1M = d.getDouble("inputCostPer1M") ?: 0.0,
                    outputCostPer1M = d.getDouble("outputCostPer1M") ?: 0.0,
                )
            }

            if (providers.isEmpty() && models.isEmpty()) return null
            val mergedProviders = AiCatalogSeed.defaultProviders().map { seedP ->
                providers.firstOrNull { it.id == seedP.id } ?: seedP
            }
            val mergedModels = if (models.isNotEmpty()) {
                val extra = AiCatalogSeed.defaultModels().filter { s -> models.none { it.id == s.id } }
                models + extra
            } else {
                AiCatalogSeed.defaultModels()
            }
            GatewayCatalogPayload(
                settings = AiAdminGatewaySettings(
                    multiModelEnabled = publicDoc.getBoolean("multiModelEnabled") ?: true,
                    gatewayUrl = gatewayUrl,
                    defaultModelId = publicDoc.getString("defaultModel") ?: OPENROUTER_DEFAULT_MODEL,
                ),
                providers = mergedProviders,
                models = mergedModels,
            )
        }.getOrNull()
    }

    private suspend fun syncConversationToFirestore(conv: WfAiConversation) {
        val firestore = db ?: return
        if (auth?.currentUser?.uid != conv.userId) return
        runCatching {
            val payload = hashMapOf<String, Any>(
                "id" to conv.id,
                "userId" to conv.userId,
                "title" to conv.title,
                "mode" to conv.mode.wireValue,
                "providerId" to conv.providerId.id,
                "modelId" to conv.modelId,
                "attachedProjectId" to (conv.attachedProjectId ?: 0L),
                "attachedProjectName" to conv.attachedProjectName,
                "isArchived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            firestore.collection("ai_conversations").document(conv.id).set(payload).await()
        }.onFailure { err ->
            if (err !is CancellationException) {
                handleFirestoreError(err, OperationType.WRITE, "ai_conversations/${conv.id}")
            }
        }
    }
}
