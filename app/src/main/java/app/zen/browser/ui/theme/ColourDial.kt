/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/*
 * The colour dial: one to three dots tint the window ground, and the first one sets the accent. Every colour is worked
 * out so that text stays readable: a ground stop keeps its own lightness, and the accent steps until it passes.
 * ZenColourDialTest checks all of it. The private plum never goes through here.
 */

/** A dot on the wheel: [hue] in degrees (0 at the top, clockwise), [strength] is its distance from the centre. */
data class ColourDot(val hue: Float, val strength: Float)

/** The rim is out of range, so no colour gets loud. */
val DotStrength = 0.10f..0.80f
const val MAX_DOTS = 3

private fun wrapHue(degrees: Float) = ((degrees % 360f) + 360f) % 360f

fun colourDot(hue: Float, strength: Float) = ColourDot(wrapHue(hue), strength.coerceIn(DotStrength))

/** "hue:strength;hue:strength". Anything unreadable is dropped, so a bad value can only mean fewer colours. */
fun parseColourDots(stored: String?): List<ColourDot> = stored.orEmpty().split(';').mapNotNull { part ->
    val numbers = part.split(':').map { it.trim().toFloatOrNull()?.takeIf(Float::isFinite) }
    if (numbers.size == 2) colourDot(numbers[0] ?: return@mapNotNull null, numbers[1] ?: return@mapNotNull null) else null
}.take(MAX_DOTS)

fun colourDotsPref(dots: List<ColourDot>): String =
    dots.joinToString(";") { "${it.hue.roundToInt() % 360}:${(it.strength * 100).roundToInt() / 100f}" }

/** Where [dot] sits, from the centre of a wheel with this [radius]. */
internal fun dotOffset(dot: ColourDot, radius: Float): Offset {
    val angle = dot.hue * PI.toFloat() / 180f
    return Offset(sin(angle), -cos(angle)) * (dot.strength * radius)
}

/** The colour under a finger at [offset] from the centre, pulled back into range. */
internal fun dotAt(offset: Offset, radius: Float): ColourDot =
    colourDot(atan2(offset.x, -offset.y) * 180f / PI.toFloat(), hypot(offset.x, offset.y) / radius)

/** The dot whose touch target holds the finger: the nearest one when targets overlap, null when none does. */
internal fun nearestDot(dots: List<ColourDot>, finger: Offset, radius: Float, reach: Float): Int? =
    dots.indices.minByOrNull { (dotOffset(dots[it], radius) - finger).getDistance() }
        ?.takeIf { (dotOffset(dots[it], radius) - finger).getDistance() <= reach }

/** The wheel shows one dot for a quick pick, so there is something to move. */
internal fun ZenAccent.dot(): ColourDot {
    val c = dark.primary
    val high = maxOf(c.red, c.green, c.blue)
    val span = high - minOf(c.red, c.green, c.blue)
    val sixth = when (high) {
        c.red -> (c.green - c.blue) / span
        c.green -> (c.blue - c.red) / span + 2f
        else -> (c.red - c.green) / span + 4f
    }
    return colourDot(sixth * 60f, 0.45f)
}

// Plain sRGB mixing, as the numbers in the spec were measured; Compose's lerp mixes in another space.
private fun mix(from: Color, to: Color, share: Float) = Color(
    from.red + (to.red - from.red) * share, from.green + (to.green - from.green) * share, from.blue + (to.blue - from.blue) * share,
)

private fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return maxOf(x, y) / minOf(x, y)
}

private fun tintStop(stop: Color, dot: ColourDot, dark: Boolean): Color {
    val lightness = (maxOf(stop.red, stop.green, stop.blue) + minOf(stop.red, stop.green, stop.blue)) / 2f
    val target = Color.hsl(dot.hue, 0.55f, lightness + if (dark) 0.07f else -0.04f)
    return mix(stop, target, (if (dark) 0.70f else 0.60f) * (0.25f + 0.75f * dot.strength))
}

