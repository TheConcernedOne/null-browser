/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

object FirefoxBookmarksJson {
    fun parse(text: String, now: Long = System.currentTimeMillis()): ParsedImport<ImportBookmark> {
        fun badFile(): Nothing = throw ImportFileException("Choose a plain Firefox bookmarks JSON backup. Compressed .jsonlz4 backups aren't supported.")
        // Bound recursion in the JSON library before parsing an untrusted document.
        var depth = 0
        var quoted = false
        var escaped = false
        for (char in text) {
            if (quoted) {
                if (escaped) escaped = false else when (char) {
                    '\\' -> escaped = true
                    '"' -> quoted = false
                    else -> Unit
                }
            } else when (char) {
                '"' -> quoted = true
                '{', '[' -> if (++depth > 256) throw ImportFileException("This JSON backup has too many nested folders. Export bookmarks as HTML instead.")
                '}', ']' -> depth--
                else -> Unit
            }
        }
        val root = try { Json.parseToJsonElement(text.removePrefix("\uFEFF")) as? JsonObject ?: badFile() }
        catch (_: IllegalArgumentException) { badFile() }
        fun JsonObject.string(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull
        if (root.string("type") != "text/x-moz-place-container" || root["children"] !is JsonArray) badFile()
        val rows = mutableListOf<ImportBookmark>()
        // depth 0 is the file's root, depth 1 are Firefox's own roots (not folders), a folder at depth 2 names its subtree.
        class Pending(val node: JsonObject, val depth: Int, val folder: String?)
        val pending = ArrayDeque<Pending>()
        pending.add(Pending(root, 0, null))
        var invalid = 0
        while (pending.isNotEmpty()) {
            val (node, depth, folder) = pending.removeLast().let { Triple(it.node, it.depth, it.folder) }
            when (node.string("type")) {
                "text/x-moz-place-container" -> {
                    val children = node["children"]
                    if (children != null && children !is JsonArray) { invalid++; continue }
                    val childFolder = if (depth == 2) importFolderName(node.string("title")) else folder
                    (children as? JsonArray)?.asReversed()?.forEach { child ->
                        if (child is JsonObject) pending.add(Pending(child, depth + 1, childFolder)) else invalid++
                    }
                }
                "text/x-moz-place" -> {
                    val url = node.string("uri").orEmpty()
                    val date = (node["dateAdded"] as? JsonPrimitive)?.longOrNull
                    if (!isImportableUrl(url) || (node.containsKey("dateAdded") && (date == null || date < 0))) { invalid++; continue }
                    rows += ImportBookmark(url, node.string("title")?.takeIf { it.isNotBlank() } ?: url, date?.div(1000) ?: now, folder)
                }
                "text/x-moz-place-separator" -> Unit
                else -> invalid++
            }
        }
        return ParsedImport(rows, invalid)
    }
}
