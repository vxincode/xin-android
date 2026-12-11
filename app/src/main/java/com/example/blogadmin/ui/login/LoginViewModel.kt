package com.example.blogadmin.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.network.ApiException
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 专用客户端：站点地址内置，这里只需要用户名和密码。 */
class LoginViewModel(private val auth: AuthRepository) : ViewModel() {

    data class UiState(
        val username: String = "",
        val password: String = "",
        val siteName: String = "",
        val loading: Boolean = false,
        val error: String = "",
        val retryAfter: Int = 0,
    ) {
        val canSubmit: Boolean
            get() = username.isNotBlank() && password.isNotEmpty() && !loading && retryAfter == 0
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _loggedIn = Channel<Unit>(Channel.BUFFERED)
    val loggedIn = _loggedIn.receiveAsFlow()

    private var countdownJob: Job? = null

    init {
        loadSiteName()
    }

    fun onUsernameChange(value: String) {
        _state.update { it.copy(username = value, error = "") }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, error = "") }
    }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = "") }
            attempt { auth.login(current.username.trim(), current.password) }
                .onSuccess { _loggedIn.send(Unit) }
                .onFailure { error ->
                    _state.update { it.copy(error = error.toUserMessage()) }
                    if (error is ApiException && error.status == 429) {
                        startCountdown(retryAfterSeconds(error.message.orEmpty()))
                    }
                }
            _state.update { it.copy(loading = false) }
        }
    }

    private fun loadSiteName() {
        viewModelScope.launch {
            attempt { auth.site() }
                .onSuccess { info -> _state.update { it.copy(siteName = info.name) } }
        }
    }

    /** 登录接口限流（5 分钟 10 次）：按后端提示的秒数倒计时。 */
    private fun startCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _state.update { it.copy(retryAfter = remaining) }
                delay(1000)
                remaining -= 1
            }
            _state.update { it.copy(retryAfter = 0) }
        }
    }

    private fun retryAfterSeconds(message: String): Int =
        Regex("\\d+").find(message)?.value?.toIntOrNull()?.coerceIn(1, 300) ?: 60
}
