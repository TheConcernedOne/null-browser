/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationLanguagesTest {
    @Test fun prefersExactDeviceLocaleBeforeBaseLanguage() {
        assertEquals("pt-BR", defaultTranslationLanguage(listOf("en", "pt", "pt-BR"), "pt-BR"))
        assertEquals("pt", defaultTranslationLanguage(listOf("en", "pt"), "pt-BR"))
    }

    @Test fun matchesLocaleCaseAndRegionalVariants() {
        assertEquals("en", defaultTranslationLanguage(listOf("de", "en"), "EN-us"))
        assertEquals("pt-PT", defaultTranslationLanguage(listOf("en", "pt-PT"), "pt_BR"))
    }

    @Test fun unsupportedDeviceLanguageFallsBackToEnglishThenAnAvailableLanguage() {
        assertEquals("en", defaultTranslationLanguage(listOf("de", "en"), "fil-PH"))
        assertEquals("de", defaultTranslationLanguage(listOf("de", "fr"), "fil-PH"))
        assertNull(defaultTranslationLanguage(emptyList(), "en-US"))
    }

    @Test fun comparesDocumentLanguageWithDeviceLanguage() {
        assertTrue(sameTranslationLanguage("en", "en-US"))
        assertTrue(sameTranslationLanguage("PT-br", "pt-PT"))
        assertFalse(sameTranslationLanguage("de", "en-US"))
    }
}
