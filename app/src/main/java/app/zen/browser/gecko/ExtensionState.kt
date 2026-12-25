/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.net.URI

const val UBLOCK_EXTENSION_ID = "uBlock0@raymondhill.net"
const val UBLOCK_INSTALL_URL = "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"
internal const val EXTENSION_UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000

private fun addonUri(url: String): URI? = runCatching { URI(url) }.getOrNull()

internal fun isAmoInstallUrl(url: String): Boolean {
    val uri = addonUri(url) ?: return false
    return uri.scheme.equals("https", true) && uri.host.equals("addons.mozilla.org", true) &&
        uri.rawUserInfo == null && (uri.port == -1 || uri.port == 443) &&
        (uri.path.endsWith(".xpi", true) || uri.path.startsWith("/firefox/downloads/"))
}

/** Also intercept other hosts so an XPI never falls through to the download manager. */
internal fun isExtensionDownload(url: String, contentType: String? = null): Boolean =
    addonUri(url)?.path?.endsWith(".xpi", true) == true || isAmoInstallUrl(url) ||
        contentType?.substringBefore(';')?.trim().equals("application/x-xpinstall", true)

/** The tab whose page started the add-on install. When a lock hides that tab, the prompt and messages go with it. */
internal class InstallSource {
    private var tabId: String? = null
    var cancelled = false
        private set

    fun start(tabId: String?) {
        this.tabId = tabId
        cancelled = false
    }

    /** True once, when the tab is hidden. */
    fun hide(isHidden: (tabId: String) -> Boolean): Boolean {
        if (cancelled || tabId?.let(isHidden) != true) return false
        cancelled = true
        return true
    }
}

/** The effective browser action for the visible tab, after applying extension defaults. */
data class ExtensionBrowserAction(val title: String, val enabled: Boolean, val badgeText: String)

data class ExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    val allowedInPrivate: Boolean,
    val optionsPageUrl: String?,
    val isBusy: Boolean = false,
    val error: String? = null,
)

/** Keep UI fallbacks and operation state independent of Gecko's Java objects. */
internal fun extensionInfo(
    id: String,
    name: String?,
    version: String?,
    enabled: Boolean,
    allowedInPrivate: Boolean,
    optionsPageUrl: String?,
    isBusy: Boolean = false,
    error: String? = null,
): ExtensionInfo = ExtensionInfo(
    id = id,
    name = name?.takeIf { it.isNotBlank() } ?: id,
    version = version.orEmpty(),
    enabled = enabled,
    allowedInPrivate = allowedInPrivate,
    optionsPageUrl = optionsPageUrl?.takeIf { it.isNotBlank() },
    isBusy = isBusy,
    error = error,
)

/** A clock moved backwards waits until the saved time catches up, avoiding repeated attempts. */
internal fun extensionUpdateDue(lastAttempt: Long, now: Long): Boolean =
    lastAttempt <= 0L || (now >= lastAttempt && now - lastAttempt >= EXTENSION_UPDATE_INTERVAL_MS)

internal fun extensionPermissionDescriptions(
    permissions: List<String>,
    origins: List<String>,
    dataCollection: List<String>,
): List<String> = buildList {
    permissions.forEach { permission ->
        add(when (permission) {
            "<all_urls>" -> "Read and change data on all websites"
            "tabs" -> "Read your open tabs"
            "activeTab" -> "Read and change data on the current tab when you use the extension"
            "webRequest" -> "Read network requests"
            "webRequestBlocking" -> "Block network requests"
            "webRequestFilterResponse" -> "Read and change network responses"
            "webNavigation" -> "Read navigation activity in your tabs"
            "storage" -> "Save extension settings on this device"
            "unlimitedStorage" -> "Store extension data without a size limit"
            "privacy" -> "Read and change browser privacy settings"
            "dns" -> "Look up website network addresses"
            "menus", "contextMenus" -> "Add items to page menus"
            "alarms" -> "Schedule extension tasks"
            "notifications" -> "Show notifications"
            "downloads" -> "Download files and read download activity"
            "cookies" -> "Read and change website cookies"
            "scripting" -> "Run extension scripts on websites"
            else -> "Use the browser permission: $permission"
        })
    }
    origins.forEach { origin ->
        val host = origin.substringAfter("://", "").substringBefore('/')
        add(when {
            origin == "<all_urls>" || host == "*" -> "Read and change data on all websites"
            host.startsWith("*.") -> "Read and change data on ${host.removePrefix("*.")} and its subdomains"
            host.isNotBlank() -> "Read and change data on $host"
            else -> "Read and change data on: $origin"
        })
    }
    dataCollection.forEach { permission ->
        add(when (permission) {
            "technicalAndInteraction" -> "Collect technical information and how you use the extension"
            "browsingActivity" -> "Collect your browsing activity"
            "websiteActivity" -> "Collect your activity on websites"
            "locationInfo" -> "Collect your location"
            "personalCommunications" -> "Collect personal communications"
            else -> "Collect data in the category: $permission"
        })
    }
}.distinct()
