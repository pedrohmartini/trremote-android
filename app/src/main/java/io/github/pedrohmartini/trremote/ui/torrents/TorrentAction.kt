package io.github.pedrohmartini.trremote.ui.torrents

import androidx.annotation.StringRes
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.RpcClient

/** Ações sobre os torrents selecionados, com os nomes do desktop. */
enum class TorrentAction(@param:StringRes val label: Int) {
    START(R.string.action_start),
    START_NOW(R.string.action_start_now),
    STOP(R.string.action_stop),
    VERIFY(R.string.action_verify),
    REANNOUNCE(R.string.action_reannounce),
    REMOVE(R.string.action_remove),
    REMOVE_WITH_DATA(R.string.action_remove_with_data),
}

suspend fun RpcClient.perform(action: TorrentAction, hashes: List<String>) = when (action) {
    TorrentAction.START -> torrentStart(hashes)
    TorrentAction.START_NOW -> torrentStartNow(hashes)
    TorrentAction.STOP -> torrentStop(hashes)
    TorrentAction.VERIFY -> torrentVerify(hashes)
    TorrentAction.REANNOUNCE -> torrentReannounce(hashes)
    TorrentAction.REMOVE -> torrentRemove(hashes, deleteData = false)
    TorrentAction.REMOVE_WITH_DATA -> torrentRemove(hashes, deleteData = true)
}

/** Aviso depois de uma ação; [error] nulo = deu certo. */
data class ActionNotice(val action: TorrentAction, val error: String? = null)
