package io.github.pedrohmartini.trremote.ui.stats

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.TransferStats
import io.github.pedrohmartini.trremote.ui.formatEta
import io.github.pedrohmartini.trremote.ui.formatRatio
import io.github.pedrohmartini.trremote.ui.formatSize
import io.github.pedrohmartini.trremote.ui.formatSpeed

@Composable
fun StatsScreen(viewModel: StatsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.poll() }
    }
    StatsContent(state, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsContent(state: StatsState, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.statistics)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.error != null) {
                Text(
                    stringResource(R.string.no_connection, state.error),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val stats = state.stats
            if (stats == null) {
                if (state.error == null) CircularProgressIndicator()
                return@Column
            }
            Title(state.serverName)
            Line(R.string.stats_version, state.serverVersion)
            Line(R.string.stats_torrents, stats.torrentCount.toString())
            Line(R.string.stats_active, stats.activeTorrentCount.toString())
            Line(R.string.stats_paused, stats.pausedTorrentCount.toString())
            Line(R.string.sort_down_speed, formatSpeed(stats.downloadSpeed))
            Line(R.string.sort_up_speed, formatSpeed(stats.uploadSpeed))
            HorizontalDivider()
            Title(stringResource(R.string.stats_current))
            Transfer(stats.current, showSessions = false)
            HorizontalDivider()
            Title(stringResource(R.string.stats_cumulative))
            Transfer(stats.cumulative, showSessions = true)
        }
    }
}

@Composable
private fun Transfer(stats: TransferStats, showSessions: Boolean) {
    Line(R.string.info_uploaded, formatSize(stats.uploadedBytes))
    Line(R.string.info_downloaded, formatSize(stats.downloadedBytes))
    val ratio = if (stats.downloadedBytes > 0) {
        stats.uploadedBytes.toDouble() / stats.downloadedBytes
    } else {
        -1.0
    }
    Line(R.string.info_ratio, formatRatio(ratio))
    Line(R.string.stats_files_added, stats.filesAdded.toString())
    Line(R.string.stats_time_active, formatEta(stats.secondsActive))
    if (showSessions) Line(R.string.stats_sessions, stats.sessionCount.toString())
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Line(@StringRes label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}
