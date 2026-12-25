/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import app.zen.browser.ZenBrowserApp
import app.zen.browser.db.HistoryDao
import app.zen.browser.db.RecentlyClosedDao
import app.zen.browser.service.Downloads
import app.zen.browser.ui.main.RecentlyClosedStore
import dagger.hilt.android.qualifiers.ApplicationContext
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
    recentlyClosedDao: RecentlyClosedDao,
    @ApplicationContext context: Context,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val app = context as ZenBrowserApp
    private val thumbnails = app.thumbnails
    /** Closed tabs are history too: they leave with the addresses and the time range deleted here. */
    private val recentlyClosed = RecentlyClosedStore(recentlyClosedDao)
    private suspend fun deletePictures(ids: Set<String>) = ids.forEach { thumbnails.delete(it) }
    val query = savedStateHandle.getStateFlow("query", "")
    val entries = query.flatMapLatest { text ->
        if (text.isBlank()) historyDao.observeAll() else historyDao.search(text.trim())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // The global delete action stays available even when a search has no matches.
    val hasHistory = historyDao.observeCount().map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    private val _deleting = MutableStateFlow(false)
    val deleting = _deleting.asStateFlow()

    fun search(text: String) {
        savedStateHandle["query"] = text
    }

    fun delete(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.delete(url)
            deletePictures(recentlyClosed.forgetUrl(url))
            Downloads.forget(app) { it.url == url }
        }
    }

    internal fun deleteRange(range: HistoryDeleteRange, onDone: (Boolean) -> Unit) {
        if (_deleting.value) return
        _deleting.value = true
        val since = historyDeleteStart(range, System.currentTimeMillis(), ZoneId.systemDefault())
        viewModelScope.launch {
            val success = try {
                withContext(Dispatchers.IO) {
                    if (since == null) historyDao.deleteAll() else historyDao.deleteSince(since)
                    deletePictures(recentlyClosed.deleteSince(since))
                    Downloads.forget(app) { since == null || it.createdAt >= since }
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
