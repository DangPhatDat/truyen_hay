package com.example.truyenhay.data.model

import java.io.Serializable

data class Story(
    val id: String = "",
    val title: String = "",
    val author: String = "",
    val coverUrl: String? = null,
    val description: String = "",
    val readUrl: String? = null,
    val source: StorySource = StorySource.GUTENDEX,
    val pageTitle: String? = null,
    val type: String = "Novel",
    val status: String = "Complete",
    val rating: Double = 0.0,
    val views: Long = 0,
    val downloadCount: Int = 0,
    val chapterCount: Int = 1,
    val genres: List<String> = emptyList(),
    val scrollY: Int = 0,
    val lastReadAt: Long = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isLocalAvailable: Boolean = true,
    val localContent: String? = null,
    val localFilePath: String? = null
) : Serializable {
    fun formatCount(count: Long): String {
        return when {
            count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
            count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
            else -> count.toString()
        }
    }
}
