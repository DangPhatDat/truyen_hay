package com.example.truyenhay.data.api

import com.example.truyenhay.data.model.dto.wikimedia.PageviewsResponse
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path

interface WikimediaApi {
    @GET("metrics/pageviews/per-article/{project}/{access}/{agent}/{article}/{granularity}/{start}/{end}")
    fun getPageviews(
        @Path("project") project: String,
        @Path("access") access: String = "all-access",
        @Path("agent") agent: String = "user",
        @Path("article") article: String,
        @Path("granularity") granularity: String = "daily",
        @Path("start") start: String,
        @Path("end") end: String
    ): Call<PageviewsResponse>
}
