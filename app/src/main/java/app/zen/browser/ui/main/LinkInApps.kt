/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.prefs.OpenLinksInApps
import java.net.URI

internal sealed interface AppLinkDecision {
    data object Ignore : AppLinkDecision
    data object Ask : AppLinkDecision
    data object OpenApp : AppLinkDecision
    data class LoadWeb(val url: String) : AppLinkDecision
    data object NoWebPage : AppLinkDecision
}

private fun webUrl(value: String?, httpsOnly: Boolean = false): String? = value?.takeIf {
    runCatching {
        val uri = URI(it)
        (uri.scheme.equals("https", true) || (!httpsOnly && uri.scheme.equals("http", true))) && !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}

/** The gesture and foreground gates apply to all three preferences, including web fallbacks. */
internal fun decideAppLink(
    setting: OpenLinksInApps,
    hasUserGesture: Boolean,
    isCurrentTab: Boolean,
    fallbackUrl: String?,
    appDataUrl: String?,
): AppLinkDecision {
    if (!hasUserGesture || !isCurrentTab) return AppLinkDecision.Ignore
    return when (setting) {
        OpenLinksInApps.ASK -> AppLinkDecision.Ask
        OpenLinksInApps.ALWAYS -> AppLinkDecision.OpenApp
        OpenLinksInApps.NEVER -> (webUrl(fallbackUrl) ?: webUrl(appDataUrl, httpsOnly = true))
            ?.let { AppLinkDecision.LoadWeb(it) } ?: AppLinkDecision.NoWebPage
    }
}
