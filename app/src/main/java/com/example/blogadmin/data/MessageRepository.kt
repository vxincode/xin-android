package com.example.blogadmin.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.blogadmin.core.model.MessageItem
import com.example.blogadmin.core.model.MessageReply
import com.example.blogadmin.core.network.requireData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 留言与评论的审核：列表、状态、回复、删除。 */
class MessageRepository(private val api: BlogApi) {

    /** 每次写操作版本号加一；列表据此刷新。 */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    /**
     * status：all | pending | approved | spam
     * scope：all（留言板与文章评论）、guestbook（只留言板）、post（指定文章，需另传 postId）
     */
    fun messages(status: String, scope: String): Flow<PagingData<MessageItem>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 5,
            enablePlaceholders = false,
        ),
    ) {
        ApiPagingSource { page, size ->
            api.messages(
                status = status.takeIf { it != "all" },
                scope = scope,
                page = page,
                pageSize = size,
            ).requireData()
        }
    }.flow

    suspend fun setStatus(id: Int, status: String) {
        api.updateMessageStatus(id, buildJsonObject { put("status", status) }).requireData()
        bump()
    }

    suspend fun delete(id: Int) {
        api.deleteMessage(id).requireData()
        bump()
    }

    suspend fun reply(id: Int, content: String): MessageReply {
        val reply = api.replyMessage(id, buildJsonObject { put("content", content) }).requireData()
        bump()
        return reply
    }

    private fun bump() {
        _version.update { it + 1 }
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
