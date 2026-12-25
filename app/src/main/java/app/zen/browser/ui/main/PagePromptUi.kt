/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.core.content.ContextCompat
import app.zen.browser.gecko.ChoiceKind
import app.zen.browser.gecko.HtmlDateTimeType
import app.zen.browser.gecko.PagePrompt
import app.zen.browser.gecko.clampHtmlDateTime
import app.zen.browser.gecko.formatHtmlColour
import app.zen.browser.gecko.formatHtmlDateTime
import app.zen.browser.gecko.parseHtmlColour
import app.zen.browser.gecko.parseHtmlDateTime
import app.zen.browser.passwords.PasswordGenerator
import app.zen.browser.ui.theme.ZenBottomSheet
import app.zen.browser.ui.theme.zenWell
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenTextField
import app.zen.browser.ui.theme.selectionRing
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** Prompts of hidden tabs, by tab id: the page gets a cancel. Dismissing one takes it out of [queue], so this works on a copy. */
internal fun dismissHiddenPrompts(queue: Map<String, List<PagePrompt>>, isHidden: (String) -> Boolean) =
    queue.filterKeys(isHidden).values.flatten().forEach { it.dismiss() }

/** The prompt a picker or chooser may answer now. One of a hidden tab is cancelled instead. */
internal fun answerablePrompt(queue: Map<String, List<PagePrompt>>, id: String, isHidden: (String) -> Boolean): PagePrompt? {
    val (tabId, prompts) = queue.entries.firstOrNull { (_, prompts) -> prompts.any { it.id == id } } ?: return null
    val prompt = prompts.first { it.id == id }
    if (!isHidden(tabId)) return prompt
    prompt.dismiss()
    return null
}

