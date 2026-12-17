/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.zen.browser.ui.theme.ZenTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@Composable
internal fun WelcomeAurora(motion: WelcomeMotion, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val chrome = ZenTheme.chrome
    val dark = colors.background.luminance() < 0.5f
    // Unit gradients can be translated/scaled without rebuilding a shader on every frame.
    val blobs = remember(colors.primary, colors.tertiary, dark) {
        val alpha = if (dark) 0.26f else 0.18f
        listOf(colors.primary, colors.tertiary, lerp(colors.primary, colors.tertiary, 0.35f)).map { color ->
            Brush.radialGradient(
                0f to color.copy(alpha = alpha),
                0.42f to color.copy(alpha = alpha * 0.45f),
                1f to color.copy(alpha = 0f),
                center = Offset.Zero,
                radius = 1f,
            )
        }
    }
    val grain = remember {
        val random = Random(0x5A454E)
        val pixels = IntArray(128 * 128) {
            if (random.nextBoolean()) android.graphics.Color.WHITE else android.graphics.Color.BLACK
        }
        val bitmap = Bitmap.createBitmap(pixels, 128, 128, Bitmap.Config.ARGB_8888).asImageBitmap()
        ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    }
    Canvas(modifier.drawWithCache {
        val ground = chrome.groundBrush(size.height)
        onDrawWithContent {
            drawContent()
            // Rein in additive peaks where blobs overlap; body text still sits on a calm ground.
            if (dark) drawRect(ground, alpha = 0.35f)
            drawRect(grain, alpha = 0.035f)
        }
    }) {
        val t = if (motion.reduced) 0f else motion.seconds
        for (index in 0..2) {
            val period = when (index) { 0 -> 17f; 1 -> 23f; else -> 29f }
            val phase = index * 2.1f
            val x = size.width * (0.2f + index * 0.3f +
                0.16f * sin(t * (2.0 * PI / period) + phase).toFloat())
            val y = size.height * (0.18f + index * 0.29f +
                0.12f * sin(t * (2.0 * PI / period) * 1.37 + phase).toFloat())
            val radius = size.width * (0.68f + index * 0.09f)
            translate(x, y) {
                scale(radius, radius, pivot = Offset.Zero) {
                    drawCircle(blobs[index], radius = 1f, center = Offset.Zero)
                }
            }
        }
    }
}
