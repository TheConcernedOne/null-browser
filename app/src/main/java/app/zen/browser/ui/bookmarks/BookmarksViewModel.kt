/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.bookmarks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Bookmark
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {
    private val dao = ZenDatabase.getInstance(application).bookmarkDao()
    val query = savedStateHandle.getStateFlow("query", "")
    val entries = query.flatMapLatest { text ->
        if (text.isBlank()) dao.observeAll() else dao.search(text.trim())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun search(text: String) { savedStateHandle["query"] = text }
    suspend fun delete(bookmark: Bookmark) = dao.delete(bookmark.url)
    suspend fun restore(bookmark: Bookmark) = dao.add(bookmark)
}
