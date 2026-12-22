package io.github.pedrohmartini.trremote.ui.torrents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.rpc.Session
import io.github.pedrohmartini.trremote.rpc.SessionStats
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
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

/** Mesmo intervalo padrão do desktop. */
private const val REFRESH_MILLIS = 3_000L
private const val APPLY_MILLIS = 500L

/** Aviso mostrado depois de tocar no botão do modo tartaruga. */
data class TurtleNotice(val session: Session, val error: String? = null)

data class TorrentListState(
    /** Falso até os perfis serem lidos do disco. */
    val ready: Boolean = false,
    val profiles: List<ServerProfile> = emptyList(),
    val active: ServerProfile? = null,
    /** Nulo enquanto o servidor ainda não respondeu. */
    val torrents: List<Torrent>? = null,
    val stats: SessionStats? = null,
    /** Configurações do servidor; nulo enquanto não se sabe (o botão tartaruga some). */
    val session: Session? = null,
    val turtleNotice: TurtleNotice? = null,
    /** Erro da última atualização; a lista anterior continua na tela. */
    val error: String? = null,
    /** Atualização pedida pelo usuário (puxar para atualizar) em andamento. */
    val refreshing: Boolean = false,
    val filter: TorrentFilter = TorrentFilter.ALL,
    val query: String = "",
    val order: SortOrder = SortOrder(),
    /** Hashes dos torrents marcados; não vazio = modo de seleção. */
    val selected: Set<String> = emptySet(),
    /** Aviso a mostrar uma vez, depois de uma ação. */
    val notice: ActionNotice? = null,
) {
    val visible: List<Torrent> by lazy {
        visibleTorrents(torrents.orEmpty(), filter, query, order, keep = selected)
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
                        session = it.session.takeIf { keep },
                        error = it.error.takeIf { keep },
                        selected = if (keep) it.selected else emptySet(),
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
            // Lido a cada ciclo: o modo pode mudar por outro cliente ou pelo horário programado.
            val session = client.sessionGet()
            val existing = torrents.mapTo(HashSet()) { it.hashString }
            _state.update {
                it.copy(
                    torrents = torrents,
                    stats = stats,
                    session = session,
                    error = null,
                    refreshing = false,
                    // O que foi removido (aqui ou em outro cliente) sai da seleção.
                    selected = it.selected.intersect(existing),
                )
            }
        } catch (e: RpcException) {
            _state.update {
                it.copy(
                    stats = null,
                    session = null,
                    error = connectionErrorMessage(e),
                    refreshing = false,
                )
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

    fun toggleSelection(hash: String) = _state.update {
        it.copy(selected = if (hash in it.selected) it.selected - hash else it.selected + hash)
    }

    /** Marca tudo o que o filtro e a busca estão mostrando. */
    fun selectAll() = _state.update { state ->
        state.copy(selected = state.visible.mapTo(HashSet()) { it.hashString })
    }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    /** Aplica a ação aos selecionados e sai do modo de seleção. */
    /** Ação sobre os torrents marcados; a seleção termina. */
    fun perform(action: TorrentAction) {
        if (_state.value.active == null) return
        val hashes = _state.value.selected.toList()
        if (hashes.isEmpty()) return
        clearSelection()
        perform(action, hashes)
    }

    /** Ação sobre um torrent só, sem mexer na seleção (o gesto de deslizar o cartão). */
    fun performOn(hash: String, action: TorrentAction) = perform(action, listOf(hash))

    private fun perform(action: TorrentAction, hashes: List<String>) {
        val profile = _state.value.active ?: return
        viewModelScope.launch {
            val notice = try {
                RpcClient(repository.rpcConfig(profile)).perform(action, hashes)
                // Reanunciar não muda nada na lista; sem aviso pareceria não ter feito nada.
                ActionNotice(action).takeIf { action == TorrentAction.REANNOUNCE }
            } catch (e: RpcException) {
                ActionNotice(action, connectionErrorMessage(e))
            }
            _state.update { it.copy(notice = notice) }
            // O servidor aplica a ação um instante depois de responder.
            delay(APPLY_MILLIS)
            refreshRequests.trySend(Unit)
        }
    }

    fun noticeShown() = _state.update { it.copy(notice = null) }

    fun toggleTurtle() {
        val profile = _state.value.active ?: return
        val session = _state.value.session ?: return
        val wanted = session.copy(altSpeedEnabled = !session.altSpeedEnabled)
        viewModelScope.launch {
            try {
                RpcClient(repository.rpcConfig(profile)).setAltSpeed(wanted.altSpeedEnabled)
                _state.update {
                    // Se o servidor foi trocado enquanto isso, a resposta não vale para o novo.
                    if (it.active != profile) it
                    else it.copy(session = wanted, turtleNotice = TurtleNotice(wanted))
                }
            } catch (e: RpcException) {
                _state.update {
                    it.copy(turtleNotice = TurtleNotice(wanted, connectionErrorMessage(e)))
                }
            }
            refreshRequests.trySend(Unit)
        }
    }

    fun turtleNoticeShown() = _state.update { it.copy(turtleNotice = null) }

    fun setActiveProfile(id: String) {
        viewModelScope.launch { repository.setActive(id) }
    }
}
