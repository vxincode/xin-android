package com.example.blogadmin.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.blogadmin.core.model.Paged
import kotlinx.coroutines.CancellationException

/**
 * 服务端分页的通用 PagingSource：页码从 1 开始，是否还有下一页以 pagination.totalPages 为准。
 */
class ApiPagingSource<T : Any>(
    private val fetch: suspend (page: Int, pageSize: Int) -> Paged<T>,
) : PagingSource<Int, T>() {

    override fun getRefreshKey(state: PagingState<Int, T>): Int? =
        state.anchorPosition?.let { anchor ->
            val page = state.closestPageToPosition(anchor)
            page?.prevKey?.plus(1) ?: page?.nextKey?.minus(1)
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> = try {
        val page = params.key ?: 1
        val data = fetch(page, params.loadSize.coerceAtMost(MAX_PAGE_SIZE))
        LoadResult.Page(
            data = data.items,
            prevKey = if (page <= 1) null else page - 1,
            nextKey = if (page >= data.pagination.totalPages || data.items.isEmpty()) null else page + 1,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LoadResult.Error(e)
    }

    private companion object {
        /** 后端各列表接口的上限 */
        const val MAX_PAGE_SIZE = 100
    }
}
