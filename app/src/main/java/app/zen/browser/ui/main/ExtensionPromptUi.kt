/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.gecko.Extensions
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing

/** Both activities host this; only the resumed activity may display or answer a request. */
@Composable
fun ExtensionPromptUi(extensions: Extensions) {
    val owner = LocalLifecycleOwner.current
    val host = remember(owner) { Any() }
    var resumed by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner, extensions) {
        fun sync() {
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            extensions.setPromptHost(host, resumed)
        }
        val observer = LifecycleEventObserver { _, _ -> sync() }
        owner.lifecycle.addObserver(observer)
        sync()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            extensions.setPromptHost(host, false)
        }
    }
    val pending by extensions.pendingPrompt.collectAsStateWithLifecycle()
    val error by extensions.installError.collectAsStateWithLifecycle()
    if (resumed && pending == null && error != null) {
        AlertDialog(
            onDismissRequest = extensions::clearInstallError,
            title = { Text("Add-on installation") },
            text = { Text(error.orEmpty()) },
            confirmButton = { TextButton(onClick = extensions::clearInstallError) { Text("OK") } },
        )
    }
    val request = pending?.takeIf { resumed } ?: return
    var privateAllowed by remember(request.id) { mutableStateOf(false) }
    val dismiss = { extensions.answerInstall(request.id, false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Add ${request.name}?") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ZenSpacing.s),
            ) {
                if (request.permissions.isEmpty()) Text("This extension requests no additional permissions.")
                else {
                    Text("This extension will be able to:")
                    request.permissions.forEach { Text("\u2022 $it") }
                }
                if (request.canAllowPrivate) {
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(privateAllowed, role = Role.Checkbox, onValueChange = { privateAllowed = it })
                            .heightIn(min = ZenSize.touchTarget),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = privateAllowed, onCheckedChange = null)
                        Text("Allow in private tabs", Modifier.padding(start = ZenSpacing.s))
                    }
                }
            }
        },
        confirmButton = {
            ZenButton(onClick = { extensions.answerInstall(request.id, true, privateAllowed) }, main = true) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}
