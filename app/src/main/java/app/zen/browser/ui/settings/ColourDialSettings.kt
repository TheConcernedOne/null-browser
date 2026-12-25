/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.zen.browser.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.center
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.ui.theme.AccentSwatches
import app.zen.browser.ui.theme.ColourDot
import app.zen.browser.ui.theme.DotStrength
import app.zen.browser.ui.theme.GroundPreview
import app.zen.browser.ui.theme.MAX_DOTS
import app.zen.browser.ui.theme.ZenAccent
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenDarkChrome
import app.zen.browser.ui.theme.ZenLightChrome
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.colourDot
import app.zen.browser.ui.theme.colourDotsPref
import app.zen.browser.ui.theme.dot
import app.zen.browser.ui.theme.dotAt
import app.zen.browser.ui.theme.dotOffset
import app.zen.browser.ui.theme.groundPreview
import app.zen.browser.ui.theme.nearestDot
import app.zen.browser.ui.theme.parseColourDots
import app.zen.browser.ui.theme.selectionRing
import app.zen.browser.ui.theme.tintedGround
import app.zen.browser.ui.theme.zenAccentSurface
import app.zen.browser.ui.theme.zenRaised
import app.zen.browser.ui.theme.zenWell
import kotlin.math.roundToInt

private val WheelSize = 172.dp
private val WheelRim = 8.dp

/** "1 colour", "2 colours", "3 colours": a quick pick counts as one. */
internal fun colourCount(stored: String): String =
    parseColourDots(stored).size.coerceAtLeast(1).let { if (it == 1) "1 colour" else "$it colours" }

private fun ColourDot.fill() = Color.hsl(hue, 0.62f, 0.56f)

