package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class BackNavigationTest(
    private val glanceOpen: Boolean,
    private val tabMenuOpen: Boolean,
    private val sidebarExpanded: Boolean,
    private val canGoBack: Boolean,
    private val expected: BackAction
) {
    @Test
    fun resolvesHighestPriorityAction() {
        assertEquals(expected, resolveBackAction(glanceOpen, tabMenuOpen, sidebarExpanded, canGoBack))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "glance={0}, menu={1}, sidebar={2}, history={3} -> {4}")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf(false, false, false, false, BackAction.EXIT),
            arrayOf(false, false, false, true,  BackAction.PAGE_BACK),
            arrayOf(false, false, true,  false, BackAction.COLLAPSE_SIDEBAR),
            arrayOf(false, false, true,  true,  BackAction.COLLAPSE_SIDEBAR),
            arrayOf(false, true,  false, false, BackAction.DISMISS_TAB_MENU),
            arrayOf(false, true,  false, true,  BackAction.DISMISS_TAB_MENU),
            arrayOf(false, true,  true,  false, BackAction.DISMISS_TAB_MENU),
            arrayOf(false, true,  true,  true,  BackAction.DISMISS_TAB_MENU),
            arrayOf(true,  false, false, false, BackAction.DISMISS_GLANCE),
            arrayOf(true,  false, false, true,  BackAction.DISMISS_GLANCE),
            arrayOf(true,  false, true,  false, BackAction.DISMISS_GLANCE),
            arrayOf(true,  false, true,  true,  BackAction.DISMISS_GLANCE),
            arrayOf(true,  true,  false, false, BackAction.DISMISS_GLANCE),
            arrayOf(true,  true,  false, true,  BackAction.DISMISS_GLANCE),
            arrayOf(true,  true,  true,  false, BackAction.DISMISS_GLANCE),
            arrayOf(true,  true,  true,  true,  BackAction.DISMISS_GLANCE)
        )
    }
}
