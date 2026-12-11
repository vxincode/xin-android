package com.example.blogadmin.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.blogadmin.core.model.AiSummaryResult
import com.example.blogadmin.core.model.Category
import com.example.blogadmin.core.model.PostDetail
import com.example.blogadmin.core.model.PostStatus
import com.example.blogadmin.core.model.PostSummary
import com.example.blogadmin.core.model.PreviewResult
import com.example.blogadmin.core.network.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 文章列表的筛选条件。 */
data class PostFilter(
    /** all | published | draft */
    val status: String = "all",
    val categorySlug: String? = null,
    val query: String = "",
    /** latest | oldest | popular */
    val sort: String = "latest",
)

class PostRepository(private val api: BlogApi) {

    /** 每次写操作版本号加一；列表页据此重新拉取（包括从编辑器保存后返回）。 */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun posts(filter: PostFilter): Flow<PagingData<PostSummary>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            // 默认首屏会请求 3 倍页大小，这里固定成 1 倍，保证页码对得上
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 5,
            enablePlaceholders = false,
        ),
    ) {
        ApiPagingSource { page, size ->
            api.posts(
                status = filter.status.takeIf { it != "all" },
                category = filter.categorySlug,
                query = filter.query.takeIf { it.isNotBlank() },
                sort = filter.sort,
                page = page,
                pageSize = size,
            ).requireData()
        }
    }.flow

    suspend fun categories(): List<Category> = api.categories().requireData()

    suspend fun get(id: Int): PostDetail = api.post(id).requireData()

    suspend fun create(body: JsonObject): PostDetail {
        val post = api.createPost(body).requireData()
        bump()
        return post
    }

    suspend fun update(id: Int, body: JsonObject): PostDetail {
        val post = api.updatePost(id, body).requireData()
        bump()
        return post
    }

    suspend fun delete(id: Int) {
        api.deletePost(id).requireData()
        bump()
    }

    suspend fun setStatus(id: Int, status: PostStatus) {
        api.updatePost(id, buildJsonObject { put("status", status.wire) }).requireData()
        bump()
    }

    suspend fun setPinned(id: Int, pinned: Boolean) {
        api.updatePost(id, buildJsonObject { put("pinned", pinned) }).requireData()
        bump()
    }

    suspend fun regenerateSummary(id: Int): AiSummaryResult = api.regenerateSummary(id).requireData()

    /** 预览与正式渲染使用同一条管线，字数、阅读时长、目录都由服务端算。 */
    suspend fun preview(content: String): PreviewResult =
        api.preview(buildJsonObject { put("content", JsonPrimitive(content)) }).requireData()

    private fun bump() {
        _version.update { it + 1 }
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
