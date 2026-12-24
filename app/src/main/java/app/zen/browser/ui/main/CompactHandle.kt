/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.zen.browser.R
import app.zen.browser.ui.theme.ZenPrivateColorScheme
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme

/** Where the 96x48dp touch target sits: the capsule is 20dp above the bottom edge, or 36dp below the top edge (under the cut-out). */
internal fun compactHandlePadding(atBottom: Boolean): Pair<Int, Int> = if (atBottom) 0 to 6 else 22 to 0

/** True while TalkBack (touch exploration) is on; Compact then behaves as Always without changing the stored choice. */
@Composable
fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager }
    var on by remember { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/**
 * The peek handle of Compact mode: tap it, or drag it toward the page centre, to bring the toolbar back.
 * [visible] must be false while a Glance card is open, so the handle neither shows nor takes touches.
 */
@Composable
fun BoxScope.CompactHandle(
    visible: Boolean,
    atBottom: Boolean,
    firstUse: Boolean,
    isPrivate: Boolean,
    onReveal: () -> Unit,
) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, ZenTheme.motion.fast(), label = "compactHandle")
    if (!visible && alpha == 0f) return
    val colors = if (isPrivate) ZenPrivateColorScheme else MaterialTheme.colorScheme
    val (top, bottom) = compactHandlePadding(atBottom)
    val label = stringResource(R.string.compact_handle_label)
    val capsule = if (firstUse) 76.dp to 26.dp else 56.dp to 20.dp
    Box(
        Modifier.align(if (atBottom) Alignment.BottomCenter else Alignment.TopCenter)
            .padding(top = top.dp, bottom = bottom.dp)
            .alpha(alpha)
            .size(96.dp, 48.dp)
            .semantics { contentDescription = label }
            .pointerInput(atBottom, visible) {
                if (!visible) return@pointerInput
                var pulled = 0f
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onVerticalDrag = { _, dy ->
                        pulled += if (atBottom) -dy else dy
                        if (pulled > 24.dp.toPx()) { pulled = Float.NEGATIVE_INFINITY; onReveal() }
                    },
                )
            }
            .then(if (visible) Modifier.clickable(onClickLabel = label, role = Role.Button, onClick = onReveal) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(capsule.first, capsule.second).clip(CircleShape)
                .background(if (firstUse) colors.primary.copy(alpha = 0.9f) else colors.surfaceVariant.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(32.dp, 4.dp).clip(CircleShape).background(if (firstUse) colors.onPrimary else colors.onSurfaceVariant))
        }
        if (firstUse && visible) {
            // One line above (below, for a top toolbar) the handle; any touch or the first reveal clears it.
            Text(
                stringResource(R.string.compact_hint),
                Modifier.align(Alignment.Center).wrapContentWidth(unbounded = true)
                    .offset(y = if (atBottom) (-44).dp else 44.dp)
                    .background(colors.surfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(ZenRadius.m))
                    .padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.xs),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
