package com.example.truyenhay.data.model.dto.wikimedia

import java.io.Serializable

data class PageviewsResponse(
    val items: List<PageviewItem>? = null
) : Serializable

data class PageviewItem(
    val views: Long = 0
) : Serializable
