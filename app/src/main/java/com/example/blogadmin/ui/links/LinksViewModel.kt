package com.example.blogadmin.ui.links

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.model.LinkItem
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.LinkRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 友链管理：审核申请、新增、编辑、删除。 */
class LinksViewModel(private val repo: LinkRepository) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val error: String = "",
        /** all | pending | approved | rejected */
        val status: String = "all",
        val items: List<LinkItem> = emptyList(),
        val pendingId: Int? = null,
        val saving: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        load()
    }

    fun setStatus(status: String) {
        _state.update { it.copy(status = status) }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = "") }
            attempt { repo.list(_state.value.status) }
                .onSuccess { list -> _state.update { it.copy(loading = false, items = list) } }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = error.toUserMessage()) }
                }
        }
    }

    fun approve(link: LinkItem) = act(link.id, "友链已通过") { repo.update(link.id, statusBody("approved")) }

    fun reject(link: LinkItem) = act(link.id, "友链已拒绝") { repo.update(link.id, statusBody("rejected")) }

    fun delete(link: LinkItem) = act(link.id, "友链已删除") { repo.delete(link.id) }

    /** existing 为 null 表示新增。 */
    fun save(
        existing: LinkItem?,
        name: String,
        url: String,
        description: String,
        category: String,
        avatar: String,
        sortOrder: Int,
    ) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val body = buildJsonObject {
                put("name", name.trim())
                put("url", url.trim())
                put("description", description.trim())
                put("category", category.trim())
                put("avatar", avatar.trim())
                put("sortOrder", sortOrder)
            }
            attempt { if (existing == null) repo.create(body) else repo.update(existing.id, body) }
                .onSuccess {
                    _messages.send(if (existing == null) "友链已添加" else "友链已更新")
                    load()
                }
                .onFailure { _messages.send(it.toUserMessage()) }
            _state.update { it.copy(saving = false) }
        }
    }

    private fun statusBody(status: String) = buildJsonObject { put("status", status) }

    private fun act(id: Int, successMessage: String, block: suspend () -> Unit) {
        if (_state.value.pendingId != null) return
        viewModelScope.launch {
            _state.update { it.copy(pendingId = id) }
            attempt { block() }
                .onSuccess {
                    _messages.send(successMessage)
                    load()
                }
                .onFailure { _messages.send(it.toUserMessage()) }
            _state.update { it.copy(pendingId = null) }
        }
    }
}
