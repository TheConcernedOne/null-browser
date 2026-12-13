package app.zen.browser.ui.main

/** What a system Back press does on the browser screen, from the innermost UI layer outwards. */
enum class BackAction { EXIT_FULLSCREEN, CLOSE_TABS_PANEL, CLEAR_ADDRESS_FOCUS, PAGE_BACK, EXIT }

fun resolveBackAction(
    fullscreen: Boolean,
    tabsPanelOpen: Boolean,
    addressFocused: Boolean,
    canGoBack: Boolean,
): BackAction = when {
    fullscreen -> BackAction.EXIT_FULLSCREEN
    tabsPanelOpen -> BackAction.CLOSE_TABS_PANEL
    addressFocused -> BackAction.CLEAR_ADDRESS_FOCUS
    canGoBack -> BackAction.PAGE_BACK
    else -> BackAction.EXIT
}
