package io.github.pedrohmartini.trremote.ui.torrents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.rpc.SessionStats
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Mesmo intervalo padrão do desktop. */
private const val REFRESH_MILLIS = 3_000L

data class TorrentListState(
    /** Falso até os perfis serem lidos do disco. */
    val ready: Boolean = false,
    val profiles: List<ServerProfile> = emptyList(),
    val active: ServerProfile? = null,
    /** Nulo enquanto o servidor ainda não respondeu. */
    val torrents: List<Torrent>? = null,
    val stats: SessionStats? = null,
    /** Erro da última atualização; a lista anterior continua na tela. */
    val error: String? = null,
    /** Atualização pedida pelo usuário (puxar para atualizar) em andamento. */
    val refreshing: Boolean = false,
    val filter: TorrentFilter = TorrentFilter.ALL,
    val query: String = "",
    val order: SortOrder = SortOrder(),
) {
    val visible: List<Torrent> by lazy {
        visibleTorrents(torrents.orEmpty(), filter, query, order)
    }

    /** Quantos torrents cada filtro tem. */
    val counts: Map<TorrentFilter, Int> by lazy {
        TorrentFilter.entries.associateWith { filter -> torrents.orEmpty().count(filter.matches) }
    }
}

class TorrentListViewModel(
    private val repository: ProfileRepository,
    private val refreshMillis: Long = REFRESH_MILLIS,
) : ViewModel() {
    private val _state = MutableStateFlow(TorrentListState())
    val state: StateFlow<TorrentListState> = _state.asStateFlow()

    /** Pedidos de atualização imediata; vários seguidos contam como um. */
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    /**
     * Atualiza a lista até ser cancelada. A tela chama esta função só enquanto está visível,
     * então não há consumo de rede nem de bateria em segundo plano.
     */
    suspend fun poll() {
        repository.data
            .map { data -> data.profiles to data.profiles.find { it.id == data.activeId } }
            .distinctUntilChanged()
            // collectLatest: ao mudar o perfil, cancela o ciclo do servidor anterior.
            .collectLatest { (profiles, active) ->
                _state.update {
                    // Dados de outro servidor (ou de outro endereço) não valem mais.
                    val keep = it.active == active
                    it.copy(
                        ready = true,
                        profiles = profiles,
                        active = active,
                        torrents = it.torrents.takeIf { keep },
                        stats = it.stats.takeIf { keep },
                        error = it.error.takeIf { keep },
                        refreshing = false,
                    )
                }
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
            val torrents = client.torrentGet()
            val stats = client.sessionStats()
            _state.update {
                it.copy(torrents = torrents, stats = stats, error = null, refreshing = false)
            }
        } catch (e: RpcException) {
            _state.update {
                it.copy(stats = null, error = connectionErrorMessage(e), refreshing = false)
            }
        }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        refreshRequests.trySend(Unit)
    }

    fun setFilter(filter: TorrentFilter) = _state.update { it.copy(filter = filter) }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    fun sortBy(key: SortKey) = _state.update { it.copy(order = it.order.select(key)) }

    fun setActiveProfile(id: String) {
        viewModelScope.launch { repository.setActive(id) }
    }
}