/** Keep the launchers registered while no prompt is visible: results may arrive for another tab. */
@Composable
fun PagePromptUi(prompt: PagePrompt?, launchedPrompt: PagePrompt?, onLaunch: (PagePrompt) -> Unit, onReturn: (String) -> Unit, findPrompt: (String) -> PagePrompt?, onPasswordSaved: () -> Unit = {}) {
    val context = LocalContext.current
    val lookup by rememberUpdatedState(findPrompt)
    val inFlight by rememberUpdatedState(launchedPrompt)
    val returned by rememberUpdatedState(onReturn)
    val registry = checkNotNull(LocalActivityResultRegistryOwner.current).activityResultRegistry
    var singleFile by remember(registry) { mutableStateOf<ActivityResultLauncher<Array<String>>?>(null) }
    var multipleFiles by remember(registry) { mutableStateOf<ActivityResultLauncher<Array<String>>?>(null) }
    var share by remember(registry) { mutableStateOf<ActivityResultLauncher<Intent>?>(null) }
    DisposableEffect(registry) {
        // Stable keys survive rotation even in BrowserModeTheme's private, non-saveable subtree.
        // The request identity stays in the ViewModel, never in the instance-state bundle.
        val single = registry.register("zen-page-prompt-file", ActivityResultContracts.OpenDocument()) { uri ->
            val id = inFlight?.id ?: return@register
            val request = lookup(id) as? PagePrompt.File
            if (uri == null) request?.dismiss() else request?.confirm(context, listOf(uri))
            returned(id)
        }
        val multiple = registry.register("zen-page-prompt-files", ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            val id = inFlight?.id ?: return@register
            (lookup(id) as? PagePrompt.File)?.confirm(context, uris)
            returned(id)
        }
        val chooser = registry.register("zen-page-prompt-share", ActivityResultContracts.StartActivityForResult()) {
            val id = inFlight?.id ?: return@register
            // Allow a queued selection broadcast to arrive before treating chooser return as Cancel.
            // This callback survives Activity replacement; RESULT_OK is not portable for choosers.
            Handler(Looper.getMainLooper()).postDelayed({
                (lookup(id) as? PagePrompt.Share)?.abort()
                returned(id)
            }, 300)
        }
        singleFile = single
        multipleFiles = multiple
        share = chooser
        onDispose { single.unregister(); multiple.unregister(); chooser.unregister() }
    }
    val shareAction = "${context.packageName}.PAGE_PROMPT_SHARE"
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val id = intent.data?.schemeSpecificPart ?: return
                (lookup(id) as? PagePrompt.Share)?.confirm()
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(shareAction).apply { addDataScheme("zen-share") }, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(prompt, launchedPrompt, singleFile, multipleFiles, share) {
        if (prompt?.active == false || launchedPrompt != null || singleFile == null || multipleFiles == null || share == null) return@LaunchedEffect
        when (prompt) {
            is PagePrompt.File -> {
                onLaunch(prompt)
                try {
                    if (prompt.multiple) multipleFiles?.launch(prompt.mimeTypes.toTypedArray())
                    else singleFile?.launch(prompt.mimeTypes.toTypedArray())
                } catch (_: Exception) {
                    prompt.dismiss()
                    onReturn(prompt.id)
                }
            }
            is PagePrompt.Share -> {
                onLaunch(prompt)
                try {
                    val selected = PendingIntent.getBroadcast(
                        context, 0, Intent(shareAction).setPackage(context.packageName)
                            .setData(android.net.Uri.parse("zen-share:${prompt.id}")),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_ONE_SHOT,
                    )
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, prompt.title)
                        .putExtra(Intent.EXTRA_TEXT, listOf(prompt.text, prompt.uri).filter { it.isNotEmpty() }.joinToString("\n"))
                    share?.launch(Intent.createChooser(send, "Share", selected.intentSender))
                } catch (_: Exception) {
                    prompt.abort()
                    onReturn(prompt.id)
                }
            }
            else -> Unit
        }
    }

    if (prompt != null) key(prompt) {
        when (prompt) {
            is PagePrompt.Alert -> SimplePromptDialog(prompt, "${prompt.host} says", prompt.message, "OK", prompt::confirm, showCancel = false)
            is PagePrompt.LoginSave -> LoginSaveSheet(prompt)
            is PagePrompt.LoginSelect -> LoginSelectSheet(prompt)
            is PagePrompt.GeneratedPassword -> GeneratedPasswordSheet(prompt, onPasswordSaved)
            is PagePrompt.Confirm -> SimplePromptDialog(prompt, "${prompt.host} says", prompt.message, "OK", prompt::confirm)
            is PagePrompt.Text -> TextPromptDialog(prompt)
            is PagePrompt.Auth -> AuthPromptDialog(prompt)
            is PagePrompt.Choice -> ChoicePromptSheet(prompt)
            is PagePrompt.DateTime -> DateTimePromptDialog(prompt)
            is PagePrompt.Colour -> ColourPromptDialog(prompt)
            is PagePrompt.BeforeUnload -> SimplePromptDialog(prompt, "Leave this page?", "Changes you made may not be saved.", "Leave", prompt::confirm, cancelLabel = "Stay")
            is PagePrompt.Repost -> SimplePromptDialog(prompt, "Resend data?", "This page needs to resend data to load again.", "Resend", prompt::confirm)
            is PagePrompt.File, is PagePrompt.Share -> Unit
        }
    }
}

