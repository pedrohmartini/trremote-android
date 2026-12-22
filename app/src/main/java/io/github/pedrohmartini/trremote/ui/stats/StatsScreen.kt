package io.github.pedrohmartini.trremote.ui.stats

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import io.github.pedrohmartini.trremote.ui.ConnectionBanner
import io.github.pedrohmartini.trremote.ui.EmptyState
import io.github.pedrohmartini.trremote.ui.InfoRow
import io.github.pedrohmartini.trremote.ui.Section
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
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        val stats = state.stats
        if (stats == null) {
            if (state.error != null) {
                EmptyState(
                    icon = R.drawable.ic_cloud_off,
                    title = stringResource(R.string.connection_failed),
                    text = state.error,
                    isError = true,
                    modifier = modifier,
                )
            } else {
                Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            return@Scaffold
        }
        Column(
            modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            if (state.error != null) {
                ConnectionBanner(state.error, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            Section(state.serverName) {
                Line(R.string.stats_version, state.serverVersion)
                Line(R.string.stats_torrents, stats.torrentCount.toString())
                Line(R.string.stats_active, stats.activeTorrentCount.toString())
                Line(R.string.stats_paused, stats.pausedTorrentCount.toString())
                Line(R.string.sort_down_speed, formatSpeed(stats.downloadSpeed))
                Line(R.string.sort_up_speed, formatSpeed(stats.uploadSpeed))
            }
            Section(stringResource(R.string.stats_current)) {
                Transfer(stats.current, showSessions = false)
            }
            Section(stringResource(R.string.stats_cumulative)) {
                Transfer(stats.cumulative, showSessions = true)
            }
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
private fun Line(@StringRes label: Int, value: String) = InfoRow(stringResource(label), value)
