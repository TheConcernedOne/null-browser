/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.content.Intent
import android.net.Uri

/** Where a link a page tries to open should go. */
enum class LinkTarget { WEB, EXTERNAL_APP, BLOCKED }

private val webSchemes = setOf("http", "https", "about", "data", "blob", "javascript", "view-source", "moz-extension", "resource")
private val blockedSchemes = setOf("file", "content", "chrome", "jar")

fun classifyLink(uri: String): LinkTarget {
    val scheme = uri.trim().substringBefore(':', missingDelimiterValue = "").lowercase()
    return when {
        scheme.isEmpty() || scheme in webSchemes -> LinkTarget.WEB
        scheme in blockedSchemes -> LinkTarget.BLOCKED
        // Schemes must be letters, digits, + - . (RFC 3986); anything else is not a link we hand to Android.
        !scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' } -> LinkTarget.BLOCKED
        else -> LinkTarget.EXTERNAL_APP
    }
}

/** An app link a page asked for, after it was made safe to hand to Android. */
data class ExternalLink(val intent: Intent, val fallbackUrl: String?)

/**
 * Builds the intent for a non-web link (tel:, mailto:, intent:, market:, ...). Pages are untrusted, so the intent
 * may only reach exported activities that accept BROWSABLE links: no explicit component or selector, and no URI
 * permission grants. Returns null for links that can't be parsed.
 */
fun externalLinkFor(uri: String): ExternalLink? {
    val intent = try {
        if (uri.startsWith("intent:", ignoreCase = true)) {
            Intent.parseUri(uri, Intent.URI_INTENT_SCHEME)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        }
    } catch (e: Exception) {
        return null
    }
    // An intent: link can carry its own data URI. Local files and other apps' content stay out of reach of pages.
    val dataScheme = intent.data?.scheme?.lowercase()
    if (dataScheme != null && dataScheme in blockedSchemes) return null
    val fallback = intent.getStringExtra("browser_fallback_url")
        ?.takeIf { classifyLink(it) == LinkTarget.WEB && (it.startsWith("https://") || it.startsWith("http://")) }
    intent.component = null
    intent.selector = null
    intent.`package` = intent.`package`?.takeIf { it.isNotBlank() }
    intent.addCategory(Intent.CATEGORY_BROWSABLE)
    intent.flags = (intent.flags and GRANT_FLAGS.inv()) or Intent.FLAG_ACTIVITY_NEW_TASK
    intent.clipData = null
    return ExternalLink(intent, fallback)
}

private const val GRANT_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or
    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
