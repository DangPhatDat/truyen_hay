package com.example.truyenhay.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_stories", primaryKeys = ["id", "userId"])
data class FavoriteStoryEntity(
    val id: String,
    val userId: String, // Thêm userId để phân biệt bookmark theo tài khoản
    val title: String,
    val author: String,
    val coverUrl: String?,
    val description: String,
    val readUrl: String?,
    val source: String,
    val pageTitle: String?,
    val downloadCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
