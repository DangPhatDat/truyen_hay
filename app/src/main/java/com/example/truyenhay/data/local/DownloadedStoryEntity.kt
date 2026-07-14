package com.example.truyenhay.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_stories", primaryKeys = ["id", "userId"])
data class DownloadedStoryEntity(
    val id: String,
    val userId: String,
    val title: String,
    val author: String,
    val coverUrl: String?,
    val description: String,
    val source: String,
    val readUrl: String?,
    val pageTitle: String?,
    val localContent: String?,
    val localFilePath: String? = null,
    val isLocalAvailable: Boolean = true,
    val downloadCount: Int = 0,
    val downloadedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
