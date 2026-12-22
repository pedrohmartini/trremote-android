package io.github.pedrohmartini.trremote.ui.torrents

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentStatus
import io.github.pedrohmartini.trremote.ui.formatEta
import io.github.pedrohmartini.trremote.ui.formatPercent
import io.github.pedrohmartini.trremote.ui.formatSize
import io.github.pedrohmartini.trremote.ui.formatSpeed

/** Forma dos cartões: torrents na lista e blocos dos detalhes. */
internal val ItemShape = RoundedCornerShape(20.dp)

/** Aparência do torrent conforme o estado: ícone e cores do círculo e da barra. */
internal data class StatusLook(val icon: Int, val container: Color, val content: Color, val bar: Color)

internal fun statusLook(torrent: Torrent, colors: ColorScheme): StatusLook = when {
    torrent.hasError ->
        StatusLook(R.drawable.ic_priority, colors.errorContainer, colors.onErrorContainer, colors.error)
    else -> when (torrent.status) {
        TorrentStatus.DOWNLOADING -> StatusLook(
            R.drawable.ic_download, colors.primaryContainer, colors.onPrimaryContainer, colors.primary,
        )
        TorrentStatus.SEEDING -> StatusLook(
            R.drawable.ic_upload, colors.tertiaryContainer, colors.onTertiaryContainer, colors.tertiary,
        )
        TorrentStatus.CHECKING -> StatusLook(
            R.drawable.ic_sync, colors.secondaryContainer, colors.onSecondaryContainer, colors.secondary,
        )
        TorrentStatus.CHECK_WAIT, TorrentStatus.DOWNLOAD_WAIT, TorrentStatus.SEED_WAIT -> StatusLook(
            R.drawable.ic_schedule, colors.secondaryContainer, colors.onSecondaryContainer, colors.secondary,
        )
        TorrentStatus.STOPPED -> StatusLook(
            R.drawable.ic_pause, colors.surfaceContainerHighest, colors.onSurfaceVariant, colors.outline,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TorrentItem(torrent: Torrent, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val look = statusLook(torrent, colors)
    // Números com largura fixa ("tnum"): as velocidades não "tremem" a cada atualização.
    val detail = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    val background by animateColorAsState(
        if (selected) colors.secondaryContainer else colors.surfaceContainer,
        label = "fundo",
    )
    // A onda só aparece enquanto baixa; nos outros estados a barra fica lisa.
    val waving = torrent.status == TorrentStatus.DOWNLOADING && !torrent.hasError
    val amplitude by animateFloatAsState(if (waving) 1f else 0f, label = "onda")

    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(ItemShape)
            .background(background)
            // O toque (e a "ondinha" do toque) fica dentro do cartão arredondado.
            .then(modifier)
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusBadge(look, selected)
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                torrent.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            LinearWavyProgressIndicator(
                progress = { torrent.progress.toFloat() },
                color = look.bar,
                trackColor = colors.surfaceContainerHighest,
                amplitude = { progress ->
                    amplitude * WavyProgressIndicatorDefaults.indicatorAmplitude(progress)
                },
                stopSize = 0.dp,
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
            // Sem tráfego e sem previsão, a linha some e o cartão fica mais baixo.
            val moving = torrent.rateDownload > 0 || torrent.rateUpload > 0
            val eta = formatEta(torrent.eta)
            if (moving || eta.isNotEmpty()) Row {
                Text(
                    if (moving) {
                        "↓ ${formatSpeed(torrent.rateDownload)}   ↑ ${formatSpeed(torrent.rateUpload)}"
                    } else "",
                    style = detail,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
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
}

/** Círculo com o ícone do estado; vira um "✓" quando o torrent está marcado. */
@Composable
private fun StatusBadge(look: StatusLook, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.primary else look.container,
        label = "círculo",
    )
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = if (selected) R.drawable.ic_check else look.icon,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith fadeOut() },
            label = "ícone",
        ) { icon ->
            Icon(
                painterResource(icon),
                // O texto do estado já é lido ao lado; o ícone é só visual.
                contentDescription = null,
                tint = if (selected) colors.onPrimary else look.content,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Mesmos textos do desktop. */
@Composable
fun statusText(torrent: Torrent): String = when {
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
