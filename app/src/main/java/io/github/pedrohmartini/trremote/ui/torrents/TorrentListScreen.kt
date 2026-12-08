package io.github.pedrohmartini.trremote.ui.torrents

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.ui.formatSpeed
import io.github.pedrohmartini.trremote.ui.rememberWithLocalNetwork

/** Ações da tela, separadas do ViewModel para o conteúdo poder ser pré-visualizado. */
data class TorrentListActions(
    val onRefresh: () -> Unit = {},
    val onFilter: (TorrentFilter) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSort: (SortKey) -> Unit = {},
    val onSelectServer: (String) -> Unit = {},
    val onManageServers: () -> Unit = {},
)

@Composable
fun TorrentListScreen(viewModel: TorrentListViewModel, onManageServers: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Só atualiza com a tela visível: para ao sair do app ou ir para outra tela.
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.poll() }
    }

    val askLocalNetwork = rememberWithLocalNetwork(viewModel::refresh)
    LaunchedEffect(state.active != null) {
        if (state.active != null) askLocalNetwork()
    }

    TorrentListContent(
        state,
        TorrentListActions(
            onRefresh = viewModel::refresh,
            onFilter = viewModel::setFilter,
            onQuery = viewModel::setQuery,
            onSort = viewModel::sortBy,
            onSelectServer = viewModel::setActiveProfile,
            onManageServers = onManageServers,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentListContent(state: TorrentListState, actions: TorrentListActions) {
    var searching by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        searching = false
        actions.onQuery("")
    }
    BackHandler(enabled = searching) { closeSearch() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) SearchField(state.query, actions.onQuery)
                    else ServerTitle(state, actions)
                },
                actions = {
                    if (searching) {
                        IconButton(onClick = closeSearch) {
                            Icon(
                                painterResource(R.drawable.ic_close),
                                stringResource(R.string.close_search),
                            )
                        }
                    } else if (state.active != null) {
                        IconButton(onClick = { searching = true }) {
                            Icon(
                                painterResource(R.drawable.ic_search),
                                stringResource(R.string.search),
                            )
                        }
                        SortButton(state.order, actions.onSort)
                    }
                },
            )
        },
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when {
            !state.ready -> Unit
            state.active == null -> Message(
                text = stringResource(R.string.no_active_server),
                button = stringResource(R.string.add_server),
                onButton = actions.onManageServers,
                modifier = modifier,
            )
            state.torrents == null && state.error != null -> Message(
                text = state.error,
                button = stringResource(R.string.try_again),
                onButton = actions.onRefresh,
                modifier = modifier,
            )
            state.torrents == null -> Column(
                modifier,
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { CircularProgressIndicator() }
            else -> Column(modifier) {
                FilterRow(state, actions.onFilter)
                if (state.error != null) ErrorBanner(state.error)
                TorrentRows(state, actions.onRefresh)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TorrentRows(state: TorrentListState, onRefresh: () -> Unit) {
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        // Trocar de filtro ou ordenação volta ao topo.
        val listState = key(state.filter, state.order) { rememberLazyListState() }
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            if (state.visible.isEmpty()) {
                // Dentro da lista para o "puxar para atualizar" continuar funcionando.
                item {
                    Message(
                        text = stringResource(
                            if (state.torrents.isNullOrEmpty()) R.string.no_torrents
                            else R.string.no_torrents_found,
                        ),
                        modifier = Modifier.fillParentMaxSize(),
                    )
                }
            }
            items(state.visible, key = { it.id }) { torrent ->
                TorrentItem(torrent)
                HorizontalDivider()
            }
        }
    }
}

/** Nome do servidor (toque para trocar) e velocidades totais. */
@Composable
private fun ServerTitle(state: TorrentListState, actions: TorrentListActions) {
    var open by remember { mutableStateOf(false) }
    val active = state.active
    if (active == null) {
        Text(stringResource(R.string.app_name))
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.switch_server)) { open = true },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                active.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null)
        }
        Text(
            state.stats?.let {
                "↓ ${formatSpeed(it.downloadSpeed)}   ↑ ${formatSpeed(it.uploadSpeed)}"
            } ?: "—",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.profiles.forEach { profile ->
                DropdownMenuItem(
                    text = { Text(profile.name) },
                    leadingIcon = {
                        RadioButton(selected = profile.id == active.id, onClick = null)
                    },
                    onClick = {
                        open = false
                        actions.onSelectServer(profile.id)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.manage_servers)) },
                onClick = {
                    open = false
                    actions.onManageServers()
                },
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus),
    )
    LaunchedEffect(Unit) {
        if (query.isEmpty()) focus.requestFocus()
    }
}

@Composable
private fun SortButton(order: SortOrder, onSort: (SortKey) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_sort), stringResource(R.string.sort))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        SortKey.entries.forEach { key ->
            DropdownMenuItem(
                text = { Text(stringResource(key.label)) },
                // A seta mostra o sentido; tocar de novo inverte.
                trailingIcon = {
                    if (key == order.key) Text(if (order.descending) "↓" else "↑")
                },
                onClick = {
                    open = false
                    onSort(key)
                },
            )
        }
    }
}

@Composable
private fun FilterRow(state: TorrentListState, onFilter: (TorrentFilter) -> Unit) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TorrentFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == state.filter,
                onClick = { onFilter(filter) },
                label = { Text("${stringResource(filter.label)} (${state.counts[filter]})") },
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(color = MaterialTheme.colorScheme.errorContainer) {
        Text(
            stringResource(R.string.no_connection, message),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Message(
    text: String,
    modifier: Modifier,
    button: String? = null,
    onButton: () -> Unit = {},
) {
    Column(
        modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center)
        if (button != null) {
            Button(onClick = onButton) { Text(button) }
        }
    }
}
