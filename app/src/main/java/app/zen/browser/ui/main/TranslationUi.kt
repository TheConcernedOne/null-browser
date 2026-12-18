/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.gecko.PageTranslations
import app.zen.browser.gecko.TranslationLanguage
import app.zen.browser.gecko.TranslationLanguages
import app.zen.browser.gecko.Translations
import app.zen.browser.gecko.defaultTranslationLanguage
import app.zen.browser.gecko.sameTranslationLanguage
import app.zen.browser.ui.theme.ZenSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import android.text.format.Formatter

@Composable
fun TranslationOffer(onTranslate: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, tonalElevation = 6.dp, shadowElevation = 3.dp) {
        Column(Modifier.padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.xs)) {
            Text("Translate this page?", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text("Not now") }
                TextButton(onClick = onTranslate) { Text("Translate") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslationSheet(page: PageTranslations, translations: Translations, onDismiss: () -> Unit) {
    val state by page.state.collectAsStateWithLifecycle()
    var languages by remember(page, state.page) { mutableStateOf<TranslationLanguages?>(null) }
    var languageError by remember(page, state.page) { mutableStateOf(false) }
    var attempt by remember(page, state.page) { mutableStateOf(0) }
    var source by remember(page, state.page) { mutableStateOf<String?>(null) }
    var target by remember(page, state.page) { mutableStateOf<String?>(null) }
    var size by remember(page, state.page) { mutableStateOf<Long?>(null) }
    var sizeError by remember(page, state.page) { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(page, state.page, attempt) {
        languageError = false
        try {
            val supportedLanguages = withTimeout(30_000) { translations.languages() }
            languages = supportedLanguages
            target = defaultTranslationLanguage(supportedLanguages.to.map { it.code })
        } catch (cancelled: CancellationException) {
            if (cancelled is kotlinx.coroutines.TimeoutCancellationException) languageError = true else throw cancelled
        } catch (_: Exception) {
            languageError = true
        }
    }
    val from = source ?: languages?.from?.let { available ->
        state.detectedLanguage?.let { detected -> defaultTranslationLanguage(available.map { it.code }, detected)
            ?.takeIf { sameTranslationLanguage(it, detected) } }
    }
    val to = target
    val validPair = from != null && to != null && !sameTranslationLanguage(from, to)
    LaunchedEffect(page, state.page, from, to) {
        size = null
        sizeError = false
        if (from != null && to != null && !sameTranslationLanguage(from, to)) try {
            size = withTimeout(30_000) { page.downloadSize(from, to) }
        } catch (cancelled: CancellationException) {
            if (cancelled is kotlinx.coroutines.TimeoutCancellationException) sizeError = true else throw cancelled
        } catch (_: Exception) {
            sizeError = true
        }
    }
    val busy = state.phase != null
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(ZenSpacing.l),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
            Text("Translate page", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text("Translation happens on this device.", style = MaterialTheme.typography.bodyMedium)
            val choices = languages
            when {
                languageError -> {
                    Text("Couldn't load translation languages. Check your connection and try again.", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { attempt++ }) { Text("Try again") }
                }
                choices == null -> CircularProgressIndicator(Modifier.size(24.dp))
                else -> {
                    val detectedName = choices.from.firstOrNull { it.code == from }?.name
                    LanguagePicker("From", source?.let { code -> choices.from.firstOrNull { it.code == code }?.name }
                        ?: "Detected language" + (detectedName?.let { " ($it)" } ?: ""), choices.from, !busy,
                        detected = true, onSelect = { source = it })
                    LanguagePicker("To", choices.to.firstOrNull { it.code == to }?.name ?: "Choose language",
                        choices.to, !busy, onSelect = { target = it })
                    if (from == null) Text("Choose the page's language if it hasn't been detected.")
                    if (from != null && to != null && !validPair) Text("Choose different source and target languages.")
                    val reportedSize = state.downloadBytes ?: size
                    if (reportedSize != null && reportedSize > 0) Text("Language download: about ${Formatter.formatFileSize(context, reportedSize)}")
                    if (sizeError) Text("Download size unavailable. A language download may be needed.")
                    Button(onClick = { if (from != null && to != null) page.translate(from, to) },
                        enabled = validPair && !busy && !state.translated, modifier = Modifier.fillMaxWidth()) {
                        Text("Translate")
                    }
                }
            }
            state.phase?.let { phase ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Text(phase.label)
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (state.translated) {
                Text("Page translated")
                OutlinedButton(onClick = page::restoreOriginal, enabled = !busy) { Text("Show original") }
            }
        }
    }
}

@Composable
private fun LanguagePicker(label: String, selected: String, languages: List<TranslationLanguage>, enabled: Boolean,
    detected: Boolean = false, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("$label: $selected")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            if (detected) DropdownMenuItem(text = { Text("Detected language") }, onClick = { expanded = false; onSelect(null) })
            languages.forEach { language ->
                DropdownMenuItem(text = { Text(language.name) }, onClick = { expanded = false; onSelect(language.code) })
            }
        }
    }
}
