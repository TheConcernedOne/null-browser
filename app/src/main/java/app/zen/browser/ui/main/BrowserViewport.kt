/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.zen.browser.gecko.PageSwipe
import app.zen.browser.gecko.ZenGeckoSession
import app.zen.browser.gecko.ZenGeckoView
import app.zen.browser.gecko.toolbarClipping
import app.zen.browser.model.Bookmark
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.zenRaised
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.InfoButton
import app.zen.browser.R
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import app.zen.browser.ui.theme.ZenPrivateColorScheme
import app.zen.browser.ui.theme.ZenSpacing
import org.mozilla.geckoview.GeckoView

/**
 * The page area. One [GeckoView] lives for the whole screen and sessions are swapped into it, so its surface
 * survives tab switches. Until Gecko composites the first frame the SurfaceView would show black, so the view
 * is covered with the theme's surface colour (GeckoView removes the cover on first paint and also uses the
 * colour as the compositor's clear colour).
 */
@Composable
internal fun PageViewport(session: ZenGeckoSession?, modifier: Modifier = Modifier,
    toolbarHeightPx: Int = 0, hiddenPx: () -> Float = { 0f },
    pullEnabled: Boolean = true, androidAutofill: Boolean = false,
    onScroll: (Float, Boolean) -> Unit = { _, _ -> },
    onPageGesture: ((PageSwipe?) -> Unit)? = null,
    onPull: (Float) -> Unit = {}, onRefresh: () -> Unit = {},
) {
    val context = LocalContext.current
    val surface = MaterialTheme.colorScheme.surface.toArgb()
    val geckoView = remember(context) { ZenGeckoView(context) }
    val scroll by rememberUpdatedState(onScroll)
    val pull by rememberUpdatedState(onPull)
    val refresh by rememberUpdatedState(onRefresh)

    AndroidView(factory = { geckoView }, modifier = modifier.fillMaxSize(), update = {
        it.pullEnabled = pullEnabled && session != null
        it.setSystemAutofill(androidAutofill)
        it.onPull = { value -> pull(value) }
        it.onRefresh = { refresh() }
        it.onPageGesture = onPageGesture
    })
    LaunchedEffect(geckoView, toolbarHeightPx, session) {
        geckoView.setDynamicToolbarMaxHeight(toolbarHeightPx)
        snapshotFlow { hiddenPx() }.collect { hidden ->
            // Gecko's dynamic toolbar starts fully shown: clipping is NEGATIVE as it slides away.
            geckoView.setVerticalClipping(toolbarClipping(hidden, toolbarHeightPx))
        }
    }

    DisposableEffect(geckoView, surface) {
        geckoView.coverUntilFirstPaint(surface)
        onDispose { }
    }
    DisposableEffect(geckoView, session) {
        geckoView.cancelPull()
        var lastY = session?.pageScrollY ?: 0
        geckoView.pageAtTop = lastY <= 0
        session?.scrollListener = { y ->
            geckoView.pageAtTop = y <= 0
            if (!geckoView.shouldPinOnScreen()) scroll((y - lastY).toFloat(), y <= 0)
            lastY = y
        }
        if (session != null) {
            session.attachView(geckoView)
        } else if (geckoView.session != null) {
            geckoView.releaseSession()
        }
        onDispose {
            session?.scrollListener = null
            session?.detachView(geckoView)
            geckoView.cancelPull()
        }
    }
    DisposableEffect(geckoView) {
        onDispose { if (geckoView.session != null) geckoView.releaseSession() }
    }
}

/** Shown in place of the page when the tab's content process crashed or was killed by Android. */
@Composable
fun CrashedPage(onReload: () -> Unit, modifier: Modifier = Modifier) {
    PageMessage(
        title = "This tab stopped working",
        body = "Its page process crashed, or Android closed it to free memory.",
        modifier = modifier,
    ) {
        ZenButton(onClick = onReload, main = true) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(ZenSize.iconSmall))
            Text("Reload")
        }
    }
}

@Composable
private fun PageMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(ZenSpacing.xl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.ReportProblem,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(ZenSpacing.l))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(ZenSpacing.s))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(ZenSpacing.xl))
        action()
    }
}

/**
 * New-tab page: the ring mark, Essentials and the tabs you used most recently. The toolbar holds the only address field.
 * No feeds, no suggestions from the network.
 */
/** How far up a message goes: over the toolbar and the Essentials, but never off the top of a short screen. */
internal fun messageLift(toolbar: Int, essentials: Int, screen: Int, message: Int): Int =
    toolbar + essentials.coerceAtMost(screen - message - toolbar).coerceAtLeast(0)

