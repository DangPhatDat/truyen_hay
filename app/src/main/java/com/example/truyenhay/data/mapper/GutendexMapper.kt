package com.example.truyenhay.data.mapper

import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.model.dto.gutendex.GutendexBookDto

object GutendexMapper {
    fun mapToStory(dto: GutendexBookDto): Story {
        return Story(
            id = "gutendex_${dto.id}",
            title = dto.title,
            author = dto.authors.firstOrNull()?.name ?: "Không rõ tác giả",
            coverUrl = dto.formats["image/jpeg"],
            description = dto.summaries?.firstOrNull() ?: dto.subjects?.firstOrNull() ?: "Chưa có mô tả",
            readUrl = getReadUrl(dto),
            source = StorySource.GUTENDEX,
            downloadCount = dto.download_count ?: 0,
            genres = dto.subjects ?: emptyList()
        )
    }

    private fun getReadUrl(dto: GutendexBookDto): String? {
        return dto.formats.keys.find { it.contains("text/html") }?.let { dto.formats[it] }
            ?: dto.formats.keys.find { it.contains("text/plain") }?.let { dto.formats[it] }
    }
}
