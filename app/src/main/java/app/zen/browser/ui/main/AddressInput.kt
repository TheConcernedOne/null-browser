/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.net.URLEncoder

enum class SearchEngine(val prefValue: String, val label: String, val template: String) {
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    GOOGLE("google", "Google", "https://www.google.com/search?q=%s"),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/do/search?query=%s"),
    BRAVE("brave", "Brave", "https://search.brave.com/search?q=%s"),
    CUSTOM("custom", "Custom", "");

    companion object {
        fun fromPref(value: String?): SearchEngine =
            entries.firstOrNull { it.prefValue == value } ?: DUCKDUCKGO
    }
}

private fun String.authority() = takeWhile { it != '/' && it != '?' && it != '#' }

private fun hasHost(url: String): Boolean {
    val host = url.substringAfter("://").authority().substringAfterLast('@').substringBefore(':')
    return host.isNotEmpty() && host.none(Char::isWhitespace)
}

fun isValidCustomTemplate(t: String): Boolean {
    val template = t.trim()
    return template.startsWith("https://", ignoreCase = true) && "%s" in template && hasHost(template)
}

fun searchUrl(query: String, engine: SearchEngine, customTemplate: String?): String {
    val template = if (engine == SearchEngine.CUSTOM) {
        customTemplate?.trim()?.takeIf(::isValidCustomTemplate) ?: SearchEngine.DUCKDUCKGO.template
    } else {
        engine.template
    }
    return template.replace("%s", URLEncoder.encode(query, "UTF-8"))
}

private val portSuffix = Regex(":[0-9]+$")
private val ipv4Octet = Regex("[0-9]{1,3}")
private val domainLabel = Regex("[A-Za-z0-9-]+")
private val topLevelDomain = Regex("[A-Za-z]{2,}")

private fun isBareAddress(input: String): Boolean {
    val host = input.authority().replace(portSuffix, "")
    if (host.equals("localhost", ignoreCase = true)) return true

    val labels = host.split('.')
    if (labels.size == 4 && labels.all { ipv4Octet.matches(it) && it.toInt() <= 255 }) return true

    // Bare Unicode domain names are searched until internationalized domains are supported.
    return labels.size > 1 && topLevelDomain.matches(labels.last()) && labels.all {
        domainLabel.matches(it) && !it.startsWith('-') && !it.endsWith('-')
    }
}

/** The URL to open for trimmed, non-empty [input], or null when it should be searched. Shared with [classifyAddressInput]. */
private fun addressUrl(input: String): String? {
    if (input.any(Char::isWhitespace)) return null
    val isWebUrl = input.startsWith("http://", ignoreCase = true) ||
        input.startsWith("https://", ignoreCase = true)
    val isExtensionUrl = input.startsWith("moz-extension://", ignoreCase = true)
    if ((isWebUrl || isExtensionUrl) && hasHost(input)) return input
    if ("://" !in input && isBareAddress(input)) return "https://$input"
    return null
}

fun resolveAddressInput(raw: String, engine: SearchEngine, customTemplate: String?): String? {
    val input = raw.trim()
    if (input.isEmpty()) return null
    return addressUrl(input) ?: searchUrl(input, engine, customTemplate)
}

/** What pressing Go would do with the current text; drives the live hint under the address bar. */
sealed interface AddressIntent {
    data object Empty : AddressIntent
    data class Navigate(val url: String) : AddressIntent

    /** [engine] is the engine actually used, so an invalid custom template reports DuckDuckGo. */
    data class Search(val query: String, val engine: SearchEngine, val fellBack: Boolean) : AddressIntent
}

fun classifyAddressInput(raw: String, engine: SearchEngine, customTemplate: String?): AddressIntent {
    val input = raw.trim()
    if (input.isEmpty()) return AddressIntent.Empty
    addressUrl(input)?.let { return AddressIntent.Navigate(it) }
    val fellBack = engine == SearchEngine.CUSTOM && customTemplate?.let(::isValidCustomTemplate) != true
    return AddressIntent.Search(input, if (fellBack) SearchEngine.DUCKDUCKGO else engine, fellBack)
}
