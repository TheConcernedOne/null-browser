/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.model.SavedLogin
import app.zen.browser.passwords.LoginRepository
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.ui.theme.SectionLabel
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenSwitch
import app.zen.browser.ui.theme.ZenTextField
import app.zen.browser.ui.theme.zenCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PasswordSettings(viewModel: SettingsViewModel, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues()) {
    val activity = LocalContext.current.passwordActivity() ?: return
    DisposableEffect(activity) {
        val wasSecure = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (!wasSecure) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    val rows by viewModel.savedLogins.collectAsStateWithLifecycle()
    val exceptions by viewModel.loginExceptions.collectAsStateWithLifecycle()
    val save by viewModel.savePasswords.collectAsStateWithLifecycle()
    val autofill by viewModel.autofillLogins.collectAsStateWithLifecycle()
    val androidAutofill by viewModel.androidAutofill.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var showExceptions by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val available by produceState<Map<String, Boolean>>(emptyMap(), rows) {
        value = withContext(Dispatchers.IO) { rows.associate { it.guid to (viewModel.passwords.decrypt(it) != null) } }
    }
    BackHandler(showExceptions) { showExceptions = false }
    val rowShape = RoundedCornerShape(ZenRadius.l)
    LazyColumn(modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(ZenSpacing.xs)) {
        if (showExceptions) {
            item { SectionLabel("Never save for these sites", Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s)) }
            if (exceptions.isEmpty()) item { Text("No exceptions", Modifier.padding(ZenSpacing.m)) }
            items(exceptions, key = { it }) { origin ->
                Row(Modifier.fillMaxWidth().zenCard(rowShape).padding(start = ZenSpacing.l, end = ZenSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(origin, Modifier.weight(1f))
                    TextButton(onClick = {
                        scope.launch {
                            try { viewModel.passwords.removeException(origin) } catch (_: Exception) { error = "Couldn't remove exception. Try again." }
                        }
                    }) { Text("Remove") }
                }
            }
            item { ZenButton(onClick = { showExceptions = false }, modifier = Modifier.padding(top = ZenSpacing.s)) { Text("Back to passwords") } }
        } else {
            item {
                Group {
                    PasswordSwitch("Save passwords", save) { viewModel.set(PrefKeys.SAVE_PASSWORDS, it) }
                    PasswordSwitch("Autofill saved logins", autofill) { viewModel.set(PrefKeys.AUTOFILL_LOGINS, it) }
                    PasswordSwitch("Use other password managers (Android autofill)", androidAutofill) {
                        viewModel.set(PrefKeys.ANDROID_AUTOFILL, it)
                    }
                    ZenButton(onClick = { showExceptions = true }, modifier = Modifier.padding(ZenSpacing.m)) { Text("Exceptions (${exceptions.size})") }
                }
                ZenTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = ZenSpacing.m),
                    label = "Search saved logins", singleLine = true)
            }
            val filtered = rows.filter { it.origin.contains(query, true) || it.username.contains(query, true) }
            if (filtered.isEmpty()) item { Text(if (rows.isEmpty()) "No saved logins" else "No matching logins", Modifier.padding(ZenSpacing.m)) }
            items(filtered, key = { it.guid }) { row ->
                Column(Modifier.fillMaxWidth().zenCard(rowShape).clip(rowShape).clickable { selected = row.guid }.padding(ZenSpacing.l)) {
                    Text(row.origin, style = MaterialTheme.typography.titleMedium)
                    Text(row.username.ifEmpty { "No username" })
                    if (available[row.guid] == false) Text("Can't decrypt", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        error?.let { item { Text(it, Modifier.padding(ZenSpacing.m), color = MaterialTheme.colorScheme.error) } }
    }
    rows.firstOrNull { it.guid == selected }?.let { row ->
        key(row) {
            PasswordDetail(row, viewModel.passwords, onDismiss = { selected = null }, onDelete = {
                viewModel.passwords.delete(row.guid)
                selected = null
            })
        }
    }
}

@Composable
private fun PasswordSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).padding(end = ZenSpacing.m), style = MaterialTheme.typography.bodyLarge)
        ZenSwitch(checked)
    }
}

@Composable
private fun PasswordDetail(row: SavedLogin, repository: LoginRepository, onDismiss: () -> Unit, onDelete: suspend () -> Unit) {
    val context = LocalContext.current
    val activity = context.passwordActivity() ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var deleteConfirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var authentication by remember { mutableStateOf<PasswordAuthentication?>(null) }
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        authentication?.credentialResult(it.resultCode)
    }
    val auth = remember(activity, credential) {
        PasswordAuthentication(activity, { credential.launch(it) }) { message = it }
    }
    DisposableEffect(auth, lifecycle) {
        authentication = auth
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) password = null }
        lifecycle.addObserver(observer)
        onDispose { authentication = null; auth.cancel(); password = null; lifecycle.removeObserver(observer) }
    }
    // Revealed values are memory-only, hidden on backgrounding and after a short timeout.
    LaunchedEffect(password) { if (password != null) { delay(30_000); password = null } }
    val available by produceState<Boolean?>(null, row) {
        value = withContext(Dispatchers.IO) { repository.decrypt(row) != null }
    }
    fun unlock(copy: Boolean) {
        auth.authenticate {
            scope.launch {
                val value = withContext(Dispatchers.IO) { repository.decrypt(row) }
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
                if (value == null) message = "Can't decrypt. This login may have been restored from another installation."
                else if (copy) {
                    val clip = ClipData.newPlainText("Password", value)
                    if (Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
                    message = "Password copied"
                } else password = value
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text("Saved login") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                Text("Site", style = MaterialTheme.typography.labelMedium)
                Text(row.origin)
                Text("Username", style = MaterialTheme.typography.labelMedium)
                Text(row.username.ifEmpty { "No username" })
                Text("Password", style = MaterialTheme.typography.labelMedium)
                Text(if (available == false) "Can't decrypt" else password ?: "••••••••")
                Row {
                    TextButton(enabled = available == true, onClick = { if (password == null) unlock(false) else password = null }) {
                        Text(if (password == null) "Reveal" else "Hide")
                    }
                    TextButton(enabled = available == true, onClick = { unlock(true) }) { Text("Copy") }
                }
                if (available == false) Text("This login may have been restored without its device key. You can delete it.")
                if (deleteConfirm) Text("Delete this saved login? This can't be undone.")
                TextButton(enabled = !busy, onClick = {
                    if (!deleteConfirm) deleteConfirm = true else {
                        busy = true
                        scope.launch {
                            try { onDelete() } catch (_: Exception) { message = "Couldn't delete login. Try again." } finally { busy = false }
                        }
                    }
                }) { Text(if (deleteConfirm) "Confirm delete" else "Delete") }
                message?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private tailrec fun Context.passwordActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.passwordActivity()
    else -> null
}
