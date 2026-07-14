package com.example.truyenhay.data.model.dto.gutendex

import java.io.Serializable

data class GutendexBookDto(
    val id: Int,
    val title: String,
    val authors: List<GutendexAuthorDto>,
    val summaries: List<String>? = null,
    val subjects: List<String>? = null,
    val languages: List<String>? = null,
    val formats: Map<String, String>,
    val download_count: Int? = null
) : Serializable
