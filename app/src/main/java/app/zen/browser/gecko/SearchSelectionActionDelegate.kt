/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.app.Activity
import android.view.MenuItem
import org.mozilla.geckoview.BasicSelectionActionDelegate
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate

/** Extends Gecko's items, including Android's process-text actions, without replacing them. */
internal class SearchSelectionActionDelegate(activity: Activity, private val onSearch: (String) -> Unit) :
    BasicSelectionActionDelegate(activity) {

    // Gecko orders menu items by their index here, so Search sits right after Copy, in the bar itself.
    override fun getAllActions(): Array<String> = super.getAllActions().toMutableList().apply {
        add(indexOf(ACTION_COPY).let { if (it < 0) size else it + 1 }, SEARCH)
    }.toTypedArray()

    override fun isActionAvailable(action: String): Boolean {
        if (action != SEARCH) return super.isActionAvailable(action)
        val selected = mSelection ?: return false
        // Ordinary editable text is useful to search too; never send password selections to an engine.
        return selected.flags and (SelectionActionDelegate.FLAG_IS_PASSWORD or SelectionActionDelegate.FLAG_IS_COLLAPSED) == 0 &&
            selected.text.isNotBlank()
    }

    override fun prepareAction(action: String, item: MenuItem) {
        if (action == SEARCH) item.title = "Search" else super.prepareAction(action, item)
    }

    override fun performAction(action: String, item: MenuItem): Boolean {
        if (action != SEARCH) return super.performAction(action, item)
        if (!isActionAvailable(SEARCH)) return false
        val text = mSelection?.text ?: return false
        dismiss()
        onSearch(text)
        return true
    }

    fun dismiss() {
        clearSelection()
        mActionMode?.finish()
    }

    private companion object {
        const val SEARCH = "app.zen.browser.SEARCH_SELECTION"
    }
}
