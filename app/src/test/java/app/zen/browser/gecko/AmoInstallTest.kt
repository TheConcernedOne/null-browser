/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.*
import org.junit.Test

class AmoInstallTest {
    @Test fun acceptsOnlySecureAmoXpisAndDownloadEndpoints() {
        listOf(
            UBLOCK_INSTALL_URL,
            "https://addons.mozilla.org/firefox/downloads/file/123/dark_reader.xpi?src=dp-btn-primary",
            "https://addons.mozilla.org/firefox/downloads/latest/darkreader/",
            "https://ADDONS.MOZILLA.ORG:443/files/addon.XPI",
        ).forEach { assertTrue(it, isAmoInstallUrl(it)) }
    }

    @Test fun rejectsOtherOriginsCredentialsPortsSchemesAndOrdinaryPages() {
        listOf(
            "http://addons.mozilla.org/addon.xpi",
            "https://addons.mozilla.org.evil.test/addon.xpi",
            "https://evil.test/addons.mozilla.org/addon.xpi",
            "https://addons.mozilla.org@evil.test/addon.xpi",
            "https://someone@addons.mozilla.org/addon.xpi",
            "https://addons.mozilla.org:8443/addon.xpi",
            "https://addons.mozilla.org/android/addon/darkreader/",
            "https://addons.mozilla.org/page?download=addon.xpi",
            "https://addons.mozilla.org/",
            "file:///sdcard/addon.xpi", "not a URL", "",
        ).forEach { assertFalse(it, isAmoInstallUrl(it)) }
    }

    @Test fun identifiesNonAmoXpisForRefusalAndMimeOnlyResponses() {
        assertTrue(isExtensionDownload("https://example.org/evil.xpi?x=1"))
        assertTrue(isExtensionDownload("https://example.org/download", "application/x-xpinstall; charset=binary"))
        assertTrue(isExtensionDownload("https://addons.mozilla.org/firefox/downloads/latest/darkreader/"))
        assertFalse(isExtensionDownload("https://example.org/page", "text/html"))
        assertFalse(isExtensionDownload("https://example.org/page?name=evil.xpi"))
    }
}
