/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.tanh

/**
 * The decisions behind swiping the toolbar to change tab (mock direction A, "slide the pill"). Pure and in dp, so
 * the gesture code only converts pixels. Swipe left = next tab in LTR; mirrored in RTL. No wrap at either end.
 */
object TabSwipe {
    /** Screen-edge strips that stay clear of the system back gesture. */
    const val ZONE_EDGE_DP = 32f
    /** Finger travel that arms the neighbour and commits on release. */
    const val COMMIT_DP = 48f
    /** A fling at least this fast (dp/s) commits after [FLICK_MIN_DP] of travel. */
    const val FLICK_VELOCITY_DP_S = 500f
    const val FLICK_MIN_DP = 24f
    /** The pill moves this many times the finger, so the next host is readable after a short thumb movement. */
    const val GAIN = 1.5f
    /** Finger travel at which the end-of-list rubber band stops (28 dp of pill). */
    const val RESIST_CAP_DP = 19f
    /** A drag is horizontal when |dx| > this * |dy|. */
    const val DIRECTION_RATIO = 1.5f
    const val NEIGHBOUR_GAP_DP = 8f
    /** The neighbour pill's host starts this far from its edge. */
    const val NEIGHBOUR_TEXT_INSET_DP = 14f
    /** Slot edges fade over this distance while the pill moves. */
    const val EDGE_FADE_DP = 10f
    /** Pill travel over which current fades 1 to 0.4 and the neighbour 0.4 to 1. */
    const val FADE_TRAVEL_DP = 220f
    const val CHIP_HOLD_MS = 1500L
    const val HINT_TIMEOUT_MS = 8000L
    /** The first-use hint nudges the pill this far. */
    const val HINT_NUDGE_DP = 22f

    enum class Engage { WAIT, ENGAGED, REJECTED }

    /** Decide a drag [dx], [dy] from the touch-down point: wait for slop, then horizontal engages and vertical releases. */
    fun engage(dx: Float, dy: Float, slop: Float): Engage {
        val ax = abs(dx)
        val ay = abs(dy)
        if (ax <= slop && ay <= slop) return Engage.WAIT
        return if (ax > slop && ax > DIRECTION_RATIO * ay) Engage.ENGAGED else Engage.REJECTED
    }

    /** +1 next tab, -1 previous tab, 0 for no movement. */
    fun step(dx: Float, rtl: Boolean): Int = when {
        dx == 0f -> 0
        (dx < 0f) != rtl -> 1
        else -> -1
    }

    /** The tab a drag of [dx] would land on, or null at the first/last tab, with fewer than 2 tabs, or when [current] is unknown. */
    fun targetIndex(current: Int, count: Int, dx: Float, rtl: Boolean): Int? {
        if (count < 2 || current !in 0 until count) return null
        return (current + step(dx, rtl)).takeIf { it != current && it in 0 until count }
    }

    /** Pill travel for [dx] of finger: 1.5x with a neighbour, a tanh rubber band capped at 1.5 * [RESIST_CAP_DP] without. */
    fun pillOffset(dx: Float, hasNeighbour: Boolean): Float =
        if (hasNeighbour) GAIN * dx
        else sign(dx) * GAIN * RESIST_CAP_DP * tanh(abs(dx) / (2.5f * RESIST_CAP_DP))

    fun isArmed(dx: Float, hasNeighbour: Boolean): Boolean = hasNeighbour && abs(dx) >= COMMIT_DP

    /** True the first time the rubber band reaches its cap (the reject tick). */
    fun hitResistCap(dx: Float): Boolean = abs(dx) >= RESIST_CAP_DP

    /**
     * Release decision. [velocity] is dp/s, signed like [dx]. Past [COMMIT_DP], or a fling of at least
     * [FLICK_VELOCITY_DP_S] after [FLICK_MIN_DP]. A fling against the drag cancels.
     */
    fun shouldCommit(dx: Float, velocity: Float, hasNeighbour: Boolean): Boolean {
        if (!hasNeighbour) return false
        val against = velocity * dx < 0f && abs(velocity) >= FLICK_VELOCITY_DP_S
        if (against) return false
        return abs(dx) >= COMMIT_DP || (abs(velocity) >= FLICK_VELOCITY_DP_S && abs(dx) >= FLICK_MIN_DP)
    }

    /** 0..1 progress of the opacity cross-fade for a pill that has travelled [pillOffsetDp]. */
    fun fadeProgress(pillOffsetDp: Float): Float = (abs(pillOffsetDp) / FADE_TRAVEL_DP).coerceIn(0f, 1f)
    fun currentAlpha(progress: Float): Float = 1f - 0.6f * progress
    fun neighbourAlpha(progress: Float): Float = 0.4f + 0.6f * progress

    fun chipText(index: Int, count: Int, groupName: String?): String =
        "${index + 1} of $count" + (groupName?.let { " · $it" } ?: "")

    fun announcement(index: Int, count: Int, host: String): String = "Tab ${index + 1} of $count, $host"
}

/** One tab in swipe order: what the neighbour pill, the chip and TalkBack need. */
data class SwipeEntry(val id: String, val host: String, val groupName: String?, val group: GroupColor?)

/**
 * Tabs in the tab manager's order: the same cards, with a group's tabs spread in place (groups never stop a swipe).
 * Private mode has no groups and no card ordering beyond the list itself.
 */
fun swipeEntries(tabs: List<Tab>, groups: List<TabFolder>, isPrivate: Boolean): List<SwipeEntry> {
    fun entry(tab: Tab, group: TabFolder?) = SwipeEntry(
        id = tab.id,
        host = if (tab.url == NEW_TAB_URL) "New tab" else displayHost(tab.url).ifEmpty { "New tab" },
        groupName = group?.title,
        group = group?.let { GroupColor.fromStored(it.color) },
    )
    if (isPrivate) return tabs.map { entry(it, null) }
    return trayEntries(tabs, groups).flatMap { card ->
        when (card) {
            is TrayEntry.Single -> listOf(entry(card.tab, null))
            is TrayEntry.Group -> card.tabs.map { entry(it, card.group) }
            is TrayEntry.Locked -> emptyList()
        }
    }
}
