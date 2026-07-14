package com.example.truyenhay.data.api

import com.example.truyenhay.data.model.dto.wikisource.WikisourceParseResponse
import com.example.truyenhay.data.model.dto.wikisource.WikisourceSearchResponse
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface WikisourceApi {
    @GET("w/api.php")
    fun search(
        @Query("srsearch") keyword: String,
        @Query("action") action: String = "query",
        @Query("list") list: String = "search",
        @Query("format") format: String = "json",
        @Query("origin") origin: String = "*"
    ): Call<WikisourceSearchResponse>

    @GET("w/api.php")
    fun parse(
        @Query("page") pageTitle: String,
        @Query("action") action: String = "parse",
        @Query("prop") prop: String = "text",
        @Query("format") format: String = "json",
        @Query("origin") origin: String = "*"
    ): Call<WikisourceParseResponse>
}
