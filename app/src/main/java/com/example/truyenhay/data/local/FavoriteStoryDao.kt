package com.example.truyenhay.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteStoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertFavorite(story: FavoriteStoryEntity)

    @Query("DELETE FROM favorite_stories WHERE id = :id AND userId = :userId")
    fun deleteFavoriteById(id: String, userId: String)

    @Query("SELECT * FROM favorite_stories WHERE userId = :userId ORDER BY addedAt DESC")
    fun getAllFavorites(userId: String): List<FavoriteStoryEntity>

    @Query("SELECT * FROM favorite_stories WHERE userId = :userId ORDER BY addedAt DESC")
    fun getAllFavoritesFlow(userId: String): Flow<List<FavoriteStoryEntity>>

    @Query("SELECT * FROM favorite_stories WHERE id = :id AND userId = :userId")
    fun getFavoriteById(id: String, userId: String): FavoriteStoryEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_stories WHERE id = :id AND userId = :userId)")
    fun isFavorite(id: String, userId: String): Boolean
}
