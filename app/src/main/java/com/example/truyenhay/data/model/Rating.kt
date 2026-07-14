package com.example.truyenhay.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

data class Rating(
    val id: String = "",
    val storyId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatar: String? = null,
    val ratingValue: Int = 0,
    val reviewText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
