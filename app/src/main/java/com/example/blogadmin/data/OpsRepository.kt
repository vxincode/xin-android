package com.example.blogadmin.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.blogadmin.core.model.BackupCreated
import com.example.blogadmin.core.model.BackupFile
import com.example.blogadmin.core.model.CacheClearResult
import com.example.blogadmin.core.model.HealthProbe
import com.example.blogadmin.core.model.LogEntry
import com.example.blogadmin.core.model.OpsSettings
import com.example.blogadmin.core.model.SystemStatus
import com.example.blogadmin.core.network.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 运维：系统状态、日志、备份、缓存，以及公开的健康探针。 */
class OpsRepository(private val api: BlogApi) {

    suspend fun status(): SystemStatus = api.opsStatus().requireData()

    /** 公开探针，不需要登录。 */
    suspend fun probe(): HealthProbe = api.health().requireData()

    /** 日志分页。level / category 传 all 表示不过滤。 */
    fun logs(level: String, category: String): Flow<PagingData<LogEntry>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 5,
            enablePlaceholders = false,
        ),
    ) {
        ApiPagingSource { page, size ->
            api.opsLogs(
                page = page,
                pageSize = size,
                category = category.takeIf { it != "all" },
                level = level.takeIf { it != "all" },
                query = null,
            ).requireData()
        }
    }.flow

    suspend fun backups(): List<BackupFile> = api.backups().requireData().items

    suspend fun createBackup(): BackupCreated = api.createBackup().requireData()

    /** scope：site（站点缓存）、dedupe（去重与限流）、all（全部，保留登录会话）。 */
    suspend fun clearCache(scope: String): CacheClearResult =
        api.clearCache(buildJsonObject { put("scope", scope) }).requireData()

    suspend fun settings(): OpsSettings = api.opsSettings().requireData()

    companion object {
        const val PAGE_SIZE = 20
    }
}
