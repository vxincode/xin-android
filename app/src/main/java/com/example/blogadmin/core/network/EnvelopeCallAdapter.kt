package com.example.blogadmin.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.ResponseBody
import okio.Timeout
import retrofit2.Call
import retrofit2.CallAdapter
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

/**
 * 校验后端统一响应包 `{ code, message, data }`。
 *
 * 接口方法声明的返回类型是 `ApiEnvelope<T>`（挂起函数），转换器按响应包解码；
 * 这里负责把「HTTP 失败」或「code !== 0」统一转成 ApiException，message 取后端的中文提示，
 * 成功时原样把响应包交给调用方，再由 `requireData()` 取出业务数据。
 *
 * 注意：responseType() 必须返回响应包类型。Retrofit 用它选择转换器，
 * 返回内层类型的话，转换器会把整段响应当成业务数据来解析。
 */
class EnvelopeCallAdapterFactory(
    private val json: Json,
    private val onUnauthorized: () -> Unit,
) : CallAdapter.Factory() {

    override fun get(
        returnType: Type,
        annotations: Array<Annotation>,
        retrofit: Retrofit,
    ): CallAdapter<*, *>? {
        if (getRawType(returnType) != Call::class.java) return null
        val envelopeType = getParameterUpperBound(0, returnType as ParameterizedType)
        if (getRawType(envelopeType) != ApiEnvelope::class.java) return null
        return EnvelopeCallAdapter<Any>(envelopeType, json, onUnauthorized)
    }
}

private class EnvelopeCallAdapter<T>(
    private val envelopeType: Type,
    private val json: Json,
    private val onUnauthorized: () -> Unit,
) : CallAdapter<ApiEnvelope<T>, Call<ApiEnvelope<T>>> {

    override fun responseType(): Type = envelopeType

    override fun adapt(call: Call<ApiEnvelope<T>>): Call<ApiEnvelope<T>> =
        EnvelopeCall(call, json, onUnauthorized)
}

private class EnvelopeCall<T>(
    private val delegate: Call<ApiEnvelope<T>>,
    private val json: Json,
    private val onUnauthorized: () -> Unit,
) : Call<ApiEnvelope<T>> {

    override fun enqueue(callback: Callback<ApiEnvelope<T>>) {
        delegate.enqueue(object : Callback<ApiEnvelope<T>> {
            override fun onResponse(call: Call<ApiEnvelope<T>>, response: Response<ApiEnvelope<T>>) {
                try {
                    callback.onResponse(this@EnvelopeCall, Response.success(response.envelopeOrThrow()))
                } catch (e: ApiException) {
                    callback.onFailure(this@EnvelopeCall, e)
                }
            }

            override fun onFailure(call: Call<ApiEnvelope<T>>, t: Throwable) {
                callback.onFailure(this@EnvelopeCall, t)
            }
        })
    }

    override fun execute(): Response<ApiEnvelope<T>> = Response.success(delegate.execute().envelopeOrThrow())

    /** 成功（HTTP 2xx 且 code === 0）时返回响应包，否则抛 ApiException。 */
    private fun Response<ApiEnvelope<T>>.envelopeOrThrow(): ApiEnvelope<T> {
        val body = body()
        if (isSuccessful && body != null && body.code == 0) return body

        val status = code()
        if (status == 401) onUnauthorized()
        val message = body?.message
            ?: messageFromErrorBody(errorBody())
            ?: "请求失败（$status）"
        throw ApiException(message, status)
    }

    /** HTTP 错误时后端同样返回 { code, message, data }，从错误体里取出中文提示。 */
    private fun messageFromErrorBody(errorBody: ResponseBody?): String? = errorBody?.let { raw ->
        runCatching {
            json.parseToJsonElement(raw.string()).jsonObject["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()
    }

    override fun clone(): Call<ApiEnvelope<T>> = EnvelopeCall(delegate.clone(), json, onUnauthorized)

    override fun cancel() = delegate.cancel()

    override fun isExecuted(): Boolean = delegate.isExecuted

    override fun isCanceled(): Boolean = delegate.isCanceled

    override fun request(): Request = delegate.request()

    override fun timeout(): Timeout = delegate.timeout()
}
