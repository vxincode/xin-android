package com.example.blogadmin.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.draft.DraftStore
import com.example.blogadmin.core.model.UserInfo
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.session.SessionStore
import com.example.blogadmin.data.AuthRepository
import com.example.blogadmin.data.StatsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val auth: AuthRepository,
    private val session: SessionStore,
    private val drafts: DraftStore,
    private val stats: StatsRepository,
) : ViewModel() {

    private val _draftCount = MutableStateFlow(0)
    val draftCount: StateFlow<Int> = _draftCount.asStateFlow()

    /** 待审核的留言与友链数量，显示在入口上 */
    private val _pendingMessages = MutableStateFlow(0)
    val pendingMessages: StateFlow<Int> = _pendingMessages.asStateFlow()

    private val _pendingLinks = MutableStateFlow(0)
    val pendingLinks: StateFlow<Int> = _pendingLinks.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val _loggedOut = Channel<Unit>(Channel.BUFFERED)
    val loggedOut = _loggedOut.receiveAsFlow()

    val user: UserInfo? get() = session.snapshot.user
    val baseUrl: String get() = session.baseUrl

    /** 登录有效期（毫秒时间戳），0 表示未登录 */
    val expiresAt: Long get() = session.snapshot.expiresAt

    init {
        viewModelScope.launch {
            drafts.drafts.collect { _draftCount.value = it.size }
        }
        viewModelScope.launch {
            attempt { stats.stats() }.onSuccess { data ->
                _pendingMessages.value = data.messages.pending
                _pendingLinks.value = data.links.pending
            }
        }
    }

    fun clearDrafts() {
        viewModelScope.launch {
            drafts.clear()
            _messages.send("本地草稿已清理")
        }
    }

    fun logout() {
        viewModelScope.launch {
            auth.logout()
            _loggedOut.send(Unit)
        }
    }
}
