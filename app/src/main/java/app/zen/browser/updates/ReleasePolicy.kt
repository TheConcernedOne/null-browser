/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.updates

import java.net.URI
import java.math.BigInteger

internal const val RELEASE_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
internal const val RELEASES_PAGE = "https://github.com/TheConcernedOne/pocket-zen/releases"
internal const val LATEST_RELEASE_API = "https://api.github.com/repos/TheConcernedOne/pocket-zen/releases/latest"

internal fun releaseCheckDue(enabled: Boolean, lastAttempt: Long, now: Long): Boolean =
    enabled && (lastAttempt <= 0L || (now >= lastAttempt && now - lastAttempt >= RELEASE_CHECK_INTERVAL_MS))

/** Missing trailing components are zero: v0.5 and 0.5.0 describe the same release. */
internal fun isNewerRelease(candidate: String, current: String): Boolean {
    fun parts(tag: String): List<BigInteger>? {
        val number = tag.removePrefix("v").removePrefix("V")
        if (!number.matches(Regex("[0-9]+(\\.[0-9]+)*"))) return null
        return number.split('.').map { it.toBigInteger() }
    }
    val next = parts(candidate) ?: return false
    val installed = parts(current) ?: return false
    for (index in 0 until maxOf(next.size, installed.size)) {
        val comparison = (next.getOrNull(index) ?: BigInteger.ZERO)
            .compareTo(installed.getOrNull(index) ?: BigInteger.ZERO)
        if (comparison != 0) return comparison > 0
    }
    return false
}

/** The repo was renamed twice (zen-android-unofficial, then null-browser); GitHub may still hand out an old path. */
private val RELEASE_TAG_PATHS = listOf(
    "/TheConcernedOne/pocket-zen/releases/tag/",
    "/TheConcernedOne/null-browser/releases/tag/",
    "/TheConcernedOne/zen-android-unofficial/releases/tag/",
)

internal fun isReleasePage(url: String): Boolean = runCatching {
    val uri = URI(url)
    uri.scheme == "https" && uri.host == "github.com" && uri.rawUserInfo == null &&
        uri.port == -1 && RELEASE_TAG_PATHS.any { uri.path.startsWith(it) }
}.getOrDefault(false)

data class AvailableRelease(val tag: String, val url: String)
