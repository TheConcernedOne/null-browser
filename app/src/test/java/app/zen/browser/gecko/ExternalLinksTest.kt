/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.app.Application
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Links from pages are untrusted: they may only become BROWSABLE, implicit, grant-free intents. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ExternalLinksTest {

    @Test
    fun classifyLink_sortsSchemes() {
        assertEquals(LinkTarget.WEB, classifyLink("https://example.com"))
        assertEquals(LinkTarget.WEB, classifyLink("HTTP://example.com"))
        assertEquals(LinkTarget.WEB, classifyLink("about:blank"))
        assertEquals(LinkTarget.WEB, classifyLink("relative/path"))
        assertEquals(LinkTarget.EXTERNAL_APP, classifyLink("tel:+123"))
        assertEquals(LinkTarget.EXTERNAL_APP, classifyLink("mailto:a@example.com"))
        assertEquals(LinkTarget.EXTERNAL_APP, classifyLink("intent://scan#Intent;scheme=zxing;end"))
        assertEquals(LinkTarget.BLOCKED, classifyLink("file:///sdcard/secret.txt"))
        assertEquals(LinkTarget.BLOCKED, classifyLink("content://com.example.provider/x"))
        assertEquals(LinkTarget.BLOCKED, classifyLink("bad scheme:x"))
    }

    @Test
    fun plainSchemeBecomesBrowsableView() {
        val link = externalLinkFor("tel:+123")!!
        assertEquals(Intent.ACTION_VIEW, link.intent.action)
        assertEquals("tel:+123", link.intent.dataString)
        assertTrue(link.intent.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertNull(link.fallbackUrl)
    }

    @Test
    fun intentLinkLosesComponentSelectorAndGrants() {
        val uri = "intent://scan/#Intent;scheme=zxing;package=com.example.scanner;" +
            "component=com.example.scanner/.Internal;launchFlags=0x43;" +
            "S.browser_fallback_url=https%3A%2F%2Fexample.com%2Fscanner;end"
        val link = externalLinkFor(uri)!!
        assertNull(link.intent.component)
        assertNull(link.intent.selector)
        assertEquals("com.example.scanner", link.intent.`package`)
        assertTrue(link.intent.hasCategory(Intent.CATEGORY_BROWSABLE))
        val grants = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        assertEquals(0, link.intent.flags and grants)
        assertTrue(link.intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertEquals("https://example.com/scanner", link.fallbackUrl)
    }

    @Test
    fun scriptFallbackIsDropped() {
        val uri = "intent://x#Intent;scheme=zxing;S.browser_fallback_url=javascript%3Aalert(1);end"
        assertNull(externalLinkFor(uri)!!.fallbackUrl)
    }

    @Test
    fun intentLinkToLocalContentIsRefused() {
        assertNull(externalLinkFor("intent://com.example.provider/secret#Intent;scheme=content;end"))
        assertNull(externalLinkFor("intent:///sdcard/secret.txt#Intent;scheme=file;end"))
    }
}
