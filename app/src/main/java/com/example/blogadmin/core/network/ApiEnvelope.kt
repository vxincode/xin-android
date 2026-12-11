package com.example.blogadmin.core.network

import kotlinx.serialization.Serializable

/** 后端统一的响应包：code === 0 表示成功，data 里是业务数据。 */
@Serializable
data class ApiEnvelope<T>(
    val code: Int,
    val message: String,
    val data: T? = null,
)

/** 接口调用失败：message 是后端返回的中文提示，可以直接展示。 */
class ApiException(message: String, val status: Int) : Exception(message)

/** 取出响应包里的业务数据；服务端没有返回数据时按失败处理。 */
fun <T> ApiEnvelope<T>.requireData(): T =
    data ?: throw ApiException(if (code == 0) "服务器没有返回数据" else message, code)
