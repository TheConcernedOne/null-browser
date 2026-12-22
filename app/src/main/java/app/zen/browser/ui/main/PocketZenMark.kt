/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/*
 * The logo: four nested pentagons on a dark tile. The numbers are fitted to the original picture, in its own pixels
 * and measured from the middle of the tile. The launcher icon and ic_pocket_zen.xml hold the same shapes.
 */
private const val TILE = 1868f
private const val EDGE = 17f
private val ringsCenter = Offset(0f, 43.5f)
private val ink = Color(0xFFF1EDE1)

/** A regular pentagon with round corners. [apothem] is the distance from its middle to a side. */
private class Ring(apothem: Float, corner: Float, stroke: Float, turn: Float) {
    val style = Stroke(stroke)
    val path = Path().apply {
        val half = (apothem - corner) * tan(PI / 5).toFloat()
        for (side in 0..4) {
            val angle = (90 + 72 * side + turn) * PI / 180
            val out = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            val along = Offset(-out.y, out.x) * half
            // Continuing the path joins this corner to the side before it.
            val middle = out * (apothem - corner)
            arcTo(
                Rect(middle - along, corner), (90 + 72 * side + turn) - 72f, 72f, forceMoveTo = side == 0,
            )
        }
        close()
    }
    val measure = PathMeasure().apply { setPath(path, false) }
}

private val rings = listOf(
    Ring(596.7f, 120f, 58.5f, 0f), Ring(462f, 98.5f, 52.5f, -5.1f), Ring(338.4f, 78.7f, 39.7f, -13.9f), Ring(223.7f, 50.4f, 34.4f, 0f),
)
internal const val MARK_RINGS = 4

private fun tilePath(side: Float) = Path().apply {
    val h = side / 2
    val r = 410f * side / TILE // where a corner starts
    val q = 164.3f * side / TILE // how far its curve is pulled in
    moveTo(-h + r, -h)
    lineTo(h - r, -h); cubicTo(h - q, -h, h, -h + q, h, -h + r)
    lineTo(h, h - r); cubicTo(h, h - q, h - q, h, h - r, h)
    lineTo(-h + r, h); cubicTo(-h + q, h, -h, h - q, -h, h - r)
    lineTo(-h, -h + r); cubicTo(-h, -h + q, -h + q, -h, -h + r, -h)
    close()
}

private val tile = tilePath(TILE)
private val tileEdge = tilePath(TILE - EDGE)
private val tileBrush = Brush.linearGradient(
    0f to Color(0xFF3C3C3C), 0.25f to Color(0xFF292929), 0.5f to Color(0xFF1D1D1D), 0.75f to Color(0xFF161616), 1f to Color(0xFF0F0F0F),
    start = Offset(-241.7f, -902.2f), end = Offset(241.7f, 902.2f),
)

private inline fun DrawScope.inTileUnits(center: Offset, side: Float, draw: DrawScope.() -> Unit) = withTransform({
    translate(center.x, center.y)
    scale(side / TILE, side / TILE, Offset.Zero)
}) { draw() }

/** [side] is the tile's width in pixels. [drawn] is how much of a ring's line shows, [turn] its extra rotation in degrees. */
internal fun DrawScope.drawPocketZen(
    center: Offset,
    side: Float,
    alpha: Float = 1f,
    drawn: (ring: Int) -> Float = { 1f },
    turn: (ring: Int) -> Float = { 0f },
) = inTileUnits(center, side) {
    drawPath(tile, tileBrush, alpha)
    drawPath(tileEdge, Color.White, 0.085f * alpha, Stroke(EDGE))
    rings.forEachIndexed { index, ring ->
        val part = drawn(index)
        if (part <= 0f) return@forEachIndexed
        val line = if (part >= 1f) ring.path else Path().also { ring.measure.getSegment(0f, ring.measure.length * part, it) }
        withTransform({ rotate(turn(index), ringsCenter); translate(ringsCenter.x, ringsCenter.y) }) {
            drawPath(line, ink, alpha, ring.style)
        }
    }
}

/** The tile's outline alone, for the echo around a tapped logo. [width] is in pixels. */
internal fun DrawScope.drawPocketZenEcho(center: Offset, side: Float, color: Color, alpha: Float, width: Float) =
    inTileUnits(center, side) { drawPath(tile, color, alpha, Stroke(width * TILE / side)) }

/** The logo on the new-tab page. */
@Composable
internal fun PocketZenMark(modifier: Modifier = Modifier, size: Dp = 72.dp) {
    Canvas(modifier.size(size).clearAndSetSemantics { }) { drawPocketZen(center, this.size.minDimension) }
}
