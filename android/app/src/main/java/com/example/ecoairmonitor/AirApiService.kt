package com.example.ecoairmonitor

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface AirApiService {
    @POST("api/v1/air/analyze")
    suspend fun analyzeAir(@Body request: AirMetricsRequest): AirAnalysisResponse
}

object RetrofitClient {
    // 10.0.2.2 — стандартний шлюз Android Emulator до localhost комп'ютера
    private const val BASE_URL = "http://127.0.0.1:8000/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val api: AirApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AirApiService::class.java)
    }
}18