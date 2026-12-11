package com.example.blogadmin.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.model.Category
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.CategoryRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 分类管理：新增、编辑、删除（删除后文章的分类会变为空）。 */
class CategoriesViewModel(private val repo: CategoryRepository) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val error: String = "",
        val items: List<Category> = emptyList(),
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

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = "") }
            attempt { repo.list() }
                .onSuccess { list -> _state.update { it.copy(loading = false, items = list) } }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = error.toUserMessage()) }
                }
        }
    }

    /** existing 为 null 表示新增。 */
    fun save(existing: Category?, name: String, slug: String, description: String, sortOrder: Int) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val body = buildJsonObject {
                put("name", name.trim())
                put("slug", slug.trim())
                put("description", description.trim())
                put("sortOrder", sortOrder)
            }
            attempt { if (existing == null) repo.create(body) else repo.update(existing.id, body) }
                .onSuccess {
                    _messages.send(if (existing == null) "分类已添加" else "分类已更新")
                    load()
                }
                .onFailure { _messages.send(it.toUserMessage()) }
            _state.update { it.copy(saving = false) }
        }
    }

    fun delete(category: Category) {
        if (_state.value.pendingId != null) return
        viewModelScope.launch {
            _state.update { it.copy(pendingId = category.id) }
            attempt { repo.delete(category.id) }
                .onSuccess {
                    _messages.send("分类已删除")
                    load()
                }
                .onFailure { _messages.send(it.toUserMessage()) }
            _state.update { it.copy(pendingId = null) }
        }
    }
}
