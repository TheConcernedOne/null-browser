package app.zen.browser.ui.main

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zen.browser.model.Tab
import app.zen.browser.ui.settings.SettingsActivity

/**
 * Motion for the sidebar. This is a mobile-oriented approximation of Zen's sidebar easing
 * (a quick start and a long, soft settle), not a measured 1:1 copy of the desktop values.
 */
object ZenMotion {
    val Settle = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1f)
    const val PanelMs = 300
    const val ScrimMs = 240
    const val TabEnterMs = 220
    const val TabExitMs = 180
    const val ColorMs = 160

    fun <T> panel() = tween<T>(PanelMs, easing = Settle)
    fun <T> tab() = tween<T>(TabEnterMs, easing = Settle)
}

/** Narrow always-visible strip: one circle per tab. Tap a circle to switch, swipe right or tap the chevron to expand. */
@Composable
fun SidebarRail(
    pinnedTabs: List<Tab>,
    regularTabs: List<Tab>,
    currentTabId: String?,
    onExpand: () -> Unit,
    onTabClick: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var drag by remember { mutableStateOf(0f) }
    Column(
        modifier = modifier
            .width(56.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = { drag = 0f }
                ) { _, dx ->
                    drag += dx
                    if (drag > 24.dp.toPx()) {
                        drag = Float.NEGATIVE_INFINITY
                        onExpand()
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(onClick = onExpand) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Expand tabs")
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pinnedTabs.forEach { RailDot(it, it.id == currentTabId, onTabClick) }
            if (pinnedTabs.isNotEmpty() && regularTabs.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.width(24.dp))
            }
            regularTabs.forEach { RailDot(it, it.id == currentTabId, onTabClick) }
        }
        IconButton(onClick = onNewTab) {
            Icon(Icons.Default.Add, contentDescription = "New Tab")
        }
    }
}

@Composable
private fun RailDot(tab: Tab, selected: Boolean, onClick: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        if (selected) colors.primary else colors.surfaceContainerHighest,
        tween(ZenMotion.ColorMs, easing = ZenMotion.Settle),
        label = "railDotBg"
    )
    val scale by animateFloatAsState(if (selected) 1f else 0.88f, ZenMotion.tab(), label = "railDotScale")
    Box(
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(bg)
            .clickable { onClick(tab.id) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tab.title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•",
            color = if (selected) colors.onPrimary else colors.onSurface,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp
        )
    }
}

/** Header for the expanded panel; swipe left on the panel (see BrowserScreen) or press the chevron to collapse. */
@Composable
fun SidebarHeader(onCollapse: () -> Unit, tabCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Tabs · $tabCount",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCollapse) {
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Collapse tabs",
                modifier = Modifier.graphicsLayer { rotationZ = 180f }
            )
        }
    }
}

/** Top bar with history controls, new tab, address field, settings and an address hint. */
@Composable
fun ZenToolbar(
    viewModel: MainViewModel,
    currentTab: Tab?,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onUrlClick: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var address by remember(currentTab?.id, currentTab?.url) {
        mutableStateOf(currentTab?.url.orEmpty().takeUnless { it == "about:blank" }.orEmpty())
    }
    val enginePref by viewModel.searchEngine.observeAsState()
    val template by viewModel.searchCustomTemplate.observeAsState()
    val engine = SearchEngine.fromPref(enginePref)
    val keyboard = LocalSoftwareKeyboardController.current
    val intent = classifyAddressInput(address, engine, template)
    val shownEngine = (intent as? AddressIntent.Search)?.engine ?: engine
    // The hint is for typing: hide it while the field shows the loaded page's own URL or isn't focused.
    var focused by remember { mutableStateOf(false) }
    val editing = focused && address.trim() != currentTab?.url.orEmpty()
    // Keep the last meaningful intent so the hint's exit animation doesn't flash empty text.
    var lastIntent by remember { mutableStateOf<AddressIntent>(AddressIntent.Empty) }
    if (intent !is AddressIntent.Empty) lastIntent = intent

    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, enabled = canGoBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                AnimatedVisibility(
                    visible = canGoForward,
                    enter = expandHorizontally(ZenMotion.tab()) + fadeIn(ZenMotion.tab()),
                    exit = shrinkHorizontally(tween(ZenMotion.TabExitMs, easing = ZenMotion.Settle)) +
                        fadeOut(tween(ZenMotion.TabExitMs))
                ) {
                    IconButton(onClick = onForward, enabled = canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                    }
                }
                IconButton(onClick = onNewTab) {
                    Icon(Icons.Default.Add, contentDescription = "New Tab")
                }
                TextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    placeholder = { Text("Search ${shownEngine.label} or enter address", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val result = resolveAddressInput(address, engine, template)
                        if (result != null) {
                            keyboard?.hide()
                            onUrlClick(result)
                        }
                    })
                )
                IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                    Icon(Icons.Default.Menu, contentDescription = "Settings")
                }
            }
            AnimatedVisibility(
                visible = editing && intent !is AddressIntent.Empty,
                enter = expandVertically(ZenMotion.tab()) + fadeIn(ZenMotion.tab()),
                exit = shrinkVertically(tween(ZenMotion.TabExitMs, easing = ZenMotion.Settle)) +
                    fadeOut(tween(ZenMotion.TabExitMs))
            ) {
                AddressHint(lastIntent)
            }
        }
    }
}

@Composable
private fun AddressHint(intent: AddressIntent) {
    val colors = MaterialTheme.colorScheme
    val isSearch = intent is AddressIntent.Search
    val container by animateColorAsState(
        if (isSearch) colors.primaryContainer else colors.tertiaryContainer,
        tween(ZenMotion.ColorMs), label = "hintBg"
    )
    val content = if (isSearch) colors.onPrimaryContainer else colors.onTertiaryContainer
    val text = when (intent) {
        is AddressIntent.Search -> buildString {
            append("SEARCH · ${intent.engine.label}: “${intent.query}”")
            if (intent.fellBack) append("  (custom template invalid, using DuckDuckGo)")
        }
        is AddressIntent.Navigate -> "OPEN · ${intent.url}"
        AddressIntent.Empty -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isSearch) Icons.Default.Search else Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = text,
            color = content,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

