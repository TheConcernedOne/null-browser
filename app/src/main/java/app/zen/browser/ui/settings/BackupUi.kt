/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.ui.main.PocketZenMark
import app.zen.browser.ui.main.zenGround
import app.zen.browser.ui.theme.ZenBottomSheet
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenButtonPair
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTextField
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import kotlinx.coroutines.launch

private const val BACKUP_TYPE = "application/octet-stream"

/** Settings > General > Backup. */
@Composable
internal fun BackupSettings(backup: BackupViewModel) {
    val restore by backup.restore.collectAsStateWithLifecycle()
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE), backup::saveBackup)
    val saveBookmarks = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html"), backup::saveBookmarks)
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), backup::openBackup)
    val scope = rememberCoroutineScope()
    fun <T> launch(picker: ActivityResultLauncher<T>, input: T) =
        try { picker.launch(input) } catch (_: ActivityNotFoundException) { backup.pickerUnavailable() }

    Group("Backup", info = "A backup holds tabs, bookmarks, history and settings. Saved passwords are not included.") {
        NavRow(null, "Export backup", null) { backup.openExport() }
        // Any type: file providers do not know .zbk, and each names it differently.
        NavRow(null, "Restore backup", null) { launch(open, arrayOf("*/*")) }
        NavRow(null, "Export bookmarks", null) { launch(saveBookmarks, "pocket-zen-bookmarks-${LocalDate.now()}.html") }
    }
    backup.form?.let { form ->
        ExportSheet(form, backup::closeExport) {
            scope.launch { if (backup.confirmExport()) launch(saveBackup, "pocket-zen-${LocalDate.now()}.zbk") }
        }
    }
    when (val step = restore) {
        null -> Unit
        RestoreStep.Checking -> BusyScreen("Opening backup", backup::closeRestore)
        is RestoreStep.Password -> PasswordSheet(step, backup.restorePassword, { backup.restorePassword = it }, backup::closeRestore, backup::unlockBackup)
        RestoreStep.NotABackup -> Notice("This is not a Pocket Zen backup", "Choose a file made with Export backup.", backup::closeRestore)
        is RestoreStep.Newer -> Notice("Made by a newer version", newerText(step.version), backup::closeRestore)
        is RestoreStep.Confirm -> AlertDialog(
            onDismissRequest = backup::closeRestore,
            title = { Text("Replace your data?") },
            text = { Text(replaceText(step.createdAt, step.lockedLeftOut)) },
            confirmButton = { ZenButton(backup::confirmRestore, main = true) { Text("Restore") } },
            dismissButton = { ZenButton(backup::closeRestore, Modifier.heightIn(min = 56.dp)) { Text("Cancel") } },
        )
        RestoreStep.Restoring -> BusyScreen("Restoring backup", onBack = null)
    }
}

internal fun newerText(version: String): String =
    "This backup is from ${if (version.isEmpty()) "a newer Pocket Zen" else "Pocket Zen $version"}. Update the app to restore it."

internal fun replaceText(createdAt: Long, lockedLeftOut: Boolean = false): String =
    "Your current tabs, bookmarks, history and settings will be replaced by this backup " +
        "(made ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(createdAt))}). Pocket Zen restarts." +
        if (lockedLeftOut) "\n\nLocked groups are left out: this phone has no passcode." else ""

@Composable
private fun Notice(title: String, text: String, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { ZenButton(onClose, main = true) { Text("OK") } },
)

