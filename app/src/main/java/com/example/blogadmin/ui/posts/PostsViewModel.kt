package com.example.blogadmin.ui.posts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.BuildConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.blogadmin.core.draft.DraftStore
import com.example.blogadmin.core.draft.PostDraftPayload
import com.example.blogadmin.core.model.Category
import com.example.blogadmin.core.model.PostStatus
import com.example.blogadmin.core.model.PostSummary
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.PostFilter
import com.example.blogadmin.data.PostRepository
import com.example.blogadmin.ui.components.LocalDraftItem
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class PostsViewModel(
    private val posts: PostRepository,
    private val draftStore: DraftStore,
) : ViewModel() {

    data class Filter(
        /** all | published | draft */
        val status: String = "all",
        val categorySlug: String? = null,
        val query: String = "",
        /** latest | oldest | popular */
        val sort: String = "latest",
    )

    private val json = Json { ignoreUnknownKeys = true }

    /** 站点地址（内置），用于拼接文章链接 */
    val baseUrl: String = BuildConfig.SITE_URL

    private val _filter = MutableStateFlow(Filter())
    val filter: StateFlow<Filter> = _filter.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories.asStateFlow()

    private val _drafts = MutableStateFlow<List<LocalDraftItem>>(emptyList())
    val drafts: StateFlow<List<LocalDraftItem>> = _drafts.asStateFlow()

    /** 正在执行操作的条目 id：显示加载状态，并防止重复点击。 */
    private val _pendingId = MutableStateFlow<Int?>(null)
    val pendingId: StateFlow<Int?> = _pendingId.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val refreshTick = MutableStateFlow(0)

    // 版本号变化说明有写操作（列表里的操作，或编辑器里保存后返回），重新拉取
    val items: Flow<PagingData<PostSummary>> =
        combine(_filter, refreshTick, posts.version) { filter, _, _ -> filter }
            .flatMapLatest { posts.posts(it.toRepositoryFilter()) }
            .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            attempt { posts.categories() }.onSuccess { _categories.value = it }
        }
        viewModelScope.launch {
            draftStore.drafts.collect { list ->
                _drafts.value = list.filter { it.type == "post" }.map { draft ->
                    LocalDraftItem(
                        targetId = draft.targetId,
                        title = draftTitle(draft.payload),
                        updatedAt = draft.updatedAt,
                    )
                }
            }
        }
    }

    fun setStatus(status: String) {
        _filter.update { it.copy(status = status) }
    }

    fun setCategory(slug: String?) {
        _filter.update { it.copy(categorySlug = slug) }
    }

    fun setQuery(query: String) {
        _filter.update { it.copy(query = query) }
    }

    fun setSort(sort: String) {
        _filter.update { it.copy(sort = sort) }
    }

    fun refresh() {
        refreshTick.update { it + 1 }
    }

    fun toggleStatus(post: PostSummary) {
        val next = if (post.status == PostStatus.Published) PostStatus.Draft else PostStatus.Published
        val message = if (next == PostStatus.Published) "文章已发布" else "文章已撤回为草稿"
        mutate(post.id, message) { posts.setStatus(post.id, next) }
    }

    fun togglePinned(post: PostSummary) {
        val message = if (post.pinned) "已取消置顶" else "文章已置顶"
        mutate(post.id, message) { posts.setPinned(post.id, !post.pinned) }
    }

    fun delete(post: PostSummary) {
        mutate(post.id, "文章已删除") { posts.delete(post.id) }
    }

    fun regenerateSummary(post: PostSummary) {
        if (_pendingId.value != null) return
        viewModelScope.launch {
            _pendingId.value = post.id
            attempt { posts.regenerateSummary(post.id) }
                .onSuccess { result ->
                    _messages.send(summaryMessage(result.aiSummaryModel))
                    refresh()
                }
                .onFailure { _messages.send(it.toUserMessage()) }
            _pendingId.value = null
        }
    }

    /** 执行一次列表操作：成功后提示（仓库的版本号变化会让列表自动刷新），失败时展示后端的中文提示。 */
    private fun mutate(id: Int, successMessage: String, block: suspend () -> Unit) {
        if (_pendingId.value != null) return
        viewModelScope.launch {
            _pendingId.value = id
            attempt { block() }
                .onSuccess { _messages.send(successMessage) }
                .onFailure { _messages.send(it.toUserMessage()) }
            _pendingId.value = null
        }
    }

    private fun Filter.toRepositoryFilter() = PostFilter(
        status = status,
        categorySlug = categorySlug,
        query = query,
        sort = sort,
    )

    private fun draftTitle(payload: String): String =
        runCatching { json.decodeFromString<PostDraftPayload>(payload).title }
            .getOrNull()
            ?.ifBlank { "未命名草稿" }
            ?: "未命名草稿"
}

/** AI 摘要的提示：服务端回退到本地摘要时要说清楚，避免以为 AI 正常工作了。 */
internal fun summaryMessage(model: String): String =
    if (model.isEmpty() || model == "local") {
        "AI 接口没有返回内容，已改用本地摘要"
    } else {
        "摘要已重新生成（$model）"
    }
