package com.example.blogadmin.ui.ops

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.blogadmin.core.model.BackupFile
import com.example.blogadmin.core.model.HealthProbe
import com.example.blogadmin.core.model.LogEntry
import com.example.blogadmin.core.model.OpsSettings
import com.example.blogadmin.core.model.SystemStatus
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.OpsRepository
import kotlinx.coroutines.async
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

/** 运维页的三个标签。 */
enum class OpsTab { Status, Logs, Backups }

class OpsViewModel(private val ops: OpsRepository) : ViewModel() {

    data class UiState(
        val tab: OpsTab = OpsTab.Status,
        val loading: Boolean = true,
        val error: String = "",
        val status: SystemStatus? = null,
        val probe: HealthProbe? = null,
        val probeLatencyMs: Long = 0,
        val probeError: String = "",
        val backups: List<BackupFile> = emptyList(),
        val settings: OpsSettings? = null,
        val creatingBackup: Boolean = false,
        /** 正在清理的缓存范围 */
        val clearing: String? = null,
        val logLevel: String = "all",
        val logCategory: String = "all",
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val logFilter = MutableStateFlow("all" to "all")

    val logs: Flow<PagingData<LogEntry>> = logFilter
        .flatMapLatest { (level, category) -> ops.logs(level, category) }
        .cachedIn(viewModelScope)

    init {
        load()
    }

    fun setTab(tab: OpsTab) {
        _state.update { it.copy(tab = tab) }
    }

    fun setLogLevel(level: String) {
        _state.update { it.copy(logLevel = level) }
        logFilter.value = level to _state.value.logCategory
    }

    fun setLogCategory(category: String) {
        _state.update { it.copy(logCategory = category) }
        logFilter.value = _state.value.logLevel to category
    }

    /** 刷新状态、探针、备份列表与运维设置。 */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = "") }

            val statusTask = async { attempt { ops.status() } }
            val backupsTask = async { attempt { ops.backups() } }
            val settingsTask = async { attempt { ops.settings() } }
            val probeTask = async {
                val started = System.nanoTime()
                attempt { ops.probe() }.map { it to (System.nanoTime() - started) / 1_000_000 }
            }

            statusTask.await()
                .onSuccess { status -> _state.update { it.copy(status = status) } }
                .onFailure { error -> _state.update { it.copy(error = error.toUserMessage()) } }
            backupsTask.await()
                .onSuccess { list -> _state.update { it.copy(backups = list) } }
            settingsTask.await()
                .onSuccess { settings -> _state.update { it.copy(settings = settings) } }
            probeTask.await()
                .onSuccess { (probe, latency) ->
                    _state.update { it.copy(probe = probe, probeLatencyMs = latency, probeError = "") }
                }
                .onFailure { error ->
                    _state.update { it.copy(probe = null, probeError = error.toUserMessage()) }
                }

            _state.update { it.copy(loading = false) }
        }
    }

    fun createBackup() {
        if (_state.value.creatingBackup) return
        viewModelScope.launch {
            _state.update { it.copy(creatingBackup = true) }
            attempt { ops.createBackup() }
                .onSuccess { created ->
                    _messages.send("已创建备份 ${created.name}（${formatBytes(created.size)}）")
                    load()
                }
                .onFailure { _messages.send("备份失败：${it.toUserMessage()}") }
            _state.update { it.copy(creatingBackup = false) }
        }
    }

    /** scope：site / dedupe / all */
    fun clearCache(scope: String) {
        if (_state.value.clearing != null) return
        viewModelScope.launch {
            _state.update { it.copy(clearing = scope) }
            attempt { ops.clearCache(scope) }
                .onSuccess { result ->
                    _messages.send("已清理 ${result.deleted} 个键（扫描 ${result.scanned} 个）")
                    load()
                }
                .onFailure { _messages.send("清理失败：${it.toUserMessage()}") }
            _state.update { it.copy(clearing = null) }
        }
    }

    private fun formatBytes(size: Long): String = com.example.blogadmin.core.util.formatBytes(size)
}