@Composable
private fun ExportSheet(form: ExportForm, onDismiss: () -> Unit, onExport: () -> Unit) {
    var passwordLeft by remember { mutableStateOf(false) }
    var repeatFocused by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { form.passcode = "" }
    BackupSheet("Export backup", onDismiss) {
        SwitchRow("Protect with a password", form.protect, { form.protect = it }, enabled = !form.checking)
        if (form.protect) {
            val tooShort = form.tooShort && passwordLeft && form.password.isNotEmpty()
            PasswordField(
                "Password", form.password, { form.password = it }, "Use at least ${ExportForm.MIN_PASSWORD} characters".takeIf { tooShort },
                Modifier.onFocusChanged { if (it.isFocused) passwordLeft = false else if (form.password.isNotEmpty()) passwordLeft = true },
                imeAction = ImeAction.Next, enabled = !form.checking,
            )
            // Not while the second one is still being typed.
            val differs = form.differs && form.repeat.isNotEmpty() && (!repeatFocused || form.repeat.length >= form.password.length)
            PasswordField(
                "Repeat password", form.repeat, { form.repeat = it }, "Passwords do not match".takeIf { differs },
                Modifier.onFocusChanged { repeatFocused = it.isFocused }, enabled = !form.checking,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l), Arrangement.spacedBy(ZenSpacing.m), Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.WarningAmber, null, Modifier.size(24.dp))
                Text("If you forget this password, the backup cannot be opened.", style = MaterialTheme.typography.bodyMedium)
            }
            if (form.lockedBy.isNotEmpty()) {
                PasscodeField(
                    "Locked tabs passcode", form.passcode, { form.passcode = it; form.wrongPasscode = false },
                    isError = form.wrongPasscode, enabled = !form.checking,
                )
                if (form.wrongPasscode) WrongPasscode(Modifier.padding(horizontal = ZenSpacing.l))
            }
        }
        if (form.lockedBy.isNotEmpty()) {
            Text(
                "Without a password and the passcode, tabs in locked groups are left out.",
                Modifier.padding(horizontal = ZenSpacing.l), style = MaterialTheme.typography.bodyMedium,
            )
        }
        SheetButtons("Export", form.valid && !form.checking, onDismiss, onExport)
    }
}

@Composable
private fun PasswordSheet(step: RestoreStep.Password, password: String, onChange: (String) -> Unit, onDismiss: () -> Unit, onOpen: () -> Unit) {
    var changed by remember(step) { mutableStateOf(false) }
    val ready = password.isNotEmpty() && !step.busy
    BackupSheet("Backup password", onDismiss) {
        PasswordField(
            "Password", password, { onChange(it); changed = true }, "Wrong password".takeIf { step.wrong && !changed },
            onDone = { if (ready) onOpen() },
        )
        SheetButtons(if (step.busy) "Opening…" else "Open", ready, onDismiss, onOpen)
    }
}

@Composable
private fun BackupSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ZenBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = ZenSpacing.m).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.s),
        ) {
            Text(title, Modifier.padding(horizontal = ZenSpacing.l).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun SheetButtons(confirm: String, enabled: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Box(Modifier.padding(top = ZenSpacing.s)) { ZenButtonPair("Cancel", onDismiss, confirm, onConfirm, enabled) }
}

@Composable
private fun PasswordField(
    label: String, value: String, onChange: (String) -> Unit, error: String?, modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done, enabled: Boolean = true, onDone: (() -> Unit)? = null,
) {
    var shown by remember { mutableStateOf(false) }
    ZenTextField(
        value, onChange, modifier.fillMaxWidth(), enabled = enabled, label = label, isError = error != null,
        supportingText = error?.let { { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }) } },
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton({ shown = !shown }) {
                Icon(if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (shown) "Hide password" else "Show password")
            }
        },
    )
}

/** Covers everything while the app must be left alone. [onBack] null: it cannot be stopped any more. */
@Composable
private fun BusyScreen(text: String, onBack: (() -> Unit)?) = Dialog(
    onDismissRequest = { onBack?.invoke() },
    properties = DialogProperties(
        dismissOnBackPress = onBack != null, dismissOnClickOutside = false,
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
    ),
) {
    Box(Modifier.fillMaxSize().zenGround(), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ZenSpacing.l)) {
            PocketZenMark()
            Row(horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                Text(
                    text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