/** Settings > Appearance > Colour dial. The page's own ground is the live preview; it is saved when the finger lifts. */
@Composable
internal fun ColourDialSettings(viewModel: SettingsViewModel) {
    val stored by viewModel.colourDots.collectAsStateWithLifecycle()
    val storedGrain by viewModel.colourGrain.collectAsStateWithLifecycle()
    val accent = ZenAccent.fromPref(viewModel.accent.collectAsStateWithLifecycle().value)
    val savedDots = remember(stored) { parseColourDots(stored) }
    var dots by remember { mutableStateOf(savedDots.ifEmpty { listOf(accent.dot()) }) }
    LaunchedEffect(savedDots, accent) { dots = savedDots.ifEmpty { listOf(accent.dot()) } }
    var grain by remember { mutableIntStateOf(storedGrain) }
    LaunchedEffect(storedGrain) { grain = storedGrain }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val selected = chosen.coerceIn(dots.indices)

    val chrome = ZenTheme.chrome
    val dark = chrome.ground[1].luminance() < 0.5f
    val base = (if (dark) ZenDarkChrome else ZenLightChrome).ground
    // The saved look has arrived, so the preview is no longer needed.
    LaunchedEffect(chrome) { groundPreview = null }
    DisposableEffect(Unit) { onDispose { groundPreview = null } }

    fun move(index: Int, dot: ColourDot) {
        if (index !in dots.indices) return
        dots = dots.toMutableList().also { it[index] = dot }
        groundPreview = GroundPreview(tintedGround(base, dots, dark), grain / 100f)
    }
    fun save() = viewModel.set(PrefKeys.COLOUR_DOTS, colourDotsPref(dots))
    fun nudge(index: Int, hue: Float = 0f, strength: Float = 0f): Boolean {
        val dot = dots.getOrNull(index) ?: return false
        chosen = index
        move(index, colourDot(dot.hue + hue, dot.strength + strength))
        save()
        return true
    }

    Group("Quick picks", info = "Presets set one colour. Move the dots to change them.") {
        QuickPicks(accent.takeIf { savedDots.isEmpty() }, viewModel::pickAccent)
    }
    Group("Colours") {
        Box(Modifier.fillMaxWidth().padding(vertical = ZenSpacing.s), Alignment.Center) {
            ColourWheel(
                dots = { dots }, selected = { chosen.coerceIn(dots.indices) }, dark = dark,
                onSelect = { chosen = it }, onMove = ::move, onDone = { save() },
            )
        }
        // Wraps at large text sizes.
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.s),
            horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center,
        ) {
            Row(Modifier.selectableGroup()) {
                dots.forEachIndexed { index, dot ->
                    val state = "Hue ${dot.hue.roundToInt() % 360} degrees, strength ${(dot.strength * 100).roundToInt()} percent"
                    Box(
                        Modifier.size(ZenSize.touchTarget)
                            .selectable(index == selected, role = Role.RadioButton) { chosen = index }
                            .semantics {
                                contentDescription = "Colour ${index + 1} of ${dots.size}"
                                stateDescription = if (index == selected) "Selected. $state" else state
                                customActions = listOf(
                                    CustomAccessibilityAction("Hue up") { nudge(index, hue = 10f) },
                                    CustomAccessibilityAction("Hue down") { nudge(index, hue = -10f) },
                                    CustomAccessibilityAction("Stronger") { nudge(index, strength = 0.05f) },
                                    CustomAccessibilityAction("Weaker") { nudge(index, strength = -0.05f) },
                                )
                            },
                        Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(32.dp).background(dot.fill(), CircleShape).then(
                                if (index == selected) Modifier.selectionRing(MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier,
                            ),
                        )
                    }
                }
            }
            Row {
                TextButton(
                    onClick = {
                        if (dots.size >= MAX_DOTS) return@TextButton
                        dots = dots + dots.last().let { colourDot(it.hue + 40f, it.strength) }
                        chosen = dots.lastIndex
                        save()
                    },
                    Modifier.heightIn(min = ZenSize.touchTarget), enabled = dots.size < MAX_DOTS,
                ) { Text("Add") }
                TextButton(
                    onClick = {
                        if (dots.size <= 1) return@TextButton
                        dots = dots.filterIndexed { index, _ -> index != selected }
                        chosen = selected.coerceAtMost(dots.lastIndex)
                        save()
                    },
                    Modifier.heightIn(min = ZenSize.touchTarget), enabled = dots.size > 1,
                ) { Text("Remove") }
            }
        }
    }
    Group("Grain") {
        Row(
            Modifier.fillMaxWidth().padding(start = ZenSpacing.l, end = ZenSpacing.l, top = ZenSpacing.s).clearAndSetSemantics { },
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Text("Grain", style = MaterialTheme.typography.bodyLarge)
            Text("$grain%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val slider = remember { SliderState(grain.toFloat(), 19, 0f..100f) }
        LaunchedEffect(grain) { slider.value = grain.toFloat() } // also when the colours are reset
        Slider(
            state = slider,
            onValueChange = {
                slider.value = it
                grain = it.roundToInt()
                // The dots on the wheel may only stand for a quick pick, so the ground comes from the saved ones.
                groundPreview = GroundPreview(chrome.ground, grain / 100f)
            },
            onValueChangeFinished = { viewModel.set(PrefKeys.COLOUR_GRAIN, grain) },
            modifier = Modifier.padding(horizontal = ZenSpacing.l).heightIn(min = ZenSize.touchTarget)
                .semantics { contentDescription = "Grain"; stateDescription = "$grain percent" },
            thumb = { Box(Modifier.size(28.dp).zenRaised(CircleShape).background(Color.White, CircleShape)) },
            track = {
                Box(Modifier.fillMaxWidth().height(10.dp).zenWell(CircleShape), Alignment.CenterStart) {
                    if (grain > 0) Box(
                        Modifier.fillMaxWidth(grain / 100f).fillMaxHeight()
                            .zenAccentSurface(CircleShape, MaterialTheme.colorScheme.primary, dark),
                    )
                }
            },
        )
    }
    ZenButton(
        onClick = {
            viewModel.set(PrefKeys.COLOUR_DOTS, "")
            viewModel.set(PrefKeys.COLOUR_GRAIN, 0)
        },
        Modifier.fillMaxWidth().padding(vertical = ZenSpacing.m).heightIn(min = 56.dp),
    ) { Text("Reset to default") }
}

/** The five accents, spread over the row; none is chosen while the dial sets the colours. */
@Composable
internal fun QuickPicks(selected: ZenAccent?, onPick: (ZenAccent) -> Unit) = AccentSwatches(
    selected, onPick, Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s), disc = 44.dp,
)

