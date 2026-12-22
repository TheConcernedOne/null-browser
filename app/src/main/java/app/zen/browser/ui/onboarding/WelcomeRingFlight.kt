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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp as lerpFloat
import app.zen.browser.ui.main.MARK_RINGS
import app.zen.browser.ui.main.drawPocketZen
import app.zen.browser.ui.main.drawPocketZenEcho

/** Measured at the canvas inside the welcome camera layer, then sampled once on exit. */
internal class WelcomeRingState {
    var coordinates: LayoutCoordinates? = null
    val ripples = mutableStateListOf<Animatable<Float, AnimationVector1D>>()

    fun captureFlight(motion: WelcomeMotion, target: Rect, density: Float, returning: Boolean): WelcomeRingFlight? {
        val canvas = coordinates?.takeIf { it.isAttached } ?: return null
        // Query at the tap: layer translations (including camera drift) are already in this rect.
        val bounds = canvas.boundsInRoot()
        val center = canvas.localToRoot(Offset(canvas.size.width / 2f, canvas.size.height / 2f))
        val side = welcomeMarkSide(minOf(canvas.size.width, canvas.size.height).toFloat(), density)
        if (bounds.isEmpty || side <= 0f || target.width <= 3f * density) return null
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
        return WelcomeRingFlight(
            start = center - camera, camera = camera, target = target,
            side = side * scale, scale = scale, breath = motion.breath(0f), opacity = motion.enter(120, 420),
            drawn = FloatArray(MARK_RINGS) { if (returning) 1f else motion.ringDrawn(it) },
            turn = FloatArray(MARK_RINGS, motion::ringTurn), echoes = echoes,
        )
    }
}

/** All source values are frozen together, so the first overlay frame matches the live mark. */
internal class WelcomeRingFlight(
    val start: Offset,
    val camera: Offset,
    val target: Rect,
    val side: Float,
    val scale: Float,
    val breath: Float,
    val opacity: Float,
    val drawn: FloatArray,
    val turn: FloatArray,
    val echoes: List<Float>,
)

/** A root overlay avoids both the scene's fading layer and the welcome column's scroll clip. */
@Composable
internal fun WelcomeFlyingRings(motion: WelcomeMotion, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(modifier.onGloballyPositioned { origin = it.boundsInRoot().topLeft }
        .clearAndSetSemantics { }
        .drawWithCache {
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
                val side = lerpFloat(flight.side, flight.target.width, travel)
                if (ornaments > 0f) for (echo in flight.echoes) drawPocketZenEcho(
                    position, side * (1f + 0.4f * echo), colors.primary, 0.6f * (1f - echo) * ornaments,
                    echoWidth * lerpFloat(flight.scale, 1f, travel),
                )
                drawPocketZen(
                    position, side * (1f + (flight.breath - 1f) * ornaments), lerpFloat(flight.opacity, 1f, settle),
                    drawn = { lerpFloat(flight.drawn[it], 1f, settle) }, turn = { flight.turn[it] * (1f - travel) },
                )
            }
        }) { /* The draw callback is the only observer of the flight clock. */ }
}
