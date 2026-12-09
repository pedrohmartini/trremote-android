package io.github.pedrohmartini.trremote.ui.stats

import androidx.lifecycle.ViewModel
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.rpc.SessionStats
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

data class StatsState(
    val serverName: String = "",
    val serverVersion: String = "",
    /** Nulo enquanto o servidor não respondeu. */
    val stats: SessionStats? = null,
    val error: String? = null,
)

class StatsViewModel(
    private val repository: ProfileRepository,
    private val refreshMillis: Long = 3_000,
) : ViewModel() {
    private val _state = MutableStateFlow(StatsState())
    val state: StateFlow<StatsState> = _state.asStateFlow()

    /** Atualiza até ser cancelada; a tela só chama enquanto está visível. */
    suspend fun poll() {
        repository.data
            .map { data -> data.profiles.find { it.id == data.activeId } }
            .distinctUntilChanged()
            .collectLatest { active ->
                if (active == null) return@collectLatest
                _state.update { it.copy(serverName = active.name) }
                val client = RpcClient(repository.rpcConfig(active))
                while (true) {
                    try {
                        val version = _state.value.serverVersion
                            .ifEmpty { client.sessionGet().version }
                        val stats = client.sessionStats()
                        _state.update {
                            it.copy(serverVersion = version, stats = stats, error = null)
                        }
                    } catch (e: RpcException) {
                        _state.update { it.copy(error = connectionErrorMessage(e)) }
                    }
                    delay(refreshMillis)
                }
            }
    }
}
