package io.github.pedrohmartini.trremote.ui.profiles

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pedrohmartini.trremote.R

/** Lista de servidores: o botão redondo escolhe o ativo, o lápis edita. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    viewModel: ProfilesViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.servers)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.add_server)) },
            )
        },
    ) { innerPadding ->
        val current = data ?: return@Scaffold
        if (current.profiles.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.no_servers),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            // Espaço para o botão flutuante não cobrir o último item.
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            items(current.profiles, key = { it.id }) { profile ->
                val active = profile.id == current.activeId
                ListItem(
                    modifier = Modifier.selectable(
                        selected = active,
                        role = Role.RadioButton,
                        onClick = { viewModel.setActive(profile.id) },
                    ),
                    leadingContent = { RadioButton(selected = active, onClick = null) },
                    supportingContent = { Text("${profile.host}:${profile.port}") },
                    trailingContent = {
                        IconButton(onClick = { onEdit(profile.id) }) {
                            Icon(
                                painterResource(R.drawable.ic_edit),
                                contentDescription =
                                    stringResource(R.string.edit_named, profile.name),
                            )
                        }
                    },
                ) { Text(profile.name) }
            }
        }
    }
}
