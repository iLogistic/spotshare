package com.spotshare.app.data.remote

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

class NetworkModule(
    val baseUrl: String,
    tokenProvider: () -> String?,
    onTokenRejected: (token: String) -> Unit,
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val token = tokenProvider()
            val request = if (token != null) {
                chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            } else {
                chain.request()
            }
            val response = chain.proceed(request)
            if (response.code == 401 && token != null) onTokenRejected(token)
            response
        }
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val users: UsersApi = retrofit.create(UsersApi::class.java)
    val content: ContentApi = retrofit.create(ContentApi::class.java)
    val interactions: InteractionsApi = retrofit.create(InteractionsApi::class.java)
    val social: SocialApi = retrofit.create(SocialApi::class.java)
    val notifications: NotificationsApi = retrofit.create(NotificationsApi::class.java)

    fun mediaUrl(path: String?): String? = path?.let { baseUrl.trimEnd('/') + it }
}
