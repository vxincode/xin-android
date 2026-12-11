package com.example.blogadmin.ui.moments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.BuildConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.blogadmin.core.draft.DraftStore
import com.example.blogadmin.core.draft.MomentDraftPayload
import com.example.blogadmin.core.model.Moment
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.MomentRepository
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

class MomentsViewModel(
    private val moments: MomentRepository,
    private val draftStore: DraftStore,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    /** 站点地址（内置） */
    val baseUrl: String = BuildConfig.SITE_URL

    private val _drafts = MutableStateFlow<List<LocalDraftItem>>(emptyList())
    val drafts: StateFlow<List<LocalDraftItem>> = _drafts.asStateFlow()

    /** 正在执行操作的条目 id：显示加载状态，并防止重复点击。 */
    private val _pendingId = MutableStateFlow<Int?>(null)
    val pendingId: StateFlow<Int?> = _pendingId.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val refreshTick = MutableStateFlow(0)

    // 版本号变化说明有写操作（列表里的操作，或编辑器里保存后返回），重新拉取
    val items: Flow<PagingData<Moment>> = combine(refreshTick, moments.version) { _, _ -> }
        .flatMapLatest { moments.moments() }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            draftStore.drafts.collect { list ->
                _drafts.value = list.filter { it.type == "moment" }.map { draft ->
                    LocalDraftItem(
                        targetId = draft.targetId,
                        title = draftSummary(draft.payload),
                        updatedAt = draft.updatedAt,
                    )
                }
            }
        }
    }

    fun refresh() {
        refreshTick.update { it + 1 }
    }

    fun togglePinned(moment: Moment) {
        val message = if (moment.pinned) "已取消置顶" else "说说已置顶"
        mutate(moment.id, message) { moments.setPinned(moment.id, !moment.pinned) }
    }

    fun delete(moment: Moment) {
        mutate(moment.id, "说说已删除") { moments.delete(moment.id) }
    }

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

    private fun draftSummary(payload: String): String =
        runCatching { json.decodeFromString<MomentDraftPayload>(payload).content }
            .getOrNull()
            ?.take(30)
            ?.ifBlank { "空白草稿" }
            ?: "空白草稿"
}
