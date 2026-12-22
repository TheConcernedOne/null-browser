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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.zen.browser.ui.main.drawPocketZen
import app.zen.browser.ui.main.drawPocketZenEcho
import kotlinx.coroutines.launch

/** The tile leaves room in its canvas for the breathing and the echoes. */
internal fun welcomeMarkSide(canvas: Float, density: Float): Float = canvas - 36f * density

@Composable
internal fun ZenRings(motion: WelcomeMotion, returning: Boolean, enabled: Boolean, state: WelcomeRingState) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ripples = state.ripples
    Box(
        Modifier.size(216.dp).graphicsLayer {
            alpha = if (motion.flight == null) 1f - motion.leave(0) else 0f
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
                .drawBehind {
                    val side = welcomeMarkSide(size.minDimension, density)
                    if (!motion.reduced) {
                        val echoWidth = 1.4.dp.toPx()
                        fun echo(progress: Float) = drawPocketZenEcho(
                            center, side * (1f + 0.4f * progress), colors.primary, 0.6f * (1f - progress), echoWidth,
                        )
                        // The two recognition echoes use the finite entrance clock, not extra jobs.
                        if (returning) for (index in 0..1) {
                            val start = 970 + index * 220
                            if (motion.entrance.value >= start && motion.entrance.value <= start + 700) echo(motion.enter(start, 700))
                        }
                        for (index in ripples.indices) echo(ripples[index].value)
                    }
                    drawPocketZen(
                        center, side * motion.breath(0f), alpha = motion.enter(120, 420),
                        drawn = { if (returning) 1f else motion.ringDrawn(it) }, turn = motion::ringTurn,
                    )
                },
        ) { /* The draw callback owns the mark and its echoes. */ }
    }
}
