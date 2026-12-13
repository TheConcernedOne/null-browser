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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zen.browser.model.Tab
import app.zen.browser.ui.settings.SettingsActivity

/**
 * Motion for the sidebar. This is a mobile-oriented approximation of Zen's sidebar easing
 * (a quick start and a long, soft settle), not a measured 1:1 copy of the desktop values.
 */
private const val SELECT_ALL_GRACE_MS = 250L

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

/** Top bar with history controls, address field, overflow menu and load progress. */
@Composable
fun ZenToolbar(
    viewModel: MainViewModel,
    currentTab: Tab?,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    progress: Int,
    loadFailed: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onUrlClick: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pageUrl = currentTab?.url.orEmpty().takeUnless { it == "about:blank" }.orEmpty()
    var address by remember(currentTab?.id, currentTab?.url) {
        mutableStateOf(TextFieldValue(pageUrl))
    }
    val enginePref by viewModel.searchEngine.observeAsState()
    val template by viewModel.searchCustomTemplate.observeAsState()
    val engine = SearchEngine.fromPref(enginePref)
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val intent = classifyAddressInput(address.text, engine, template)
    val shownEngine = (intent as? AddressIntent.Search)?.engine ?: engine
    // The hint is for typing: hide it while the field shows the loaded page's own URL or isn't focused.
    var focused by remember { mutableStateOf(false) }
    // The tap that focuses the field places the caret just after focus lands and would undo select-all.
    // For a moment after focus, selection-only changes are therefore forced back to "select all".
    var selectAllPending by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (focused) {
            selectAllPending = true
            address = address.copy(selection = TextRange(0, address.text.length))
            delay(SELECT_ALL_GRACE_MS)
            selectAllPending = false
        } else {
            selectAllPending = false
            if (address.text.isEmpty()) address = TextFieldValue(pageUrl)
        }
    }
    val editing = focused && address.text.trim() != currentTab?.url.orEmpty()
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
                BasicTextField(
                    value = address,
                    onValueChange = { new ->
                        val selectionOnly = new.text == address.text
                        address = if (selectAllPending && selectionOnly) {
                            new.copy(selection = TextRange(0, new.text.length))
                        } else {
                            new
                        }
                    },
                    modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val result = resolveAddressInput(address.text, engine, template)
                        if (result != null) {
                            keyboard?.hide()
                            focusManager.clearFocus()
                            onUrlClick(result)
                        }
                    }),
                    decorationBox = { innerTextField ->
                        AddressPill(
                            pageUrl = pageUrl,
                            text = address.text,
                            focused = focused,
                            placeholder = "Search ${shownEngine.label} or enter address",
                            isLoading = isLoading,
                            loadFailed = loadFailed,
                            onClear = { address = TextFieldValue() },
                            onReload = onReload,
                            onStop = onStop,
                            innerTextField = innerTextField
                        )
                    }
                )
                ToolbarMenu(onNewTab)
            }
            AnimatedVisibility(
                visible = isLoading,
                enter = fadeIn(ZenMotion.tab()),
                exit = fadeOut(tween(ZenMotion.TabExitMs, easing = ZenMotion.Settle))
            ) {
                // 0 means "started, nothing reported yet" (cold start, DNS, connect): show motion, not an empty track.
                if (progress <= 0) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                } else {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(2.dp)
                    )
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
private fun AddressPill(
    pageUrl: String,
    text: String,
    focused: Boolean,
    placeholder: String,
    isLoading: Boolean,
    loadFailed: Boolean,
    onClear: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    innerTextField: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val idle = !focused && (text == pageUrl || text.isEmpty())
    val showingPage = pageUrl.isNotEmpty() && (idle || text == pageUrl)
    // A page that failed to load was never secured, so it gets a warning instead of a lock.
    val failed = showingPage && loadFailed
    val secure = showingPage && !loadFailed && isSecureUrl(pageUrl)

    Surface(
        // The field's decoration keeps a 48dp touch target around the 40dp pill.
        modifier = Modifier.padding(vertical = 4.dp).height(40.dp),
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    failed -> Icons.Default.Warning
                    secure -> Icons.Default.Lock
                    showingPage -> Icons.Default.Info
                    else -> Icons.Default.Search
                },
                contentDescription = when {
                    failed -> "Page failed to load"
                    secure -> "HTTPS"
                    showingPage -> "Not HTTPS"
                    else -> null
                },
                tint = when {
                    failed -> colors.error
                    secure -> colors.primary
                    else -> colors.onSurfaceVariant
                },
                modifier = Modifier.padding(end = 8.dp).size(18.dp)
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                // Keep the full URL in the editor, including while the host is visible.
                Box(Modifier.alpha(if (idle) 0f else 1f)) { innerTextField() }
                if (idle || text.isEmpty()) {
                    val host = if (idle) displayHost(pageUrl) else ""
                    Text(
                        text = host.ifEmpty { placeholder },
                        color = if (host.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (focused && text.isNotEmpty()) {
                IconButton(onClick = onClear, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Clear address")
                }
            } else if (!focused && pageUrl.isNotEmpty()) {
                IconButton(onClick = if (isLoading) onStop else onReload, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                        contentDescription = if (isLoading) "Stop loading" else "Reload"
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarMenu(onNewTab: () -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("New tab") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                    expanded = false
                    onNewTab()
                }
            )
            DropdownMenuItem(
                text = { Text("Settings") },
                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                onClick = {
                    expanded = false
                    context.startActivity(Intent(context, SettingsActivity::class.java))
                }
            )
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

