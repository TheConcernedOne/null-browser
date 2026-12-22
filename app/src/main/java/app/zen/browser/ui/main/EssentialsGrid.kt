/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.zen.browser.R
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import kotlinx.coroutines.launch

/*
 * Essentials on screen: one heading and one grid of tiles, the same on the new-tab page, by the address bar and in the
 * tab manager, so a site is always in the same place. The rules are in Essentials.kt.
 */

/** Same limit as the new-tab page's column, so tiles don't stretch on tablets. */
private val MAX_WIDTH = 560.dp
private val TILE_MIN_HEIGHT = 76.dp
private val DISC_SIZE = 40.dp
private val PANEL_MAX_HEIGHT = 300.dp
private val PANEL_FADE = 32.dp
/** Clears the bottom toolbar, so the tile that was tapped usually stays in sight above the menu. */
private val MENU_BOTTOM_SPACE = 72.dp

/** What the tiles can do. [onMenu] opens the tile's menu: a long press anywhere, a tap while editing. */
class EssentialActions(
    val onOpen: (String) -> Unit,
    val onMenu: (String) -> Unit,
    val onEditingChange: (Boolean) -> Unit,
    val onAdd: () -> Unit,
)

/** A quiet heading over a section of a page or list. */
@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    bottomSpace: Dp = ZenSpacing.s,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
            .padding(bottom = if (action == null) bottomSpace else 0.dp),
        verticalAlignment = if (action == null) Alignment.Bottom else Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action?.invoke()
    }
}

/** The heading with its Edit button, and the tiles. [enabled] is false while the tab manager is selecting tabs. */
@Composable
internal fun EssentialsSection(
    tiles: List<EssentialTile>,
    currentTabId: String?,
    actions: EssentialActions,
    modifier: Modifier = Modifier,
    canEdit: Boolean = true,
    editing: Boolean = false,
    canAdd: Boolean = false,
    enabled: Boolean = true,
) {
    Column(modifier.widthIn(max = MAX_WIDTH).fillMaxWidth()) {
        SectionHeader(
            stringResource(R.string.essentials),
            action = if (!canEdit || tiles.isEmpty()) null else {
                {
                    val label = stringResource(if (editing) R.string.essentials_done_label else R.string.essentials_edit_label)
                    // Not a TextButton: that centres its text, and this text has to end where the tiles do.
                    Box(
                        Modifier.offset(x = ZenSpacing.s)
                            .sizeIn(minWidth = ZenSize.touchTarget, minHeight = ZenSize.touchTarget)
                            .clip(RoundedCornerShape(ZenRadius.m))
                            .clickable(enabled = enabled, role = Role.Button) { actions.onEditingChange(!editing) }
                            .semantics { contentDescription = label }
                            .padding(horizontal = ZenSpacing.s),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(
                            stringResource(if (editing) R.string.essentials_done else R.string.essentials_edit),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.alpha(if (enabled) 1f else 0.5f).clearAndSetSemantics { },
                        )
                    }
                }
            },
        )
        if (canAdd && tiles.isEmpty()) Text(
            stringResource(R.string.essentials_hint, MAX_ESSENTIALS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = ZenSpacing.m),
        )
        EssentialsGrid(tiles, currentTabId, editing, enabled, actions, canAdd && !editing && tiles.size < MAX_ESSENTIALS)
    }
}

@Composable
private fun EssentialsGrid(
    tiles: List<EssentialTile>,
    currentTabId: String?,
    editing: Boolean,
    enabled: Boolean,
    actions: EssentialActions,
    addTile: Boolean,
) {
    val columns = essentialColumns(LocalDensity.current.fontScale)
    val motion = ZenTheme.motion
    Layout(
        content = {
            tiles.forEach { tile ->
                key(tile.id) {
                    EssentialTileCard(
                        tile = tile,
                        current = tile.id == currentTabId,
                        editing = editing,
                        enabled = enabled,
                        actions = actions,
                        modifier = if (motion.reduced) Modifier else Modifier.animatePlacement(),
                    )
                }
            }
            if (addTile) AddTile(actions.onAdd)
        },
    ) { children, constraints ->
        val gap = ZenSpacing.s.roundToPx()
        val width = (constraints.maxWidth - gap * (columns - 1)) / columns
        // One height for all, and the leftover pixels go to the gaps: every tile is the same size.
        val height = children.maxOfOrNull { it.maxIntrinsicHeight(width) } ?: 0
        val placeables = children.map { it.measure(Constraints.fixed(width, height)) }
        val rows = (placeables.size + columns - 1) / columns
        layout(constraints.maxWidth, (rows * (height + gap) - gap).coerceAtLeast(0)) {
            placeables.forEachIndexed { i, placeable ->
                val x = (constraints.maxWidth - width) * (i % columns) / (columns - 1)
                placeable.placeRelative(x, i / columns * (height + gap))
            }
        }
    }
}

/** Slides a tile to its new place after a move or removal. The first placement is not animated. */
@Composable
private fun Modifier.animatePlacement(): Modifier {
    val scope = rememberCoroutineScope()
    val spec = ZenTheme.motion.standard<IntOffset>()
    var target by remember { mutableStateOf(IntOffset.Zero) }
    val holder = remember { arrayOfNulls<Animatable<IntOffset, AnimationVector2D>>(1) }
    // onPlaced reports the new place before the offset below is applied, so no frame shows the jump.
    return onPlaced { target = it.positionInParent().round() }.absoluteOffset {
        val animation = holder[0] ?: Animatable(target, IntOffset.VectorConverter).also { holder[0] = it }
        if (animation.targetValue != target) scope.launch { animation.animateTo(target, spec) }
        animation.value - target
    }
}

