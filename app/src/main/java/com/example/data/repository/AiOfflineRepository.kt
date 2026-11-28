package com.example.data.repository

import com.example.data.local.AiOfflineDao
import com.example.data.local.CachedAiResponseEntity
import com.example.data.local.PendingAiRequestEntity
import com.example.data.local.PendingAiStatus
import kotlinx.coroutines.flow.Flow

class AiOfflineRepository(private val dao: AiOfflineDao) {
    val cachedResponses: Flow<List<CachedAiResponseEntity>> = dao.observeCachedResponses()
    val pendingRequests: Flow<List<PendingAiRequestEntity>> = dao.observePendingRequests()

    suspend fun cacheResponse(
        requestType: String,
        promptSummary: String,
        responseText: String,
        proposedCode: String? = null,
    ) {
        val cleanText = responseText.trim()
        val cleanCode = proposedCode?.trim()?.takeIf { it.isNotBlank() }
        if (cleanText.isBlank() && cleanCode == null) return
        dao.saveCachedResponseKeeping20(
            CachedAiResponseEntity(
                requestType = requestType,
                promptSummary = promptSummary.trim().take(160).ifBlank { requestType },
                responseText = cleanText.take(20_000),
                proposedCode = cleanCode,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun enqueueRequest(
        actionType: String,
        prompt: String,
        extraParam: String = "",
        mobileAppMode: Boolean = false,
        preferArabic: Boolean = false,
        currentCode: String = "",
    ): Long {
        return dao.insertPendingRequest(
            PendingAiRequestEntity(
                actionType = actionType,
                prompt = prompt,
                extraParam = extraParam,
                mobileAppMode = mobileAppMode,
                preferArabic = preferArabic,
                currentCode = currentCode,
                status = PendingAiStatus.PENDING,
                lastError = null,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getPendingRequestsSync(): List<PendingAiRequestEntity> = dao.getPendingRequestsSync()

    suspend fun markStatus(id: Long, status: String, lastError: String? = null) {
        dao.updatePendingStatus(id = id, status = status, lastError = lastError)
    }

    suspend fun deletePendingRequest(id: Long) {
        dao.deletePendingRequest(id)
    }

    suspend fun clearCachedResponses() {
        dao.clearCachedResponses()
    }
}
