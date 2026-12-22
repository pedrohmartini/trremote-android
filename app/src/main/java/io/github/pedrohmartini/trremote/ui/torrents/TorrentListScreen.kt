package io.github.pedrohmartini.trremote.ui.torrents

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.repeatOnLifecycle
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.ui.add.AddTorrentActivity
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
    val onToggleSelection: (String) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onAction: (TorrentAction) -> Unit = {},
    val onSwipe: (String, TorrentAction) -> Unit = { _, _ -> },
    val onNoticeShown: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onAbout: () -> Unit = {},
    val onStats: () -> Unit = {},
    val onServerPrefs: () -> Unit = {},
    val onToggleTurtle: () -> Unit = {},
    val onTurtleNoticeShown: () -> Unit = {},
)

@Composable
fun TorrentListScreen(
    viewModel: TorrentListViewModel,
    onManageServers: () -> Unit,
    onOpenTorrent: (String) -> Unit,
    onAbout: () -> Unit,
    onStats: () -> Unit,
    onServerPrefs: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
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
            onOpen = onOpenTorrent,
            onAbout = onAbout,
            onStats = onStats,
            onServerPrefs = onServerPrefs,
            onToggleTurtle = viewModel::toggleTurtle,
            onTurtleNoticeShown = viewModel::turtleNoticeShown,
            onToggleSelection = viewModel::toggleSelection,
            onSelectAll = viewModel::selectAll,
            onClearSelection = viewModel::clearSelection,
            onAction = viewModel::perform,
            onSwipe = viewModel::performOn,
            onNoticeShown = viewModel::noticeShown,
            onAdd = dropUnlessResumed {
                context.startActivity(Intent(context, AddTorrentActivity::class.java))
            },
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TorrentListContent(state: TorrentListState, actions: TorrentListActions) {
    var searching by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        searching = false
        actions.onQuery("")
    }
    BackHandler(enabled = searching) { closeSearch() }
    // Declarado depois: na seleção, o "voltar" sai primeiro dela.
    val selecting = state.selected.isNotEmpty()
    BackHandler(enabled = selecting) { actions.onClearSelection() }

    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    if (confirmRemove && selecting) {
        val count = state.selected.size
        RemoveDialog(
            count = count,
            name = state.torrents?.takeIf { count == 1 }
                ?.find { it.hashString in state.selected }?.name,
            onDismiss = { confirmRemove = false },
            onConfirm = { action ->
                confirmRemove = false
                actions.onAction(action)
            },
        )
    }

    val snackbar = rememberNoticeSnackbar(state.notice, actions.onNoticeShown)
    TurtleSnackbar(state.turtleNotice, snackbar, actions.onTurtleNoticeShown)

    // Trocar de filtro ou ordenação volta ao topo.
    val listState = key(state.filter, state.order) { rememberLazyListState() }
    // O botão "+ Adicionar" mostra o texto só no topo da lista; rolando, fica só o "+".
    val fabExpanded by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex == 0 }
    }

    // Liga a rolagem da lista à barra: ela encolhe quando a lista sobe.
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbar) },
        // Na seleção, o lugar do botão "+" vira a barra de ações, centralizada embaixo.
        floatingActionButtonPosition = if (selecting) FabPosition.Center else FabPosition.End,
        floatingActionButton = {
            if (selecting) {
                SelectionToolbar(actions.onAction, onRemove = { confirmRemove = true })
            } else if (state.active != null) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.add)) },
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_add),
                            // Encolhido, o texto some; o leitor de tela ainda precisa do nome.
                            if (fabExpanded) null else stringResource(R.string.add_torrent),
                        )
                    },
                    onClick = actions.onAdd,
                    expanded = fabExpanded,
                )
            }
        },
        topBar = {
            if (selecting) {
                SelectionBar(state.selected.size, actions)
            } else if (searching) {
                TopAppBar(title = { SearchField(state.query, actions.onQuery, closeSearch) })
            } else MediumFlexibleTopAppBar(
                title = { ServerName(state, actions) },
                subtitle = { ServerSpeeds(state) },
                actions = {
                    state.session?.let {
                        TurtleButton(it.altSpeedEnabled, actions.onToggleTurtle)
                    }
                    if (state.active != null) {
                        IconButton(onClick = { searching = true }) {
                            Icon(
                                painterResource(R.drawable.ic_search),
                                stringResource(R.string.search),
                            )
                        }
                        SortButton(state.order, actions.onSort)
                    }
                    MoreButton(state.active != null, actions)
                },
                scrollBehavior = scrollBehavior,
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
                TorrentRows(state, actions, listState)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TorrentRows(
    state: TorrentListState,
    actions: TorrentListActions,
    listState: LazyListState,
) {
    val haptics = LocalHapticFeedback.current
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = actions.onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            // Espaço no fim para o botão "+" não cobrir o último torrent.
            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
        ) {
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
                val selected = torrent.hashString in state.selected
                val toggle = { actions.onToggleSelection(torrent.hashString) }
                // Anima a entrada, a saída e a troca de posição na lista.
                val swipe = swipeAction(torrent)
                val swipeLabel = stringResource(swipe.label)
                Box(Modifier.animateItem()) {
                    // Deslizar inicia ou pausa; desligado durante a seleção.
                    SwipeToToggle(
                        torrent,
                        enabled = state.selected.isEmpty(),
                        onSwipe = { actions.onSwipe(torrent.hashString, it) },
                    ) {
                        TorrentItem(
                            torrent,
                            selected = selected,
                            // Toque longo começa a seleção; depois, um toque marca ou desmarca.
                            modifier = Modifier
                                .semantics {
                                    this.selected = selected
                                    // O leitor de tela não desliza: oferece a mesma ação no menu.
                                    customActions = listOf(
                                        CustomAccessibilityAction(swipeLabel) {
                                            actions.onSwipe(torrent.hashString, swipe)
                                            true
                                        },
                                    )
                                }
                                .combinedClickable(
                                    onClick = {
                                        if (state.selected.isNotEmpty()) toggle()
                                        else actions.onOpen(torrent.hashString)
                                    },
                                    onLongClickLabel = stringResource(R.string.select),
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        toggle()
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** Barra do topo enquanto há torrents marcados: quantos são e "selecionar todos". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(count: Int, actions: TorrentListActions) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = actions.onClearSelection) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel_selection))
            }
        },
        title = { Text(pluralStringResource(R.plurals.selected_count, count, count)) },
        actions = {
            IconButton(onClick = actions.onSelectAll) {
                Icon(painterResource(R.drawable.ic_select_all), stringResource(R.string.select_all))
            }
        },
        // Mesma cor da seleção nos cartões: deixa claro que a tela está em outro modo.
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    )
}