@Composable
private fun LoginSaveSheet(prompt: PagePrompt.LoginSave) {
    var selected by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ZenBottomSheet(onDismissRequest = { if (!busy) prompt.dismiss() }) {
        Column(Modifier.fillMaxWidth().padding(ZenSpacing.xl), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
            Text(if (prompt.updating) "Update password for ${prompt.host}?" else "Save password for ${prompt.host}?", style = MaterialTheme.typography.titleLarge)
            // Include the scheme and port so different origins are distinguishable.
            Text(prompt.origin, style = MaterialTheme.typography.bodySmall)
            prompt.options.forEachIndexed { index, option ->
                Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { selected = index }.padding(vertical = ZenSpacing.s)) {
                    if (prompt.options.size > 1) RadioButton(selected == index, onClick = null)
                    Text(option.value.username.ifEmpty { "No username" })
                }
            }
            ZenButton(onClick = { prompt.save(selected) }, Modifier.fillMaxWidth(), main = true, enabled = !busy) { Text(if (prompt.updating) "Update" else "Save") }
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try { prompt.never() } catch (_: Exception) { error = true } finally { busy = false }
                }
            }) { Text("Never for this site") }
            TextButton(enabled = !busy, onClick = prompt::dismiss) { Text("Not now") }
            if (error) Text("Couldn't save exception. Try again.", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** The suggested password lives in memory only: no saved instance state, no log. A failed save fills nothing and says so here. */
@Composable
private fun GeneratedPasswordSheet(prompt: PagePrompt.GeneratedPassword, onSaved: () -> Unit) {
    var password by remember { mutableStateOf(PasswordGenerator.generate()) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val mono = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    val shape = RoundedCornerShape(ZenRadius.l)
    ZenBottomSheet(onDismissRequest = { if (!busy) prompt.dismiss() }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l).padding(bottom = ZenSpacing.l), verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
            Text("Use a strong password", style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).zenWell(shape).padding(start = ZenSpacing.m, end = ZenSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SelectionContainer(Modifier.weight(1f)) {
                    Text(
                        buildAnnotatedString {
                            password.forEach { c ->
                                if (c.isLetter()) append(c) else withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(c) }
                            }
                        },
                        Modifier.semantics { contentDescription = PasswordGenerator.speakable(password) },
                        style = mono,
                    )
                }
                IconButton(onClick = { password = PasswordGenerator.generate(); failed = false }, enabled = !busy, modifier = Modifier.size(ZenSize.touchTarget)) {
                    Icon(Icons.Outlined.Refresh, "New password")
                }
            }
            if (failed) Text("Could not save the password", color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(ZenSpacing.s)) {
                ZenButton(prompt::dismiss, Modifier.weight(1f).heightIn(min = 56.dp), enabled = !busy) { Text("Not now") }
                ZenButton({
                    busy = true; failed = false
                    scope.launch {
                        val ok = try { prompt.use(password) } catch (_: Exception) { false }
                        busy = false
                        if (ok) onSaved() else failed = true
                    }
                }, Modifier.weight(1f), main = true, enabled = !busy) { Text("Use password") }
            }
        }
    }
}

@Composable
private fun LoginSelectSheet(prompt: PagePrompt.LoginSelect) {
    ZenBottomSheet(onDismissRequest = prompt::dismiss) {
        LazyColumn(Modifier.fillMaxWidth().padding(ZenSpacing.xl)) {
            item { Text("Choose a login for ${prompt.host}", style = MaterialTheme.typography.titleLarge) }
            items(prompt.options.size) { index ->
                val login = prompt.options[index].value
                Column(Modifier.fillMaxWidth().clickable { prompt.select(index) }.padding(vertical = ZenSpacing.m)) {
                    Text(login.username.ifEmpty { "No username" })
                    Text(login.origin, style = MaterialTheme.typography.bodySmall)
                }
            }
            item { TextButton(onClick = prompt::dismiss) { Text("Cancel") } }
        }
    }
}

@Composable
private fun SimplePromptDialog(prompt: PagePrompt, title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, showCancel: Boolean = true, cancelLabel: String = "Cancel") {
    AlertDialog(
        onDismissRequest = prompt::dismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { if (showCancel) TextButton(onClick = prompt::dismiss) { Text(cancelLabel) } },
    )
}

