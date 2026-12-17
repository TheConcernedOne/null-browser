/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun ZenRings(motion: WelcomeMotion, returning: Boolean, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ripples = remember { mutableStateListOf<Animatable<Float, AnimationVector1D>>() }
    Box(
        Modifier.size(216.dp).graphicsLayer {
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
                    // Crop the adaptive icon's empty 108-unit inset; preserve all ring/stroke ratios.
                    val unit = (size.minDimension - 12.dp.toPx()) / 54f
                    val radii = floatArrayOf(27f * unit, 18f * unit, 9.5f * unit)
                    val strokes = arrayOf(
                        Stroke(3.2f * unit, cap = StrokeCap.Round),
                        Stroke(2.4f * unit, cap = StrokeCap.Round),
                        Stroke(2f * unit, cap = StrokeCap.Round),
                    )
                    val ringColors = arrayOf(colors.primary, colors.onBackground, colors.onBackground)
                    val alphas = floatArrayOf(1f, 0.75f, 0.45f)
                    val starts = intArrayOf(160, 300, 420)
                    val phases = floatArrayOf(0f, 0.35f, 0.7f)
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
                        for (index in 0..2) {
                            val radius = radii[index] * motion.breath(phases[index])
                            val sweep = if (returning) 360f else
                                360f * motion.enter(starts[index], 900, WelcomeInOutCubic)
                            val opacity = if (returning && !motion.reduced) 0.6f + 0.4f * recognition
                                else motion.enter(starts[index], 360)
                            if (sweep > 0f) drawArc(
                                color = if (index == 0) lerp(ringColors[index], bright, flash) else ringColors[index],
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2f, radius * 2f),
                                alpha = alphas[index] * if (index == 0) maxOf(opacity, flash) else opacity,
                                style = strokes[index],
                            )
                        }
                        if (!motion.reduced) {
                            val radius = radii[0] * motion.breath(0f)
                            rotate((motion.seconds - 2.2f).coerceAtLeast(0f) * 40f - 90f) {
                                drawArc(
                                    brush = orbit, startAngle = 322f, sweepAngle = 38f, useCenter = false,
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = Size(radius * 2f, radius * 2f),
                                    alpha = motion.enter(1_500, 700), style = strokes[0],
                                )
                            }
                            // The two recognition echoes use the finite entrance clock, not extra jobs.
                            if (returning) for (index in 0..1) {
                                val start = 970 + index * 220
                                if (motion.entrance.value >= start && motion.entrance.value <= start + 700) {
                                    val progress = motion.enter(start, 700)
                                    drawCircle(colors.primary, radii[0] * (1f + 1.2f * progress),
                                        alpha = 0.5f * (1f - progress), style = rippleStroke)
                                }
                            }
                            for (index in ripples.indices) {
                                val progress = ripples[index].value
                                drawCircle(colors.primary, radii[0] * (1f + 1.2f * progress),
                                    alpha = 0.5f * (1f - progress), style = rippleStroke)
                            }
                        }
                    }
                },
        ) { /* Cached draw callback owns the mark, orbit and echoes. */ }
    }
}
