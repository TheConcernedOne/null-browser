/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.os.Build
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.zen.browser.ui.theme.AddressTextStyle
import app.zen.browser.ui.theme.ZenMotionSpec
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.selectionRing
import kotlinx.coroutines.delay
import kotlin.math.sign

/*
 * Swipe the toolbar to switch tab (mock direction A, docs/design: "slide the pill"). Only the address pill moves,
 * 1.5x the finger; the neighbour tab's pill slides in beside it; the page stays still. The decisions live in
 * [TabSwipe]; this file holds the gesture, the moving parts and the two small popups (chip, first-use hint).
 */

/** What the gesture needs to know, read at the start and end of each drag. */
class TabSwipeInputs(val active: Boolean, val index: Int, val count: Int, val rtl: Boolean)

/** Why a drag ended: [step] is +1/-1, [endOfList] when there was no neighbour to go to. Compared by identity. */
class TabSwipeRelease(val commit: Boolean, val step: Int, val endOfList: Boolean)

/** One per tab: a new tab starts at rest, which is also what swaps the pill atomically after a commit. */
@Stable
class TabSwipeState {
    /** Pill travel in px (already multiplied by the gain). */
    var offsetPx by mutableFloatStateOf(0f)
    var armed by mutableStateOf(false)
    /** From release until the pill is back at rest; new drags are ignored meanwhile. */
    var settling by mutableStateOf(false)
    var release by mutableStateOf<TabSwipeRelease?>(null)
}

