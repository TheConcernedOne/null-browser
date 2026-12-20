/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp as lerpFloat

/** Measured at the canvas inside the welcome camera layer, then sampled once on exit. */
internal class WelcomeRingState {
    var coordinates: LayoutCoordinates? = null
    val ripples = mutableStateListOf<Animatable<Float, AnimationVector1D>>()

    fun captureFlight(motion: WelcomeMotion, target: Rect, density: Float, returning: Boolean): WelcomeRingFlight? {
        val canvas = coordinates?.takeIf { it.isAttached } ?: return null
        // Query at the tap: layer translations (including camera drift) are already in this rect.
        val bounds = canvas.boundsInRoot()
        val center = canvas.localToRoot(Offset(canvas.size.width / 2f, canvas.size.height / 2f))
        val unit = (minOf(canvas.size.width, canvas.size.height) - 12f * density) / 66f
        if (bounds.isEmpty || unit <= 0f || target.width <= 3f * density) return null
        val arrival = motion.enter(120, 850, WelcomeOutExpo)
        val scale = 1.18f - 0.18f * arrival
        val camera = Offset(motion.cameraX() * density, motion.cameraY() * density)
        val echoes = ripples.map { it.value }.toMutableList()
        if (returning) for (index in 0..1) {
            val start = 970 + index * 220
            if (motion.entrance.value >= start && motion.entrance.value <= start + 700) {
                echoes.add(motion.enter(start, 700))
            }
        }
        val flash = if (returning) motion.enter(970, 160) * (1f - motion.enter(1_130, 540)) else 0f
        val opacity = FloatArray(2) { index ->
            val value = if (returning) 0.6f + 0.4f * motion.enter(970, 700)
                else motion.enter(intArrayOf(160, 420)[index], 360)
            if (index == 0) maxOf(value, flash) else value
        }
        return WelcomeRingFlight(
            start = center - camera, camera = camera, target = target,
            outerRadius = 21f * unit * scale, scale = scale,
            breath = floatArrayOf(motion.breath(0f), motion.breath(0.35f)),
            opacity = opacity, flash = flash, echoes = echoes,
            orbitAngle = (motion.seconds - 2.2f).coerceAtLeast(0f) * 40f - 90f + 6f * (1f - arrival),
            orbitAlpha = motion.enter(1_500, 700),
        )
    }
}

/** All source values are frozen together, so the first overlay frame matches the live mark. */
internal data class WelcomeRingFlight(
    val start: Offset,
    val camera: Offset,
    val target: Rect,
    val outerRadius: Float,
    val scale: Float,
    val breath: FloatArray,
    val opacity: FloatArray,
    val flash: Float,
    val echoes: List<Float>,
    val orbitAngle: Float,
    val orbitAlpha: Float,
)

/** A root overlay avoids both the scene's fading layer and the welcome column's scroll clip. */
@Composable
internal fun WelcomeFlyingRings(motion: WelcomeMotion, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(modifier.onGloballyPositioned { origin = it.boundsInRoot().topLeft }
        .clearAndSetSemantics { }
        .drawWithCache {
            // Welcome stroke is 5/21 of the circle radius; the new-tab mark uses a fixed 2.5dp.
            val welcomeWidth = 5f / 21f
            val targetWidth = 2.5.dp.toPx()
            val sourceColors = arrayOf(colors.primary, colors.onBackground)
            val targetColors = arrayOf(colors.primary, colors.onSurface.copy(alpha = 0.9f))
            val bright = lerp(colors.primary, Color.White, 0.55f)
            val orbit = Brush.sweepGradient(
                0f to bright.copy(alpha = 0f), 0.894f to bright.copy(alpha = 0f),
                0.95f to bright.copy(alpha = 0.25f), 1f to bright, center = Offset.Zero,
            )
            val echoWidth = 1.4.dp.toPx()
            onDrawBehind {
                val flight = motion.flight ?: return@onDrawBehind
                if (motion.flightComplete) return@onDrawBehind
                val progress = motion.exit.value
                val travel = WelcomeFlightEasing.transform(progress)
                val travelY = WelcomeFlightYEasing.transform(progress)
                val settle = WelcomeOutCubic.transform((progress * WelcomeFlightDuration / 300f).coerceIn(0f, 1f))
                val ornaments = 1f - settle
                val destination = flight.target.center
                val position = Offset(
                    lerpFloat(flight.start.x, destination.x, travel),
                    lerpFloat(flight.start.y, destination.y, travelY),
                ) + flight.camera * ornaments - origin
                val targetRadius = flight.target.width / 2f
                // ZenMarkLarge draws the circle at 0.68 of its canvas radius; the slash corners sit on its bounding square.
                val targetCircle = targetRadius * 0.68f
                val circleRadius = lerpFloat(flight.outerRadius, targetCircle, travel)
                val radius = circleRadius * (1f + (flight.breath[0] - 1f) * ornaments)
                val reach = circleRadius * (1f + (flight.breath[1] - 1f) * ornaments)
                val width = lerpFloat(flight.outerRadius * welcomeWidth, targetWidth, travel)
                translate(position.x, position.y) {
                    val circleColor = lerp(sourceColors[0], bright, flight.flash * ornaments)
                    // Full circle and full slash throughout; widths are screen pixels, independent of shrinking radii.
                    drawCircle(lerp(circleColor, targetColors[0], travel), radius, center = Offset.Zero,
                        alpha = lerpFloat(flight.opacity[0], 1f, settle), style = Stroke(width))
                    drawLine(lerp(sourceColors[1], targetColors[1], travel),
                        start = Offset(-reach, reach), end = Offset(reach, -reach),
                        strokeWidth = width, cap = StrokeCap.Round,
                        alpha = lerpFloat(flight.opacity[1], 1f, settle))
                    if (ornaments > 0f) {
                        rotate(flight.orbitAngle, pivot = Offset.Zero) {
                            drawArc(orbit, startAngle = 322f, sweepAngle = 38f, useCenter = false,
                                topLeft = Offset(-radius, -radius), size = Size(radius * 2f, radius * 2f),
                                alpha = flight.orbitAlpha * ornaments, style = Stroke(width, cap = StrokeCap.Round))
                        }
                        for (echo in flight.echoes) {
                            drawCircle(colors.primary,
                                lerpFloat(flight.outerRadius, targetCircle, travel) * (1f + 1.2f * echo),
                                center = Offset.Zero, alpha = 0.5f * (1f - echo) * ornaments,
                                style = Stroke(echoWidth * lerpFloat(flight.scale, 1f, travel)))
                        }
                    }
                }
            }
        }) { /* The draw callback is the only observer of the flight clock. */ }
}
