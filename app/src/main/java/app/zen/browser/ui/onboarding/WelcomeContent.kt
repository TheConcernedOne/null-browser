/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zen.browser.ui.theme.ZenMotionSpec
import app.zen.browser.ui.theme.ZenRadius

/** The name counts as one word, so it gets one accent and never splits over two lines. */
internal const val WelcomeProductName = "Pocket\u00A0Zen"
internal fun welcomeWords(title: String): List<String> =
    title.replace("Pocket Zen", WelcomeProductName).split(' ').filter { it.isNotEmpty() }

internal fun welcomeWordStart(index: Int, accent: Boolean): Int = 700 + index * 70 + if (accent) 160 else 0

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WelcomeTitle(title: String, words: List<String>, accentIndex: Int, motion: WelcomeMotion) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val style = (if (LocalConfiguration.current.screenWidthDp < 360) typography.headlineLarge
        else typography.displaySmall).copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.7).sp)
    val accent = remember(colors.primary, colors.tertiary) {
        Brush.horizontalGradient(listOf(colors.primary, lerp(colors.primary, colors.tertiary, 0.18f)))
    }
    val density = LocalDensity.current.density
    // Quantised, cached blur avoids making native RenderEffects for every animation frame.
    val blurs = remember(density, motion.reduced) {
        List(13) { radius ->
            if (radius == 0 || motion.reduced || Build.VERSION.SDK_INT < 31) null else
                android.graphics.RenderEffect.createBlurEffect(
                    radius * density, radius * density, android.graphics.Shader.TileMode.DECAL,
                ).asComposeRenderEffect()
        }
    }
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = title
            heading()
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        words.forEachIndexed { index, word ->
            val start = welcomeWordStart(index, index == accentIndex && word == WelcomeProductName)
            Text(
                text = word,
                style = if (index == accentIndex) style.copy(brush = accent) else style,
                color = if (index == accentIndex) Color.Unspecified else colors.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.clearAndSetSemantics { }.graphicsLayer {
                    val entered = motion.enter(start, 480, WelcomeOutExpo)
                    val leaving = motion.leave(4)
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = entered * (1f - leaving)
                    translationY = 18.dp.toPx() * (1f - entered) + 16.dp.toPx() * leaving
                    renderEffect = blurs[(12f * (1f - entered)).toInt().coerceIn(0, 12)]
                }.then(
                    if (index == accentIndex) Modifier.welcomeLightSweep(
                        motion, start + 480, 900, 0.22f, BlendMode.SrcAtop,
                    ) else Modifier,
                ),
            )
        }
    }
}

@Composable
internal fun WelcomePrimaryAction(
    label: String,
    enabled: Boolean,
    start: Int,
    motion: WelcomeMotion,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(ZenRadius.pill)
    val interactions = remember { MutableInteractionSource() }
    val gradient = remember(colors.primary, colors.tertiary) {
        Brush.horizontalGradient(listOf(colors.primary, lerp(colors.primary, colors.tertiary, 0.14f)))
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactions,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = colors.onPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = colors.onPrimary.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth().height(56.dp)
            .welcomeReveal(motion, start, 600, 40.dp, 2, WelcomeOutQuint)
            .welcomePressScale(interactions, motion.reduced)
            .clip(shape).background(gradient)
            .welcomeLightSweep(motion, start + 750, 900, 0.12f),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun WelcomeSecondaryAction(
    label: String,
    enabled: Boolean,
    start: Int,
    motion: WelcomeMotion,
    onClick: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactions,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .welcomeReveal(motion, start, 460, 10.dp, 1)
            .welcomePressScale(interactions, motion.reduced),
    ) { Text(label, textAlign = TextAlign.Center) }
}

@Composable
private fun Modifier.welcomePressScale(source: MutableInteractionSource, reduced: Boolean): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.97f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "Welcome press",
    )
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

private fun Modifier.welcomeLightSweep(
    motion: WelcomeMotion,
    start: Int,
    duration: Int,
    alpha: Float,
    blendMode: BlendMode = BlendMode.SrcOver,
): Modifier = drawWithCache {
    val band = size.width * 0.7f
    val brush = Brush.horizontalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = alpha), Color.Transparent), endX = band,
    )
    val bandSize = Size(band, size.height)
    onDrawWithContent {
        drawContent()
        if (!motion.reduced && motion.entrance.value > start && motion.entrance.value < start + duration) {
            val progress = motion.enter(start, duration, ZenMotionSpec.Emphasized)
            translate(left = -band + (size.width + band) * progress) {
                drawRect(brush, topLeft = Offset.Zero, size = bandSize, blendMode = blendMode)
            }
        }
    }
}
