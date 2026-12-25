/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import java.util.Locale

/** A pressed control sinks a little. Pair it with the click modifier's interaction source. */
@Composable
fun Modifier.zenPress(interactions: InteractionSource): Modifier {
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !ZenTheme.motion.reduced) 0.975f else 1f, ZenTheme.motion.fast(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** [main] is the lit accent button: at most one on a screen. All other buttons stay quiet. */
@Composable
fun ZenButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    main: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(ZenRadius.l),
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val surface = if (main) Modifier.zenAccentSurface(shape, colors.primary, colors.surface.luminance() < 0.5f) else Modifier.zenRaised(shape)
    Row(
        modifier.zenPress(interactions).alpha(if (enabled) 1f else 0.45f).then(surface).clip(shape)
            .clickable(interactions, ripple(), enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = ZenSize.touchTarget, minHeight = if (main) 56.dp else ZenSize.touchTarget)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        Arrangement.spacedBy(ZenSpacing.s, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (main) colors.onPrimary else colors.onSurface,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(fontSize = if (main) 16.sp else 14.sp),
        ) { content() }
    }
}

/** Two equal buttons at the end of a sheet or dialog, the lit one on the right. */
@Composable
fun ZenButtonPair(quiet: String, onQuiet: () -> Unit, main: String, onMain: () -> Unit, enabled: Boolean = true, icon: ImageVector? = null) {
    // Large text stacks them, the main action on top; else the taller label sets the height of both.
    if (LocalDensity.current.fontScale > 1.5f) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(ZenSpacing.s)) {
            val cell = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ZenButton(onMain, cell, main = true, enabled = enabled) {
                if (icon != null) Icon(icon, contentDescription = null, Modifier.size(20.dp))
                Text(main, textAlign = TextAlign.Center)
            }
            ZenButton(onQuiet, cell) { Text(quiet, textAlign = TextAlign.Center, fontSize = 16.sp) }
        }
        return
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(ZenSpacing.s)) {
        val cell = Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp)
        ZenButton(onQuiet, cell) { Text(quiet, textAlign = TextAlign.Center, fontSize = 16.sp) }
        ZenButton(onMain, cell, main = true, enabled = enabled) {
            if (icon != null) Icon(icon, contentDescription = null, Modifier.size(20.dp))
            Text(main, textAlign = TextAlign.Center)
        }
    }
}

/** Thumb gradient: white, except on a lit dark-mode track, where white would vanish into the pale accent. */
internal fun switchThumb(checked: Boolean, dark: Boolean, onPrimary: Color): List<Color> =
    if (checked && dark) listOf(onPrimary, onPrimary) else listOf(Color.White, Color(0xFFD9D2D6))

/** A tactile switch, 52x32dp. The row around it owns the click and the semantics, so it takes no callback. */
@Composable
fun ZenSwitch(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val x by animateDpAsState(if (checked) 24.dp else 4.dp, ZenTheme.motion.fast(), label = "switch")
    val track = if (checked) {
        Modifier.background(Brush.verticalGradient(accentFill(colors.primary, colors.surface.luminance() < 0.5f).reversed()), CircleShape)
            .innerShadow(CircleShape, Shadow(radius = 5.dp, color = Color(0x593C1905), offset = DpOffset(0.dp, 2.dp)))
    } else {
        Modifier.zenWell(CircleShape).selectionRing(colors.outline, CircleShape, 1.5.dp)
    }
    Box(modifier.alpha(if (enabled) 1f else 0.45f).size(52.dp, 32.dp).then(track)) {
        Box(
            Modifier.offset(x, 4.dp).size(24.dp).zenRaised(CircleShape)
                .background(Brush.verticalGradient(switchThumb(checked, colors.surface.luminance() < 0.5f, colors.onPrimary)), CircleShape),
        )
    }
}

/** The one permitted outline: what is selected or current, or the edge of a control that needs 3:1. */
fun Modifier.selectionRing(color: Color, shape: Shape, width: Dp = 2.dp): Modifier = border(width, color, shape)

/** The chosen segment is told apart by a raised tile on a darker track and by a heavier label, never by a line. */
internal fun segmentWeight(chosen: Boolean) = if (chosen) FontWeight.Bold else FontWeight.Medium

/**
 * Two to four choices in a pressed-in track, the chosen one raised. Each label keeps at least 12dp to the tile edge on both sides:
 * segments are sized by label and stack vertically when they no longer fit on one line. [columns] below the option count
 * wraps longer names onto equal-width rows instead; [adaptive] = false keeps equal thirds for tight bars (the tab tray).
 */
