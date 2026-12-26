package com.example.androidgpssportsmap.api

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object Connection {

    private const val BASE_URL = "https://ardzek-backend.proxy.itcollege.ee/"

    @Volatile
    var accessToken: String? = null

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val token = accessToken
            val request = if (token == null) {
                chain.request()
            } else {
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
            chain.proceed(request)
        }
        .build()

    val api: ApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)
}