@Composable
private fun TextPromptDialog(prompt: PagePrompt.Text) {
    var value by rememberSaveable { mutableStateOf(prompt.defaultValue) }
    AlertDialog(
        onDismissRequest = prompt::dismiss,
        title = { Text("${prompt.host} says", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
                Text(prompt.message)
                ZenTextField(value, { value = it }, Modifier.fillMaxWidth(), label = "Response", singleLine = false)
            }
        },
        confirmButton = { TextButton(onClick = { prompt.confirm(value) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = prompt::dismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AuthPromptDialog(prompt: PagePrompt.Auth) {
    // Credentials stay in memory across recomposition, never in saved instance state.
    var username by remember { mutableStateOf(prompt.username) }
    var password by remember { mutableStateOf(prompt.password) }
    var showPassword by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = prompt::dismiss,
        title = { Text("Sign in to ${prompt.host}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
                if (prompt.message.isNotEmpty()) Text(prompt.message)
                if (!prompt.passwordOnly) ZenTextField(username, { username = it }, Modifier.fillMaxWidth(), label = "Username")
                ZenTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), label = "Password",
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (showPassword) "Hide password" else "Show password")
                        }
                    },
                )
            }
        },
        confirmButton = { TextButton(onClick = { prompt.confirm(username, password) }) { Text("Sign in") } },
        dismissButton = { TextButton(onClick = prompt::dismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ChoicePromptSheet(prompt: PagePrompt.Choice) {
    var selectedIds by remember { mutableStateOf(prompt.choices.filter { it.selected }.mapTo(mutableSetOf()) { it.id }.toSet()) }
    ZenBottomSheet(onDismissRequest = prompt::dismiss) {
        Text(prompt.title.ifEmpty { "Choose an option" }, Modifier.padding(horizontal = ZenSpacing.xl, vertical = ZenSpacing.s), style = MaterialTheme.typography.titleLarge)
        if (prompt.message.isNotEmpty()) Text(prompt.message, Modifier.padding(horizontal = ZenSpacing.xl, vertical = ZenSpacing.s))
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(prompt.choices) { row ->
                val inset = ZenSpacing.xl + ZenSpacing.l * row.depth
                when (row.kind) {
                    ChoiceKind.SEPARATOR -> Spacer(Modifier.height(ZenSpacing.l))
                    ChoiceKind.GROUP -> Text(row.label, Modifier.padding(start = inset, top = ZenSpacing.m, bottom = ZenSpacing.s), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
                    ChoiceKind.OPTION -> {
                        val checked = row.id in selectedIds
                        val toggle: () -> Unit = {
                            if (prompt.multiple) selectedIds = if (checked) selectedIds - row.id else selectedIds + row.id
                            else prompt.confirm(setOf(row.id))
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
                                .toggleable(checked, enabled = !row.disabled, role = if (prompt.multiple) Role.Checkbox else Role.RadioButton, onValueChange = { toggle() })
                                .padding(start = inset, end = ZenSpacing.xl),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (prompt.multiple) Checkbox(checked, onCheckedChange = null, enabled = !row.disabled)
                            else RadioButton(checked, onClick = null, enabled = !row.disabled)
                            Text(row.label, Modifier.padding(start = ZenSpacing.m), color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (row.disabled) 0.38f else 1f))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = prompt::dismiss) { Text("Cancel") }
            if (prompt.multiple) TextButton(onClick = { prompt.confirm(selectedIds) }) { Text("Done") }
        }
    }
}

@Composable
private fun DateTimePromptDialog(prompt: PagePrompt.DateTime) {
    val initial = remember {
        val value = parseHtmlDateTime(prompt.type, prompt.defaultValue) ?: LocalDateTime.now()
        parseHtmlDateTime(prompt.type, clampHtmlDateTime(prompt.type, formatHtmlDateTime(prompt.type, value), prompt.minValue, prompt.maxValue)) ?: value
    }
    var pickedDate by rememberSaveable { mutableStateOf(initial.toLocalDate().toEpochDay()) }
    var pickingTime by rememberSaveable { mutableStateOf(prompt.type == HtmlDateTimeType.TIME) }
    val minimum = remember { parseHtmlDateTime(prompt.type, prompt.minValue) }
    val maximum = remember { parseHtmlDateTime(prompt.type, prompt.maxValue) }
    val clearAndCancel: @Composable () -> Unit = {
        Row {
            TextButton(onClick = { prompt.confirm("") }) { Text("Clear") }
            TextButton(onClick = prompt::dismiss) { Text("Cancel") }
        }
    }
    if (pickingTime) {
        val time = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current))
        AlertDialog(
            onDismissRequest = prompt::dismiss,
            title = { Text("Choose time") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(time) } },
            confirmButton = {
                TextButton(onClick = {
                    prompt.confirm(formatHtmlDateTime(prompt.type, LocalDate.ofEpochDay(pickedDate).atTime(LocalTime.of(time.hour, time.minute))))
                }) { Text("OK") }
            },
            dismissButton = clearAndCancel,
        )
    } else {
        val selectable = remember {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val date = Instant.ofEpochMilli(utcTimeMillis).atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay()
                    val candidate = parseHtmlDateTime(prompt.type, formatHtmlDateTime(prompt.type, date)) ?: return false
                    return (minimum == null || candidate.toLocalDate() >= minimum.toLocalDate()) &&
                        (maximum == null || minimum != null && maximum < minimum || candidate.toLocalDate() <= maximum.toLocalDate())
                }
            }
        }
        val dates = rememberDatePickerState(
            initialSelectedDateMillis = initial.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            yearRange = minOf(1900, initial.year, minimum?.year ?: 1900).coerceAtLeast(1)..maxOf(2100, initial.year, maximum?.year ?: 2100).coerceAtMost(9999),
            selectableDates = selectable,
        )
        DatePickerDialog(
            onDismissRequest = prompt::dismiss,
            confirmButton = {
                TextButton(enabled = dates.selectedDateMillis != null, onClick = {
                    val date = Instant.ofEpochMilli(dates.selectedDateMillis ?: return@TextButton).atOffset(ZoneOffset.UTC).toLocalDate()
                    pickedDate = date.toEpochDay()
                    if (prompt.type == HtmlDateTimeType.DATETIME_LOCAL) pickingTime = true
                    else prompt.confirm(formatHtmlDateTime(prompt.type, date.atStartOfDay()))
                }) { Text(if (prompt.type == HtmlDateTimeType.DATETIME_LOCAL) "Next" else "OK") }
            },
            dismissButton = clearAndCancel,
        ) {
            DatePicker(dates, title = {
                Text(when (prompt.type) { HtmlDateTimeType.MONTH -> "Choose month"; HtmlDateTimeType.WEEK -> "Choose week"; else -> "Choose date" }, Modifier.padding(ZenSpacing.xl))
            })
        }
    }
}

