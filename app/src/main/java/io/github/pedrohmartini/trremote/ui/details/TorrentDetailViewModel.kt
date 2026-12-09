package io.github.pedrohmartini.trremote.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
import io.github.pedrohmartini.trremote.ui.torrents.ActionNotice
import io.github.pedrohmartini.trremote.ui.torrents.TorrentAction
import io.github.pedrohmartini.trremote.ui.torrents.perform
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class TorrentDetailState(
    /** Nulo enquanto o servidor não respondeu. */
    val torrent: Torrent? = null,
    /** O servidor respondeu que não tem mais esse torrent. */
    val missing: Boolean = false,
    val error: String? = null,
    val notice: ActionNotice? = null,
    /** Removido por esta tela: hora de voltar à lista. */
    val removed: Boolean = false,
)

class TorrentDetailViewModel(
    private val repository: ProfileRepository,
    private val hash: String,
    private val refreshMillis: Long = 3_000,
) : ViewModel() {
    private val _state = MutableStateFlow(TorrentDetailState())
    val state: StateFlow<TorrentDetailState> = _state.asStateFlow()

    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private var server: ServerProfile? = null

    /** Atualiza até ser cancelada; a tela só chama enquanto está visível. */
    suspend fun poll() {
        repository.data
            .map { data -> data.profiles.find { it.id == data.activeId } }
            .distinctUntilChanged()
            .collectLatest { active ->
                server = active
                if (active == null) return@collectLatest
                val client = RpcClient(repository.rpcConfig(active))
                while (true) {
                    refreshOnce(client)
                    withTimeoutOrNull(refreshMillis) { refreshRequests.receive() }
                }
            }
    }

    private suspend fun refreshOnce(client: RpcClient) {
        try {
            val torrent = client.torrentGet(listOf(hash), Torrent.DETAIL_FIELDS).firstOrNull()
            _state.update { it.copy(torrent = torrent, missing = torrent == null, error = null) }
        } catch (e: RpcException) {
            _state.update { it.copy(error = connectionErrorMessage(e)) }
        }
    }

    fun refresh() {
        refreshRequests.trySend(Unit)
    }

    fun perform(action: TorrentAction) {
        val profile = server ?: return
        viewModelScope.launch {
            try {
                RpcClient(repository.rpcConfig(profile)).perform(action, listOf(hash))
            } catch (e: RpcException) {
                _state.update {
                    it.copy(notice = ActionNotice(action, connectionErrorMessage(e)))
                }
                return@launch
            }
            when (action) {
                TorrentAction.REMOVE, TorrentAction.REMOVE_WITH_DATA ->
                    _state.update { it.copy(removed = true) }
                else -> {
                    if (action == TorrentAction.REANNOUNCE) {
                        _state.update { it.copy(notice = ActionNotice(action)) }
                    }
                    delay(500) // o servidor aplica a ação um instante depois de responder
                    refresh()
                }
            }
        }
    }

    fun noticeShown() = _state.update { it.copy(notice = null) }
}
