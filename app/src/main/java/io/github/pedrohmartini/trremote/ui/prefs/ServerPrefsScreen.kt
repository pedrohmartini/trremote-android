package io.github.pedrohmartini.trremote.ui.prefs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pedrohmartini.trremote.R
import kotlinx.coroutines.launch

/** Ações da tela, separadas do ViewModel para o conteúdo poder ser pré-visualizado. */
data class ServerPrefsActions(
    val onEdit: (PrefField, String) -> Unit = { _, _ -> },
    val onSave: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onNoticeShown: () -> Unit = {},
    val onTestPort: () -> Unit = {},
    val onUpdateBlocklist: () -> Unit = {},
)

@Composable
fun ServerPrefsScreen(viewModel: ServerPrefsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ServerPrefsContent(
        state,
        ServerPrefsActions(
            onEdit = viewModel::edit,
            onSave = viewModel::save,
            onRetry = viewModel::load,
            onNoticeShown = viewModel::noticeShown,
            onTestPort = viewModel::testPort,
            onUpdateBlocklist = viewModel::updateBlocklist,
        ),
        onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerPrefsContent(state: ServerPrefsState, actions: ServerPrefsActions, onBack: () -> Unit) {
    val values = state.values
    val dirty = values?.dirty == true
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = dirty) { confirmDiscard = true }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onBack()
                }) { Text(stringResource(R.string.discard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        snackbar.showSnackbar(
            notice.error?.let { resources.getString(R.string.prefs_save_failed, it) }
                ?: resources.getString(R.string.prefs_saved),
        )
        actions.onNoticeShown()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.server_prefs))
                        Text(
                            state.serverName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (dirty) confirmDiscard = true else onBack() }) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    TextButton(
                        onClick = actions.onSave,
                        enabled = dirty && values.valid && !state.saving,
                    ) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { innerPadding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            // Com o teclado aberto, a lista encolhe em vez de ficar por baixo dele.
            .consumeWindowInsets(innerPadding)
            .imePadding()
        if (values == null) {
            Column(
                modifier.padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.loadError == null) {
                    CircularProgressIndicator()
                } else {
                    Text(state.loadError, textAlign = TextAlign.Center)
                    Button(onClick = actions.onRetry) { Text(stringResource(R.string.try_again)) }
                }
            }
            return@Scaffold
        }

        val pager = rememberPagerState { PREF_PAGES.size }
        val scope = rememberCoroutineScope()
        Column(modifier) {
            PrimaryTabRow(selectedTabIndex = pager.currentPage) {
                PREF_PAGES.forEachIndexed { index, page ->
                    Tab(
                        selected = pager.currentPage == index,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        text = { Text(stringResource(page.title), maxLines = 1) },
                    )
                }
            }
            HorizontalPager(pager, Modifier.fillMaxSize()) { index ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PREF_PAGES[index].sections.forEach { section ->
                        PrefSectionContent(section, values, state, actions)
                    }
                }
            }
        }
    }
}
