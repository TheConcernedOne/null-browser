/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.db.HistoryDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyDao: HistoryDao,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val query = savedStateHandle.getStateFlow("query", "")
    val entries = query.flatMapLatest { text ->
        if (text.isBlank()) historyDao.observeAll() else historyDao.search(text.trim())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // The global delete action stays available even when a search has no matches.
    val hasHistory = historyDao.observeAll().map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    private val _deleting = MutableStateFlow(false)
    val deleting = _deleting.asStateFlow()

    fun search(text: String) {
        savedStateHandle["query"] = text
    }

    fun delete(url: String) {
        viewModelScope.launch(Dispatchers.IO) { historyDao.delete(url) }
    }

    internal fun deleteRange(range: HistoryDeleteRange, onDone: (Boolean) -> Unit) {
        if (_deleting.value) return
        _deleting.value = true
        val since = historyDeleteStart(range, System.currentTimeMillis(), ZoneId.systemDefault())
        viewModelScope.launch {
            val success = try {
                withContext(Dispatchers.IO) {
                    if (since == null) historyDao.deleteAll() else historyDao.deleteSince(since)
                }
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } finally {
                _deleting.value = false
            }
            onDone(success)
        }
    }
}
