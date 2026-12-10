package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "wf_ai_conversations",
    indices = [Index(value = ["userId", "updatedAt"])],
)
data class WfAiConversationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val mode: String, // "GENERAL_CHAT" | "AI_PROGRAMMER"
    val providerId: String,
    val modelId: String,
    val attachedProjectId: Long? = null,
    val attachedProjectName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "wf_ai_messages",
    foreignKeys = [
        ForeignKey(
            entity = WfAiConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("conversationId"), Index("userId")],
)
data class WfAiMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val userId: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val providerId: String,
    val modelId: String,
    val mode: String,
    val tokenInput: Int = 0,
    val tokenOutput: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val filePatchesJson: String = "[]",
    val attachedImageBase64: String? = null,
    val attachedFileName: String? = null,
    val status: String = "COMPLETED",
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "wf_ai_usage_logs",
    indices = [Index(value = ["userId", "createdAt"])],
)
data class WfAiUsageLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val conversationId: String?,
    val providerId: String,
    val modelId: String,
    val mode: String,
    val tokenInput: Int = 0,
    val tokenOutput: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val latencyMs: Long = 0L,
    val status: String = "OK",
    val errorCode: String? = null,
    val errorSummary: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface MultiModelAiDao {
    @Query("SELECT * FROM wf_ai_conversations WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observeConversationsForUser(userId: String): Flow<List<WfAiConversationEntity>>

    @Query("SELECT * FROM wf_ai_conversations WHERE userId = :userId ORDER BY updatedAt DESC")
    suspend fun getConversationsForUserOnce(userId: String): List<WfAiConversationEntity>

    @Query("SELECT * FROM wf_ai_conversations WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getConversation(id: String, userId: String): WfAiConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conv: WfAiConversationEntity)

    @Query("UPDATE wf_ai_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id AND userId = :userId")
    suspend fun renameConversation(id: String, userId: String, title: String, updatedAt: Long)

    @Query("UPDATE wf_ai_conversations SET providerId = :providerId, modelId = :modelId, updatedAt = :updatedAt WHERE id = :id AND userId = :userId")
    suspend fun updateConversationModel(id: String, userId: String, providerId: String, modelId: String, updatedAt: Long)

    @Query("UPDATE wf_ai_conversations SET mode = :mode, updatedAt = :updatedAt WHERE id = :id AND userId = :userId")
    suspend fun updateConversationMode(id: String, userId: String, mode: String, updatedAt: Long)

    @Query("UPDATE wf_ai_conversations SET attachedProjectId = :projectId, attachedProjectName = :projectName, updatedAt = :updatedAt WHERE id = :id AND userId = :userId")
    suspend fun updateAttachedProject(id: String, userId: String, projectId: Long?, projectName: String, updatedAt: Long)

    @Query("UPDATE wf_ai_conversations SET updatedAt = :updatedAt WHERE id = :id AND userId = :userId")
    suspend fun touchConversation(id: String, userId: String, updatedAt: Long)

    @Query("DELETE FROM wf_ai_conversations WHERE id = :id AND userId = :userId")
    suspend fun deleteConversation(id: String, userId: String)

    @Query("SELECT * FROM wf_ai_messages WHERE conversationId = :conversationId AND userId = :userId ORDER BY createdAt ASC")
    fun observeMessages(conversationId: String, userId: String): Flow<List<WfAiMessageEntity>>

    @Query("SELECT * FROM wf_ai_messages WHERE conversationId = :conversationId AND userId = :userId ORDER BY createdAt ASC")
    suspend fun getMessagesOnce(conversationId: String, userId: String): List<WfAiMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: WfAiMessageEntity)

    @Transaction
    suspend fun appendMessageAndTouch(msg: WfAiMessageEntity) {
        insertMessage(msg)
        touchConversation(msg.conversationId, msg.userId, msg.createdAt)
    }

    @Query("INSERT INTO wf_ai_usage_logs (id, userId, conversationId, providerId, modelId, mode, tokenInput, tokenOutput, estimatedCostUsd, latencyMs, status, errorCode, errorSummary, createdAt) VALUES (:id, :userId, :conversationId, :providerId, :modelId, :mode, :tokenInput, :tokenOutput, :estimatedCostUsd, :latencyMs, :status, :errorCode, :errorSummary, :createdAt)")
    suspend fun insertUsageLogRaw(
        id: String,
        userId: String,
        conversationId: String?,
        providerId: String,
        modelId: String,
        mode: String,
        tokenInput: Int,
        tokenOutput: Int,
        estimatedCostUsd: Double,
        latencyMs: Long,
        status: String,
        errorCode: String?,
        errorSummary: String?,
        createdAt: Long,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsageLog(log: WfAiUsageLogEntity)

    @Query("SELECT * FROM wf_ai_usage_logs WHERE userId = :userId ORDER BY createdAt DESC LIMIT 100")
    fun observeUsageLogs(userId: String): Flow<List<WfAiUsageLogEntity>>

    @Query("SELECT * FROM wf_ai_usage_logs WHERE userId = :userId AND createdAt >= :sinceMs ORDER BY createdAt DESC")
    suspend fun getUsageSince(userId: String, sinceMs: Long): List<WfAiUsageLogEntity>
}
