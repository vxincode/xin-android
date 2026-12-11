package com.example.blogadmin.core.util

/** 把站内相对路径（/api/uploads/...、/api/media/...）拼成完整地址；已经是 http(s) 的原样返回。 */
fun String.absolute(baseUrl: String): String =
    if (startsWith("http://") || startsWith("https://")) this else baseUrl.trimEnd('/') + this