private fun HapticFeedback.tick() {
    performHapticFeedback(if (Build.VERSION.SDK_INT >= 27) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
}

/**
 * Horizontal drag over the whole row. Reads in the Initial pass, so it sees moves before the buttons and the address
 * field (whose own horizontal scroll would take a long URL's drag); taps stay untouched. Once the drag engages it
 * consumes the moves, which cancels the press or scroll under it (a drag never clicks Back, reload or the menu).
 */
internal fun Modifier.tabSwipeGesture(state: TabSwipeState, inputs: State<TabSwipeInputs>, haptic: HapticFeedback): Modifier =
    pointerInput(state) {
        val dp = density
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val cfg = inputs.value
            val edge = TabSwipe.ZONE_EDGE_DP * dp
            if (!cfg.active || state.settling || down.position.x < edge || down.position.x > size.width - edge) {
                return@awaitEachGesture
            }
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            var origin: Offset? = null
            var dx = 0f
            var capHit = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (origin == null && change.isConsumed) return@awaitEachGesture
                tracker.addPointerInputChange(change)
                if (origin == null) {
                    val total = change.position - down.position
                    when (TabSwipe.engage(total.x / dp, total.y / dp, slop / dp)) {
                        TabSwipe.Engage.WAIT -> Unit
                        TabSwipe.Engage.REJECTED -> return@awaitEachGesture
                        TabSwipe.Engage.ENGAGED -> origin = change.position
                    }
                }
                val from = origin
                if (from != null) {
                    change.consume()
                    dx = (change.position.x - from.x) / dp
                    val has = TabSwipe.targetIndex(cfg.index, cfg.count, dx, cfg.rtl) != null
                    state.offsetPx = TabSwipe.pillOffset(dx, has) * dp
                    val armed = TabSwipe.isArmed(dx, has)
                    if (armed != state.armed) {
                        state.armed = armed
                        haptic.tick()
                    }
                    if (!has && !capHit && TabSwipe.hitResistCap(dx)) {
                        capHit = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                if (!change.pressed) break
            }
            if (origin == null) return@awaitEachGesture
            val has = TabSwipe.targetIndex(cfg.index, cfg.count, dx, cfg.rtl) != null
            val commit = TabSwipe.shouldCommit(dx, tracker.calculateVelocity().x / dp, has)
            if (!commit) state.armed = false
            state.settling = true
            state.release = TabSwipeRelease(commit, TabSwipe.step(dx, cfg.rtl), endOfList = !has)
        }
    }

/** Slides the pill to its end state after a release; on commit, waits for the tab to change (which resets the state). */
@Composable
internal fun TabSwipeSettle(state: TabSwipeState, slotWidthPx: () -> Int, onCommit: (Int) -> Unit) {
    val motion = ZenTheme.motion
    val density = LocalDensity.current.density
    val commit by rememberUpdatedState(onCommit)
    LaunchedEffect(state, state.release) {
        val release = state.release ?: return@LaunchedEffect
        val to = if (release.commit) sign(state.offsetPx) * (slotWidthPx() + TabSwipe.NEIGHBOUR_GAP_DP * density) else 0f
        val spec = if (release.endOfList) motion.fast<Float>() else motion.standard<Float>()
        animate(state.offsetPx, to, animationSpec = spec) { value, _ -> state.offsetPx = value }
        if (release.commit) {
            commit(release.step)
            // The new tab brings a fresh state; this only runs on if the switch was refused.
            delay(COMMIT_WAIT_MS)
        }
        state.offsetPx = 0f
        state.armed = false
        state.settling = false
        state.release = null
    }
}

private const val COMMIT_WAIT_MS = 400L

/** The first-use hint's nudge: the pill moves 22 dp toward [direction] (+1 right, -1 left) and back. */
@Composable
internal fun TabSwipeNudge(state: TabSwipeState, show: Boolean, direction: Float) {
    val motion = ZenTheme.motion
    val density = LocalDensity.current.density
    LaunchedEffect(state, show) {
        if (!show || motion.reduced) return@LaunchedEffect
        val px = TabSwipe.HINT_NUDGE_DP * density * direction
        state.settling = true // keeps a drag from fighting the nudge
        try {
            animate(0f, px, animationSpec = tween(240, easing = ZenMotionSpec.Emphasized)) { v, _ -> state.offsetPx = v }
            animate(px, 0f, animationSpec = tween(240, easing = ZenMotionSpec.Standard)) { v, _ -> state.offsetPx = v }
        } finally {
            state.offsetPx = 0f
            state.settling = false
        }
    }
}

/** Fades the slot's left and right edges over 10 dp while the pill is out of place. */
internal fun Modifier.slotEdgeFade(fadePx: Float): Modifier = this
    .graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        clip = true
    }
    .drawWithContent {
        drawContent()
        val f = (fadePx / size.width).coerceIn(0f, 0.5f)
        drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, f to Color.Black, 1f - f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/** The next or previous tab's pill: host only. Brighter, with an accent ring, once a release would switch. */
@Composable
internal fun NeighbourPill(host: String, armed: Boolean, modifier: Modifier = Modifier) {
    val chrome = ZenTheme.chrome
    val shape = RoundedCornerShape(LocalMods.current.addressShape.radius())
    Surface(
        modifier = modifier.fillMaxWidth().height(ZenSize.addressBar).clearAndSetSemantics { }
            .then(if (armed) Modifier.selectionRing(MaterialTheme.colorScheme.primary, shape, 1.5.dp) else Modifier),
        shape = shape,
        color = if (armed) chrome.layerStrong else chrome.layer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(Modifier.padding(start = TabSwipe.NEIGHBOUR_TEXT_INSET_DP.dp), contentAlignment = Alignment.CenterStart) {
            Text(host, style = AddressTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What the chip shows after a switch; [announcement] is what TalkBack says. */
class SwipeChip(val text: String, val group: GroupColor?, val announcement: String)

/** Places a popup centred over (or under) its anchor, kept inside the window. */
private class EdgePositioner(private val above: Boolean, private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = if (above) anchorBounds.top - popupContentSize.height - gapPx else anchorBounds.bottom + gapPx
        return IntOffset(x, y)
    }
}

/** "4 of 7 · Name", held 1.5 s then faded. Placed on the page side of the toolbar row it is called in. */
@Composable
internal fun SwipeChipPopup(chip: SwipeChip?, pageAbove: Boolean, onGone: () -> Unit) {
    if (chip == null) return
    val motion = ZenTheme.motion
    var fading by remember(chip) { mutableStateOf(false) }
    val gone by rememberUpdatedState(onGone)
    val view = LocalView.current
    // A freshly attached popup window is not reliably announced by a live region, so say it outright.
    LaunchedEffect(chip) { view.announceForAccessibility(chip.announcement) }
    LaunchedEffect(chip) {
        delay(TabSwipe.CHIP_HOLD_MS)
        fading = true
        delay(motion.shortMs.toLong())
        gone()
    }
    val chipAlpha by animateFloatAsState(if (fading) 0f else 1f, motion.fast(), label = "swipeChip")
    val gap = with(LocalDensity.current) { ZenSpacing.s.roundToPx() }
    Popup(popupPositionProvider = remember(pageAbove, gap) { EdgePositioner(pageAbove, gap) }) {
        Surface(
            modifier = Modifier
                .graphicsLayer { this.alpha = chipAlpha }
                .widthIn(max = 320.dp)
                .height(28.dp)
                .semantics(mergeDescendants = true) { contentDescription = chip.announcement },
            shape = RoundedCornerShape(14.dp),
            color = ZenTheme.chrome.tileStrong,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Row(Modifier.padding(horizontal = ZenSpacing.m), verticalAlignment = Alignment.CenterVertically) {
                chip.group?.let {
                    Box(Modifier.padding(end = ZenSpacing.s).size(8.dp).background(it.fill, CircleShape))
                }
                Text(chip.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The one-time card: "Turn off" also switches the setting off. Gone after 8 s, on a tap, or via its buttons. */
@Composable
internal fun SwipeHintPopup(visible: Boolean, pageAbove: Boolean, onDismiss: (turnOff: Boolean) -> Unit) {
    if (!visible) return
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) {
        delay(TabSwipe.HINT_TIMEOUT_MS)
        dismiss(false)
    }
    val gap = with(LocalDensity.current) { ZenSpacing.s.roundToPx() }
    Popup(
        popupPositionProvider = remember(pageAbove, gap) { EdgePositioner(pageAbove, gap) },
        properties = PopupProperties(focusable = false),
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 340.dp).clickable { dismiss(false) },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.padding(start = ZenSpacing.l, top = ZenSpacing.m, end = ZenSpacing.s, bottom = ZenSpacing.xs)) {
                Text("Swipe the address bar to switch tabs.", style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                    TextButton(
                        onClick = { dismiss(true) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    ) { Text("Turn off") }
                    TextButton(onClick = { dismiss(false) }) { Text("Got it") }
                }
            }
        }
    }
}
