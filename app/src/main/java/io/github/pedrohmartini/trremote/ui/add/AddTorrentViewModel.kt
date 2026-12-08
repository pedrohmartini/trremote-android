package io.github.pedrohmartini.trremote.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.AddResult
import io.github.pedrohmartini.trremote.rpc.AddSource
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AddState(
    /** Falso até os perfis serem lidos do disco. */
    val ready: Boolean = false,
    val profiles: List<ServerProfile> = emptyList(),
    val server: ServerProfile? = null,
    val link: String = "",
    /** Quando há arquivo, ele vale no lugar do link. */
    val file: PickedFile? = null,
    /** Vazio = pasta padrão do servidor. */
    val folder: String = "",
    val paused: Boolean = false,
    val adding: Boolean = false,
    val linkError: Boolean = false,
    val fileError: Boolean = false,
    /** Erro vindo do servidor ou da rede. */
    val error: String? = null,
    /** Preenchido quando o servidor aceitou; a tela avisa e fecha. */
    val result: AddResult? = null,
)

class AddTorrentViewModel(
    private val repository: ProfileRepository,
    private val readFile: (String) -> PickedFile,
    initialText: String? = null,
    initialFile: String? = null,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AddState(
            link = initialText?.let { extractLink(it) ?: it.trim() }.orEmpty(),
        ),
    )
    val state: StateFlow<AddState> = _state.asStateFlow()

    private var folderJob: Job? = null
    private var folderEdited = false

    init {
        viewModelScope.launch {
            repository.data.collect { data ->
                val current = _state.value.server?.id
                val server = data.profiles.find { it.id == current }
                    ?: data.profiles.find { it.id == data.activeId }
                val changed = server != _state.value.server
                _state.update { it.copy(ready = true, profiles = data.profiles, server = server) }
                if (changed) loadDefaultFolder()
            }
        }
        if (initialFile != null) pickFile(initialFile)
    }

    /** Preenche a pasta com a padrão do servidor, sem passar por cima do que foi digitado. */
    fun loadDefaultFolder() {
        folderJob?.cancel()
        val server = _state.value.server ?: return
        folderJob = viewModelScope.launch {
            try {
                val session = RpcClient(repository.rpcConfig(server)).sessionGet()
                if (!folderEdited) _state.update { it.copy(folder = session.downloadDir) }
            } catch (e: RpcException) {
                // Sem a pasta padrão ainda dá para adicionar; o erro aparece se persistir.
            }
        }
    }

    fun selectServer(id: String) {
        val server = _state.value.profiles.find { it.id == id } ?: return
        if (server == _state.value.server) return
        // A pasta de um servidor não vale no outro.
        folderEdited = false
        _state.update { it.copy(server = server, folder = "", error = null) }
        loadDefaultFolder()
    }

    fun setLink(link: String) = _state.update { it.copy(link = link, linkError = false) }

    fun setFolder(folder: String) {
        folderEdited = true
        _state.update { it.copy(folder = folder) }
    }

    fun setPaused(paused: Boolean) = _state.update { it.copy(paused = paused) }

    fun pickFile(address: String) {
        viewModelScope.launch {
            val file = try {
                withContext(io) { readFile(address) }.takeIf { looksLikeTorrent(it.bytes) }
            } catch (e: Exception) {
                // Cada app que fornece arquivos pode falhar de um jeito (IO, permissão...).
                null
            }
            _state.update { it.copy(file = file, fileError = file == null, error = null) }
        }
    }

    fun removeFile() = _state.update { it.copy(file = null, error = null) }

    fun add() {
        val current = _state.value
        val server = current.server ?: return
        if (current.adding) return
        val source = current.file?.let { AddSource.Metainfo(it.bytes) }
            ?: extractLink(current.link)?.let { AddSource.Url(it) }
        if (source == null) {
            _state.update { it.copy(linkError = true) }
            return
        }
        _state.update { it.copy(adding = true, error = null) }
        viewModelScope.launch {
            try {
                val result = RpcClient(repository.rpcConfig(server)).torrentAdd(
                    source,
                    downloadDir = current.folder.trim().ifEmpty { null },
                    paused = current.paused,
                )
                _state.update { it.copy(result = result) }
            } catch (e: RpcException) {
                _state.update { it.copy(adding = false, error = connectionErrorMessage(e)) }
            }
        }
    }
}
