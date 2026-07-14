package com.example.truyenhay.data.local

import androidx.room.*

@Dao
interface DownloadedStoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedStory(story: DownloadedStoryEntity)

    @Query("DELETE FROM downloaded_stories WHERE id = :id AND userId = :userId")
    suspend fun deleteDownloadedStoryById(id: String, userId: String)

    @Query("SELECT * FROM downloaded_stories WHERE userId = :userId ORDER BY downloadedAt DESC")
    suspend fun getAllDownloadedStories(userId: String): List<DownloadedStoryEntity>

    @Query("SELECT * FROM downloaded_stories WHERE id = :id AND userId = :userId")
    suspend fun getDownloadedStoryById(id: String, userId: String): DownloadedStoryEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM downloaded_stories WHERE id = :id AND userId = :userId)")
    suspend fun isDownloaded(id: String, userId: String): Boolean

    @Query("DELETE FROM downloaded_stories WHERE userId = :userId")
    suspend fun deleteAllDownloadedStories(userId: String)

    @Query("SELECT COUNT(*) FROM downloaded_stories WHERE userId = :userId")
    suspend fun getDownloadedStoriesCount(userId: String): Int

    @Query("SELECT SUM(LENGTH(localContent)) FROM downloaded_stories WHERE userId = :userId")
    suspend fun getTotalStorageSize(userId: String): Long?
}
