package com.example.blogadmin.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.model.DashboardStats
import com.example.blogadmin.core.model.HealthProbe
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.OpsRepository
import com.example.blogadmin.data.StatsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val stats: StatsRepository,
    private val ops: OpsRepository,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val error: String = "",
        val stats: DashboardStats? = null,
        /** 探针结果与手机到服务器的往返耗时 */
        val probe: HealthProbe? = null,
        val probeLatencyMs: Long = 0,
        val probeError: String = "",
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = "") }

            val statsTask = async { attempt { stats.stats() } }
            val probeTask = async {
                val started = System.nanoTime()
                val result = attempt { ops.probe() }
                result.map { it to (System.nanoTime() - started) / 1_000_000 }
            }

            statsTask.await()
                .onSuccess { data -> _state.update { it.copy(stats = data) } }
                .onFailure { error -> _state.update { it.copy(error = error.toUserMessage()) } }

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
}
