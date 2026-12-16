package app.zen.browser.ui.main

/** A selection is always a search, even when it looks like an address. */
internal fun selectionSearchUrl(text: String, enginePref: String, customTemplate: String?): String? =
    text.trim().takeIf { it.isNotEmpty() }?.let { searchUrl(it, SearchEngine.fromPref(enginePref), customTemplate) }
