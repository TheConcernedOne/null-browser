/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.R
import app.zen.browser.privacy.ExitClearItem
import app.zen.browser.ui.theme.ZenSpacing

private fun ExitClearItem.label(): Int = when (this) {
    ExitClearItem.HISTORY -> R.string.clear_item_history
    ExitClearItem.SITE_DATA -> R.string.clear_item_site_data
    ExitClearItem.CACHE -> R.string.clear_item_cache
    ExitClearItem.OPEN_TABS -> R.string.clear_item_open_tabs
}

/** Settings > Privacy > "Close and clear": the switch (asks first when turned on) and the list of what to clear. */
@Composable
fun ClearOnExitGroup(viewModel: SettingsViewModel) {
    val on by viewModel.clearOnExit.collectAsStateWithLifecycle()
    val items by viewModel.clearOnExitItems.collectAsStateWithLifecycle()
    var confirm by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    Group(stringResource(R.string.clear_on_exit_group)) {
        SwitchRow(
            title = stringResource(R.string.clear_on_exit_title),
            checked = on,
            onChange = { if (it) confirm = true else viewModel.setClearOnExit(false) },
            info = stringResource(R.string.clear_on_exit_info),
        )
        if (on) NavRow(null, stringResource(R.string.clear_on_exit_what), items.size.toString()) { choosing = true }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.clear_on_exit_confirm_title)) },
        text = {
            val names = items.map { stringResource(it.label()) }
            Text(names.joinToString("\n", postfix = "\n\n") + stringResource(R.string.clear_on_exit_confirm_body))
        },
        confirmButton = { TextButton(onClick = { confirm = false; viewModel.setClearOnExit(true) }) { Text(stringResource(R.string.clear_on_exit_confirm_on)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text(stringResource(R.string.clear_on_exit_what)) },
        text = {
            androidx.compose.foundation.layout.Column {
                ExitClearItem.entries.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = item in items, role = Role.Checkbox,
                            onValueChange = { checked ->
                                val next = if (checked) items + item else items - item
                                viewModel.setClearOnExitItems(next)
                                if (next.isEmpty()) choosing = false
                            },
                        ).padding(vertical = ZenSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
                    ) {
                        Checkbox(checked = item in items, onCheckedChange = null)
                        Text(stringResource(item.label()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(stringResource(R.string.clear_on_exit_info), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(android.R.string.ok)) } },
    )
}
