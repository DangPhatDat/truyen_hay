package com.example.truyenhay.data.model.dto.gutendex

import java.io.Serializable

data class GutendexAuthorDto(
    val name: String,
    val birth_year: Int? = null,
    val death_year: Int? = null
) : Serializable
