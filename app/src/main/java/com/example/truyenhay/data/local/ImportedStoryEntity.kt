package com.example.truyenhay.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "imported_stories", primaryKeys = ["id", "userId"])
data class ImportedStoryEntity(
    val id: String,
    val userId: String,
    val title: String,
    val author: String,
    val description: String,
    val fileName: String,
    val mimeType: String,
    val fileType: String, // TXT, HTML, EPUB, PDF
    val source: String, // LOCAL_IMPORT, LOCAL_PDF
    val localContent: String?, // For small text files
    val localFilePath: String?, // For larger files or EPUB/PDF
    val coverUrl: String?,
    val importedAt: Long,
    var lastOpenedAt: Long,
    val updatedAt: Long = System.currentTimeMillis()
)
