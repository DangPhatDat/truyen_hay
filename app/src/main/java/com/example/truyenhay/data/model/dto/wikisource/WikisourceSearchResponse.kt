package com.example.truyenhay.data.model.dto.wikisource

import java.io.Serializable

data class WikisourceSearchResponse(
    val query: WikisourceQueryDto?
) : Serializable

data class WikisourceQueryDto(
    val search: List<WikisourceSearchItemDto>
) : Serializable

data class WikisourceSearchItemDto(
    val ns: Int,
    val title: String,
    val pageid: Int,
    val size: Int,
    val wordcount: Int,
    val snippet: String,
    val timestamp: String
) : Serializable