/**
 * Angle is the hue, distance from the centre the strength; the shaded rim is out of range. A finger on a dot drags it (the
 * nearest one when two overlap), a tap elsewhere brings the chosen dot there, and any other drag scrolls the page.
 * TalkBack uses the row of dots under the wheel, which offers the same as actions.
 */
@Composable
private fun ColourWheel(
    dots: () -> List<ColourDot>,
    selected: () -> Int,
    dark: Boolean,
    onSelect: (Int) -> Unit,
    onMove: (Int, ColourDot) -> Unit,
    onDone: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val move by rememberUpdatedState(onMove)
    val done by rememberUpdatedState(onDone)
    Box(
        Modifier.size(WheelSize + WheelRim * 2).zenWell(CircleShape).pointerInput(Unit) {
            val radius = WheelSize.toPx() / 2f
            awaitEachGesture {
                val down = awaitFirstDown()
                val centre = size.center.toOffset()
                val hit = nearestDot(dots(), down.position - centre, radius, ZenSize.touchTarget.toPx() / 2f)
                if (hit == null) {
                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                    up.consume()
                    if ((up.position - centre).getDistance() > radius) return@awaitEachGesture
                    move(selected(), dotAt(up.position - centre, radius))
                    done()
                } else {
                    down.consume()
                    onSelect(hit)
                    // Keeps the dot from jumping to the finger when the target was touched off its middle.
                    val grip = dotOffset(dots()[hit], radius) - (down.position - centre)
                    var moved = false
                    drag(down.id) {
                        moved = true
                        move(hit, dotAt(it.position - centre + grip, radius))
                        it.consume()
                    }
                    if (moved) done()
                }
            }
        }.padding(WheelRim),
    ) {
        // Its own layer, so moving a dot does not record the wheel again.
        Box(Modifier.fillMaxSize().graphicsLayer { }.drawWithCache {
            val middle = size.center
            // Sweeps start at three o'clock; hue 0 is at the top.
            val hues = Brush.sweepGradient((0..36).map { Color.hsl((it * 10f + 90f) % 360f, 0.62f, if (dark) 0.52f else 0.58f) }, middle)
            val neutral = if (dark) Color(0xFF8A8588) else Color(0xFFCFC7C2)
            val centre = Brush.radialGradient(0f to neutral, 0.62f to neutral.copy(alpha = 0f), center = middle, radius = size.width / 2f)
            val rim = if (dark) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.55f)
            val rimWidth = size.width / 2f * (1f - DotStrength.endInclusive)
            onDrawBehind {
                drawCircle(hues)
                drawCircle(centre)
                drawCircle(rim, radius = (size.width - rimWidth) / 2f, style = Stroke(rimWidth))
            }
        })
        Box(Modifier.fillMaxSize().drawBehind {
            dots().forEachIndexed { index, dot ->
                val at: Offset = size.center + dotOffset(dot, size.width / 2f)
                drawCircle(Color.Black.copy(alpha = 0.25f), 15.dp.toPx(), at)
                drawCircle(Color.White, 14.dp.toPx(), at)
                drawCircle(dot.fill(), 11.dp.toPx(), at)
                if (index == selected()) drawCircle(ink, 15.dp.toPx(), at, style = Stroke(2.dp.toPx()))
            }
        })
    }
}
