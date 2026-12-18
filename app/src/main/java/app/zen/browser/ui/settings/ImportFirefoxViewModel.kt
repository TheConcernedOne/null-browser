/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.importer.FirefoxImporter
import app.zen.browser.importer.FirefoxImportResult
import app.zen.browser.importer.FirefoxImportType
import app.zen.browser.importer.ImportFileException
import app.zen.browser.importer.ImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ImportCardResult(val message: String, val error: Boolean = false)
data class ImportFirefoxState(
    val importing: FirefoxImportType? = null,
    val results: Map<FirefoxImportType, ImportCardResult> = emptyMap(),
)

@HiltViewModel
class ImportFirefoxViewModel @Inject constructor(private val importer: FirefoxImporter) : ViewModel() {
    private val mutableState = MutableStateFlow(ImportFirefoxState())
    val state = mutableState.asStateFlow()

    fun importFile(type: FirefoxImportType, uri: Uri) {
        if (mutableState.value.importing != null) return
        mutableState.value = mutableState.value.copy(importing = type, results = mutableState.value.results - type)
        viewModelScope.launch {
            try {
                val result = importer.importFile(type, uri)
                finish(type, ImportCardResult(result.message()))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Never log errors or display provider/parser exception text: it may contain credentials.
                val message = (error as? ImportFileException)?.message
                    ?: "Couldn't import this file. Check that it is a readable Firefox export of the selected type. Nothing was imported."
                finish(type, ImportCardResult(message, error = true))
            } finally {
                mutableState.value = mutableState.value.copy(importing = null)
            }
        }
    }

    fun pickerUnavailable(type: FirefoxImportType) {
        finish(type, ImportCardResult("Couldn't open the file picker. Try again.", error = true))
    }

    private fun finish(type: FirefoxImportType, result: ImportCardResult) {
        mutableState.value = mutableState.value.copy(results = mutableState.value.results + (type to result))
    }
}

private fun FirefoxImportResult.message(): String = listOfNotNull(
    passwords?.message("passwords"), bookmarks?.message("bookmarks"), history?.message("history entries"),
).joinToString("\n")

private fun ImportResult.message(noun: String): String = buildList {
    add("Imported $imported $noun")
    if (merged > 0) add("$merged merged")
    if (duplicates > 0) add("$duplicates duplicates skipped")
    if (invalid > 0) add("$invalid invalid ${if (invalid == 1) "row" else "rows"} skipped")
}.joinToString(" · ")
