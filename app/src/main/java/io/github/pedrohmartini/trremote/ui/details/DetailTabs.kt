package io.github.pedrohmartini.trremote.ui.details

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.Tracker
import io.github.pedrohmartini.trremote.ui.EmptyState
import io.github.pedrohmartini.trremote.ui.formatDate
import io.github.pedrohmartini.trremote.ui.formatEta
import io.github.pedrohmartini.trremote.ui.formatPercent
import io.github.pedrohmartini.trremote.ui.formatRatio
import io.github.pedrohmartini.trremote.ui.formatSize
import io.github.pedrohmartini.trremote.ui.formatSpeed
import io.github.pedrohmartini.trremote.ui.torrents.ItemShape
import io.github.pedrohmartini.trremote.ui.torrents.progress
import io.github.pedrohmartini.trremote.ui.torrents.statusText

/** Mesmos nomes de campos do desktop, agrupados em blocos. */
@Composable
fun GeneralTab(torrent: Torrent) {
    // Permite selecionar e copiar os valores (hash, pasta, comentário...).
    SelectionContainer {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            if (torrent.hasError) ErrorCard(torrent.errorString)
            Group(R.string.group_transfer) {
                Field(R.string.info_status, statusText(torrent))
                Field(
                    R.string.info_completed,
                    stringResource(
                        R.string.completed_value,
                        formatPercent(torrent.progress),
                        formatSize(torrent.sizeWhenDone - torrent.leftUntilDone),
                        formatSize(torrent.sizeWhenDone),
                    ),
                )
                Field(R.string.info_size, formatSize(torrent.totalSize))
                Field(R.string.info_eta, formatEta(torrent.eta).ifEmpty { "—" })
                Field(R.string.sort_down_speed, formatSpeed(torrent.rateDownload))
                Field(R.string.sort_up_speed, formatSpeed(torrent.rateUpload))
            }
            Group(R.string.group_activity) {
                Field(R.string.info_downloaded, formatSize(torrent.downloadedEver))
                Field(R.string.info_uploaded, formatSize(torrent.uploadedEver))
                Field(R.string.info_ratio, formatRatio(torrent.uploadRatio))
                Field(R.string.info_corrupted, formatSize(torrent.corruptEver))
                Field(
                    R.string.info_seeders,
                    stringResource(
                        R.string.seeders_value,
                        count(torrent.trackerStats.maxOfOrNull { it.seederCount } ?: -1),
                        torrent.peersSendingToUs,
                    ),
                )
                Field(
                    R.string.info_leechers,
                    stringResource(
                        R.string.leechers_value,
                        count(torrent.trackerStats.maxOfOrNull { it.leecherCount } ?: -1),
                        torrent.peersGettingFromUs,
                    ),
                )
            }
            Group(R.string.group_info) {
                Field(R.string.info_location, torrent.downloadDir, stacked = true)
                Field(R.string.info_added, formatDate(torrent.addedDate).ifEmpty { "—" })
                Field(R.string.info_done, formatDate(torrent.doneDate).ifEmpty { "—" })
                val date = formatDate(torrent.dateCreated)
                val created = when {
                    torrent.creator.isEmpty() -> date
                    date.isEmpty() -> stringResource(R.string.created_by, torrent.creator)
                    else -> "$date ${stringResource(R.string.created_by, torrent.creator)}"
                }
                if (created.isNotEmpty()) Field(R.string.info_created, created, stacked = true)
                Field(
                    R.string.info_privacy,
                    stringResource(
                        if (torrent.isPrivate) R.string.privacy_private else R.string.privacy_public,
                    ),
                )
                Field(
                    R.string.info_pieces,
                    if (torrent.pieceCount > 0) {
                        "${torrent.pieceCount} × ${formatSize(torrent.pieceSize)}"
                    } else {
                        "—"
                    },
                )
                Field(R.string.info_hash, torrent.hashString, stacked = true)
                if (torrent.comment.isNotEmpty()) {
                    Field(R.string.info_comment, torrent.comment, stacked = true)
                }
            }
        }
    }
}

private fun count(value: Int) = if (value < 0) "—" else value.toString()

/** Título colorido e, embaixo, um bloco arredondado com os campos. */
@Composable
private fun Group(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(ItemShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun ErrorCard(message: String) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(ItemShape)
            .background(colors.errorContainer)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.info_error),
            style = MaterialTheme.typography.titleSmall,
            color = colors.onErrorContainer,
        )
        Text(message, color = colors.onErrorContainer)
    }
}

