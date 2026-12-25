/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.zen.browser.prefs.isValidPasscode
import app.zen.browser.prefs.passcodeMatches
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sets, changes or turns off the one passcode of the locked groups and tabs. [stored] is its hash, "" when there is none. */
@Composable
internal fun PasscodeDialog(stored: String, onDismiss: () -> Unit, onTurnOff: () -> Unit, onSave: suspend (String) -> Unit) {
    var changing by remember(stored) { mutableStateOf(stored.isEmpty()) }
    var current by rememberPasscode(stored)
    var passcode by rememberPasscode(stored)
    var confirm by rememberPasscode(stored)
    var wrong by remember(stored) { mutableStateOf(false) }
    // PBKDF2 runs off the main thread; the scope dies with the dialog, so dismissing mid-hash drops the result.
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun hashing(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { try { block() } finally { busy = false } }
    }
    fun checkCurrent(then: () -> Unit) = hashing {
        val matches = withContext(Dispatchers.Default) { passcodeMatches(current, stored) }
        current = ""
        if (matches) then() else wrong = true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Locked tabs passcode") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                if (changing) {
                    PasscodeField("Passcode", passcode, { passcode = it }, enabled = !busy)
                    PasscodeField("Confirm", confirm, { confirm = it }, enabled = !busy)
                    Text("Use at least 4 characters. Letters, digits and symbols are allowed.",
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    PasscodeField("Current passcode", current, { current = it; wrong = false }, isError = wrong, enabled = !busy)
                    if (wrong) WrongPasscode()
                }
            }
        },
        confirmButton = {
            if (changing) {
                TextButton(
                    enabled = !busy && isValidPasscode(passcode) && passcode.trim() == confirm.trim(),
                    onClick = { hashing { onSave(passcode) } },
                ) { Text(if (busy) "Saving…" else "Save") }
            } else {
                Row {
                    TextButton(enabled = !busy, onClick = { checkCurrent { changing = true; wrong = false } }) {
                        Text(if (busy) "Checking…" else "Change")
                    }
                    TextButton(enabled = !busy, onClick = { checkCurrent(onTurnOff) }) { Text("Turn off") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Typed passcode text: never in saved instance state, and gone when the app leaves the screen. */
@Composable
internal fun rememberPasscode(vararg keys: Any?): MutableState<String> {
    val text = remember(*keys) { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { text.value = "" }
    return text
}

/** A field for the passcode: dots, no suggestions, and no password manager that offers to save it. */
@Composable
internal fun PasscodeField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true,
    onDone: (() -> Unit)? = null,
) {
    // A dialog or sheet has a window of its own, so this reaches only what is in it.
    val view = LocalView.current
    DisposableEffect(view) {
        val before = view.importantForAutofill
        view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        onDispose { view.importantForAutofill = before }
    }
    ZenTextField(
        value = value,
        enabled = enabled,
        onValueChange = onChange,
        label = label,
        singleLine = true,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false, keyboardType = KeyboardType.Password,
            imeAction = if (onDone == null) ImeAction.Default else ImeAction.Done,
        ),
        keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth(),
    )
}

internal const val WRONG_PASSCODE = "Wrong passcode"

/** Spoken at once, because the field is empty again. */
@Composable
internal fun WrongPasscode(modifier: Modifier = Modifier, text: String = WRONG_PASSCODE) = Text(
    text,
    modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    color = MaterialTheme.colorScheme.error,
    style = MaterialTheme.typography.labelLarge,
)