private val defaultSwatches = listOf("#000000", "#ffffff", "#808080", "#c0c0c0", "#ff0000", "#800000", "#ff8000", "#ffff00", "#808000", "#00ff00", "#008000", "#00ffff", "#008080", "#0000ff", "#800080", "#ff00ff")

@Composable
private fun ColourPromptDialog(prompt: PagePrompt.Colour) {
    var hex by rememberSaveable { mutableStateOf(prompt.defaultValue.ifEmpty { "#000000" }) }
    val parsed = parseHtmlColour(hex)
    val swatches = remember { (listOf(prompt.defaultValue) + prompt.swatches + defaultSwatches).mapNotNull(::parseHtmlColour).distinct() }
    AlertDialog(
        onDismissRequest = prompt::dismiss,
        title = { Text("Choose colour") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
                swatches.chunked(4).forEach { colours ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        colours.forEach { rgb ->
                            Box(Modifier.size(ZenSize.touchTarget)
                                .semantics { contentDescription = formatHtmlColour(rgb); selected = parsed == rgb }
                                .clickable { hex = formatHtmlColour(rgb) }
                                .padding(ZenSpacing.xs)
                                .background(Color(rgb or (0xff shl 24)), RoundedCornerShape(ZenRadius.s))
                                // Web-page colours may match the card, so a swatch keeps a thin edge; selection uses the ring.
                                .then(if (parsed == rgb) Modifier.selectionRing(MaterialTheme.colorScheme.primary, RoundedCornerShape(ZenRadius.s), ZenSpacing.xs)
                                    else Modifier.border(ZenSpacing.xxs / 2, MaterialTheme.colorScheme.outline, RoundedCornerShape(ZenRadius.s))))
                        }
                    }
                }
                ZenTextField(hex, { hex = it }, Modifier.fillMaxWidth(), label = "Hex colour", supportingText = { Text("#rrggbb") }, isError = parsed == null)
            }
        },
        confirmButton = { TextButton(enabled = parsed != null, onClick = { prompt.confirm(hex) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = prompt::dismiss) { Text("Cancel") } },
    )
}
