package com.example.blogadmin.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.blogadmin.core.model.Moment
import com.example.blogadmin.core.network.ApiException
import com.example.blogadmin.core.network.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

class MomentRepository(private val api: BlogApi) {

    /** 每次写操作版本号加一；列表页据此重新拉取（包括从编辑器保存后返回）。 */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    /**
     * 后端没有「取单条说说」的接口，编辑时需要的数据来自列表。
     * 这里缓存列表里已经取到的条目；缓存里没有时再按页查找。
     */
    private val cache = ConcurrentHashMap<Int, Moment>()

    /** 顺序由服务端决定：置顶在前，再按时间倒序。 */
    fun moments(): Flow<PagingData<Moment>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 5,
            enablePlaceholders = false,
        ),
    ) {
        ApiPagingSource { page, size ->
            api.moments(page, size).requireData().also { data -> data.items.forEach { cache[it.id] = it } }
        }
    }.flow

    suspend fun get(id: Int): Moment {
        cache[id]?.let { return it }
        var page = 1
        while (page <= MAX_SEARCH_PAGES) {
            val data = api.moments(page, 100).requireData()
            data.items.forEach { cache[it.id] = it }
            cache[id]?.let { return it }
            if (page >= data.pagination.totalPages) break
            page += 1
        }
        throw ApiException("说说不存在", 404)
    }

    suspend fun create(body: JsonObject): Moment {
        val moment = api.createMoment(body).requireData()
        cache[moment.id] = moment
        bump()
        return moment
    }

    suspend fun update(id: Int, body: JsonObject): Moment {
        val moment = api.updateMoment(id, body).requireData()
        cache[id] = moment
        bump()
        return moment
    }

    suspend fun delete(id: Int) {
        api.deleteMoment(id).requireData()
        cache.remove(id)
        bump()
    }

    suspend fun setPinned(id: Int, pinned: Boolean) {
        val moment = api.updateMoment(id, buildJsonObject { put("pinned", pinned) }).requireData()
        cache[id] = moment
        bump()
    }

    private fun bump() {
        _version.update { it + 1 }
    }

    companion object {
        const val PAGE_SIZE = 20

        /** 缓存里找不到时最多翻 10 页（1000 条） */
        private const val MAX_SEARCH_PAGES = 10
    }
}
