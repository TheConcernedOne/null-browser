/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenPrivateColorScheme

/** Corner radius and side inset of the floating page card. */
val PageCardRadius = 16.dp
val PageCardInset = 6.dp

/** Measure the page once at full height; scroll only changes placement, masks, and Gecko's clipping. */
@Composable
internal fun BrowserPageLayout(
    position: ToolbarPosition,
    hiddenPx: () -> Float,
    onToolbarHeight: (Int) -> Unit,
    modifier: Modifier = Modifier,
    page: @Composable () -> Unit,
    toolbar: @Composable () -> Unit,
    topOverlay: @Composable () -> Unit = {},
) {
    Layout(content = { Box { page() }; Box { toolbar() }; Box { topOverlay() } },
        modifier = modifier.clipToBounds()) { children, constraints ->
        val bar = children[1].measure(constraints.copy(minHeight = 0))
        val overlay = children[2].measure(constraints.copy(minHeight = 0))
        onToolbarHeight(bar.height)
        val content = children[0].measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val hidden = hiddenPx().toInt().coerceIn(0, bar.height)
            val visible = bar.height - hidden
            content.placeRelative(0, if (position == ToolbarPosition.TOP) visible else 0)
            bar.placeRelative(0, if (position == ToolbarPosition.TOP) -hidden else constraints.maxHeight - visible)
            val overlayOffset = if (bar.height > 0) (overlay.height * (hidden.toFloat() / bar.height)).toInt() else 0
            overlay.placeRelative(0, -overlayOffset)
        }
    }
}

/** Paints the Zen ground: the chrome's gradient, laid out over the whole box (use it on the window root). */
@Composable
fun Modifier.zenGround(): Modifier {
    val chrome = ZenTheme.chrome
    return drawBehind { drawRect(chrome.groundBrush(size.height)) }
}

/**
 * The page as a floating card on the ground, as on Zen desktop. GeckoView draws into a SurfaceView, which a
 * Compose clip cannot round, so the corners are masked instead: the ground is painted back over everything
 * outside the rounded card, lined up with the window-wide gradient, and a hairline marks the card's edge.
 * [framed] false (page fullscreen) draws the page edge to edge.
 */
@Composable
fun PageCard(
    framed: Boolean,
    modifier: Modifier = Modifier,
    progress: Int? = null,
    toolbarPosition: ToolbarPosition = ToolbarPosition.BOTTOM,
    bottomOcclusionPx: () -> Int = { 0 },
    content: @Composable BoxScope.() -> Unit,
) {
    val chrome = ZenTheme.chrome
    var top by remember { mutableFloatStateOf(0f) }
    var windowHeight by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier.onGloballyPositioned {
            top = it.positionInRoot().y
            windowHeight = it.findRootCoordinates().size.height.toFloat()
        },
    ) {
        content()
        if (progress != null) {
            val accent = if (chrome.isPrivate) ZenPrivateColorScheme.primary else MaterialTheme.colorScheme.primary
            val line = Modifier.align(if (toolbarPosition == ToolbarPosition.BOTTOM) Alignment.BottomCenter else Alignment.TopCenter)
                .offset { IntOffset(0, if (toolbarPosition == ToolbarPosition.BOTTOM) -bottomOcclusionPx() else 0) }
                .fillMaxWidth().height(ZenSize.progress)
            if (progress > 0) {
                LinearProgressIndicator(progress = { progress.coerceIn(0, 100) / 100f }, modifier = line,
                    color = accent, trackColor = Color.Transparent,
                    gapSize = 0.dp, drawStopIndicator = {})
            } else {
                LinearProgressIndicator(modifier = line, color = accent,
                    trackColor = Color.Transparent, gapSize = 0.dp)
            }
        }
        if (framed) {
            Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
                val radius = PageCardRadius.toPx()
                val cardHeight = (size.height - bottomOcclusionPx()).coerceAtLeast(radius * 2)
                val outside = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, size.width, size.height))
                    addRoundRect(RoundRect(0f, 0f, size.width, cardHeight, CornerRadius(radius)))
                }
                drawPath(outside, chrome.groundBrush(windowHeight.coerceAtLeast(size.height), top))
                val hair = 1.dp.toPx()
                drawRoundRect(
                    color = chrome.cardEdge,
                    topLeft = Offset(hair / 2, hair / 2),
                    size = Size(size.width - hair, cardHeight - hair),
                    cornerRadius = CornerRadius(radius - hair / 2),
                    style = Stroke(hair),
                )
            }
        }
    }
}