@Composable
fun NewTabPage(
    recentTabs: List<Tab>,
    onOpenTab: (String) -> Unit,
    /** Null while the tabs are still being read. */
    essentials: List<EssentialTile>?,
    editingEssentials: Boolean,
    essentialActions: EssentialActions,
    bottomSpace: Dp,
    thumbAtBottom: Boolean = true,
    /** How much of the bottom the Essentials take, so a message can appear above them. */
    onBottomSection: (Int) -> Unit = {},
    isPrivate: Boolean = false,
    /** Null: no bookmarks, no block. Never shown on the private page. */
    bookmarks: NewTabBookmarksData? = null,
    onOpenBookmark: (String) -> Unit = {},
    onAllBookmarks: () -> Unit = {},
    onBookmarkMenu: (Bookmark) -> Unit = {},
    choice: NewTabChoice = NewTabChoice.ESSENTIALS,
    /** The rows of [NewTabChoice.BOOKMARKS]; null without any bookmark, then the Essentials page shows. */
    bookmarksPage: NewTabBookmarksData? = null,
    /** A private tab that hides behind the passcode. */
    isLocked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shown = if (isPrivate || choice == NewTabChoice.BOOKMARKS && bookmarksPage == null) NewTabChoice.ESSENTIALS else choice
    LaunchedEffect(shown) { if (shown != NewTabChoice.ESSENTIALS) onBottomSection(0) }
    val colors = if (isPrivate) ZenPrivateColorScheme else MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val hasEssentials = !essentials.isNullOrEmpty()
    // With the bookmark block the first screen must fit a 360 x 760dp phone: fewer recent tabs; the rest scrolls.
    val recent = if (isPrivate || shown == NewTabChoice.BOOKMARKS) emptyList() else recentTabs.filterNot { it.isIncognito }
        .let { if (bookmarks != null) it.take(newTabRecentRows(hasEssentials, fontScale)) else it }
    val section: @Composable () -> Unit = {
        if (!isPrivate && shown == NewTabChoice.ESSENTIALS && essentials != null) EssentialsSection(essentials, currentTabId = null, essentialActions, editing = editingEssentials, canAdd = true)
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (isPrivate) {
            // Centred a little above the middle, so the toolbar and keyboard do not crowd it.
            // Scrolls, so a short window or 200% text never cuts the title off.
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(bottom = 72.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Box(Modifier.size(112.dp).zenRaised(RoundedCornerShape(28.dp)), Alignment.Center) {
                    Icon(painterResource(if (isLocked) R.drawable.ic_private_locked else R.drawable.ic_private), contentDescription = null, Modifier.size(64.dp), colors.primary)
                }
                Spacer(Modifier.height(ZenSpacing.xl))
                Text(if (isLocked) "Locked private tab" else "Private tab", style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), color = colors.onSurface,
                    modifier = Modifier.semantics { heading() })
            }
            InfoButton(
                if (isLocked) "Only visible after you type the passcode. Hidden again when you leave the app."
                else "This tab and its history are not saved. Sites and your network can still see you.",
                if (isLocked) "locked private tabs" else "private tabs",
                Modifier.align(Alignment.TopEnd).padding(ZenSpacing.s))
            return@BoxWithConstraints
        }
        if (shown == NewTabChoice.BLANK) {
            Box(Modifier.fillMaxSize().semantics { contentDescription = "Blank page" })
            return@BoxWithConstraints
        }
        // With the toolbar at the bottom, Essentials sit right above it, where the thumb already is. A page that is
        // taller than the screen starts at that end.
        // Counted from that end, so it also stays there when the tiles arrive or a row is added.
        val scroll = key(thumbAtBottom) { rememberScrollState() }
        // The keyboard cuts the page to a few rows, so a tall Essentials grid overflows. Counted from the bottom, that
        // pushes the mark (the first thing on the page) out past the top edge, under the status bar; with the keyboard up
        // the page starts at the top instead and the grid scrolls.
        val fromBottom = thumbAtBottom && shown == NewTabChoice.ESSENTIALS && !WindowInsets.isImeVisible
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(scroll, reverseScrolling = fromBottom)
                .heightIn(min = maxHeight)
                .padding(start = ZenSpacing.l, end = ZenSpacing.l, top = 40.dp, bottom = bottomSpace + ZenSpacing.l),
            verticalArrangement = if (fromBottom) Arrangement.SpaceBetween else Arrangement.Top,
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val markModifier = if (!isPrivate) {
                    val anchor = LocalZenMarkAnchor.current
                    DisposableEffect(anchor) {
                        onDispose { anchor?.bounds = null }
                    }
                    Modifier.onGloballyPositioned { anchor?.bounds = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (anchor?.handoff == true) 0f else 1f }
                } else Modifier
                PocketZenMark(markModifier)
                Spacer(Modifier.height(ZenSpacing.l))
                if (!thumbAtBottom) section()
                if (recent.isNotEmpty()) {
                    SectionHeader("Recent tabs", Modifier.padding(top = ZenSpacing.m))
                    recent.forEach { tab -> TabRow(tab, onClickLabel = "Switch to tab") { onOpenTab(tab.id) } }
                }
                if (shown == NewTabChoice.BOOKMARKS) {
                    if (bookmarksPage != null && bookmarksPage != BookmarksPageLoading) NewTabBookmarkBlock(bookmarksPage, BOOKMARKS_PAGE_ROWS, onOpenBookmark, onAllBookmarks, onBookmarkMenu)
                } else if (bookmarks != null) NewTabBookmarkBlock(bookmarks, newTabBookmarkRows(hasEssentials, fontScale), onOpenBookmark, onAllBookmarks, onBookmarkMenu)
            }
            if (thumbAtBottom) Box(Modifier.onSizeChanged { onBottomSection(it.height) }) { section() }
        }
    }
}