/**
 * Nome à esquerda e valor à direita; [stacked] põe o valor embaixo, para textos longos
 * (pasta, hash, comentário).
 */
@Composable
private fun Field(@StringRes label: Int, value: String, stacked: Boolean = false) {
    val labelStyle = MaterialTheme.typography.bodyMedium
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(label), style = labelStyle, color = labelColor)
            Text(value)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(label), style = labelStyle, color = labelColor)
            Text(
                value,
                // Números com largura fixa, alinhados à direita.
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Cartão arredondado de cada item das abas Arquivos, Peers e Trackers. */
@Composable
internal fun Modifier.detailCard(): Modifier = this
    .padding(horizontal = 12.dp, vertical = 4.dp)
    .fillMaxWidth()
    .clip(ItemShape)
    .background(MaterialTheme.colorScheme.surfaceContainer)
    .padding(horizontal = 16.dp, vertical = 12.dp)

/** Espaço no topo e no fim das listas das abas. */
internal val TabListPadding = PaddingValues(vertical = 8.dp)

/** Um arquivo do torrent já pronto para a lista. */
data class FileRow(
    val name: String,
    val length: Long,
    val completed: Long,
    val wanted: Boolean,
    val priority: Int,
)

/**
 * Junta `files` e `fileStats` (mesma ordem). A pasta raiz com o nome do torrent é omitida,
 * porque se repetiria em todas as linhas.
 */
fun fileRows(torrent: Torrent): List<FileRow> {
    val root = "${torrent.name}/"
    return torrent.files.mapIndexed { index, file ->
        val stat = torrent.fileStats.getOrNull(index)
        FileRow(
            name = file.name.removePrefix(root),
            length = file.length,
            completed = file.bytesCompleted,
            wanted = stat?.wanted ?: true,
            priority = stat?.priority ?: 0,
        )
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

@Composable
fun FilesTab(torrent: Torrent) {
    val rows = remember(torrent.files, torrent.fileStats) { fileRows(torrent) }
    if (rows.isEmpty()) {
        Empty(R.drawable.ic_folder_open, R.string.no_files)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabListPadding) {
        items(rows) { file ->
            val progress =
                if (file.length > 0) file.completed.toDouble() / file.length else 1.0
            val note = when {
                !file.wanted -> stringResource(R.string.file_skipped)
                file.priority > 0 -> stringResource(R.string.priority_high)
                file.priority < 0 -> stringResource(R.string.priority_low)
                else -> null
            }
            Column(
                Modifier.detailCard(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(file.name)
                LinearProgressIndicator(
                    progress = { progress.toFloat() },
                    color = if (file.wanted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth(),
                )
                Detail(
                    listOfNotNull(
                        stringResource(
                            R.string.progress_of_size,
                            formatPercent(progress),
                            formatSize(file.length),
                        ),
                        note,
                    ).joinToString("  ·  "),
                )
            }
        }
    }
}

@Composable
fun TrackersTab(torrent: Torrent) {
    if (torrent.trackerStats.isEmpty()) {
        Empty(R.drawable.ic_cell_tower, R.string.no_trackers)
        return
    }
    val trackers = torrent.trackerStats.sortedWith(compareBy<Tracker> { it.tier }.thenBy { it.id })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabListPadding) {
        items(trackers) { tracker ->
            Column(
                Modifier.detailCard(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SelectionContainer { Text(tracker.announce) }
                Detail(
                    stringResource(
                        R.string.tracker_counts,
                        tracker.tier + 1,
                        count(tracker.seederCount),
                        count(tracker.leecherCount),
                        count(tracker.downloadCount),
                    ),
                )
                val last = formatDate(tracker.lastAnnounceTime)
                if (last.isNotEmpty()) {
                    Detail(
                        stringResource(
                            R.string.tracker_last,
                            last,
                            tracker.lastAnnounceResult,
                            tracker.lastAnnouncePeerCount,
                        ),
                    )
                }
                val next = formatDate(tracker.nextAnnounceTime)
                if (next.isNotEmpty()) Detail(stringResource(R.string.tracker_next, next))
            }
        }
    }
}

@Composable
internal fun Detail(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun Empty(@DrawableRes icon: Int, @StringRes text: Int) {
    EmptyState(icon, stringResource(text), Modifier.fillMaxSize())
}
