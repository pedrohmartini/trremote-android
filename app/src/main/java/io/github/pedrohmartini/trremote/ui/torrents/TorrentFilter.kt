package io.github.pedrohmartini.trremote.ui.torrents

import androidx.annotation.StringRes
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentStatus
import java.text.Collator
import java.util.Locale

/** Filtros por status, com os nomes e as regras do desktop (`filters.rs`). */
enum class TorrentFilter(@param:StringRes val label: Int, val matches: (Torrent) -> Boolean) {
    ALL(R.string.filter_all, { true }),
    DOWNLOADING(R.string.filter_downloading, { it.status == TorrentStatus.DOWNLOADING }),
    QUEUE_DOWN(R.string.filter_queue_down, { it.status == TorrentStatus.DOWNLOAD_WAIT }),
    SEEDING(R.string.filter_seeding, { it.status == TorrentStatus.SEEDING }),
    QUEUE_UP(R.string.filter_queue_up, { it.status == TorrentStatus.SEED_WAIT }),
    PAUSED(R.string.filter_paused, { it.status == TorrentStatus.STOPPED }),
    COMPLETE(R.string.filter_complete, {
        it.leftUntilDone == 0L && it.metadataPercentComplete >= 1.0
    }),
    INCOMPLETE(R.string.filter_incomplete, {
        it.leftUntilDone > 0L || it.metadataPercentComplete < 1.0
    }),
    ACTIVE(R.string.filter_active, {
        it.rateDownload > 0 || it.rateUpload > 0 ||
            it.peersSendingToUs > 0 || it.peersGettingFromUs > 0
    }),
    CHECKING(R.string.filter_checking, {
        it.status == TorrentStatus.CHECKING || it.status == TorrentStatus.CHECK_WAIT
    }),
    ERROR(R.string.filter_error, { it.hasError }),
}

/** O que a barra de progresso mostra: depende do que o torrent está fazendo. */
val Torrent.progress: Double
    get() = when {
        status == TorrentStatus.CHECKING -> recheckProgress
        metadataPercentComplete < 1.0 -> metadataPercentComplete
        else -> percentDone
    }

/** [descendingFirst]: sentido natural da ordenação ao escolhê-la. */
enum class SortKey(@param:StringRes val label: Int, val descendingFirst: Boolean) {
    NAME(R.string.sort_name, false),
    ADDED(R.string.sort_added, true),
    QUEUE(R.string.sort_queue, false),
    SIZE(R.string.sort_size, true),
    PROGRESS(R.string.sort_progress, true),
    DOWN_SPEED(R.string.sort_down_speed, true),
    UP_SPEED(R.string.sort_up_speed, true),
}

data class SortOrder(val key: SortKey = SortKey.NAME, val descending: Boolean = false) {
    /** Escolher a mesma chave de novo inverte o sentido. */
    fun select(newKey: SortKey) =
        if (newKey == key) copy(descending = !descending)
        else SortOrder(newKey, newKey.descendingFirst)
}

fun visibleTorrents(
    torrents: List<Torrent>,
    filter: TorrentFilter,
    query: String,
    order: SortOrder,
    /** Hashes que aparecem mesmo fora do filtro: os selecionados nunca ficam escondidos. */
    keep: Set<String> = emptySet(),
): List<Torrent> {
    // O Collator ordena como um dicionário: ignora maiúsculas e trata acentos.
    val collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"))
    val byName = Comparator<Torrent> { a, b -> collator.compare(a.name, b.name) }
    val byKey: Comparator<Torrent> = when (order.key) {
        SortKey.NAME -> byName
        SortKey.ADDED -> compareBy { it.addedDate }
        SortKey.QUEUE -> compareBy { it.queuePosition }
        SortKey.SIZE -> compareBy { it.sizeWhenDone }
        SortKey.PROGRESS -> compareBy { it.progress }
        SortKey.DOWN_SPEED -> compareBy { it.rateDownload }
        SortKey.UP_SPEED -> compareBy { it.rateUpload }
    }
    val directed = if (order.descending) byKey.reversed() else byKey
    val text = query.trim()
    return torrents
        .filter {
            it.hashString in keep ||
                (filter.matches(it) && it.name.contains(text, ignoreCase = true))
        }
        // Empates ficam em ordem de nome, para os itens não trocarem de lugar sozinhos.
        .sortedWith(directed.then(byName))
}
