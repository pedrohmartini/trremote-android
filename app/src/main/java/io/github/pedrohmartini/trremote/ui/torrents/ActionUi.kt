package io.github.pedrohmartini.trremote.ui.torrents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R

/** Botões de ação: na barra flutuante da seleção e no topo da tela de detalhes. */
@Composable
fun TorrentActionButtons(
    onAction: (TorrentAction) -> Unit,
    onRemove: () -> Unit,
    onSelectAll: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    IconButton(onClick = { onAction(TorrentAction.START) }) {
        Icon(painterResource(R.drawable.ic_play), stringResource(TorrentAction.START.label))
    }
    IconButton(onClick = { onAction(TorrentAction.STOP) }) {
        Icon(painterResource(R.drawable.ic_pause), stringResource(TorrentAction.STOP.label))
    }
    IconButton(onClick = onRemove) {
        Icon(painterResource(R.drawable.ic_delete), stringResource(TorrentAction.REMOVE.label))
    }
    IconButton(onClick = { menu = true }) {
        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_actions))
    }
    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
        listOf(
            TorrentAction.START_NOW,
            TorrentAction.VERIFY,
            TorrentAction.REANNOUNCE,
        ).forEach { action ->
            DropdownMenuItem(
                text = { Text(stringResource(action.label)) },
                onClick = {
                    menu = false
                    onAction(action)
                },
            )
        }
        if (onSelectAll != null) {
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.select_all)) },
                onClick = {
                    menu = false
                    onSelectAll()
                },
            )
        }
    }
}

/** Confirmação de remoção. [name] aparece quando é um só torrent. */
@Composable
fun RemoveDialog(
    count: Int,
    name: String?,
    onDismiss: () -> Unit,
    onConfirm: (TorrentAction) -> Unit,
) {
    var deleteData by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.remove_title, count, count)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (name != null) Text(name)
                Text(
                    stringResource(
                        if (deleteData) R.string.remove_delete_data_text
                        else R.string.remove_keep_data_text,
                    ),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = deleteData,
                            role = Role.Checkbox,
                            onValueChange = { deleteData = it },
                        )
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(checked = deleteData, onCheckedChange = null)
                    Text(stringResource(R.string.remove_delete_data))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        if (deleteData) TorrentAction.REMOVE_WITH_DATA else TorrentAction.REMOVE,
                    )
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(
                    stringResource(
                        if (deleteData) R.string.remove_and_delete else R.string.action_remove,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** Mostra o aviso de uma ação numa "snackbar" (a faixa no rodapé). */
@Composable
fun rememberNoticeSnackbar(notice: ActionNotice?, onShown: () -> Unit): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val text = notice?.let {
        if (it.error == null) stringResource(R.string.reannounce_sent)
        else stringResource(R.string.action_failed, stringResource(it.action.label), it.error)
    }
    LaunchedEffect(notice) {
        if (text != null) {
            snackbar.showSnackbar(text, withDismissAction = true)
            onShown()
        }
    }
    return snackbar
}
