/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import app.zen.browser.ui.theme.ZenMotionSpec
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val WelcomeOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
internal val WelcomeOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
internal val WelcomeOutQuint = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val WelcomeInOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
internal val WelcomeFlightEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal val WelcomeFlightYEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
internal const val WelcomeFlightDuration = 720
private val WelcomeInCubic = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)
private val WelcomeAccelerate = CubicBezierEasing(0.7f, 0f, 0.84f, 0f)

/** One finite entrance clock, one live clock. Consumers read them only in draw/layer callbacks. */
internal class WelcomeMotion(val reduced: Boolean) {
    val entrance = Animatable(if (reduced) 4_000f else 0f)
    val exit = Animatable(0f)
    var flight: WelcomeRingFlight? by mutableStateOf(null)
    var flightComplete by mutableStateOf(false)
    var seconds by mutableFloatStateOf(0f)
        private set

    suspend fun run() = coroutineScope {
        if (reduced) return@coroutineScope
        launch { entrance.animateTo(4_000f, tween(4_000, easing = LinearEasing)) }
        launch {
            val origin = withFrameNanos { it }
            while (isActive) withFrameNanos { seconds = ((it - origin) / 1_000_000_000.0).toFloat() }
        }
    }

    fun enter(start: Int, duration: Int, easing: Easing = WelcomeOutCubic): Float =
        if (reduced) 1f else easing.transform(((entrance.value - start) / duration).coerceIn(0f, 1f))

    fun leave(order: Int): Float = if (flight == null) {
        WelcomeInCubic.transform(((exit.value * 520f - order * 40f) / 260f).coerceIn(0f, 1f))
    } else {
        WelcomeInCubic.transform(((exit.value * WelcomeFlightDuration - order * 20f) / 180f).coerceIn(0f, 1f))
    }

    fun surfaceAlpha(): Float = (if (reduced) 1f else enter(0, 600, ZenMotionSpec.Standard)) *
        (1f - if (flight == null) exit.value else
            ((exit.value * WelcomeFlightDuration - 120f) / 400f).coerceIn(0f, 1f))

    fun heroExpansion(): Float = 1f + 0.25f * WelcomeAccelerate.transform(exit.value)

    fun cameraX(): Float = if (reduced) 0f else sin(liveSeconds() * (2.0 * PI / 14.0)).toFloat() * 6f
    fun cameraY(): Float = if (reduced) 0f else sin(liveSeconds() * (2.0 * PI / 14.0) + PI / 3).toFloat() * 6f

    fun breath(phase: Float): Float = if (reduced) 1f else
        1f + 0.0125f * (1f - cos((liveSeconds() / 5.2f - phase) * (2.0 * PI)).toFloat())

    /** The rings draw themselves one after another, outside in. */
    fun ringDrawn(ring: Int): Float = enter(260 + ring * 170, 900, WelcomeInOutCubic)

    /** The three inner rings drift a few degrees around their middle, each a little later than the one outside it. */
    fun ringTurn(ring: Int): Float = if (reduced) 0f else
        sin(((liveSeconds() - ring * 0.35f).coerceAtLeast(0f)) * (2.0 * PI / 9.0)).toFloat() * 2.5f * ring

    private fun liveSeconds(): Float = (seconds - 2.2f).coerceAtLeast(0f)
}

@Composable
internal fun rememberWelcomeMotion(reduced: Boolean): WelcomeMotion {
    val motion = remember(reduced) { WelcomeMotion(reduced) }
    LaunchedEffect(motion) { motion.run() }
    return motion
}

internal fun Modifier.welcomeReveal(
    motion: WelcomeMotion,
    start: Int,
    duration: Int,
    rise: Dp,
    exitOrder: Int,
    easing: Easing = WelcomeOutCubic,
): Modifier = graphicsLayer {
    val entered = motion.enter(start, duration, easing)
    val leaving = motion.leave(exitOrder)
    alpha = entered * (1f - leaving)
    translationY = rise.toPx() * (1f - entered) + 16f * density * leaving
}
