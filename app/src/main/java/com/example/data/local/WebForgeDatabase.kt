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
        WfAiConversationEntity::class,
        WfAiMessageEntity::class,
        WfAiUsageLogEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class WebForgeDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun aiOfflineDao(): AiOfflineDao
    abstract fun aiChatDao(): AiChatDao
    abstract fun multiModelAiDao(): MultiModelAiDao

    companion object {
        private const val DB_NAME = "webforge_local.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema alignment for legacy v1 installs
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `projectId` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `htmlContent` TEXT NOT NULL,
                        `assetsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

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

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3.migrate(db)
                MIGRATION_3_4.migrate(db)
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `deletedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `projectType` TEXT NOT NULL DEFAULT 'website'")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `lastBuildStatus` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `lastBuildFormat` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `lastBuildAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wf_ai_conversations` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `providerId` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `attachedProjectId` INTEGER,
                        `attachedProjectName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wf_ai_conversations_userId_updatedAt` ON `wf_ai_conversations` (`userId`, `updatedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wf_ai_messages` (
                        `id` TEXT NOT NULL,
                        `conversationId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `providerId` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `tokenInput` INTEGER NOT NULL,
                        `tokenOutput` INTEGER NOT NULL,
                        `estimatedCostUsd` REAL NOT NULL,
                        `filePatchesJson` TEXT NOT NULL,
                        `attachedImageBase64` TEXT,
                        `attachedFileName` TEXT,
                        `status` TEXT NOT NULL,
                        `errorMessage` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`conversationId`) REFERENCES `wf_ai_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wf_ai_messages_conversationId` ON `wf_ai_messages` (`conversationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wf_ai_messages_userId` ON `wf_ai_messages` (`userId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wf_ai_usage_logs` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `conversationId` TEXT,
                        `providerId` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `tokenInput` INTEGER NOT NULL,
                        `tokenOutput` INTEGER NOT NULL,
                        `estimatedCostUsd` REAL NOT NULL,
                        `latencyMs` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `errorCode` TEXT,
                        `errorSummary` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wf_ai_usage_logs_userId_createdAt` ON `wf_ai_usage_logs` (`userId`, `createdAt`)")
            }
        }

        @Volatile
        private var instance: WebForgeDatabase? = null

        private fun buildPersistent(appContext: Context): WebForgeDatabase {
            return Room.databaseBuilder(
                appContext,
                WebForgeDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
        }

        private fun buildInMemoryFallback(appContext: Context): WebForgeDatabase {
            return Room.inMemoryDatabaseBuilder(
                appContext,
                WebForgeDatabase::class.java,
            ).build()
        }

        private fun deleteDatabaseFiles(appContext: Context) {
            runCatching { appContext.deleteDatabase(DB_NAME) }
            runCatching {
                val dbFile = appContext.getDatabasePath(DB_NAME)
                listOf(
                    dbFile,
                    java.io.File(dbFile.path + "-wal"),
                    java.io.File(dbFile.path + "-shm"),
                    java.io.File(dbFile.path + "-journal"),
                ).forEach { f ->
                    if (f.exists()) f.delete()
                }
            }
        }

        fun getInstance(context: Context): WebForgeDatabase {
            val appContext = context.applicationContext ?: context
            return instance ?: synchronized(this) {
                instance ?: runCatching {
                    buildPersistent(appContext)
                }.getOrElse {
                    deleteDatabaseFiles(appContext)
                    runCatching { buildPersistent(appContext) }
                        .getOrElse { buildInMemoryFallback(appContext) }
                }.also { instance = it }
            }
        }

        /**
         * Verifies the database schema/file on a background thread and deletes+recreates if corrupted.
         * Never call this on the main thread.
         */
        fun verifyOrResetOnBackground(context: Context): WebForgeDatabase {
            val appContext = context.applicationContext ?: context
            val current = getInstance(appContext)
            return runCatching {
                current.openHelper.writableDatabase
                current
            }.getOrElse {
                synchronized(this) {
                    runCatching { current.close() }
                    instance = null
                    deleteDatabaseFiles(appContext)
                    val recreated = runCatching {
                        buildPersistent(appContext).also { db -> db.openHelper.writableDatabase }
                    }.getOrElse {
                        buildInMemoryFallback(appContext)
                    }
                    instance = recreated
                    recreated
                }
            }
        }
    }
}