/** Ações sobre os marcados numa barra flutuante, perto do polegar. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectionToolbar(onAction: (TorrentAction) -> Unit, onRemove: () -> Unit) {
    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
    ) {
        TorrentActionButtons(onAction, onRemove)
    }
}

/** Nome do servidor; um toque abre a lista para trocar. */
@Composable
private fun ServerName(state: TorrentListState, actions: TorrentListActions) {
    var open by remember { mutableStateOf(false) }
    val active = state.active
    if (active == null) {
        Text(stringResource(R.string.app_name))
        return
    }
    // O tamanho do texto vem da barra: grande aberta, menor quando encolhe.
    Box {
        Row(
            Modifier.clickable(onClickLabel = stringResource(R.string.switch_server)) { open = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                active.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null)
        }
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

/** Velocidades totais do servidor; com o modo tartaruga ligado, avisa ao lado. */
@Composable
private fun ServerSpeeds(state: TorrentListState) {
    if (state.active == null) return
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            state.stats?.let {
                "↓ ${formatSpeed(it.downloadSpeed)}   ↑ ${formatSpeed(it.uploadSpeed)}"
            } ?: "—",
            color = colors.onSurfaceVariant,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
        if (state.session?.altSpeedEnabled == true) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_turtle),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(stringResource(R.string.turtle_mode), color = colors.primary, maxLines = 1)
            }
        }
    }
}

/** Campo de busca em forma de pílula; filtra a lista enquanto se digita. */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close_search))
            }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            // Sem a linha embaixo do campo: a pílula já mostra onde digitar.
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 16.dp)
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

/** Menu "⋮"; estatísticas e preferências precisam de um servidor. */
@Composable
private fun MoreButton(hasServer: Boolean, actions: TorrentListActions) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        val item = @Composable { label: Int, onClick: () -> Unit ->
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    open = false
                    onClick()
                },
            )
        }
        if (hasServer) {
            item(R.string.statistics, actions.onStats)
            item(R.string.server_prefs, actions.onServerPrefs)
        }
        item(R.string.about, actions.onAbout)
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
