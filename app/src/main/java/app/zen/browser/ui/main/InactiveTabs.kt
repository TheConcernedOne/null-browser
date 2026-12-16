package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.prefs.CloseInactiveTabs

/** Strictly older than the limit; the selected tab and every private tab are always kept. */
internal fun inactiveTabIds(tabs: List<Tab>, selectedId: String?, setting: CloseInactiveTabs, now: Long): Set<String> {
    val age = setting.ageMillis ?: return emptySet()
    val cutoff = now - age
    return tabs.filter { !it.isIncognito && it.id != selectedId && it.lastAccessed < cutoff }
        .mapTo(LinkedHashSet()) { it.id }
}
