package com.example.truyenhay.data.api

import android.util.Log
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private const val GUTENDEX_BASE_URL = "https://gutendex.com/"
    private const val WIKISOURCE_BASE_URL = "https://vi.wikisource.org/"
    private const val WIKIMEDIA_BASE_URL = "https://wikimedia.org/api/rest_v1/"
    private const val TAG = "RetrofitClient"

    private val client: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor { message ->
            Log.d(TAG, "OkHttp: $message")
        }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "Mozilla/5.0 (Android Studio; AuraBooks/1.0)")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val gutendexApi: GutendexApi by lazy {
        Retrofit.Builder()
            .baseUrl(GUTENDEX_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GutendexApi::class.java)
    }

    val wikisourceApi: WikisourceApi by lazy {
        Retrofit.Builder()
            .baseUrl(WIKISOURCE_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WikisourceApi::class.java)
    }

    val wikimediaApi: WikimediaApi by lazy {
        Retrofit.Builder()
            .baseUrl(WIKIMEDIA_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WikimediaApi::class.java)
    }
}