@Composable
private fun EssentialTileCard(
    tile: EssentialTile,
    current: Boolean,
    editing: Boolean,
    enabled: Boolean,
    actions: EssentialActions,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val chrome = ZenTheme.chrome
    val shape = RoundedCornerShape(ZenRadius.l)
    val spoken = stringResource(
        if (editing) R.string.essentials_tile_edit_label else R.string.essentials_tile_label, tile.title, tile.address,
    )
    Box(
        modifier
            .heightIn(min = TILE_MIN_HEIGHT)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(if (current) chrome.tileStrong else chrome.tile)
            .border(if (current) 2.dp else 1.dp, if (current) colors.primary else chrome.cardEdge, shape)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.essentials_edit),
                onLongClick = { actions.onMenu(tile.id) },
                onClick = { if (editing) actions.onMenu(tile.id) else actions.onOpen(tile.id) },
            )
            .semantics {
                contentDescription = spoken
                if (current) selected = true
            },
    ) {
        TileContent(tile.label, colors.onSurface, Modifier.align(Alignment.Center)) {
            LetterDisc(tile.avatar, Modifier.size(DISC_SIZE), letterSize = 17.dp)
        }
        if (editing) Icon(
            Icons.Default.MoreVert, contentDescription = null, tint = colors.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopEnd).padding(ZenSpacing.xs).size(16.dp),
        )
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(ZenRadius.l)
    val label = stringResource(R.string.essentials_add)
    Box(
        Modifier
            .heightIn(min = TILE_MIN_HEIGHT)
            .clip(shape)
            .border(1.dp, ZenTheme.chrome.cardEdge, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        TileContent(stringResource(R.string.essentials_add_tile), colors.onSurfaceVariant, Modifier.align(Alignment.Center)) {
            Box(Modifier.size(DISC_SIZE), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Add, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(ZenSize.icon))
            }
        }
    }
}

@Composable
private fun TileContent(label: String, color: Color, modifier: Modifier, picture: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = ZenSpacing.xs, vertical = ZenSpacing.s),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZenSpacing.xs),
    ) {
        picture()
        Text(
            label,
            // No tracking: it costs a letter or two at this width.
            style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.sp),
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** The tiles beside the address bar. Scrolls when they don't fit, and fades out only where there is more below. */
@Composable
internal fun EssentialsPanel(tiles: List<EssentialTile>, currentTabId: String?, actions: EssentialActions) {
    val scroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = PANEL_MAX_HEIGHT)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (scroll.canScrollForward) drawRect(
                    Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - PANEL_FADE.toPx()),
                    blendMode = BlendMode.DstIn,
                )
            }
            .verticalScroll(scroll)
            .padding(start = ZenSpacing.m, end = ZenSpacing.m, bottom = ZenSpacing.s),
    ) {
        EssentialsSection(tiles, currentTabId, actions, canEdit = false)
    }
}

/** One tile's menu. It stays open after a move, so a tile can go several places in a row. */
@Composable
internal fun EssentialMenu(
    tile: EssentialTile,
    index: Int,
    count: Int,
    onHome: () -> Unit,
    onMove: (step: Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val moved = stringResource(R.string.essentials_moved, index + 1, count)
        var announced by remember { mutableIntStateOf(index) }
        LaunchedEffect(index) {
            if (index != announced) view.announceForAccessibility(moved)
            announced = index
        }
        Box(
            Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
                .safeDrawingPadding()
                .padding(start = ZenSpacing.xl, end = ZenSpacing.xl, top = ZenSpacing.xl, bottom = MENU_BOTTOM_SPACE),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                shape = RoundedCornerShape(ZenRadius.l),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, ZenTheme.chrome.cardEdge),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = ZenSpacing.s)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(start = ZenSpacing.l, end = ZenSpacing.l, top = ZenSpacing.xs, bottom = ZenSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
                    ) {
                        LetterDisc(tile.avatar)
                        Text(
                            tile.host,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    MenuRow(R.string.essentials_go_home, Icons.Outlined.Home, onClick = onHome)
                    MenuRow(R.string.essentials_move_earlier, Icons.AutoMirrored.Filled.ArrowBack, enabled = index > 0) { onMove(-1) }
                    MenuRow(R.string.essentials_move_later, Icons.AutoMirrored.Filled.ArrowForward, enabled = index < count - 1) { onMove(1) }
                    MenuRow(R.string.essentials_remove, Icons.Default.Close, onClick = onRemove)
                }
            }
        }
    }
}

@Composable
private fun MenuRow(label: Int, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = ZenSpacing.l),
    )
}

/** Picks an open tab for the Add tile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEssentialSheet(tabs: List<Tab>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        LazyColumn(contentPadding = PaddingValues(bottom = ZenSpacing.xl)) {
            item {
                Column(Modifier.padding(start = ZenSpacing.xl, end = ZenSpacing.xl, bottom = ZenSpacing.s)) {
                    Text(
                        stringResource(R.string.essentials_add),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(if (tabs.isEmpty()) R.string.essentials_no_tabs else R.string.essentials_choose_tab),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = ZenSpacing.xs),
                    )
                }
            }
            items(tabs, key = { it.id }) { tab -> TabRow(tab, sidePadding = ZenSpacing.xl) { onPick(tab.id) } }
        }
    }
}

/** An open tab as a plain row: letter, title and host. */
@Composable
internal fun TabRow(tab: Tab, sidePadding: Dp = 0.dp, onClickLabel: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = sidePadding, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabAvatar(tab, selected = false)
        Spacer(Modifier.size(ZenSpacing.m))
        Column(Modifier.weight(1f)) {
            Text(tab.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                displayHost(tab.url),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
