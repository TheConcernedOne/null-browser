/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.onboarding

sealed interface OnboardingState {
    data object NONE : OnboardingState
    data object WELCOME : OnboardingState
    data class WELCOME_BACK(val marker: ZenMarker) : OnboardingState
}

fun decideOnboarding(
    onboardingDone: Boolean,
    internalMarker: ZenMarker?,
    existingTabs: Int,
): OnboardingState = when {
    onboardingDone -> OnboardingState.NONE
    internalMarker != null -> OnboardingState.WELCOME_BACK(internalMarker)
    existingTabs > 0 -> OnboardingState.NONE
    else -> OnboardingState.WELCOME
}
