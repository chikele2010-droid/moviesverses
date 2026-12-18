package com.example.data.remote

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    private const val TMDB_BASE_URL = "https://api.themoviedb.org/3/"
    private const val PLACEHOLDER_KEY = "MY_TMDB_API_KEY"

    fun hasConfiguredApiKey(): Boolean {
        val key = BuildConfig.TMDB_API_KEY.trim()
        return key.isNotEmpty() && key != PLACEHOLDER_KEY
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val apiKey = BuildConfig.TMDB_API_KEY.trim()
        val requestBuilder = original.newBuilder()

        val urlBuilder = original.url.newBuilder()
            .addQueryParameter("language", "en-US")

        if (apiKey.startsWith("eyJ")) {
            // Supports TMDB v4 Read Access Token if provided
            requestBuilder.addHeader("Authorization", "Bearer $apiKey")
        } else if (apiKey.isNotEmpty() && apiKey != PLACEHOLDER_KEY) {
            urlBuilder.addQueryParameter("api_key", apiKey)
        }

        requestBuilder.url(urlBuilder.build())
        chain.proceed(requestBuilder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val tmdbApiService: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(TMDB_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)
    }
}
