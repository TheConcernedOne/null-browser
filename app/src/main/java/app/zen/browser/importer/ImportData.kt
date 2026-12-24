/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import app.zen.browser.passwords.loginOrigin

class ImportFileException(message: String) : Exception(message)

data class ParsedImport<T>(val rows: List<T>, val invalid: Int = 0)
/** [folder] is the top-level Firefox folder's name; null means the top level (see [importFolderName]). */
data class ImportBookmark(val url: String, val title: String, val createdAt: Long, val folder: String? = null)

/** A Firefox folder title as a Zen folder name: trimmed, cut to 40 characters, blank becomes "Imported". */
fun importFolderName(title: String?): String =
    title.orEmpty().trim().take(app.zen.browser.model.BookmarkFolder.MAX_NAME)
        .let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }.trim().ifEmpty { "Imported" }
data class ImportHistory(val url: String, val title: String?, val lastVisitedAt: Long, val visitCount: Int)
data class PlacesImport(val bookmarks: ParsedImport<ImportBookmark>, val history: ParsedImport<ImportHistory>)
data class ImportResult(val imported: Int = 0, val duplicates: Int = 0, val invalid: Int = 0, val merged: Int = 0)

/** No generated toString/copy: these objects contain plaintext passwords only while importing. */
class FirefoxLogin(
    val origin: String, val username: String, val password: String,
    val httpRealm: String?, val formActionOrigin: String?,
    val timeCreated: Long, val timeLastUsed: Long, val timePasswordChanged: Long,
)

/** Validate web URLs without changing bookmark paths, queries or fragments. */
fun isImportableUrl(url: String): Boolean = loginOrigin(url) != null

data class LoginImportKey private constructor(
    val origin: String, val username: String, val httpRealm: String?, val formActionOrigin: String?,
) {
    companion object {
        fun of(origin: String, username: String, httpRealm: String?, formActionOrigin: String?): LoginImportKey? {
            val normalized = loginOrigin(origin) ?: return null
            val action = when (formActionOrigin) {
                null -> null
                "" -> ""
                else -> loginOrigin(formActionOrigin) ?: return null
            }
            return LoginImportKey(normalized, username, httpRealm?.takeIf { it.isNotEmpty() }, action)
        }
    }
}
