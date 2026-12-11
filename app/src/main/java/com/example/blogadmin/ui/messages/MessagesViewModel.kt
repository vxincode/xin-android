package com.example.blogadmin.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.blogadmin.core.model.MessageItem
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.MessageRepository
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

/** 留言与评论审核。 */
class MessagesViewModel(private val repo: MessageRepository) : ViewModel() {

    data class UiState(
        /** all | pending | approved | spam */
        val status: String = "all",
        /** all | guestbook */
        val scope: String = "all",
        val pendingId: Int? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val filter = MutableStateFlow("all" to "all")

    val items: Flow<PagingData<MessageItem>> = combine(filter, repo.version) { current, _ -> current }
        .flatMapLatest { (status, scope) -> repo.messages(status, scope) }
        .cachedIn(viewModelScope)

    fun setStatus(status: String) {
        _state.update { it.copy(status = status) }
        filter.value = status to _state.value.scope
    }

    fun setScope(scope: String) {
        _state.update { it.copy(scope = scope) }
        filter.value = _state.value.status to scope
    }

    fun approve(message: MessageItem) = act(message.id, "留言已通过") { repo.setStatus(message.id, "approved") }

    fun markSpam(message: MessageItem) = act(message.id, "已标记为垃圾") { repo.setStatus(message.id, "spam") }

    fun delete(message: MessageItem) = act(message.id, "留言已删除") { repo.delete(message.id) }

    fun reply(message: MessageItem, content: String) =
        act(message.id, "回复已发送") { repo.reply(message.id, content) }

    private fun act(id: Int, successMessage: String, block: suspend () -> Unit) {
        if (_state.value.pendingId != null) return
        viewModelScope.launch {
            _state.update { it.copy(pendingId = id) }
            attempt { block() }
                .onSuccess { _messages.send(successMessage) }
                .onFailure { _messages.send(it.toUserMessage()) }
            _state.update { it.copy(pendingId = null) }
        }
    }
}
