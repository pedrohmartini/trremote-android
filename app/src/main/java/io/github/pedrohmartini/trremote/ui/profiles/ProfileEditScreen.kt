package io.github.pedrohmartini.trremote.ui.profiles

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.data.FormField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditScreen(viewModel: ProfileEditViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.finished) {
        if (state.finished) onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (viewModel.isNew) R.string.new_server else R.string.edit_server,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (!viewModel.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.delete),
                            )
                        }
                    }
                    TextButton(onClick = viewModel::save, enabled = !state.loading) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (state.loading) return@Scaffold
        ProfileFields(
            state = state,
            viewModel = viewModel,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_server_title)) },
            text = { Text(stringResource(R.string.delete_server_text, state.form.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ProfileFields(
    state: ProfileEditState,
    viewModel: ProfileEditViewModel,
    modifier: Modifier,
) {
    val form = state.form
    val testConnection = rememberConnectionTest(viewModel::test)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(
            value = form.name,
            onValueChange = { viewModel.onFormChange(form.copy(name = it)) },
            label = R.string.field_name,
            error = R.string.error_name.takeIf { FormField.NAME in state.errors },
            keyboard = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        )
        Field(
            value = form.host,
            onValueChange = { viewModel.onFormChange(form.copy(host = it)) },
            label = R.string.field_host,
            error = R.string.error_host.takeIf { FormField.HOST in state.errors },
            keyboard = plainKeyboard(KeyboardType.Uri),
        )
        Field(
            value = form.port,
            onValueChange = { viewModel.onFormChange(form.copy(port = it)) },
            label = R.string.field_port,
            error = R.string.error_port.takeIf { FormField.PORT in state.errors },
            keyboard = plainKeyboard(KeyboardType.Number),
        )
        Field(
            value = form.path,
            onValueChange = { viewModel.onFormChange(form.copy(path = it)) },
            label = R.string.field_path,
            keyboard = plainKeyboard(KeyboardType.Uri),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = form.https,
                    role = Role.Switch,
                    onValueChange = { viewModel.onFormChange(form.copy(https = it)) },
                )
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.field_https), Modifier.weight(1f))
            Switch(checked = form.https, onCheckedChange = null)
        }
        Field(
            value = form.username,
            onValueChange = { viewModel.onFormChange(form.copy(username = it)) },
            label = R.string.field_username,
            keyboard = plainKeyboard(KeyboardType.Email),
        )
        PasswordField(form.password, viewModel::onPasswordChange)
        Field(
            value = form.timeout,
            onValueChange = { viewModel.onFormChange(form.copy(timeout = it)) },
            label = R.string.field_timeout,
            error = R.string.error_timeout.takeIf { FormField.TIMEOUT in state.errors },
            keyboard = plainKeyboard(KeyboardType.Number, ImeAction.Done),
        )

        OutlinedButton(
            onClick = testConnection,
            enabled = state.test != TestResult.Running,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.test_connection)) }

        when (val test = state.test) {
            null -> Unit
            TestResult.Running -> CircularProgressIndicator(
                Modifier
                    .size(32.dp)
                    .align(Alignment.CenterHorizontally),
            )
            is TestResult.Success -> Text(
                stringResource(R.string.test_success, test.version, test.rpcVersion),
                color = MaterialTheme.colorScheme.primary,
            )
            is TestResult.Failure -> Text(test.message, color = MaterialTheme.colorScheme.error)
        }

        Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.save))
        }
    }
}

/**
 * A partir do Android 17 o usuário precisa autorizar o acesso à rede local.
 * Pede a permissão (se faltar) e testa em seguida, autorizada ou não.
 */
@Composable
private fun rememberConnectionTest(test: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { test() }
    return {
        if (Build.VERSION.SDK_INT >= 37 &&
            context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            test()
        }
    }
}

private fun plainKeyboard(type: KeyboardType, action: ImeAction = ImeAction.Next) =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = type,
        imeAction = action,
    )

@Composable
private fun PasswordField(initial: String, onChange: (String) -> Unit) {
    // `remember` e não `rememberSaveable`: a senha não deve ir para o estado salvo da tela.
    val text = remember { TextFieldState(initial) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect(onChange)
    }
    OutlinedSecureTextField(
        state = text,
        label = { Text(stringResource(R.string.field_password)) },
        textObfuscationMode =
            if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        keyboardOptions = plainKeyboard(KeyboardType.Password),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(stringResource(if (visible) R.string.hide else R.string.show))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: Int,
    keyboard: KeyboardOptions,
    error: Int? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it)) } },
        singleLine = true,
        keyboardOptions = keyboard,
        modifier = Modifier.fillMaxWidth(),
    )
}
