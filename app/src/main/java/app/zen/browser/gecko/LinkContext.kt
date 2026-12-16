/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

data class LinkContext(val linkUri: String?, val srcUri: String?, val title: String?, val altText: String?)
data class FindResult(val current: Int = 0, val total: Int = 0, val found: Boolean = false)
