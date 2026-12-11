package com.example.blogadmin.core.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 按设备本地时区展示，例如 2026-12-09 21:30；为空时显示破折号。 */
fun Instant?.formatDateTime(): String =
    this?.atZone(ZoneId.systemDefault())?.format(dateTimeFormatter) ?: "—"

fun Instant.toLocalDateTime(): LocalDateTime = atZone(ZoneId.systemDefault()).toLocalDateTime()

fun LocalDateTime.toInstant(): Instant = atZone(ZoneId.systemDefault()).toInstant()
