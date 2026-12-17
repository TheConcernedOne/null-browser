/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import java.net.URI
import java.util.Locale

/** Exact web origin, including non-default ports; never suffix-match one site's credentials to another. */
fun loginOrigin(value: String?): String? = try {
    val uri = URI(value.orEmpty())
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    val host = uri.host?.lowercase(Locale.ROOT)
    if (scheme !in setOf("http", "https") || host.isNullOrEmpty() || uri.rawUserInfo != null || uri.port !in -1..65535) null
    else {
        val port = uri.port.takeUnless { it == -1 || scheme == "https" && it == 443 || scheme == "http" && it == 80 }
        "$scheme://$host${port?.let { ":$it" }.orEmpty()}"
    }
} catch (_: Exception) { null }

fun loginOriginsMatch(first: String?, second: String?): Boolean =
    loginOrigin(first)?.let { it == loginOrigin(second) } == true

/** Gecko fetches by eTLD+1, then filters by exact form origin (see GeckoPrefs). */
internal fun loginMatchesFetch(origin: String, domain: String): Boolean {
    if (domain.contains("://")) return loginOriginsMatch(origin, domain)
    val host = runCatching { URI(origin).host }.getOrNull()?.removeSurrounding("[", "]") ?: return false
    val base = domain.removeSurrounding("[", "]")
    if (base.isBlank()) return false
    return host.equals(base, ignoreCase = true) || host.endsWith(".$base", ignoreCase = true)
}
