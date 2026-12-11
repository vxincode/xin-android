package com.example.blogadmin.core.network

import com.example.blogadmin.core.session.SessionStore
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** 给每个请求带上 Bearer Token。 */
class AuthInterceptor(private val session: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("Authorization", "Bearer ${session.snapshot.token}")
            .build()
        return chain.proceed(request)
    }
}

/**
 * 把请求地址换成内置的站点地址：Retrofit 用的是占位 baseUrl，
 * 真正的站点地址来自 BuildConfig.SITE_URL（专用客户端，登录页不填写）。
 */
class BaseUrlInterceptor(private val baseUrl: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val base = baseUrl().toHttpUrlOrNull() ?: throw IOException("站点地址无效，请重新登录")
        val url = base.newBuilder()
            .addEncodedPathSegments(request.url.encodedPath.trimStart('/'))
            .encodedQuery(request.url.encodedQuery)
            .build()
        return chain.proceed(request.newBuilder().url(url).build())
    }
}
