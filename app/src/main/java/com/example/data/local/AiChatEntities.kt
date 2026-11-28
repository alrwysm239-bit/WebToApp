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
import com.example.data.model.AiChatConversation
import com.example.data.model.AiChatMessage
import com.example.data.model.AiFilePatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "ai_conversations")
data class AiConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "ai_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("conversationId")],
)
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val isUser: Boolean,
    val text: String,
    val proposedCode: String? = null,
    val isApplied: Boolean = false,
    val hasImageAttachment: Boolean = false,
    val attachedImagePreviewBase64: String? = null,
    val attachedFileName: String? = null,
    val filePatchesJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface AiChatDao {
    @Query("SELECT * FROM ai_conversations ORDER BY updatedAt DESC, id DESC")
    fun observeConversations(): Flow<List<AiConversationEntity>>

    @Query("SELECT * FROM ai_conversations ORDER BY updatedAt DESC, id DESC")
    suspend fun getConversationsOnce(): List<AiConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conv: AiConversationEntity): Long

    @Query("UPDATE ai_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateConversation(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE ai_conversations SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchConversation(id: Long, updatedAt: Long)

    @Query("DELETE FROM ai_conversations WHERE id = :id")
    suspend fun deleteConversationById(id: Long)

    @Query("DELETE FROM ai_conversations")
    suspend fun clearAllConversations()

    @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY id ASC")
    fun observeMessages(conversationId: Long): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_messages WHERE conversationId = :conversationId ORDER BY id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: AiChatMessageEntity): Long

    @Query("UPDATE ai_messages SET text = :text, attachedImagePreviewBase64 = :imgB64 WHERE id = :messageId")
    suspend fun updateMessageText(messageId: Long, text: String, imgB64: String?)

    @Query("UPDATE ai_messages SET isApplied = 1 WHERE conversationId = :conversationId AND (proposedCode = :proposedCode OR filePatchesJson != '[]')")
    suspend fun markProposedCodeApplied(conversationId: Long, proposedCode: String)

    @Query("DELETE FROM ai_messages WHERE conversationId = :conversationId AND id > :afterMessageId")
    suspend fun deleteMessagesAfter(conversationId: Long, afterMessageId: Long)

    @Query("DELETE FROM ai_messages WHERE conversationId = :conversationId AND id >= :fromMessageId")
    suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long)

    @Query("DELETE FROM ai_messages WHERE conversationId = :conversationId")
    suspend fun clearMessagesForConversation(conversationId: Long)

    @Transaction
    suspend fun appendMessageAndTouch(msg: AiChatMessageEntity): Long {
        val inserted = insertMessage(msg)
        touchConversation(msg.conversationId, System.currentTimeMillis())
        return inserted
    }
}

class AiChatRepository(private val dao: AiChatDao) {

    val conversations: Flow<List<AiChatConversation>> = dao.observeConversations().map { list ->
        list.map { c ->
            AiChatConversation(
                id = c.id,
                title = c.title,
                updatedAt = c.updatedAt,
            )
        }
    }

    fun observeMessages(conversationId: Long): Flow<List<AiChatMessage>> =
        dao.observeMessages(conversationId).map { entities ->
            entities.map { e ->
                AiChatMessage(
                    id = e.id,
                    isUser = e.isUser,
                    text = e.text,
                    proposedCode = e.proposedCode,
                    isApplied = e.isApplied,
                    hasImageAttachment = e.hasImageAttachment,
                    attachedImagePreviewBase64 = e.attachedImagePreviewBase64,
                    attachedFileName = e.attachedFileName,
                    filePatches = decodePatches(e.filePatchesJson),
                )
            }
        }

    suspend fun getOrCreateDefaultConversation(defaultTitle: String): Long {
        val existing = dao.getConversationsOnce().firstOrNull()
        if (existing != null) return existing.id
        return dao.insertConversation(AiConversationEntity(title = defaultTitle))
    }

    suspend fun createConversation(title: String): Long {
        return dao.insertConversation(AiConversationEntity(title = title))
    }

    suspend fun renameConversation(id: Long, newTitle: String) {
        if (newTitle.isNotBlank()) {
            dao.updateConversation(id, newTitle.trim().take(64), System.currentTimeMillis())
        }
    }

    suspend fun deleteConversation(id: Long) {
        dao.deleteConversationById(id)
    }

    suspend fun clearAll() {
        dao.clearAllConversations()
    }

    suspend fun clearMessages(conversationId: Long) {
        dao.clearMessagesForConversation(conversationId)
    }

    suspend fun appendMessage(
        conversationId: Long,
        msg: AiChatMessage,
        autoTitleFromFirstPrompt: String? = null,
    ): Long {
        val id = dao.appendMessageAndTouch(
            AiChatMessageEntity(
                conversationId = conversationId,
                isUser = msg.isUser,
                text = msg.text,
                proposedCode = msg.proposedCode,
                isApplied = msg.isApplied,
                hasImageAttachment = msg.hasImageAttachment,
                attachedImagePreviewBase64 = msg.attachedImagePreviewBase64,
                attachedFileName = msg.attachedFileName,
                filePatchesJson = encodePatches(msg.filePatches),
            ),
        )
        if (!autoTitleFromFirstPrompt.isNullOrBlank()) {
            val clean = autoTitleFromFirstPrompt.trim().replace(Regex("\\s+"), " ").take(42)
            if (clean.isNotBlank()) {
                dao.updateConversation(conversationId, clean, System.currentTimeMillis())
            }
        }
        return id
    }

    suspend fun updateMessageText(messageId: Long, newText: String, imgB64: String? = null) {
        if (messageId > 0L) {
            dao.updateMessageText(messageId, newText.trim(), imgB64)
        }
    }

    suspend fun truncateAfter(conversationId: Long, messageId: Long) {
        if (messageId > 0L) dao.deleteMessagesAfter(conversationId, messageId)
    }

    suspend fun truncateFrom(conversationId: Long, messageId: Long) {
        if (messageId > 0L) dao.deleteMessagesFrom(conversationId, messageId)
    }

    suspend fun markApplied(conversationId: Long, proposedCode: String) {
        dao.markProposedCodeApplied(conversationId, proposedCode)
    }

    private fun encodePatches(patches: List<AiFilePatch>): String {
        if (patches.isEmpty()) return "[]"
        val arr = JSONArray()
        patches.forEach { p ->
            arr.put(JSONObject().put("path", p.path).put("content", p.content))
        }
        return arr.toString()
    }

    private fun decodePatches(json: String): List<AiFilePatch> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val path = o.optString("path").trim()
                    val content = o.optString("content")
                    if (path.isNotBlank()) add(AiFilePatch(path = path, content = content))
                }
            }
        }.getOrDefault(emptyList())
    }
}