/** The three ground stops: one dot colours all of them, two run into each other, three take one each. */
internal fun tintedGround(base: List<Color>, dots: List<ColourDot>, dark: Boolean): List<Color> = when (dots.size) {
    0 -> base
    1 -> base.map { tintStop(it, dots[0], dark) }
    2 -> {
        val top = tintStop(base.first(), dots[0], dark)
        val low = tintStop(base.last(), dots[1], dark)
        listOf(top, mix(top, low, 0.5f), low)
    }
    else -> base.mapIndexed { i, stop -> tintStop(stop, dots[i], dark) }
}

/**
 * The accent for a hue. It is a button fill and also the colour of text buttons, so by day it gets darker until its white
 * label, and the accent itself on [ground], can be read. At night the pale accent always passes.
 */
internal fun dialAccent(hue: Float, ground: List<Color>, dark: Boolean): AccentColors {
    if (dark) return AccentColors(
        Color.hsl(hue, 0.62f, 0.78f), Color.hsl(hue, 0.55f, 0.12f), Color.hsl(hue, 0.45f, 0.28f), Color.hsl(hue, 0.80f, 0.90f),
    )
    val behind = ground + ZenLightChrome.surfaces.raisedLow
    fun passes(accent: Color) = contrast(Color.White, accent) >= 5f &&
        accentFill(accent, dark = false).all { contrast(Color.White, it) >= 4.6f } && behind.all { contrast(accent, it) >= 4.6f }
    val lightness = (36 downTo 10).first { it == 10 || passes(Color.hsl(hue, 0.55f, it / 100f)) } / 100f
    return AccentColors(
        Color.hsl(hue, 0.55f, lightness), Color.White, Color.hsl(hue, 0.90f, 0.90f), Color.hsl(hue, 0.60f, 0.12f),
    )
}

/** The chrome under [dots] and [grain] (0..100). Cards, tiles, sheets and wells keep their colours. */
internal fun ZenChromeColors.withDial(dots: List<ColourDot>, grain: Int, dark: Boolean): ZenChromeColors = copy(
    ground = tintedGround(ground, dots, dark),
    grain = grain.coerceIn(0, 100) / 100f,
    // The untinted grey gets too faint on a coloured ground.
    surfaces = if (dots.isEmpty()) surfaces else surfaces.copy(caption = if (dark) Color(0xFFB3ABB2) else Color(0xFF4F464B)),
)

/** The accent and the text greys that go with a tinted ground. */
internal fun ColorScheme.withDial(dots: List<ColourDot>, dark: Boolean): ColorScheme {
    val hue = dots.firstOrNull()?.hue ?: return this
    fun ground(night: Boolean) = tintedGround((if (night) ZenDarkChrome else ZenLightChrome).ground, dots, night)
    val here = ground(dark)
    val accent = dialAccent(hue, here, dark)
    return accent.applyTo(this, inverse = dialAccent(hue, ground(!dark), !dark).primary).copy(
        background = here[1],
        onSurfaceVariant = if (dark) Color(0xFFC9C1C8) else Color(0xFF4A4146),
        error = if (dark) error else Color(0xFFA31515),
    )
}

/** A quick pick sets the accent as before the dial existed, so it takes the dots away. */
suspend fun PreferencesRepository.saveQuickPick(accent: ZenAccent) {
    update(PrefKeys.PALETTE, accent.pref)
    update(PrefKeys.COLOUR_DOTS, "")
}

/** What the ground shows while a finger moves a dot or the grain: read only when drawing, saved when the finger lifts. */
class GroundPreview(val ground: List<Color>, val grain: Float)

internal var groundPreview: GroundPreview? by mutableStateOf(null)

/** Grain at full strength is still only a light speckle. */
internal const val GRAIN_ALPHA = 0.055f

private var grainTile: Pair<Int, ShaderBrush>? = null

/** A repeating tile of noise, made once. */
internal fun grainBrush(tilePx: Int): ShaderBrush {
    grainTile?.let { (size, brush) -> if (size == tilePx) return brush }
    val random = Random(0x5A454E)
    val pixels = IntArray(tilePx * tilePx) { if (random.nextBoolean()) android.graphics.Color.WHITE else android.graphics.Color.BLACK }
    val bitmap = Bitmap.createBitmap(pixels, tilePx, tilePx, Bitmap.Config.ARGB_8888).asImageBitmap()
    return ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated)).also { grainTile = tilePx to it }
}
