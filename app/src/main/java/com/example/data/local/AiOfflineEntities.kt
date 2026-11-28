package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

object AiOfflineActionType {
    const val GENERATE_SITE = "GENERATE_SITE"
    const val QUICK_ACTION = "QUICK_ACTION"
    const val CHAT = "CHAT"
    const val SUGGEST_IDENTITY = "SUGGEST_IDENTITY"
    const val CUSTOMIZE_SITE = "CUSTOMIZE_SITE"
    const val GENERATE_ICON = "GENERATE_ICON"
}

object PendingAiStatus {
    const val PENDING = "PENDING"
    const val RUNNING = "RUNNING"
    const val FAILED = "FAILED"
}

@Entity(tableName = "cached_ai_responses")
data class CachedAiResponseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val requestType: String,
    val promptSummary: String,
    val responseText: String,
    val proposedCode: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pending_ai_requests")
data class PendingAiRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actionType: String,
    val prompt: String,
    val extraParam: String = "",
    val mobileAppMode: Boolean = false,
    val preferArabic: Boolean = false,
    val currentCode: String = "",
    val status: String = PendingAiStatus.PENDING,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface AiOfflineDao {
    @Query("SELECT * FROM cached_ai_responses ORDER BY createdAt DESC, id DESC LIMIT 20")
    fun observeCachedResponses(): Flow<List<CachedAiResponseEntity>>

    @Query("SELECT * FROM cached_ai_responses ORDER BY createdAt DESC, id DESC LIMIT 20")
    suspend fun getCachedResponsesOnce(): List<CachedAiResponseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedResponse(item: CachedAiResponseEntity): Long

    @Query(
        "DELETE FROM cached_ai_responses WHERE id NOT IN (" +
            "SELECT id FROM cached_ai_responses ORDER BY createdAt DESC, id DESC LIMIT 20" +
            ")",
    )
    suspend fun pruneCachedResponsesTo20()

    @Transaction
    suspend fun saveCachedResponseKeeping20(item: CachedAiResponseEntity): Long {
        val insertedId = insertCachedResponse(item)
        pruneCachedResponsesTo20()
        return insertedId
    }

    @Query("DELETE FROM cached_ai_responses")
    suspend fun clearCachedResponses()

    @Query("SELECT * FROM pending_ai_requests ORDER BY createdAt ASC, id ASC")
    fun observePendingRequests(): Flow<List<PendingAiRequestEntity>>

    @Query("SELECT * FROM pending_ai_requests ORDER BY createdAt ASC, id ASC")
    suspend fun getPendingRequestsSync(): List<PendingAiRequestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingRequest(item: PendingAiRequestEntity): Long

    @Query("UPDATE pending_ai_requests SET status = :status, lastError = :lastError WHERE id = :id")
    suspend fun updatePendingStatus(id: Long, status: String, lastError: String?)

    @Query("DELETE FROM pending_ai_requests WHERE id = :id")
    suspend fun deletePendingRequest(id: Long)

    @Query("DELETE FROM pending_ai_requests")
    suspend fun clearPendingRequests()
}
