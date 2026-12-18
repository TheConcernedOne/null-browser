/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.util.Locale

data class TranslationLanguage(val code: String, val name: String)
data class TranslationLanguages(
    val from: List<TranslationLanguage> = emptyList(),
    val to: List<TranslationLanguage> = emptyList(),
)

/** Prefer the device's exact locale, then its language, then English, then an available target. */
fun defaultTranslationLanguage(supported: List<String>, deviceTag: String = Locale.getDefault().toLanguageTag()): String? {
    val tag = deviceTag.replace('_', '-')
    return supported.firstOrNull { it.equals(tag, ignoreCase = true) }
        ?: supported.firstOrNull { it.equals(tag.substringBefore('-'), ignoreCase = true) }
        ?: supported.firstOrNull { it.substringBefore('-').equals(tag.substringBefore('-'), ignoreCase = true) }
        ?: supported.firstOrNull { it.equals("en", ignoreCase = true) }
        ?: supported.firstOrNull()
}

fun sameTranslationLanguage(first: String, second: String): Boolean =
    first.substringBefore('-').equals(second.substringBefore('-'), ignoreCase = true)
