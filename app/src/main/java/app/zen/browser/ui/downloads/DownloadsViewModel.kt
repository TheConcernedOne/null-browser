/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.downloads

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.zen.browser.service.DownloadAction
import app.zen.browser.service.DownloadItem
import app.zen.browser.service.DownloadList
import app.zen.browser.service.Downloads
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(application: Application) : AndroidViewModel(application) {
    private val _entries = MutableStateFlow<List<DownloadItem>>(emptyList())
    val entries = _entries.asStateFlow()
    /** Running and stopped downloads. */
    val active = Downloads.active
    private val _loading = MutableStateFlow(true)
    val loading = _loading.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private var query: Job? = null

    init { viewModelScope.launch { Downloads.results.collect { refresh() } } }

    fun act(action: DownloadAction, id: String) = Downloads.act(getApplication(), action, id)

    fun refresh() {
        query?.cancel()
        query = viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try { _entries.value = withContext(Dispatchers.IO) { DownloadList.query(getApplication()) } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { _error.value = "Couldn't load downloads" }
            finally { _loading.value = false }
        }
    }

    fun delete(item: DownloadItem) {
        viewModelScope.launch {
            try {
                val removed = withContext(Dispatchers.IO) { DownloadList.delete(getApplication(), item) }
                if (removed) refresh() else _error.value = "Couldn't delete ${item.name}"
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { _error.value = "Couldn't delete ${item.name}" }
        }
    }
}
