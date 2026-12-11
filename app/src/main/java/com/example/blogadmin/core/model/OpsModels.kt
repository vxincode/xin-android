@file:UseSerializers(InstantSerializer::class)

package com.example.blogadmin.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.JsonObject
import java.time.Instant

/* ------------------------------ 系统状态 ------------------------------ */

@Serializable
data class SystemStatus(
    val checkedAt: Instant,
    val app: AppStatus,
    val database: DatabaseStatus,
    val redis: RedisStatus,
    val storage: StorageStatus,
    val logs: LogsStatus,
    val backups: BackupsStatus,
)

@Serializable
data class AppStatus(
    val ok: Boolean,
    val detail: String = "",
    val version: String = "",
    val node: String = "",
    val platform: String = "",
    val uptimeSeconds: Long = 0,
    val memory: MemoryUsage = MemoryUsage(),
)

@Serializable
data class MemoryUsage(
    val rss: Long = 0,
    val heapUsed: Long = 0,
    val heapTotal: Long = 0,
)

@Serializable
data class DatabaseStatus(
    val ok: Boolean,
    val detail: String = "",
    val latencyMs: Long = 0,
    val sizeBytes: Long = 0,
    /** 各表行数 */
    val tables: Map<String, Long> = emptyMap(),
)

@Serializable
data class RedisStatus(
    val ok: Boolean,
    val detail: String = "",
    val latencyMs: Long = 0,
    val keys: Long = 0,
    val memoryBytes: Long = 0,
)

@Serializable
data class StorageStatus(
    val ok: Boolean,
    val detail: String = "",
    /** local | s3 */
    val driver: String = "local",
    val local: LocalUsage = LocalUsage(),
    val media: MediaUsage = MediaUsage(),
    val objectStorage: ObjectStorageCheck = ObjectStorageCheck(),
)

@Serializable
data class LocalUsage(val files: Long = 0, val bytes: Long = 0)

@Serializable
data class MediaUsage(val count: Long = 0, val bytes: Long = 0)

@Serializable
data class ObjectStorageCheck(val ok: Boolean = false, val message: String = "")

@Serializable
data class LogsStatus(
    val ok: Boolean,
    val detail: String = "",
    val count: Long = 0,
)

@Serializable
data class BackupsStatus(
    val ok: Boolean,
    val detail: String = "",
    val count: Long = 0,
    val bytes: Long = 0,
)

/* -------------------------------- 日志 -------------------------------- */

@Serializable
data class LogEntry(
    val id: Int,
    /** info | warn | error */
    val level: String,
    /** ops | backup | mail | storage | access */
    val category: String,
    val message: String,
    val detail: JsonObject = JsonObject(emptyMap()),
    val createdAt: Instant,
)

@Serializable
data class LogsCleared(
    val deleted: Long,
    val days: Int? = null,
)

/* -------------------------------- 备份 -------------------------------- */

@Serializable
data class BackupFile(
    val name: String,
    val size: Long,
    val createdAt: Instant,
)

@Serializable
data class BackupList(
    val items: List<BackupFile> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class BackupCreated(
    val name: String,
    val size: Long,
    val createdAt: Instant,
    val tables: Map<String, Long> = emptyMap(),
)

/* ------------------------------ 缓存与设置 ------------------------------ */

@Serializable
data class CacheClearResult(
    /** site | dedupe | all */
    val scope: String,
    val deleted: Long,
    val scanned: Long,
)

@Serializable
data class OpsSettings(
    val autoBackup: Boolean = false,
    val backupTime: String = "",
    val backupKeep: Int = 0,
    val cleanupEnabled: Boolean = false,
    val logsKeepDays: Int = 0,
    val nextRunAt: Instant? = null,
)

/* -------------------------------- 探针 -------------------------------- */

/** 公开的健康探针：应用、数据库、Redis 三项。 */
@Serializable
data class HealthProbe(
    /** ok | degraded */
    val status: String,
    val checkedAt: Instant,
    val checks: HealthChecks = HealthChecks(),
)

@Serializable
data class HealthChecks(
    val app: ProbeCheck = ProbeCheck(),
    val database: ProbeCheck = ProbeCheck(),
    val redis: ProbeCheck = ProbeCheck(),
)

@Serializable
data class ProbeCheck(
    val ok: Boolean = false,
    val latencyMs: Long = 0,
    val detail: String = "",
)
