package com.example.truyenhay.data.model.dto.gutendex

import java.io.Serializable

data class GutendexBookResponse(
    val count: Int,
    val next: String?,
    val previous: String?,
    val results: List<GutendexBookDto>
) : Serializable
