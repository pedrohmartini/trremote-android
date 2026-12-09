package io.github.pedrohmartini.trremote.ui.torrents

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.ui.formatSpeed

/** Botão liga/desliga; ligado, ganha um fundo colorido. */
@Composable
fun TurtleButton(enabled: Boolean, onToggle: () -> Unit) {
    IconToggleButton(
        checked = enabled,
        onCheckedChange = { onToggle() },
        colors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Icon(painterResource(R.drawable.ic_turtle), stringResource(R.string.turtle_mode))
    }
}

/** Confirma a troca e diz quais limites passaram a valer. */
@Composable
fun TurtleSnackbar(notice: TurtleNotice?, host: SnackbarHostState, onShown: () -> Unit) {
    val resources = LocalResources.current
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        val session = notice.session
        val message = when {
            notice.error != null -> resources.getString(R.string.turtle_failed, notice.error)
            !session.altSpeedEnabled -> resources.getString(R.string.turtle_off)
            // O servidor informa os limites em kB/s.
            else -> resources.getString(
                R.string.turtle_on,
                formatSpeed(session.altSpeedDown * 1000),
                formatSpeed(session.altSpeedUp * 1000),
            )
        }
        host.showSnackbar(message)
        onShown()
    }
}
