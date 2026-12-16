/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Locale

/** The name and type a download is saved under. */
data class DownloadName(val fileName: String, val mimeType: String)

/** MIME type <-> extension lookups. Android's MimeTypeMap at runtime; [BuiltInMimes] in unit tests. */
interface MimeLookup {
    fun extensionFor(mimeType: String): String?
    fun mimeFor(extension: String): String?
}

const val FALLBACK_MIME = "application/octet-stream"
private const val FALLBACK_NAME = "download"
private const val MAX_NAME_LENGTH = 120
/** Server script names that say nothing about the file they return (`get.php` serving a PDF). */
private val SCRIPT_EXTENSIONS = setOf("php", "asp", "aspx", "jsp", "cgi", "pl", "do", "action", "py")

/**
 * Picks the file name and MIME type for a download, like Firefox: the `Content-Disposition` header first
 * (`filename*=` RFC 5987, then `filename=`), else the URL's last path segment, else "download". The type
 * comes from `Content-Type` (or a `data:` URL), else from the extension. An extension is added when the
 * name has none; a name taken from the URL gets the server's extension when it plainly disagrees
 * (`get.php` served as a PDF becomes `get.pdf`). Path separators and control characters are removed.
 * Pure, so it is unit-tested.
 */
fun resolveDownloadName(
    url: String,
    contentDisposition: String?,
    contentType: String?,
    mimes: MimeLookup = BuiltInMimes,
): DownloadName {
    val headerName = contentDisposition?.let(::fileNameFromContentDisposition)?.let(::sanitizeFileName)
    val urlName = if (headerName == null) fileNameFromUrl(url)?.let(::sanitizeFileName) else null
    var name = headerName ?: urlName ?: FALLBACK_NAME

    val declared = (contentType ?: dataUrlMime(url))?.let(::baseMime)?.takeIf { it.isNotEmpty() && it != FALLBACK_MIME }
    val ext = extensionOf(name)
    val declaredExt = declared?.let { mimes.extensionFor(it) }
    if (declared != null && declaredExt != null) {
        if (ext == null) {
            name = "$name.$declaredExt"
        } else if (urlName != null && !declared.startsWith("text/")) {
            // Only second-guess names taken from the URL; text types often carry .csv, .log and the like.
            val extMime = mimes.mimeFor(ext)
            if (extMime != declared) {
                name = if (ext in SCRIPT_EXTENSIONS || extMime != null) name.dropLast(ext.length) + declaredExt
                else "$name.$declaredExt"
            }
        }
    }
    val mime = declared ?: extensionOf(name)?.let { mimes.mimeFor(it) } ?: FALLBACK_MIME
    return DownloadName(limitLength(name), mime)
}

/** `filename*` (RFC 5987/6266) wins over `filename`; null when neither gives a usable name. */
fun fileNameFromContentDisposition(header: String): String? {
    val params = parseParams(header)
    params["filename*"]?.let(::decodeExtValue)?.takeIf { it.isNotBlank() }?.let { return it }
    return params["filename"]?.takeIf { it.isNotBlank() }
}

private fun fileNameFromUrl(url: String): String? {
    val lower = url.lowercase(Locale.ROOT)
    if (lower.startsWith("data:") || lower.startsWith("blob:")) return null
    val noQuery = url.substringBefore('#').substringBefore('?')
    val path = if (noQuery.contains("://")) noQuery.substringAfter("://").substringAfter('/', "") else noQuery
    val segment = path.trimEnd('/').substringAfterLast('/')
    if (segment.isEmpty()) return null
    return percentDecode(segment, Charsets.UTF_8) ?: segment
}

private fun dataUrlMime(url: String): String? {
    if (!url.startsWith("data:", ignoreCase = true)) return null
    val meta = url.substring(5).substringBefore(',')
    return meta.substringBefore(';').takeIf { it.contains('/') }
}

private fun baseMime(contentType: String) = contentType.substringBefore(';').trim().lowercase(Locale.ROOT)

private fun extensionOf(name: String): String? {
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.length - 1) return null
    return name.substring(dot + 1).takeIf { it.length <= 8 && it.all(Char::isLetterOrDigit) }?.lowercase(Locale.ROOT)
}

/** Keeps the last path element, drops characters file systems reject; null when nothing usable is left. */
fun sanitizeFileName(raw: String): String? {
    val last = raw.substringAfterLast('/').substringAfterLast('\\')
    val cleaned = buildString {
        for (c in last) {
            append(if (c.code < 0x20 || c.code == 0x7f || c in "<>:\"|?*") '_' else c)
        }
    }.trim().trim('.', ' ')
    return cleaned.takeIf { it.isNotEmpty() && it.any { ch -> ch != '_' } }
}

