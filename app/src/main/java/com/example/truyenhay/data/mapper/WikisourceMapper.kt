package com.example.truyenhay.data.mapper

import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.model.dto.wikisource.WikisourceSearchItemDto

object WikisourceMapper {
    fun mapToStory(dto: WikisourceSearchItemDto): Story {
        return Story(
            id = "wikisource_${dto.title}",
            title = dto.title,
            author = "Wikisource tiếng Việt",
            coverUrl = null,
            description = stripHtml(dto.snippet),
            source = StorySource.WIKISOURCE_VI,
            pageTitle = dto.title
        )
    }

    private fun stripHtml(html: String): String {
        return html.replace(Regex("<[^>]*>"), "").trim()
    }
}
