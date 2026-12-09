package io.github.pedrohmartini.trremote.ui.prefs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** Teste de porta e atualização da lista podem demorar mais que uma chamada comum. */
private const val SLOW_TIMEOUT_SECONDS = 90L

/** Situação de uma operação demorada. */
sealed interface Task<out T> {
    data object Idle : Task<Nothing>
    data object Running : Task<Nothing>
    data class Done<T>(val result: T) : Task<T>
    data class Failed(val message: String) : Task<Nothing>
}

data class SaveNotice(val error: String? = null)

data class ServerPrefsState(
    val serverName: String = "",
    /** Nulo enquanto o servidor não respondeu. */
    val values: PrefValues? = null,
    val loadError: String? = null,
    val saving: Boolean = false,
    val notice: SaveNotice? = null,
    val portTest: Task<Boolean> = Task.Idle,
    val blocklist: Task<Long> = Task.Idle,
)

class ServerPrefsViewModel(private val repository: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(ServerPrefsState())
    val state: StateFlow<ServerPrefsState> = _state.asStateFlow()

    /** O servidor que foi lido: é nele que se salva, mesmo que o ativo mude depois. */
    private var profile: ServerProfile? = null

    init {
        load()
    }

    /** Lê uma vez só; atualizar sozinho apagaria o que está sendo digitado. */
    fun load() {
        _state.update { it.copy(loadError = null) }
        viewModelScope.launch {
            val data = repository.data.first()
            val active = data.profiles.find { it.id == data.activeId } ?: return@launch
            profile = active
            _state.update { it.copy(serverName = active.name) }
            try {
                val settings = client(active).sessionSettings()
                _state.update { it.copy(values = PrefValues(settings)) }
            } catch (e: RpcException) {
                _state.update { it.copy(loadError = connectionErrorMessage(e)) }
            }
        }
    }

    fun edit(field: PrefField, draft: String) = _state.update {
        it.copy(values = it.values?.edit(field, draft))
    }

    fun save() {
        val target = profile ?: return
        val values = _state.value.values ?: return
        if (_state.value.saving || !values.dirty || !values.valid) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val client = client(target)
            try {
                client.sessionSet(values.changes())
            } catch (e: RpcException) {
                // As alterações continuam na tela para tentar de novo.
                _state.update {
                    it.copy(saving = false, notice = SaveNotice(connectionErrorMessage(e)))
                }
                return@launch
            }
            // Relê: o servidor pode ter ajustado algum valor.
            val settings = try {
                client.sessionSettings()
            } catch (e: RpcException) {
                JsonObject(values.original + values.changes())
            }
            _state.update {
                it.copy(saving = false, values = PrefValues(settings), notice = SaveNotice())
            }
        }
    }

    fun noticeShown() = _state.update { it.copy(notice = null) }

    fun testPort() {
        if (_state.value.portTest == Task.Running) return
        runSlow({ copy(portTest = it) }) { portTest() }
    }

    fun updateBlocklist() {
        if (_state.value.blocklist == Task.Running) return
        runSlow({ copy(blocklist = it) }) { blocklistUpdate() }
    }

    private fun <T> runSlow(
        store: ServerPrefsState.(Task<T>) -> ServerPrefsState,
        call: suspend RpcClient.() -> T,
    ) {
        val target = profile ?: return
        _state.update { it.store(Task.Running) }
        viewModelScope.launch {
            val result = try {
                Task.Done(client(target, SLOW_TIMEOUT_SECONDS).call())
            } catch (e: RpcException) {
                Task.Failed(connectionErrorMessage(e))
            }
            _state.update { it.store(result) }
        }
    }

    private fun client(profile: ServerProfile, minTimeoutSeconds: Long = 0): RpcClient {
        val config = repository.rpcConfig(profile)
        return RpcClient(
            config.copy(timeoutSeconds = maxOf(config.timeoutSeconds, minTimeoutSeconds)),
        )
    }
}