/**
 * Zen's ring mark, drawn as the tab button: the inner ring holds the tab count, the outer ring is the track a
 * peach arc runs along while the page loads (a turning arc before Gecko reports any progress). A private tab
 * doubles the inner ring.
 */
@Composable
fun ZenRingButton(count: Int, isPrivate: Boolean, progress: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (count > 99) "∞" else count.toString()
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics {
            contentDescription = buildString {
                append(if (isPrivate) "Private tabs, $count open" else "Tabs, $count open")
                if (progress != null) append(". Page loading")
            }
        },
    ) {
        Box(Modifier.size(40.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            ZenRings(progress = progress, doubled = isPrivate, modifier = Modifier.fillMaxSize())
            // Fixed size: the count lives inside the inner ring and must not overflow at large font scales.
            val fontSize = with(LocalDensity.current) { 12.dp.toSp() }
            Text(label, fontSize = fontSize, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ZenRings(progress: Int?, doubled: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val motion = ZenTheme.motion
    val indeterminate = progress != null && progress <= 0 && !motion.reduced
    val sweep by animateFloatAsState(
        targetValue = when {
            progress == null -> 0f
            progress <= 0 -> 0.22f
            else -> progress.coerceIn(5, 100) / 100f
        },
        animationSpec = motion.standard(),
        label = "ringSweep",
    )
    val turn = if (indeterminate) {
        val spin = rememberInfiniteTransition(label = "ringSpin")
        spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "turn").value
    } else {
        0f
    }
    val track = colors.onSurface.copy(alpha = 0.16f)
    val inner = colors.onSurface.copy(alpha = 0.45f)
    val arc = colors.primary
    Canvas(modifier) {
        val outerR = size.minDimension / 2f - 2.5.dp.toPx()
        drawCircle(track, outerR, style = Stroke(2.dp.toPx()))
        if (progress != null && sweep > 0f) {
            drawRingArc(arc, outerR, startDeg = -90f + turn, sweepDeg = 360f * sweep, width = 2.5.dp.toPx())
        }
        val innerR = outerR - 5.5.dp.toPx()
        drawCircle(if (doubled) arc else inner, innerR, style = Stroke(1.25.dp.toPx()))
        if (doubled) drawCircle(arc.copy(alpha = 0.55f), innerR - 2.5.dp.toPx(), style = Stroke(1.dp.toPx()))
    }
}

private fun DrawScope.drawRingArc(color: Color, radius: Float, startDeg: Float, sweepDeg: Float, width: Float) {
    drawArc(
        color = color,
        startAngle = startDeg,
        sweepAngle = sweepDeg,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(width, cap = StrokeCap.Round),
    )
}

/** The large empty-set mark on the new-tab page: a circle in the accent crossed by a diagonal slash. */
@Composable
fun ZenMarkLarge(accent: Color, ink: Color, modifier: Modifier = Modifier, size: Dp = 72.dp) {
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2f
        // The slash corners sit on the circle's bounding square, so the whole mark stays inside the canvas.
        val circle = r * 0.68f
        val stroke = 2.5.dp.toPx()
        drawCircle(accent, circle, style = Stroke(stroke))
        drawLine(
            ink.copy(alpha = 0.9f),
            start = Offset(center.x - circle, center.y + circle),
            end = Offset(center.x + circle, center.y - circle),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
