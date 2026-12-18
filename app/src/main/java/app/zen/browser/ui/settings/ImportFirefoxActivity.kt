/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.importer.FirefoxImportType
import app.zen.browser.ui.main.zenGround
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ImportFirefoxActivity : ComponentActivity() {
    private val viewModel: ImportFirefoxViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Set before composing, keep it throughout file selection, background work and result display.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent { ZenTheme { ImportFirefoxScreen(viewModel, ::finish) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportFirefoxScreen(viewModel: ImportFirefoxViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        modifier = Modifier.zenGround(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(title = { Text("Import from Firefox") }, navigationIcon = {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            })
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(ZenSpacing.m),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.m),
        ) {
            FirefoxImportType.entries.forEach { type -> key(type) {
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) viewModel.importFile(type, uri)
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(ZenSpacing.m), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                        Text(when (type) {
                            FirefoxImportType.PASSWORDS -> "Passwords (CSV)"
                            FirefoxImportType.BOOKMARKS -> "Bookmarks (HTML or JSON)"
                            FirefoxImportType.PLACES -> "History and bookmarks (places.sqlite)"
                        }, style = MaterialTheme.typography.titleMedium)
                        Text(when (type) {
                            FirefoxImportType.PASSWORDS -> "Firefox: Settings > Passwords > ⋮ > Export, or desktop about:logins > ⋯ > Export."
                            FirefoxImportType.BOOKMARKS -> "Firefox desktop: Bookmarks > Manage bookmarks > Import and Backup > Export Bookmarks to HTML or Backup."
                            FirefoxImportType.PLACES -> "Close Firefox, then copy places.sqlite from its desktop profile folder to this device."
                        }, style = MaterialTheme.typography.bodyMedium)
                        if (type == FirefoxImportType.BOOKMARKS) Text("Folders are flattened. Use plain .json; .jsonlz4 isn't supported.", style = MaterialTheme.typography.bodySmall)
                        if (type == FirefoxImportType.PLACES) Text("Imports up to 10,000 recent history entries. A copy without its WAL may omit recent changes. Re-importing adds visit counts again.", style = MaterialTheme.typography.bodySmall)
                        Button(enabled = state.importing == null, onClick = {
                            try {
                                picker.launch(when (type) {
                                    FirefoxImportType.PASSWORDS -> arrayOf("text/*", "text/csv", "application/csv")
                                    FirefoxImportType.BOOKMARKS -> arrayOf("text/*", "text/html", "application/json")
                                    FirefoxImportType.PLACES -> arrayOf("*/*")
                                })
                            } catch (_: Exception) { viewModel.pickerUnavailable(type) }
                        }) { Text("Choose file") }
                        if (state.importing == type) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text("Importing…", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                        state.results[type]?.let { result ->
                            Text(result.message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (result.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            if (type == FirefoxImportType.PASSWORDS) Text("Delete the CSV file now: it holds your passwords in plain text.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } }
        }
    }
}
