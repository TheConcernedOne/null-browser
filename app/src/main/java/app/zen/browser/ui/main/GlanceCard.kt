/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.zen.browser.gecko.ZenGeckoSession
import app.zen.browser.gecko.ZenGeckoView
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.zenSheet
import kotlin.math.roundToInt

/** Drag on the handle past this to close. */
private val CloseDrag = 96.dp

/**
 * A link in a nearly full-height card over the current tab, which stays visible at the top under a scrim.
 * A solid sheet, not glass: Glass cannot sample a live web page.
 */
@Composable
fun GlanceCard(state: GlanceState, session: ZenGeckoSession?, onClose: () -> Unit, onOpenInTab: () -> Unit) {
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    val motion = ZenTheme.motion
    val close by rememberUpdatedState(onClose)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = "Close Glance", onClick = onClose,
            ),
        )
        AnimatedVisibility(
            shown, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(motion.standard<IntOffset>()) { it } + fadeIn(motion.fast()),
        ) {
            val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            var drag by remember { mutableFloatStateOf(0f) }
            val closeAt = with(LocalDensity.current) { CloseDrag.toPx() }
            Column(
                Modifier.fillMaxWidth().fillMaxHeight(0.92f).semantics { paneTitle = "Glance" }.windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 6.dp).offset { IntOffset(0, drag.roundToInt()) }.zenSheet(shape).clip(shape),
            ) {
                // The handle and title are the drag area.
                Column(
                    Modifier.fillMaxWidth().pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { if (drag > closeAt) close() else drag = 0f },
                            onDragCancel = { drag = 0f },
                        ) { _, delta -> drag = (drag + delta).coerceAtLeast(0f) }
                    }.semantics {
                        contentDescription = "Glance. Swipe down to close"
                        customActions = listOf(CustomAccessibilityAction("Close") { close(); true })
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.padding(top = ZenSpacing.m, bottom = ZenSpacing.s).size(32.dp, 4.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), CircleShape))
                    Row(Modifier.height(32.dp).padding(horizontal = ZenSpacing.l), Arrangement.spacedBy(ZenSpacing.s), Alignment.CenterVertically) {
                        if (state.secure && !state.failed) {
                            Icon(rememberVectorPainter(Icons.Outlined.Lock), contentDescription = "Secure", Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(displayHost(state.url), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = ZenSpacing.s).clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)) {
                    if (session != null) GlancePage(session)
                    if (state.failed) {
                        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(ZenSpacing.xl),
                            Arrangement.spacedBy(ZenSpacing.m, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                            Text("Can't open this page", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                            ZenButton(onClick = { session?.reload() }) { Text("Try again") }
                        }
                    }
                    state.progress?.takeIf { !state.failed }?.let { p ->
                        Box(Modifier.align(Alignment.TopStart).fillMaxWidth(p.coerceIn(3, 100) / 100f).height(3.dp)
                            .background(MaterialTheme.colorScheme.primary))
                    }
                }
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = ZenSpacing.s, end = ZenSpacing.s, top = ZenSpacing.m, bottom = ZenSpacing.s),
                    Arrangement.spacedBy(ZenSpacing.s)) {
                    ZenButton(onClose, Modifier.weight(1f).height(56.dp)) {
                        Icon(rememberVectorPainter(Icons.Outlined.Close), contentDescription = null, Modifier.size(ZenSize.icon))
                        Text("Close")
                    }
                    ZenButton(onOpenInTab, Modifier.weight(1.6f).height(56.dp), main = true) {
                        Icon(rememberVectorPainter(Icons.Outlined.OpenInNew), contentDescription = null, Modifier.size(ZenSize.icon))
                        Text("Open in tab")
                    }
                }
            }
        }
    }
}

@Composable
private fun GlancePage(session: ZenGeckoSession) {
    val surface = MaterialTheme.colorScheme.surface.toArgb()
    val context = LocalContext.current
    val view = remember(context) { ZenGeckoView(context) }
    AndroidView(factory = { view.apply { pullEnabled = false } }, modifier = Modifier.fillMaxSize())
    DisposableEffect(view, surface) { view.coverUntilFirstPaint(surface); onDispose { } }
    DisposableEffect(view, session) {
        session.attachView(view)
        onDispose { session.detachView(view); if (view.session != null) view.releaseSession() }
    }
}
