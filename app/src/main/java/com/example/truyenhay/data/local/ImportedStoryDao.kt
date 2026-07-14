package com.example.truyenhay.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ImportedStoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedStory(story: ImportedStoryEntity)

    @Query("SELECT * FROM imported_stories WHERE userId = :userId ORDER BY lastOpenedAt DESC")
    suspend fun getAllImportedStories(userId: String): List<ImportedStoryEntity>

    @Query("SELECT * FROM imported_stories WHERE id = :id AND userId = :userId")
    suspend fun getImportedStoryById(id: String, userId: String): ImportedStoryEntity?

    @Query("DELETE FROM imported_stories WHERE id = :id AND userId = :userId")
    suspend fun deleteImportedStoryById(id: String, userId: String)

    @Query("UPDATE imported_stories SET lastOpenedAt = :time WHERE id = :id AND userId = :userId")
    suspend fun updateLastOpenedAt(id: String, userId: String, time: Long)
}
