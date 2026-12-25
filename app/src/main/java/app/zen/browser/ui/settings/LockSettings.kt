/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.prefs.hashPasscode
import app.zen.browser.ui.theme.ZenButtonPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class LockDialog { PASSCODE, TURN_OFF, LOCK_ALL, UNLOCK_ALL }

internal fun lockAllBody(ordinary: Int): String = when (ordinary) {
    0 -> ""
    1 -> "1 open private tab moves to Locked. "
    else -> "$ordinary open private tabs move to Locked. "
} + "New private tabs open locked."

/** Settings > Privacy: the passcode, and "Lock all private tabs", which only shows while the locked tabs do. */
@Composable
internal fun LockRows(viewModel: SettingsViewModel) {
    val passcode by viewModel.privateTabsPasscode.collectAsStateWithLifecycle()
    val lockAll by viewModel.lockAllPrivateTabs.collectAsStateWithLifecycle()
    val hasLockedGroups by viewModel.hasLockedGroups.collectAsStateWithLifecycle()
    val summary by viewModel.privateSummary.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<LockDialog?>(null) }
    val revealed = passcode.isNotEmpty() && summary.open
    // Leaving the app ends a passed passcode check and any question about the locked tabs.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { dialog = null }
    fun turnOff() {
        viewModel.savePasscode("")
        dialog = null
    }

    NavRow(
        icon = null,
        title = "Locked tabs passcode",
        value = if (passcode.isEmpty()) "Off" else "On",
        onClick = { dialog = LockDialog.PASSCODE },
        info = "Type the passcode in the address bar to show locked tabs.",
    )
    if (revealed) SwitchRow(
        "Lock all private tabs", lockAll,
        onChange = { on -> dialog = if (on) LockDialog.LOCK_ALL else LockDialog.UNLOCK_ALL },
        info = "New private tabs open locked, and your open ones move to Locked.",
    )
    when (dialog) {
        null -> Unit
        LockDialog.PASSCODE -> PasscodeDialog(
            stored = passcode,
            onDismiss = { dialog = null },
            onTurnOff = { if (summary.locked > 0 || hasLockedGroups) dialog = LockDialog.TURN_OFF else turnOff() },
            onSave = { input ->
                viewModel.savePasscode(withContext(Dispatchers.Default) { hashPasscode(input) })
                dialog = null
            },
        )
        LockDialog.TURN_OFF -> ConfirmLock(
            "Turn off the passcode?", "Locked tabs and groups will show without it.", "Turn off", { dialog = null }, ::turnOff,
        )
        // The app was left meanwhile: the tabs are hidden again, and so is this question about them.
        LockDialog.LOCK_ALL, LockDialog.UNLOCK_ALL -> if (revealed) {
            val on = dialog == LockDialog.LOCK_ALL
            ConfirmLock(
                title = if (on) "Lock all private tabs?" else "Unlock all private tabs?",
                body = if (on) lockAllBody(summary.ordinary) else "They will show without the passcode.",
                confirm = if (on) "Lock all" else "Unlock all",
                onDismiss = { dialog = null },
                onConfirm = { viewModel.setLockAllPrivateTabs(on); dialog = null },
            )
        }
    }
}

@Composable
private fun ConfirmLock(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = { ZenButtonPair("Cancel", onDismiss, confirm, onConfirm) },
)
