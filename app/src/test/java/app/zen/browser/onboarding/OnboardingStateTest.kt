/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingStateTest {
    private val marker = ZenMarker(firstUsedAt = 100, lastSeenAt = 200)

    @Test
    fun done_skipsOnboardingRegardlessOfMarkerOrTabs() {
        listOf(null, marker).forEach { internal ->
            listOf(0, 3).forEach { tabs ->
                assertEquals(OnboardingState.NONE, decideOnboarding(true, internal, tabs))
            }
        }
    }

    @Test
    fun restoredMarker_welcomesBackBeforeCheckingExistingTabs() {
        listOf(0, 3).forEach { tabs ->
            assertEquals(OnboardingState.WELCOME_BACK(marker), decideOnboarding(false, marker, tabs))
        }
    }

    @Test
    fun olderInstallWithTabs_skipsOnboarding() {
        assertEquals(OnboardingState.NONE, decideOnboarding(false, null, 1))
    }

    @Test
    fun freshInstall_showsWelcome() {
        assertEquals(OnboardingState.WELCOME, decideOnboarding(false, null, 0))
    }
}
