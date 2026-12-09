package io.github.pedrohmartini.trremote.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.ui.torrents.RemoveDialog
import io.github.pedrohmartini.trremote.ui.torrents.TorrentAction
import io.github.pedrohmartini.trremote.ui.torrents.TorrentActionButtons
import io.github.pedrohmartini.trremote.ui.torrents.rememberNoticeSnackbar
import kotlinx.coroutines.launch

@Composable
fun TorrentDetailScreen(viewModel: TorrentDetailViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.poll() }
    }
    LaunchedEffect(state.removed) {
        if (state.removed) onBack()
    }
    TorrentDetailContent(
        state,
        onBack = onBack,
        onAction = viewModel::perform,
        onRetry = viewModel::refresh,
        onNoticeShown = viewModel::noticeShown,
    )
}

private val TABS = listOf(
    R.string.tab_general,
    R.string.tab_files,
    R.string.tab_peers,
    R.string.tab_trackers,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentDetailContent(
    state: TorrentDetailState,
    onBack: () -> Unit,
    onAction: (TorrentAction) -> Unit,
    onRetry: () -> Unit,
    onNoticeShown: () -> Unit,
) {
    val torrent = state.torrent
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    if (confirmRemove && torrent != null) {
        RemoveDialog(
            count = 1,
            name = torrent.name,
            onDismiss = { confirmRemove = false },
            onConfirm = {
                confirmRemove = false
                onAction(it)
            },
        )
    }
    val snackbar = rememberNoticeSnackbar(state.notice, onNoticeShown)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (torrent != null) {
                        TorrentActionButtons(onAction, onRemove = { confirmRemove = true })
                    }
                },
            )
        },
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        if (torrent == null) {
            Column(
                modifier.padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    state.missing -> Text(
                        stringResource(R.string.torrent_missing),
                        textAlign = TextAlign.Center,
                    )
                    state.error != null -> {
                        Text(state.error, textAlign = TextAlign.Center)
                        Button(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
                    }
                    else -> CircularProgressIndicator()
                }
            }
            return@Scaffold
        }

        // O "pager" permite trocar de aba também arrastando para os lados.
        val pager = rememberPagerState { TABS.size }
        val scope = rememberCoroutineScope()
        Column(modifier) {
            Text(
                torrent.name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            PrimaryTabRow(selectedTabIndex = pager.currentPage) {
                TABS.forEachIndexed { index, title ->
                    Tab(
                        selected = pager.currentPage == index,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        text = { Text(stringResource(title)) },
                    )
                }
            }
            if (state.error != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        stringResource(R.string.no_connection, state.error),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                when (page) {
                    0 -> GeneralTab(torrent)
                    1 -> FilesTab(torrent)
                    2 -> PeersTab(torrent)
                    else -> TrackersTab(torrent)
                }
            }
        }
    }
}
