/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import androidx.compose.ui.input.pointer.pointerInput
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/*
 * Surfaces: depth comes from light, never from an outline (DESIGN.md "Elevation & Depth"). The light sits above, so a
 * raised surface is brighter at the top, catches a thin light on its top edge and drops a soft shadow. A well is pressed
 * in: darker, with its shade at the top. Outlines are only for selection and keyboard focus.
 */
@Immutable
data class ZenSurfaceColors(
    val raisedTop: Color,
    val raisedLow: Color,
    val cardTop: Color,
    val cardLow: Color,
    val sheetTop: Color,
    val sheetLow: Color,
    val well: Color,
    val wellShade: Color,
    val light: Color,
    val accentLight: Color,
    val shadow: Color,
    val glass: Color,
    /** Section labels in capitals: 4.5:1 on the ground and the card. */
    val caption: Color,
) {
    val raised get() = Brush.verticalGradient(listOf(raisedTop, raisedLow))
    val card get() = Brush.verticalGradient(0f to cardTop, 0.4f to cardLow)
    val sheet get() = Brush.verticalGradient(0f to sheetTop, 0.45f to sheetLow)
}

private fun Modifier.topLight(shape: Shape, light: Color) =
    innerShadow(shape, Shadow(radius = 1.dp, color = light, offset = DpOffset(0.dp, 1.dp)))

private fun Modifier.softShadow(shape: Shape, color: Color) =
    dropShadow(shape, Shadow(radius = 16.dp, color = color, spread = (-4).dp, offset = DpOffset(0.dp, 6.dp)))

/** Tiles, tab cards, quiet buttons and groups of settings. */
@Composable
fun Modifier.zenRaised(shape: Shape): Modifier = with(ZenTheme.chrome.surfaces) {
    softShadow(shape, shadow).background(raised, shape).topLight(shape, light)
}

/** A full-page card that holds the app's own content. */
@Composable
fun Modifier.zenCard(shape: Shape): Modifier = with(ZenTheme.chrome.surfaces) { background(card, shape).topLight(shape, light) }

/** Bottom sheets, menus, popovers and prompts. It takes the touches on it, so a page underneath never reacts. */
@Composable
fun Modifier.zenSheet(shape: Shape): Modifier = with(ZenTheme.chrome.surfaces) {
    pointerInput(Unit) {}.softShadow(shape, shadow).background(sheet, shape).topLight(shape, light)
}

/** The address field, search fields and the track of a segmented control. */
@Composable
fun Modifier.zenWell(shape: Shape): Modifier = with(ZenTheme.chrome.surfaces) {
    background(well, shape).innerShadow(shape, Shadow(radius = 5.dp, color = wellShade, offset = DpOffset(0.dp, 2.dp)))
}

/** Top and bottom of a lit accent fill. ZenSurfaceTest guards the contrast of the text on it. */
internal fun accentFill(accent: Color, dark: Boolean): List<Color> =
    if (dark) listOf(lerp(accent, Color.White, 0.28f), lerp(accent, Color.Black, 0.03f))
    else listOf(lerp(accent, Color.White, 0.08f), lerp(accent, Color.Black, 0.08f))

/** The one main action on a screen. */
@Composable
fun Modifier.zenAccentSurface(shape: Shape, accent: Color, dark: Boolean): Modifier = with(ZenTheme.chrome.surfaces) {
    softShadow(shape, shadow).background(Brush.verticalGradient(accentFill(accent, dark)), shape).topLight(shape, accentLight)
}

/** Content that glass can lie over. Only for the app's own content: a live web page cannot be captured this way. */
class GlassSource internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    /** Glass surfaces drawing from this source; the content is only recorded while there is one. */
    internal var users by mutableIntStateOf(0)
}

@Composable
fun rememberGlassSource(): GlassSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassSource(layer) }
}

/** Put this on the scrolling content, which must reach under the glass. */
fun Modifier.glassSource(source: GlassSource): Modifier = onGloballyPositioned { source.origin = it.positionInRoot() }
    .drawWithContent {
        if (source.users == 0) return@drawWithContent drawContent()
        source.layer.record { this@drawWithContent.drawContent() }
        drawLayer(source.layer)
    }

/** Frosted glass over [source]. It takes the touches on it, so nothing scrolled underneath reacts. Android 11 and older cannot blur, so they get the solid sheet colour. */
@Composable
fun Modifier.zenGlass(source: GlassSource, shape: Shape): Modifier {
    val surfaces = ZenTheme.chrome.surfaces
    val shadowed = pointerInput(Unit) {}.softShadow(shape, surfaces.shadow)
    if (Build.VERSION.SDK_INT < 31) return shadowed.background(surfaces.sheetTop, shape)
    DisposableEffect(source) { source.users++; onDispose { source.users-- } }
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    return shadowed.onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
        val radius = 22.dp.toPx()
        blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        val from = source.origin - origin
        blurred.record { translate(from.x, from.y) { drawLayer(source.layer) } }
        val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }
        clipPath(outline) {
            drawLayer(blurred)
            drawRect(surfaces.glass)
        }
    }.topLight(shape, surfaces.light)
}
