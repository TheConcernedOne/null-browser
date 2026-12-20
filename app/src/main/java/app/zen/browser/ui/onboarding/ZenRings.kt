/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun ZenRings(motion: WelcomeMotion, returning: Boolean, enabled: Boolean, state: WelcomeRingState) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ripples = state.ripples
    Box(
        Modifier.size(216.dp).graphicsLayer {
            alpha = if (motion.flight == null) 1f else 0f
            val arrival = motion.enter(120, 850, WelcomeOutExpo)
            val zoom = (1.18f - 0.18f * arrival) * motion.heroExpansion()
            scaleX = zoom
            scaleY = zoom
            rotationZ = 6f * (1f - arrival)
            translationX = motion.cameraX() * density
            translationY = motion.cameraY() * density
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier.size(168.dp)
                .onGloballyPositioned { state.coordinates = it }
                .pointerInput(motion.reduced, enabled) {
                    if (!motion.reduced && enabled) detectTapGestures {
                        runCatching {
                            haptics.performHapticFeedback(
                                if (Build.VERSION.SDK_INT >= 27) HapticFeedbackType.TextHandleMove
                                else HapticFeedbackType.LongPress,
                            )
                        }
                        val ripple = Animatable(0f)
                        ripples.add(ripple)
                        scope.launch {
                            try { ripple.animateTo(1f, tween(700, easing = WelcomeOutCubic)) }
                            finally { ripples.remove(ripple) }
                        }
                    }
                }
                .clearAndSetSemantics { }
                .drawWithCache {
                    // Crop the adaptive icon's empty 108-unit inset; the empty-set mark spans 66 units
                    // (circle radius 21, slash corners on the circle's bounding square).
                    val unit = (size.minDimension - 12.dp.toPx()) / 66f
                    val circleRadius = 21f * unit
                    val markStroke = Stroke(5f * unit, cap = StrokeCap.Round)
                    val starts = intArrayOf(160, 420)
                    val phases = floatArrayOf(0f, 0.35f)
                    val bright = lerp(colors.primary, Color.White, 0.55f)
                    val orbit = Brush.sweepGradient(
                        0f to bright.copy(alpha = 0f),
                        0.894f to bright.copy(alpha = 0f),
                        0.95f to bright.copy(alpha = 0.25f),
                        1f to bright,
                        center = Offset(size.width / 2f, size.height / 2f),
                    )
                    val rippleStroke = Stroke(1.4.dp.toPx())
                    onDrawBehind {
                        val recognition = motion.enter(970, 700)
                        val flash = if (returning && !motion.reduced) {
                            motion.enter(970, 160) * (1f - motion.enter(1_130, 540))
                        } else 0f
                        fun opacityAt(index: Int) = if (returning && !motion.reduced) 0.6f + 0.4f * recognition
                            else motion.enter(starts[index], 360)
                        val radius = circleRadius * motion.breath(phases[0])
                        val circleSweep = if (returning) 360f else
                            360f * motion.enter(starts[0], 900, WelcomeInOutCubic)
                        if (circleSweep > 0f) drawArc(
                            color = lerp(colors.primary, bright, flash),
                            startAngle = -90f,
                            sweepAngle = circleSweep,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            alpha = maxOf(opacityAt(0), flash),
                            style = markStroke,
                        )
                        // The slash is drawn from lower left to upper right.
                        val reach = circleRadius * motion.breath(phases[1])
                        val slashFrom = Offset(center.x - reach, center.y + reach)
                        val slashTo = Offset(center.x + reach, center.y - reach)
                        val slashProgress = if (returning) 1f else motion.enter(starts[1], 700, WelcomeInOutCubic)
                        if (slashProgress > 0f) drawLine(
                            color = colors.onBackground,
                            start = slashFrom,
                            end = androidx.compose.ui.geometry.lerp(slashFrom, slashTo, slashProgress),
                            strokeWidth = markStroke.width,
                            cap = StrokeCap.Round,
                            alpha = opacityAt(1),
                        )
                        if (!motion.reduced) {
                            val radius = circleRadius * motion.breath(0f)
                            rotate((motion.seconds - 2.2f).coerceAtLeast(0f) * 40f - 90f) {
                                drawArc(
                                    brush = orbit, startAngle = 322f, sweepAngle = 38f, useCenter = false,
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = Size(radius * 2f, radius * 2f),
                                    alpha = motion.enter(1_500, 700), style = markStroke,
                                )
                            }
                            // The two recognition echoes use the finite entrance clock, not extra jobs.
                            if (returning) for (index in 0..1) {
                                val start = 970 + index * 220
                                if (motion.entrance.value >= start && motion.entrance.value <= start + 700) {
                                    val progress = motion.enter(start, 700)
                                    drawCircle(colors.primary, circleRadius * (1f + 1.2f * progress),
                                        alpha = 0.5f * (1f - progress), style = rippleStroke)
                                }
                            }
                            for (index in ripples.indices) {
                                val progress = ripples[index].value
                                drawCircle(colors.primary, circleRadius * (1f + 1.2f * progress),
                                    alpha = 0.5f * (1f - progress), style = rippleStroke)
                            }
                        }
                    }
                },
        ) { /* Cached draw callback owns the mark, orbit and echoes. */ }
    }
}
