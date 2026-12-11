package com.example.blogadmin.core.network

import com.example.blogadmin.core.session.SessionStore
import com.example.blogadmin.data.BlogApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** 网络入口：组装 OkHttp、Retrofit 与统一的解包、鉴权逻辑。 */
class ApiClient(
    session: SessionStore,
    onUnauthorized: () -> Unit,
    enableLogging: Boolean,
) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor(session))
        .addInterceptor(BaseUrlInterceptor { session.baseUrl })
        .apply {
            if (enableLogging) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Authorization")
                    },
                )
            }
        }
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://placeholder.invalid/")
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .addCallAdapterFactory(EnvelopeCallAdapterFactory(json, onUnauthorized))
        .build()

    val api: BlogApi = retrofit.create(BlogApi::class.java)
}
