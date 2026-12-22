/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSpacing

@Composable
fun TranslationSettings(viewModel: SettingsViewModel) {
    val supported by viewModel.translations.supported.collectAsStateWithLifecycle()
    val models by viewModel.translationModels.collectAsStateWithLifecycle()
    val busy by viewModel.modelsBusy.collectAsStateWithLifecycle()
    val error by viewModel.modelsError.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(supported) { if (supported) viewModel.refreshTranslationModels() }
    if (!supported) return
    Group(
        "Downloaded languages",
        info = "Models are downloaded the first time you translate a language pair. Shared model files may affect reported sizes.",
    ) {
        Column(Modifier.fillMaxWidth().padding(ZenSpacing.l), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
            Text("Total reported size: ${Formatter.formatFileSize(context, models.sumOf { it.bytes })}")
            if (busy) CircularProgressIndicator(Modifier.size(24.dp))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!busy && error == null && models.isEmpty()) Text("No language models downloaded yet.")
            models.forEach { model ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(model.name, style = MaterialTheme.typography.bodyLarge)
                        Text(Formatter.formatFileSize(context, model.bytes), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { viewModel.deleteTranslationModel(model.code) }, enabled = !busy) {
                        Text("Delete ${model.name}")
                    }
                }
            }
            ZenButton(onClick = viewModel::refreshTranslationModels, enabled = !busy) { Text("Refresh") }
        }
    }
}
