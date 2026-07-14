package com.example.truyenhay.data.local

import androidx.room.*

@Dao
interface ReadingHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertOrUpdateHistory(story: ReadingHistoryEntity)

    @Query("SELECT * FROM reading_history WHERE userId = :userId ORDER BY lastReadAt DESC")
    fun getAllHistory(userId: String): List<ReadingHistoryEntity>

    @Query("SELECT * FROM reading_history WHERE userId = :userId ORDER BY lastReadAt DESC LIMIT 3")
    fun getRecentHistory(userId: String): List<ReadingHistoryEntity>

    @Query("SELECT * FROM reading_history WHERE id = :id AND userId = :userId")
    fun getHistoryById(id: String, userId: String): ReadingHistoryEntity?

    @Query("UPDATE reading_history SET scrollY = :scrollY, lastReadAt = :lastReadAt WHERE id = :storyId AND userId = :userId")
    fun updateScrollPosition(storyId: String, userId: String, scrollY: Int, lastReadAt: Long)

    @Query("DELETE FROM reading_history WHERE id = :id AND userId = :userId")
    fun deleteHistoryById(id: String, userId: String)

    @Query("DELETE FROM reading_history WHERE userId = :userId")
    fun clearHistory(userId: String)
}
