/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import app.zen.browser.gecko.PagePrompt
import app.zen.browser.gecko.PagePromptResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A file picker or share chooser that was opened from a tab must not answer into it once the tab is locked. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HiddenTabPromptsTest {
    /** Gecko's own class; its constructor is not public. */
    private fun rawFilePrompt() = PromptDelegate.FilePrompt::class.java.declaredConstructors.single().apply { isAccessible = true }
        .newInstance("raw", null, PromptDelegate.FilePrompt.Type.SINGLE, 0, null, null) as PromptDelegate.FilePrompt

    private val queue = mutableMapOf<String, List<PagePrompt>>()

    /** Queued like the browser does it: an answered prompt leaves the queue. */
    private fun ask(tabId: String): PagePrompt {
        val response = PagePromptResponse(rawFilePrompt())
        val prompt = PagePrompt.File("example.com", false, listOf("*/*"), response)
        queue[tabId] = queue[tabId].orEmpty() + prompt
        response.onFinished = {
            prompt.active = false
            val left = queue[tabId].orEmpty() - prompt
            if (left.isEmpty()) queue.remove(tabId) else queue[tabId] = left
        }
        return prompt
    }

    @Test fun lockingCancelsEveryPromptOfTheHiddenTabs() {
        val first = ask("locked")
        val second = ask("locked")
        val other = ask("plain")
        dismissHiddenPrompts(queue) { it == "locked" }
        assertTrue(first.response.completed && second.response.completed) // the page got its cancel
        assertFalse(other.response.completed)
        assertEquals(setOf("plain"), queue.keys)
    }

    @Test fun aPickerResultForAHiddenTabIsDroppedAndThePageGetsACancel() {
        val prompt = ask("locked")
        assertSame(prompt, answerablePrompt(queue, prompt.id) { false })
        assertFalse(prompt.response.completed)
        assertNull(answerablePrompt(queue, prompt.id) { it == "locked" })
        assertTrue(prompt.response.completed)
        assertNull(answerablePrompt(queue, prompt.id) { false }) // unlocking does not bring it back
    }
}
