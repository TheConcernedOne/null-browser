/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

/** A selection is always a search, even when it looks like an address. */
internal fun selectionSearchUrl(text: String, enginePref: String, customTemplate: String?): String? =
    text.trim().takeIf { it.isNotEmpty() }?.let { searchUrl(it, SearchEngine.fromPref(enginePref), customTemplate) }
