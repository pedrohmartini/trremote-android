package io.github.pedrohmartini.trremote.ui.torrents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentStatus
import io.github.pedrohmartini.trremote.ui.formatEta
import io.github.pedrohmartini.trremote.ui.formatPercent
import io.github.pedrohmartini.trremote.ui.formatSize
import io.github.pedrohmartini.trremote.ui.formatSpeed

@Composable
fun TorrentItem(torrent: Torrent, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val detail = MaterialTheme.typography.bodySmall
    Column(
        modifier
            .fillMaxWidth()
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            torrent.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        LinearProgressIndicator(
            progress = { torrent.progress.toFloat() },
            color = when {
                torrent.hasError -> colors.error
                torrent.status == TorrentStatus.STOPPED -> colors.outline
                torrent.status == TorrentStatus.SEEDING -> colors.tertiary
                else -> colors.primary
            },
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                statusText(torrent),
                style = detail,
                color = if (torrent.hasError) colors.error else colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(
                    R.string.progress_of_size,
                    formatPercent(torrent.progress),
                    formatSize(torrent.sizeWhenDone),
                ),
                style = detail,
                color = colors.onSurfaceVariant,
            )
        }
        Row {
            Text(
                "↓ ${formatSpeed(torrent.rateDownload)}   ↑ ${formatSpeed(torrent.rateUpload)}",
                style = detail,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            val eta = formatEta(torrent.eta)
            if (eta.isNotEmpty()) {
                Text(
                    stringResource(R.string.eta_remaining, eta),
                    style = detail,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** Mesmos textos do desktop. */
@Composable
private fun statusText(torrent: Torrent): String = when {
    torrent.hasError -> stringResource(R.string.status_error, torrent.errorString)
    torrent.status == TorrentStatus.CHECKING ->
        stringResource(R.string.status_checking_percent, formatPercent(torrent.recheckProgress))
    torrent.status == TorrentStatus.DOWNLOADING && torrent.metadataPercentComplete < 1.0 ->
        stringResource(
            R.string.status_metadata_percent,
            formatPercent(torrent.metadataPercentComplete),
        )
    else -> stringResource(
        when (torrent.status) {
            TorrentStatus.STOPPED -> R.string.status_stopped
            TorrentStatus.CHECK_WAIT -> R.string.status_check_wait
            TorrentStatus.CHECKING -> R.string.filter_checking
            TorrentStatus.DOWNLOAD_WAIT -> R.string.status_download_wait
            TorrentStatus.DOWNLOADING -> R.string.filter_downloading
            TorrentStatus.SEED_WAIT -> R.string.status_seed_wait
            TorrentStatus.SEEDING -> R.string.filter_seeding
        },
    )
}
