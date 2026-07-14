package com.example.truyenhay.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [FavoriteStoryEntity::class, ReadingHistoryEntity::class, DownloadedStoryEntity::class, ImportedStoryEntity::class], version = 9, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteStoryDao(): FavoriteStoryDao
    abstract fun readingHistoryDao(): ReadingHistoryDao
    abstract fun downloadedStoryDao(): DownloadedStoryDao
    abstract fun importedStoryDao(): ImportedStoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE reading_history ADD COLUMN scrollY INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `downloaded_stories` (
                        `id` TEXT NOT NULL, 
                        `title` TEXT NOT NULL, 
                        `author` TEXT NOT NULL, 
                        `coverUrl` TEXT, 
                        `description` TEXT NOT NULL, 
                        `source` TEXT NOT NULL, 
                        `readUrl` TEXT, 
                        `pageTitle` TEXT, 
                        `localContent` TEXT, 
                        `localFilePath` TEXT, 
                        `downloadedAt` INTEGER NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE favorite_stories ADD COLUMN downloadCount INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE reading_history ADD COLUMN downloadCount INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE downloaded_stories ADD COLUMN downloadCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `imported_stories` (
                        `id` TEXT NOT NULL, 
                        `title` TEXT NOT NULL, 
                        `author` TEXT NOT NULL, 
                        `description` TEXT NOT NULL, 
                        `fileName` TEXT NOT NULL, 
                        `mimeType` TEXT NOT NULL, 
                        `fileType` TEXT NOT NULL, 
                        `source` TEXT NOT NULL, 
                        `localContent` TEXT, 
                        `localFilePath` TEXT, 
                        `coverUrl` TEXT, 
                        `importedAt` INTEGER NOT NULL, 
                        `lastOpenedAt` INTEGER NOT NULL, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Việc thay đổi Khóa chính (PK) thành (id, userId) yêu cầu tạo lại các bảng
                
                // 1. Danh sách truyện yêu thích
                database.execSQL("CREATE TABLE `favorite_stories_new` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `coverUrl` TEXT, `description` TEXT NOT NULL, `readUrl` TEXT, `source` TEXT NOT NULL, `pageTitle` TEXT, `downloadCount` INTEGER NOT NULL DEFAULT 0, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`, `userId`))")
                database.execSQL("INSERT INTO `favorite_stories_new` (id, userId, title, author, coverUrl, description, readUrl, source, pageTitle, downloadCount, addedAt) SELECT id, '', title, author, coverUrl, description, readUrl, source, pageTitle, downloadCount, addedAt FROM favorite_stories")
                database.execSQL("DROP TABLE favorite_stories")
                database.execSQL("ALTER TABLE favorite_stories_new RENAME TO favorite_stories")

                // 2. Lịch sử đọc
                database.execSQL("CREATE TABLE `reading_history_new` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `coverUrl` TEXT, `description` TEXT NOT NULL, `readUrl` TEXT, `source` TEXT NOT NULL, `pageTitle` TEXT, `scrollY` INTEGER NOT NULL DEFAULT 0, `downloadCount` INTEGER NOT NULL DEFAULT 0, `lastReadAt` INTEGER NOT NULL, PRIMARY KEY(`id`, `userId`))")
                database.execSQL("INSERT INTO `reading_history_new` (id, userId, title, author, coverUrl, description, readUrl, source, pageTitle, scrollY, downloadCount, lastReadAt) SELECT id, '', title, author, coverUrl, description, readUrl, source, pageTitle, scrollY, downloadCount, lastReadAt FROM reading_history")
                database.execSQL("DROP TABLE reading_history")
                database.execSQL("ALTER TABLE reading_history_new RENAME TO reading_history")

                // 3. Truyện đã tải xuống
                database.execSQL("CREATE TABLE `downloaded_stories_new` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `coverUrl` TEXT, `description` TEXT NOT NULL, `source` TEXT NOT NULL, `readUrl` TEXT, `pageTitle` TEXT, `localContent` TEXT, `localFilePath` TEXT, `downloadedAt` INTEGER NOT NULL, `downloadCount` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`, `userId`))")
                database.execSQL("INSERT INTO `downloaded_stories_new` (id, userId, title, author, coverUrl, description, source, readUrl, pageTitle, localContent, localFilePath, downloadedAt, downloadCount) SELECT id, '', title, author, coverUrl, description, source, readUrl, pageTitle, localContent, localFilePath, downloadedAt, downloadCount FROM downloaded_stories")
                database.execSQL("DROP TABLE downloaded_stories")
                database.execSQL("ALTER TABLE downloaded_stories_new RENAME TO downloaded_stories")

                // 4. Truyện đã nhập (Imported)
                database.execSQL("CREATE TABLE `imported_stories_new` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `description` TEXT NOT NULL, `fileName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `fileType` TEXT NOT NULL, `source` TEXT NOT NULL, `localContent` TEXT, `localFilePath` TEXT, `coverUrl` TEXT, `importedAt` INTEGER NOT NULL, `lastOpenedAt` INTEGER NOT NULL, PRIMARY KEY(`id`, `userId`))")
                database.execSQL("INSERT INTO `imported_stories_new` (id, userId, title, author, description, fileName, mimeType, fileType, source, localContent, localFilePath, coverUrl, importedAt, lastOpenedAt) SELECT id, '', title, author, description, fileName, mimeType, fileType, source, localContent, localFilePath, coverUrl, importedAt, lastOpenedAt FROM imported_stories")
                database.execSQL("DROP TABLE imported_stories")
                database.execSQL("ALTER TABLE imported_stories_new RENAME TO imported_stories")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Tăng phiên bản để xử lý thay đổi schema chính xác
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE favorite_stories ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE downloaded_stories ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE imported_stories ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE downloaded_stories ADD COLUMN isLocalAvailable INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aura_books_db"
                )
                .addMigrations(
                    MIGRATION_1_2, 
                    MIGRATION_2_3, 
                    MIGRATION_3_4, 
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9
                )
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
