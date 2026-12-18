/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import java.io.PushbackReader
import java.io.Reader

object FirefoxLoginsCsv {
    fun parse(reader: Reader, now: Long = System.currentTimeMillis()): ParsedImport<FirefoxLogin> {
        val records = records(reader).iterator()
        if (!records.hasNext()) throw ImportFileException("This file is empty. Choose a Firefox passwords CSV export.")
        val header = records.next().mapIndexed { index, value -> if (index == 0) value.removePrefix("\uFEFF") else value }
        if (!header.containsAll(listOf("url", "username", "password")) || header.distinct().size != header.size) {
            throw ImportFileException("Choose a Firefox passwords CSV export with url, username and password columns.")
        }
        val rows = mutableListOf<FirefoxLogin>()
        var invalid = 0
        for (record in records) {
            if (record.size == 1 && record[0].isEmpty()) continue
            if (record.size != header.size) { invalid++; continue }
            fun field(name: String): String? = header.indexOf(name).takeIf { it >= 0 }?.let { record[it] }
            val realm = field("httpRealm")?.takeIf { it.isNotEmpty() }
            val action = field("formActionOrigin")?.let { if (it.isEmpty() && realm != null) null else it }
            val key = LoginImportKey.of(field("url").orEmpty(), field("username").orEmpty(), realm, action)
            fun time(name: String, fallback: Long): Long? = field(name)?.takeIf { it.isNotEmpty() }
                ?.let { it.toLongOrNull()?.takeIf { time -> time >= 0 } } ?: if (field(name).isNullOrEmpty()) fallback else null
            val created = time("timeCreated", now)
            val used = time("timeLastUsed", 0)
            val changed = time("timePasswordChanged", created ?: now)
            val password = field("password").orEmpty()
            if (key == null || password.isEmpty() || created == null || used == null || changed == null) { invalid++; continue }
            rows += FirefoxLogin(key.origin, key.username, password, key.httpRealm, key.formActionOrigin, created, used, changed)
        }
        return ParsedImport(rows, invalid)
    }

    /** RFC 4180, including escaped quotes and CR/LF inside quoted fields. Malformed quoting rejects the file. */
    private fun records(reader: Reader): Sequence<List<String>> = sequence {
        val input = PushbackReader(reader, 1)
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        var started = false
        while (true) {
            val next = input.read()
            if (next == -1) {
                if (quoted) throw ImportFileException("The CSV has an unfinished quoted field. Export it from Firefox again.")
                if (started || fields.isNotEmpty() || field.isNotEmpty()) yield(fields + field.toString())
                break
            }
            val char = next.toChar()
            if (!started && fields.isEmpty() && field.isEmpty() && char == '\uFEFF') continue
            started = true
            if (quoted) {
                if (char == '"') {
                    val following = input.read()
                    if (following == '"'.code) field.append('"') else {
                        quoted = false; closed = true
                        if (following != -1) input.unread(following)
                    }
                } else field.append(char)
            } else when (char) {
                '"' -> {
                    if (field.isNotEmpty() || closed) throw ImportFileException("The CSV quoting is invalid. Export it from Firefox again.")
                    quoted = true
                }
                ',' -> { fields += field.toString(); field.setLength(0); closed = false }
                '\r', '\n' -> {
                    if (char == '\r') {
                        val following = input.read()
                        if (following != -1 && following != '\n'.code) input.unread(following)
                    }
                    yield(fields + field.toString())
                    fields.clear(); field.setLength(0); closed = false; started = false
                }
                else -> {
                    if (closed) throw ImportFileException("The CSV quoting is invalid. Export it from Firefox again.")
                    field.append(char)
                }
            }
        }
    }
}
