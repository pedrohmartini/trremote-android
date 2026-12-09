package io.github.pedrohmartini.trremote.ui.prefs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R

@Composable
internal fun PrefSectionContent(
    section: PrefSection,
    values: PrefValues,
    state: ServerPrefsState,
    actions: ServerPrefsActions,
) {
    val fields = section.fields.filter(values::has)
    if (fields.isEmpty()) return
    Text(
        stringResource(section.title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
    fields.forEach { field ->
        PrefFieldContent(field, values, onEdit = { actions.onEdit(field, it) })
        // As ações ficam logo depois do campo a que se referem.
        when (field.key) {
            "port-forwarding-enabled" -> SlowAction(
                button = stringResource(R.string.port_test),
                status = when (val task = state.portTest) {
                    Task.Idle -> stringResource(R.string.port_test_hint)
                    Task.Running -> stringResource(R.string.testing)
                    is Task.Done -> stringResource(
                        if (task.result) R.string.port_open else R.string.port_closed,
                    )
                    is Task.Failed -> task.message
                },
                enabled = state.portTest != Task.Running,
                onClick = actions.onTestPort,
            )
            "blocklist-url" -> SlowAction(
                button = stringResource(R.string.blocklist_update),
                status = when (val task = state.blocklist) {
                    Task.Idle -> stringResource(
                        R.string.blocklist_rules, values.number("blocklist-size") ?: 0,
                    )
                    Task.Running -> stringResource(R.string.updating)
                    is Task.Done -> stringResource(R.string.blocklist_rules, task.result)
                    is Task.Failed -> task.message
                },
                // O servidor usa o endereço salvo, não o que está sendo digitado.
                enabled = state.blocklist != Task.Running && !values.dirty &&
                    values.isOn("blocklist-enabled"),
                onClick = actions.onUpdateBlocklist,
            )
        }
    }
}

@Composable
private fun SlowAction(button: String, status: String, enabled: Boolean, onClick: () -> Unit) {
    Column {
        OutlinedButton(onClick = onClick, enabled = enabled) { Text(button) }
        Text(
            status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrefFieldContent(field: PrefField, values: PrefValues, onEdit: (String) -> Unit) {
    val label = stringResource(field.label)
    val enabled = values.isEnabled(field)
    val draft = values.draft(field)
    when (field) {
        is PrefField.Toggle -> Row(
            Modifier
                .fillMaxWidth()
                .toggleable(values.isOn(field.key), enabled, Role.Switch) {
                    onEdit(it.toString())
                }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.weight(1f))
            Switch(checked = values.isOn(field.key), onCheckedChange = null, enabled = enabled)
        }

        is PrefField.Number -> Input(label, draft, enabled, values.isInvalid(field), onEdit,
            KeyboardType.Number,
            stringResource(R.string.number_range, field.range.first, field.range.last))

        is PrefField.Decimal -> Input(label, draft, enabled, values.isInvalid(field), onEdit,
            KeyboardType.Decimal, stringResource(R.string.invalid_number))

        is PrefField.Text -> Input(label, draft, enabled, values.isInvalid(field), onEdit,
            KeyboardType.Uri, "")

        is PrefField.Choice -> Column {
            Text(label)
            field.options.forEach { (value, name) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(draft == value, role = Role.RadioButton) { onEdit(value) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = draft == value, onClick = null)
                    Text(stringResource(name))
                }
            }
        }

        is PrefField.Time -> TimeField(label, draft.toIntOrNull() ?: 0, enabled, onEdit)

        is PrefField.Days -> Column {
            Text(label)
            val mask = draft.toIntOrNull() ?: 0
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                stringArrayResource(R.array.week_days).forEachIndexed { day, name ->
                    val bit = 1 shl day
                    FilterChip(
                        selected = mask and bit != 0,
                        onClick = { onEdit((mask xor bit).toString()) },
                        label = { Text(name) },
                        enabled = enabled,
                    )
                }
            }
        }
    }
}

@Composable
private fun Input(
    label: String,
    value: String,
    enabled: Boolean,
    invalid: Boolean,
    onChange: (String) -> Unit,
    keyboard: KeyboardType,
    error: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        enabled = enabled,
        isError = invalid,
        supportingText = if (invalid) ({ Text(error) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Mostra o horário; tocar abre uma caixa para digitar hora e minuto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(label: String, minutes: Int, enabled: Boolean, onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        OutlinedButton(onClick = { open = true }, enabled = enabled) {
            Text("%02d:%02d".format(minutes / 60, minutes % 60))
        }
    }
    if (!open) return
    val picker = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = { TimeInput(picker) },
        confirmButton = {
            TextButton(onClick = {
                open = false
                onChange((picker.hour * 60 + picker.minute).toString())
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
        },
    )
}