@Composable
fun <T> ZenSegmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    columns: Int = options.size,
    adaptive: Boolean = true,
    label: @Composable RowScope.(T) -> Unit,
) {
    @Composable
    fun Cell(option: T, cellModifier: Modifier, pad: Dp) {
        val colors = MaterialTheme.colorScheme
        val shape = RoundedCornerShape(ZenRadius.m)
        val on = option == selected
        Row(
            cellModifier.then(if (on) Modifier.zenRaised(shape) else Modifier).clip(shape)
                .selectable(on, enabled, Role.RadioButton) { onSelect(option) }
                .heightIn(min = ZenSize.touchTarget).padding(horizontal = pad),
            Arrangement.spacedBy(ZenSpacing.s, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides if (on) colors.onSurface else colors.onSurfaceVariant,
                LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(fontWeight = segmentWeight(on)),
            ) { label(option) }
        }
    }
    val well = modifier.zenWell(RoundedCornerShape(ZenRadius.l)).padding(ZenSpacing.xs).selectableGroup()
    if (!adaptive || columns < options.size) {
        Column(well, Arrangement.spacedBy(ZenSpacing.xs)) { options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ZenSpacing.xs)) {
                row.forEach { Cell(it, Modifier.weight(1f), ZenSpacing.s) }
            }
        } }
        return
    }
    val pad = SEGMENT_LABEL_PADDING_DP.dp
    SubcomposeLayout(well.fillMaxWidth()) { constraints ->
        val gap = ZenSpacing.xs.roundToPx()
        // Probe each cell alone, without padding, to learn how wide its label wants to be.
        val probes = options.mapIndexed { i, o ->
            subcompose("probe$i") { Cell(o, Modifier, 0.dp) }.first().measure(Constraints()).width
        }
        val widths = segmentWidths(probes, constraints.maxWidth, gap, pad.roundToPx())
        val cells = options.mapIndexed { i, o ->
            val w = widths?.get(i) ?: constraints.maxWidth
            subcompose(i) { Cell(o, Modifier, pad) }.first().measure(Constraints(minWidth = w, maxWidth = w))
        }
        if (widths != null) {
            layout(constraints.maxWidth, cells.maxOf { it.height }) {
                var x = 0
                cells.forEach { it.placeRelative(x, 0); x += it.width + gap }
            }
        } else {
            layout(constraints.maxWidth, cells.sumOf { it.height } + gap * (cells.size - 1)) {
                var y = 0
                cells.forEach { it.placeRelative(0, y); y += it.height + gap }
            }
        }
    }
}

/** Every text field: a pressed-in well instead of an outline. The error colour shows on the label and supporting text. */
@Composable
fun ZenTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val shape = RoundedCornerShape(ZenRadius.l)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val ring = when {
        isError -> Modifier.selectionRing(MaterialTheme.colorScheme.error, shape)
        focused -> Modifier.selectionRing(MaterialTheme.colorScheme.primary, shape)
        else -> Modifier
    }
    Column(modifier) {
        TextField(
            value, onValueChange, Modifier.fillMaxWidth().zenWell(shape).then(ring),
            enabled = enabled, singleLine = singleLine, isError = isError, shape = shape,
            label = label?.let { { Text(it) } }, placeholder = placeholder?.let { { Text(it) } },
            leadingIcon = leadingIcon, trailingIcon = trailingIcon,
            visualTransformation = visualTransformation, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            interactionSource = interactions,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent, errorContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
            ),
        )
        if (supportingText != null) {
            Box(Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.xs)) {
                CompositionLocalProvider(
                    LocalContentColor provides if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    LocalTextStyle provides MaterialTheme.typography.bodySmall,
                ) { supportingText() }
            }
        }
    }
}

/** A muted section heading in capitals; TalkBack gets the normal spelling. [info] adds an (i) with one short line. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, info: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(Locale.getDefault()),
            Modifier.weight(1f).semantics {
                heading()
                contentDescription = text
            },
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.07.em),
            color = ZenTheme.chrome.surfaces.caption,
        )
        if (info != null) InfoButton(info, text)
        trailing()
    }
}

/** An (i) that opens one short line. For help only: values, errors and warnings stay visible on the screen. */
@Composable
fun InfoButton(text: String, about: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton({ open = !open }) {
            Icon(Icons.Outlined.Info, "About $about", Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) {
            Popup(AboveAnchor, onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
                Text(
                    text,
                    Modifier.padding(ZenSpacing.l).widthIn(max = 260.dp).zenSheet(RoundedCornerShape(ZenRadius.m))
                        .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** Above the anchor and centred on it, kept on the screen; below it when there is no room above. */
private object AboveAnchor : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val above = anchorBounds.top - popupContentSize.height
        return IntOffset(
            (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            if (above >= 0) above else anchorBounds.bottom,
        )
    }
}

/** Every bottom sheet: a solid lit surface, because it often lies over a live web page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val surfaces = ZenTheme.chrome.surfaces
    ModalBottomSheet(
        onDismissRequest, modifier, sheetState,
        shape = shape,
        containerColor = surfaces.sheetLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        // The handle stays in its slot: Material adds the TalkBack actions (dismiss, expand, collapse) there. The light
        // falls from it down over the top of the sheet, under the content.
        dragHandle = {
            Box(
                Modifier.fillMaxWidth().drawBehind {
                    val depth = 240.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(surfaces.sheetTop, surfaces.sheetLow), endY = depth), size = Size(size.width, depth))
                }.innerShadow(shape, Shadow(radius = 1.dp, color = surfaces.light, offset = DpOffset(0.dp, 1.dp))).padding(vertical = ZenSpacing.m),
                Alignment.Center,
            ) {
                Box(Modifier.size(32.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), CircleShape))
            }
        },
        content = content,
    )
}

/** Every small pop-up menu. */
@Composable
fun ZenMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded, onDismissRequest, modifier,
        shape = RoundedCornerShape(ZenRadius.l), containerColor = ZenTheme.chrome.surfaces.sheetTop, tonalElevation = 0.dp, content = content,
    )
}

/** Every short message at the bottom of a screen: the same lit surface as sheets and menus. */
@Composable
fun ZenSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { message ->
        Snackbar(
            message,
            shape = RoundedCornerShape(ZenRadius.l),
            containerColor = ZenTheme.chrome.surfaces.sheetTop,
            contentColor = MaterialTheme.colorScheme.onSurface,
            actionColor = MaterialTheme.colorScheme.primary,
            dismissActionContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
