package com.example.blogadmin.core.network

import kotlinx.coroutines.CancellationException
import java.io.IOException

/**
 * 执行一段可能失败的代码并返回 Result。
 * 协程取消属于正常控制流，直接往外抛，不当成失败。
 */
inline fun <T> attempt(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

/** 把任意异常转成可以直接展示的中文文案。 */
fun Throwable.toUserMessage(): String = when (this) {
    is ApiException -> message ?: "操作失败，请稍后再试"
    is IOException -> "网络请求失败，请检查网络连接"
    else -> message ?: "操作失败，请稍后再试"
}
