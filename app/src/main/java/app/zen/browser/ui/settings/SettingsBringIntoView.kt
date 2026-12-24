/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * How far to scroll so a focused row sits between a bar over the top and an inset over the bottom. The default spec
 * measures against the whole viewport, so a row focused by keyboard could land behind the frosted bar.
 */
internal fun bringIntoViewDistance(offset: Float, size: Float, containerSize: Float, topInset: Float, bottomInset: Float): Float {
    val top = topInset
    val bottom = containerSize - bottomInset
    return when {
        offset >= top && offset + size <= bottom -> 0f
        size > bottom - top -> offset - top // taller than the window: show its start
        offset < top -> offset - top
        else -> offset + size - bottom
    }
}

/** Keeps keyboard focus clear of the glass bar ([top]) and the bottom inset ([bottom]) for the pages inside. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KeepFocusClear(top: Dp, bottom: Dp, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val spec = remember(top, bottom, density) {
        val topPx = with(density) { top.toPx() }
        val bottomPx = with(density) { bottom.toPx() }
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
                bringIntoViewDistance(offset, size, containerSize, topPx, bottomPx)
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}
