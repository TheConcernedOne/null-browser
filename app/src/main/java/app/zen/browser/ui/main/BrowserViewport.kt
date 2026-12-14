package app.zen.browser.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.zen.browser.gecko.ZenGeckoSession
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenSize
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
fun PageViewport(session: ZenGeckoSession?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val surface = MaterialTheme.colorScheme.surface.toArgb()
    val geckoView = remember(context) { GeckoView(context) }

    AndroidView(factory = { geckoView }, modifier = modifier.fillMaxSize())

    DisposableEffect(geckoView, surface) {
        geckoView.coverUntilFirstPaint(surface)
        onDispose { }
    }
    DisposableEffect(geckoView, session) {
        if (session != null) {
            session.attachView(geckoView)
        } else if (geckoView.session != null) {
            geckoView.releaseSession()
        }
        onDispose { }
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
        Button(onClick = onReload) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(ZenSize.iconSmall))
            Spacer(Modifier.size(ZenSpacing.s))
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
 * New-tab page: a search entry and the tabs you used most recently.
 * No feeds, no suggestions from the network.
 */
@Composable
fun NewTabPage(
    recentTabs: List<Tab>,
    engineLabel: String,
    onSearch: () -> Unit,
    onOpenTab: (String) -> Unit,
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = if (isPrivate) ZenPrivateColorScheme else MaterialTheme.colorScheme
    val recent = if (isPrivate) emptyList() else recentTabs.filterNot { it.isIncognito }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZenSpacing.xl, vertical = ZenSpacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(ZenSpacing.xxl))
            if (!isPrivate) ZenMark()
            Spacer(Modifier.height(ZenSpacing.l))
            Spacer(Modifier.height(ZenSpacing.xl))
            Surface(
                onClick = onSearch,
                shape = MaterialTheme.shapes.extraLarge,
                color = colors.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = colors.onSurfaceVariant)
                    Spacer(Modifier.size(ZenSpacing.m))
                    Text(
                        "Search $engineLabel or enter address",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(ZenSpacing.xxl))
            if (isPrivate) {
                Text(
                    "Private tab: Zen won't save history or this tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else if (recent.isNotEmpty()) {
                Text(
                    "Recent tabs",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = ZenSpacing.s)
                        .semantics { heading() },
                )
                recent.forEach { tab ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = ZenSize.touchTarget)
                            .clickable(role = Role.Button, onClickLabel = "Switch to tab") { onOpenTab(tab.id) }
                            .padding(vertical = ZenSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TabAvatar(tab, selected = false)
                        Spacer(Modifier.size(ZenSpacing.m))
                        Column(Modifier.weight(1f)) {
                            Text(tab.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                displayHost(tab.url),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Text(
                    "Nothing open here yet. Search or type an address to start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** A quiet brand mark: a soft ring, not a logo copy. */
@Composable
private fun ZenMark() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(colors.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .background(colors.primary, CircleShape)
        )
    }
}


