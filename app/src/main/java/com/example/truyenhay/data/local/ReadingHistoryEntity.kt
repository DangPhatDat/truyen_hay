package com.example.truyenhay.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reading_history", primaryKeys = ["id", "userId"])
data class ReadingHistoryEntity(
    val id: String,
    val userId: String,
    val title: String,
    val author: String,
    val coverUrl: String?,
    val description: String,
    val readUrl: String?,
    val source: String,
    val pageTitle: String?,
    val scrollY: Int = 0,
    val downloadCount: Int = 0,
    val lastReadAt: Long = System.currentTimeMillis()
)
