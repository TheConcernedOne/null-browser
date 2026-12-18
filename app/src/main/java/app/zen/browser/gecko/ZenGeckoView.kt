/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController
import kotlin.math.abs

/** Positive scroll deltas hide chrome; any upward scroll or a forced reveal restores it. */
internal fun toolbarHiddenOffset(current: Float, delta: Float, height: Float, atTop: Boolean,
    enabled: Boolean, forceVisible: Boolean): Float = when {
    !enabled || forceVisible || atTop || delta < 0 -> 0f
    else -> (current + delta).coerceIn(0f, height.coerceAtLeast(0f))
}

internal fun toolbarClipping(hidden: Float, height: Int): Int = -hidden.toInt().coerceIn(0, height.coerceAtLeast(0))

/** Distance is resisted and clamped. Only a browser-owned, vertical gesture begun at the top can arm it. */
internal fun pullDistance(down: Float, sideways: Float, slop: Float, threshold: Float, eligible: Boolean): Float =
    if (!eligible || down <= slop || abs(sideways) >= down) 0f
    else ((down - slop) * 0.5f).coerceIn(0f, threshold * 1.5f)

internal fun shouldRefresh(distance: Float, threshold: Float, cancelled: Boolean): Boolean =
    !cancelled && threshold > 0f && distance >= threshold

internal fun canStartPull(atTop: Boolean, browserHandled: Boolean, canScrollUp: Boolean, verticalOverscroll: Boolean) =
    atTop && browserHandled && !canScrollUp && verticalOverscroll

/** Sends DOWN through the detailed API once, never dispatching that event to Gecko twice. */
class ZenGeckoView(context: Context) : GeckoView(context) {
    init {
        setSystemAutofill(false)
    }

    /** Zen's own login manager fills through Gecko either way; this only exposes fields to Android autofill. */
    fun setSystemAutofill(enabled: Boolean) {
        setAutofillEnabled(enabled)
        importantForAutofill = if (enabled) IMPORTANT_FOR_AUTOFILL_YES else IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
    }

    var onPull: (Float) -> Unit = {}
    var onRefresh: () -> Unit = {}
    internal var onPageGesture: ((PageSwipe?) -> Unit)? = null
    var pageAtTop = true
    var pullEnabled = true
        set(value) {
            if (field != value) cancelPull()
            field = value
        }
    private val threshold = 72f * resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var generation = 0
    private var startX = 0f
    private var startY = 0f
    private var eligible = false
    private var dragging = false
    private var distance = 0f
    private var blocked = false
    private var trackPageSwipe = false

    fun cancelPull() {
        generation++
        eligible = false
        blocked = true
        distance = 0f
        onPull(0f)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelPull()
                dragging = false
                blocked = false
                startX = event.rawX
                startY = event.rawY
                trackPageSwipe = onPageGesture != null
                val token = generation
                val beganAtTop = pageAtTop && pullEnabled
                super.onTouchEventForDetailResult(event).accept { detail ->
                    if (token == generation && detail != null && beganAtTop && !blocked) {
                        val result = detail.handledResult()
                        // CONTENT includes touch listeners; IGNORED includes internal gestures. Never take either.
                        eligible = canStartPull(pageAtTop && pullEnabled,
                            result == PanZoomController.INPUT_RESULT_UNHANDLED || result == PanZoomController.INPUT_RESULT_HANDLED,
                            detail.scrollableDirections() and PanZoomController.SCROLLABLE_FLAG_TOP != 0,
                            detail.overscrollDirections() and PanZoomController.OVERSCROLL_FLAG_VERTICAL != 0)
                    }
                }
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                trackPageSwipe = false
                cancelPull()
            }
            MotionEvent.ACTION_MOVE -> {
                val down = event.rawY - startY
                val sideways = event.rawX - startX
                if (!pageAtTop || !pullEnabled || shouldPinOnScreen() || down < -slop || abs(sideways) > slop && abs(sideways) >= down) {
                    cancelPull()
                }
                distance = pullDistance(down, sideways, slop, threshold, eligible && !blocked)
                if (distance > 0f && !dragging) {
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    super.onTouchEvent(cancel)
                    cancel.recycle()
                    dragging = true
                }
                onPull(distance / threshold)
                if (dragging) return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val reportGesture = trackPageSwipe && event.actionMasked == MotionEvent.ACTION_UP
                trackPageSwipe = false
                val refresh = shouldRefresh(distance, threshold,
                    event.actionMasked == MotionEvent.ACTION_CANCEL || blocked || !pullEnabled || !pageAtTop)
                val consumed = dragging
                dragging = false
                cancelPull()
                if (refresh) onRefresh()
                if (consumed) return true
                val swipe = if (reportGesture) pageSwipe(event.rawX - startX, event.rawY - startY, slop) else null
                val handled = super.onTouchEvent(event)
                // Observe completed swipes even at the page boundary, after Gecko handles the touch.
                if (reportGesture) onPageGesture?.invoke(swipe)
                return handled
            }
        }
        return super.onTouchEvent(event)
    }
}
