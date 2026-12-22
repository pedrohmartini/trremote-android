package io.github.pedrohmartini.trremote.ui.torrents

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.ui.CardShape
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentStatus
import kotlinx.coroutines.launch

/** O que o gesto faz: parado, inicia; em qualquer outro estado, pausa. */
fun swipeAction(torrent: Torrent): TorrentAction =
    if (torrent.status == TorrentStatus.STOPPED) TorrentAction.START else TorrentAction.STOP

/**
 * Deslizar o cartão para qualquer lado inicia ou pausa o torrent. O cartão volta ao lugar:
 * o gesto só dispara a ação, não tira o torrent da lista.
 */
@Composable
fun SwipeToToggle(
    torrent: Torrent,
    enabled: Boolean,
    onSwipe: (TorrentAction) -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val action = swipeAction(torrent)
    val haptics = LocalHapticFeedback.current
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        gesturesEnabled = enabled,
        onDismiss = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onSwipe(action)
            // reset() anima a volta; animações rodam numa corrotina.
            scope.launch { state.reset() }
        },
        backgroundContent = { SwipeBackground(state, action) },
        content = content,
    )
}

/** O que aparece atrás do cartão enquanto ele é arrastado. */
@Composable
private fun SwipeBackground(state: SwipeToDismissBoxState, action: TorrentAction) {
    val direction = state.dismissDirection
    if (direction == SwipeToDismissBoxValue.Settled) return
    val colors = MaterialTheme.colorScheme
    val starting = action == TorrentAction.START
    // Passou do ponto em que soltar dispara a ação: a cor fica mais forte.
    val armed = state.targetValue != SwipeToDismissBoxValue.Settled
    val background by animateColorAsState(
        when {
            armed && starting -> colors.primary
            armed -> colors.secondary
            starting -> colors.primaryContainer
            else -> colors.secondaryContainer
        },
        label = "fundo do gesto",
    )
    val content = when {
        armed && starting -> colors.onPrimary
        armed -> colors.onSecondary
        starting -> colors.onPrimaryContainer
        else -> colors.onSecondaryContainer
    }
    Row(
        Modifier
            .fillMaxSize()
            // Mesmas margens e forma do cartão (ver TorrentItem).
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(CardShape)
            .background(background)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(
            8.dp,
            if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.Start else Alignment.End,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (starting) R.drawable.ic_play else R.drawable.ic_pause),
            contentDescription = null,
            tint = content,
        )
        Text(stringResource(action.label), color = content, style = MaterialTheme.typography.labelLarge)
    }
}
