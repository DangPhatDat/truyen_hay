package com.example.truyenhay.data.api

import com.example.truyenhay.data.model.dto.gutendex.GutendexBookResponse
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface GutendexApi {
    @GET("books/")
    fun getBooks(
        @Query("search") search: String? = null,
        @Query("topic") topic: String? = null,
        @Query("languages") languages: String? = "en",
        @Query("mime_type") mimeType: String? = null,
        @Query("page") page: Int? = null
    ): Call<GutendexBookResponse>
}
