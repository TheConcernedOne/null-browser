package app.zen.browser.ui.main

enum class BackAction { DISMISS_GLANCE, DISMISS_TAB_MENU, COLLAPSE_SIDEBAR, PAGE_BACK, EXIT }

fun resolveBackAction(
    glanceOpen: Boolean,
    tabMenuOpen: Boolean,
    sidebarExpanded: Boolean,
    canGoBack: Boolean
): BackAction = when {
    glanceOpen -> BackAction.DISMISS_GLANCE
    tabMenuOpen -> BackAction.DISMISS_TAB_MENU
    sidebarExpanded -> BackAction.COLLAPSE_SIDEBAR
    canGoBack -> BackAction.PAGE_BACK
    else -> BackAction.EXIT
}
