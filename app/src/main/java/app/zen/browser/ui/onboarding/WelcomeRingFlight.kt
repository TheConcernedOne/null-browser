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
        val unit = (minOf(canvas.size.width, canvas.size.height) - 12f * density) / 54f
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
        val opacity = FloatArray(3) { index ->
            val value = if (returning) 0.6f + 0.4f * motion.enter(970, 700)
                else motion.enter(intArrayOf(160, 300, 420)[index], 360)
            if (index == 0) maxOf(value, flash) else value
        }
        return WelcomeRingFlight(
            start = center - camera, camera = camera, target = target,
            outerRadius = 27f * unit * scale, scale = scale,
            breath = floatArrayOf(motion.breath(0f), motion.breath(0.35f), motion.breath(0.7f)),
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
            val ratios = floatArrayOf(1f, 18f / 27f, 9.5f / 27f)
            val welcomeWidths = floatArrayOf(3.2f / 27f, 2.4f / 27f, 2f / 27f)
            val targetWidths = floatArrayOf(2.dp.toPx(), 1.5.dp.toPx(), 1.25.dp.toPx())
            val sourceColors = arrayOf(colors.primary, colors.onBackground.copy(alpha = 0.75f),
                colors.onBackground.copy(alpha = 0.45f))
            val targetColors = arrayOf(colors.primary, colors.onSurface.copy(alpha = 0.40f),
                colors.onSurface.copy(alpha = 0.22f))
            val bright = lerp(colors.primary, Color.White, 0.55f)
            val orbit = Brush.sweepGradient(
                0f to bright.copy(alpha = 0f), 0.894f to bright.copy(alpha = 0f),
                0.95f to bright.copy(alpha = 0.25f), 1f to bright, center = Offset.Zero,
            )
            val inset = 1.5.dp.toPx()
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
                // ZenMarkLarge's inner radii use the canvas radius, before the outer 1.5dp inset.
                val targetRadii = floatArrayOf(targetRadius - inset, targetRadius * 0.68f, targetRadius * 0.38f)
                val radii = FloatArray(3) { index ->
                    lerpFloat(flight.outerRadius * ratios[index], targetRadii[index], travel) *
                        (1f + (flight.breath[index] - 1f) * ornaments)
                }
                val widths = FloatArray(3) { index ->
                    lerpFloat(flight.outerRadius * welcomeWidths[index], targetWidths[index], travel)
                }
                translate(position.x, position.y) {
                    for (index in 0..2) {
                        val source = if (index == 0) lerp(sourceColors[0], bright, flight.flash * ornaments)
                            else sourceColors[index]
                        // Full circles throughout; widths are screen pixels, independent of shrinking radii.
                        drawCircle(lerp(source, targetColors[index], travel), radii[index], center = Offset.Zero,
                            alpha = lerpFloat(flight.opacity[index], 1f, settle), style = Stroke(widths[index]))
                    }
                    if (ornaments > 0f) {
                        rotate(flight.orbitAngle, pivot = Offset.Zero) {
                            drawArc(orbit, startAngle = 322f, sweepAngle = 38f, useCenter = false,
                                topLeft = Offset(-radii[0], -radii[0]), size = Size(radii[0] * 2f, radii[0] * 2f),
                                alpha = flight.orbitAlpha * ornaments, style = Stroke(widths[0], cap = StrokeCap.Round))
                        }
                        for (echo in flight.echoes) {
                            drawCircle(colors.primary,
                                lerpFloat(flight.outerRadius, targetRadii[0], travel) * (1f + 1.2f * echo),
                                center = Offset.Zero, alpha = 0.5f * (1f - echo) * ornaments,
                                style = Stroke(echoWidth * lerpFloat(flight.scale, 1f, travel)))
                        }
                    }
                }
            }
        }) { /* The draw callback is the only observer of the flight clock. */ }
}
