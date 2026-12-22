package io.github.pedrohmartini.trremote.ui.add

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.AddResult
import io.github.pedrohmartini.trremote.ui.EmptyState
import io.github.pedrohmartini.trremote.ui.NoticeCard
import io.github.pedrohmartini.trremote.ui.Section
import io.github.pedrohmartini.trremote.ui.SwitchRow
import io.github.pedrohmartini.trremote.ui.rememberWithLocalNetwork

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTorrentScreen(
    viewModel: AddTorrentViewModel,
    onClose: () -> Unit,
    onAdded: (AddResult, serverName: String) -> Unit,
    onOpenApp: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.result) {
        state.result?.let { onAdded(it, state.server?.name.orEmpty()) }
    }
    val askLocalNetwork = rememberWithLocalNetwork(viewModel::loadDefaultFolder)
    LaunchedEffect(state.server != null) {
        if (state.server != null) askLocalNetwork()
    }

    // Abre o seletor de arquivos do próprio Android.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickFile(uri.toString())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_torrent)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (!state.ready) return@Scaffold
        if (state.server == null) {
            EmptyState(
                icon = R.drawable.ic_dns,
                text = stringResource(R.string.no_active_server),
                button = stringResource(R.string.add_server),
                onButton = onOpenApp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            Section(stringResource(R.string.add_section_torrent)) {
                Source(
                    state,
                    onLink = viewModel::setLink,
                    onPickFile = {
                        picker.launch(
                            arrayOf("application/x-bittorrent", "application/octet-stream"),
                        )
                    },
                    onRemoveFile = viewModel::removeFile,
                )
            }
            Section(stringResource(R.string.add_section_options)) {
                ServerField(state, viewModel::selectServer)
                OutlinedTextField(
                    value = state.folder,
                    onValueChange = viewModel::setFolder,
                    label = { Text(stringResource(R.string.download_folder)) },
                    supportingText = { Text(stringResource(R.string.download_folder_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow(
                    stringResource(R.string.add_paused),
                    checked = state.paused,
                    onChange = viewModel::setPaused,
                )
            }
            // Erro e botão fora dos blocos, com a mesma margem deles.
            Column(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.error?.let { NoticeCard(R.drawable.ic_cloud_off, it, isError = true) }
                Button(
                    onClick = viewModel::add,
                    enabled = !state.adding,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.adding) CircularProgressIndicator()
                    else Text(stringResource(R.string.add))
                }
            }
        }
    }
}

/** O que será adicionado: um link digitado ou um arquivo .torrent do celular. */
@Composable
private fun Source(
    state: AddState,
    onLink: (String) -> Unit,
    onPickFile: () -> Unit,
    onRemoveFile: () -> Unit,
) {
    val file = state.file
    if (file != null) {
        // Já dentro de um bloco: só o nome do arquivo e o "x" para tirar.
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_folder_open),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                file.name,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemoveFile) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.remove_file),
                )
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val name = magnetName(state.link.trim())
        OutlinedTextField(
            value = state.link,
            onValueChange = onLink,
            label = { Text(stringResource(R.string.link_field)) },
            isError = state.linkError,
            supportingText = when {
                state.linkError -> ({ Text(stringResource(R.string.error_link)) })
                name != null -> ({ Text(name) })
                else -> null
            },
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = onPickFile) {
            Text(stringResource(R.string.pick_torrent_file))
        }
        if (state.fileError) {
            NoticeCard(R.drawable.ic_priority, stringResource(R.string.error_file), isError = true)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerField(state: AddState, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = state.server?.name.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.server)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.profiles.forEach { profile ->
                DropdownMenuItem(
                    text = { Text(profile.name) },
                    onClick = {
                        open = false
                        onSelect(profile.id)
                    },
                )
            }
        }
    }
}
