/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.net.URI

fun isHttpPage(url: String): Boolean = runCatching {
    val uri = URI(url)
    (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) && !uri.rawAuthority.isNullOrBlank()
}.getOrDefault(false)
