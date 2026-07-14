package com.example.truyenhay.data.model.dto.wikisource

import java.io.Serializable

data class WikisourceParseResponse(
    val parse: WikisourceParseDto?
) : Serializable

data class WikisourceParseDto(
    val title: String,
    val pageid: Int,
    val text: Map<String, String>
) : Serializable