private fun limitLength(name: String): String {
    if (name.length <= MAX_NAME_LENGTH) return name
    val ext = extensionOf(name)?.let { ".$it" } ?: ""
    return name.take(MAX_NAME_LENGTH - ext.length).trimEnd() + ext
}

/** Splits `attachment; a=b; c="d;e"` into lowercase keys and unquoted values. */
private fun parseParams(header: String): Map<String, String> {
    val result = mutableMapOf<String, String>()
    var i = header.indexOf(';').takeIf { it >= 0 } ?: return result
    while (i < header.length) {
        i++ // past ';'
        val eq = header.indexOf('=', i)
        if (eq < 0) break
        val key = header.substring(i, eq).trim().lowercase(Locale.ROOT)
        var j = eq + 1
        while (j < header.length && header[j] == ' ') j++
        val value: String
        if (j < header.length && header[j] == '"') {
            val sb = StringBuilder()
            j++
            while (j < header.length && header[j] != '"') {
                if (header[j] == '\\' && j + 1 < header.length) j++
                sb.append(header[j])
                j++
            }
            value = sb.toString()
            j = header.indexOf(';', j).let { if (it < 0) header.length else it }
        } else {
            val end = header.indexOf(';', j).let { if (it < 0) header.length else it }
            value = header.substring(j, end).trim()
            j = end
        }
        if (key.isNotEmpty() && key !in result) result[key] = value
        i = j
    }
    return result
}

/** RFC 5987 `charset'lang'pct-encoded`. */
private fun decodeExtValue(value: String): String? {
    val parts = value.split('\'', limit = 3)
    if (parts.size != 3) return null
    val charset = runCatching { Charset.forName(parts[0].ifEmpty { "UTF-8" }) }.getOrNull() ?: return null
    return percentDecode(parts[2], charset)
}

private fun percentDecode(text: String, charset: Charset): String? {
    val bytes = ByteArrayOutputStream()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '%') {
            if (i + 2 >= text.length) return null
            val byte = text.substring(i + 1, i + 3).toIntOrNull(16) ?: return null
            bytes.write(byte)
            i += 3
        } else {
            bytes.write(c.toString().toByteArray(charset))
            i++
        }
    }
    return String(bytes.toByteArray(), charset)
}

/** `a.pdf`, then `a (1).pdf`, `a (2).pdf`… for folders where MediaStore doesn't de-duplicate (Android 9 and older). */
fun uniqueFileName(name: String, taken: (String) -> Boolean): String {
    if (!taken(name)) return name
    val ext = extensionOf(name)?.let { name.substring(name.length - it.length - 1) } ?: ""
    val stem = name.dropLast(ext.length)
    var n = 1
    while (taken("$stem ($n)$ext")) n++
    return "$stem ($n)$ext"
}

/** "2.1 MB", for the download prompt. */
fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    val shown = if (value >= 10) "%.0f".format(Locale.ROOT, value) else "%.1f".format(Locale.ROOT, value)
    return "$shown ${units[unit]}"
}

/** Common types, so names resolve the same in unit tests and when MimeTypeMap lacks one. */
object BuiltInMimes : MimeLookup {
    private val byExt = mapOf(
        "pdf" to "application/pdf", "zip" to "application/zip", "apk" to "application/vnd.android.package-archive",
        "json" to "application/json", "txt" to "text/plain", "html" to "text/html", "csv" to "text/csv",
        "png" to "image/png", "jpg" to "image/jpeg", "gif" to "image/gif", "webp" to "image/webp",
        "svg" to "image/svg+xml", "mp3" to "audio/mpeg", "mp4" to "video/mp4", "webm" to "video/webm",
        "doc" to "application/msword", "xls" to "application/vnd.ms-excel",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "epub" to "application/epub+zip", "gz" to "application/gzip", "7z" to "application/x-7z-compressed",
    )
    private val byMime = byExt.entries.associate { (ext, mime) -> mime to ext }

    override fun extensionFor(mimeType: String) = byMime[mimeType.lowercase(Locale.ROOT)]
    override fun mimeFor(extension: String) = when (val ext = extension.lowercase(Locale.ROOT)) {
        "jpeg" -> "image/jpeg"
        "htm" -> "text/html"
        else -> byExt[ext]
    }
}
