package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ProjectHistoryEntity::class,
        CachedAiResponseEntity::class,
        PendingAiRequestEntity::class,
        AiConversationEntity::class,
        AiChatMessageEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class WebForgeDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun aiOfflineDao(): AiOfflineDao
    abstract fun aiChatDao(): AiChatDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_ai_responses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `requestType` TEXT NOT NULL,
                        `promptSummary` TEXT NOT NULL,
                        `responseText` TEXT NOT NULL,
                        `proposedCode` TEXT,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_ai_requests` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `prompt` TEXT NOT NULL,
                        `extraParam` TEXT NOT NULL,
                        `mobileAppMode` INTEGER NOT NULL,
                        `preferArabic` INTEGER NOT NULL,
                        `currentCode` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `lastError` TEXT,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_conversations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `conversationId` INTEGER NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `proposedCode` TEXT,
                        `isApplied` INTEGER NOT NULL,
                        `hasImageAttachment` INTEGER NOT NULL,
                        `attachedImagePreviewBase64` TEXT,
                        `attachedFileName` TEXT,
                        `filePatchesJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`conversationId`) REFERENCES `ai_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_messages_conversationId` ON `ai_messages` (`conversationId`)")
            }
        }

        @Volatile
        private var instance: WebForgeDatabase? = null

        fun getInstance(context: Context): WebForgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WebForgeDatabase::class.java,
                    "webforge_local.db",
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
