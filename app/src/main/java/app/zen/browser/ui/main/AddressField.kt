/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange

/**
 * The address bar's text, site-search chip and inline completion. Inline completion happens inside the very edit that
 * the key makes ([transformation]), from [hosts] already in memory, so a key typed at the same instant can never be
 * overwritten by a later write (the old value-based field wrote the completion a frame after the key).
 * Main thread only.
 */
internal class AddressFieldState(initial: String) {
    val state = TextFieldState(initial)

    /** Candidate hosts, best first; refreshed in the background from the suggestions, never awaited. */
    var hosts: List<String> = emptyList()

    /** While true, a change that only moves the selection keeps everything selected (the tap that focuses the field moves the caret). */
    var selectAllPending = false

    /** Set while the field searches one site; the text is then only the query. */
    var site by mutableStateOf<SearchSite?>(null)
        private set

    /** Length of what the user typed while the rest is a selected completion; -1 when nothing is completed. */
    private var typedLength = -1

    /** The last edit was one key typed at the end. Only then may a late suggestion complete: never after a deletion or a paste. */
    private var keyTyped = false

    val text: String get() = state.text.toString()

    /** What the user typed, without a selected completion: what is searched, checked as a passcode and used to find suggestions. */
    fun typed(): String {
        val all = text
        return if (typedLength in 0 until all.length && state.selection == TextRange(typedLength, all.length)) all.substring(0, typedLength) else all
    }

    val transformation = InputTransformation {
        // A keyboard echoing the selection it already has must not make the selected completion count as typed.
        if (changes.changeCount == 0 && selection == originalSelection) return@InputTransformation
        typedLength = -1
        if (selectAllPending) {
            if (changes.changeCount == 0) { selectAll(); return@InputTransformation }
            selectAllPending = false
        }
        if (changes.changeCount > 0) keyTyped = false
        if (changes.changeCount == 0 || !selection.collapsed) return@InputTransformation
        val next = asCharSequence().toString()
        val before = originalSelection
        // An IME composition would be cancelled by the extra text, so only a settled field is completed. state.composition is the
        // previous edit's: a keyboard that composes from the first letter is still completed once, then settles.
        if (site != null || state.composition != null) return@InputTransformation
        keyTyped = typedKeyAtEnd(originalText.toString(), before.start, before.end, next, selection.end)
        if (keyTyped) inlineHostCompletion(next, hosts)?.let { done ->
            typedLength = next.length
            replace(next.length, next.length, done.drop(next.length))
            selection = TextRange(next.length, done.length)
        }
    }

    /** The suggestions for [query] arrived: complete only if the field still holds exactly that, untouched since. */
    fun completeLate(query: String) {
        if (!keyTyped) return
        state.edit {
            if (site != null || asCharSequence().toString() != query || !selection.collapsed || selection.end != length || state.composition != null) return@edit
            inlineHostCompletion(query, hosts)?.let { done ->
                typedLength = query.length
                replace(query.length, query.length, done.drop(query.length))
                selection = TextRange(query.length, done.length)
            }
        }
    }

    fun set(value: String) { typedLength = -1; keyTyped = false; state.setTextAndPlaceCursorAtEnd(value) }

    fun clear() { typedLength = -1; keyTyped = false; state.clearText() }

    fun focusGained() { selectAllPending = true; state.edit { selectAll() } }

    /** Only from choosing the offered row; a typed space never does this. */
    fun enterSite(found: SearchSite) { site = found; clear() }

    /** Leaves site search; [restoreName] puts the site's name back as text, caret at the end (what tap and Backspace do). */
    fun exitSite(restoreName: Boolean = false) {
        val left = site ?: return
        site = null
        if (restoreName) set(left.name.lowercase())
    }

    /** Backspace on an empty field leaves site search. */
    fun onKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || event.key != Key.Backspace || site == null || text.isNotEmpty()) return false
        exitSite(restoreName = true)
        return true
    }
}
