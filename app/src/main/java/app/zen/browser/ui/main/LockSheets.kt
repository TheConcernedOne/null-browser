/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.ui.settings.PasscodeDialog
import app.zen.browser.ui.settings.PasscodeField
import app.zen.browser.ui.settings.WRONG_PASSCODE
import app.zen.browser.ui.settings.WrongPasscode
import app.zen.browser.ui.settings.rememberPasscode
import app.zen.browser.ui.theme.ZenBottomSheet
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenButtonPair
import app.zen.browser.ui.theme.ZenMenu
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.zenRaised
import app.zen.browser.ui.theme.zenWell
import kotlinx.coroutines.launch

/*
 * How locks look in the tab manager; the rules are in TabLocks.kt. A hidden group shows its name and colour and nothing
 * about its tabs. Hidden private tabs show nothing at all.
 */

/** What the tab manager knows about locks and may do with them. The suspending ones take the typed passcode. */
class TrayLocks(
    val state: LockState,
    /** Locked groups that have tabs, open or hidden. */
    val groups: List<TabFolder>,
    /** False without a passcode. Also locks an open group again. */
    val onLockGroup: (String) -> Boolean,
    val onUnlockGroup: suspend (String, String) -> Boolean,
    val onRemoveLock: suspend (String, String) -> RemoveLockResult,
    val onDeleteGroup: suspend (String, String) -> Boolean,
    val onFirstPasscode: suspend (String) -> Unit,
    /** False without a passcode. */
    val onLockTabs: (Set<String>) -> Boolean,
    val onUnlockTabs: (Set<String>) -> Unit,
    val onHidePrivate: () -> Unit,
    val onNewLockedTab: () -> Unit,
) {
    val hiddenGroups: List<TabFolder> = groups.filter { state.isGroupHidden(it) }

    /** The passcode was typed: the locked private tabs are on the Private page. */
    val privateRevealed: Boolean = state.hasPasscode && !state.isPrivateHidden(locked = true)

    fun isLocked(tab: Tab): Boolean = state.keyOf(tab) == PRIVATE_LOCK

    /** A locked group that is open now. */
    fun isOpenLocked(group: TabFolder): Boolean = state.hasPasscode && group.isLocked && !state.isGroupHidden(group)
}

/** The Private page once the passcode was typed: ordinary tabs, then the locked ones under their own heading. */
internal class PrivateSections(val ordinary: Int, val showLocked: Boolean, val showEmpty: Boolean, val onHide: () -> Unit) {
    /** Headings above the tab at [index], for scrolling to it. */
    fun headingsBefore(index: Int): Int = (if (ordinary > 0) 1 else 0) + (if (index >= ordinary) 1 else 0)
}

/** A question about a lock that is on screen. */
internal sealed interface LockPrompt {
    enum class Then { OPEN, REMOVE_LOCK, DELETE }

    data class Passcode(val group: TabFolder, val then: Then) : LockPrompt

    /** There is no passcode yet: offer to set one, then lock the group or the private tabs. */
    data class First(val groupId: String? = null, val tabIds: Set<String> = emptySet(), val typing: Boolean = false) : LockPrompt
}

@Composable
internal fun LockPromptUi(prompt: LockPrompt, locks: TrayLocks, onPrompt: (LockPrompt?) -> Unit, onOpened: (String) -> Unit) {
    when (prompt) {
        is LockPrompt.Passcode -> PasscodeSheet(
            name = prompt.group.title,
            check = { input ->
                val id = prompt.group.id
                when (prompt.then) {
                    LockPrompt.Then.OPEN -> if (locks.onUnlockGroup(id, input)) null else WRONG_PASSCODE
                    LockPrompt.Then.REMOVE_LOCK -> locks.onRemoveLock(id, input).sheetError()
                    LockPrompt.Then.DELETE -> if (locks.onDeleteGroup(id, input)) null else WRONG_PASSCODE
                }
            },
            onRight = {
                onPrompt(null)
                if (prompt.then == LockPrompt.Then.OPEN) onOpened(prompt.group.id)
            },
            onDismiss = { onPrompt(null) },
        )
        is LockPrompt.First -> if (prompt.typing) PasscodeDialog(
            stored = "",
            onDismiss = { onPrompt(null) },
            onTurnOff = {},
            onSave = { input ->
                // Once this returns, the lock below follows even if the dialog has closed meanwhile: nothing here suspends.
                locks.onFirstPasscode(input)
                prompt.groupId?.let(locks.onLockGroup)
                if (prompt.tabIds.isNotEmpty()) locks.onLockTabs(prompt.tabIds)
                onPrompt(null)
            },
        ) else LockSheet(
            if (prompt.groupId != null) "Set a passcode to lock groups" else "Set a passcode to lock tabs",
            onDismiss = { onPrompt(null) },
        ) {
            ZenButtonPair("Not now", { onPrompt(null) }, "Set passcode", { onPrompt(prompt.copy(typing = true)) }, icon = Icons.Outlined.Key)
        }
    }
}

@Composable
private fun LockSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ZenBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ZenSpacing.m).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.l),
        ) {
            Text(
                title, Modifier.padding(horizontal = ZenSpacing.xs).semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            content()
        }
    }
}

internal const val REMOVE_LOCK_FAILED = "Couldn't remove the lock. Try again."

/** What the passcode sheet says and stays open for; null closes it. */
internal fun RemoveLockResult.sheetError(): String? = when (this) {
    RemoveLockResult.REMOVED -> null
    RemoveLockResult.NOT_OPENED -> WRONG_PASSCODE
    RemoveLockResult.NOT_STORED -> REMOVE_LOCK_FAILED
}

/** [check] answers with what went wrong, or null. */
@Composable
private fun PasscodeSheet(name: String, check: suspend (String) -> String?, onRight: () -> Unit, onDismiss: () -> Unit) {
    var input by rememberPasscode()
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    fun submit() {
        if (busy || input.isBlank()) return
        busy = true
        scope.launch {
            val failure = try { check(input) } finally {
                busy = false
                input = ""
            }
            if (failure == null) onRight() else error = failure
        }
    }
    LockSheet("Passcode for $name", onDismiss) {
        Column {
            // Not disabled during the check, or the keyboard would go away.
            PasscodeField(
                "Passcode", input, { if (!busy) { input = it; error = null } }, Modifier.focusRequester(focus),
                isError = error != null, onDone = ::submit,
            )
            error?.let { WrongPasscode(Modifier.padding(start = ZenSpacing.xs, top = ZenSpacing.s), it) }
        }
        ZenButtonPair("Cancel", onDismiss, "Unlock", ::submit, enabled = !busy && input.isNotBlank())
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
}

/** What a hidden group's card and row offer. All of it asks for the passcode first. */
internal class LockedGroupActions(
    val onUnlock: (TabFolder) -> Unit,
    val onRemoveLock: (TabFolder) -> Unit,
    val onDelete: (TabFolder) -> Unit,
)

@Composable
private fun LockedGroupMenu(group: TabFolder, actions: LockedGroupActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Menu for locked group ${group.title}")
        }
        ZenMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Remove lock") },
                leadingIcon = { Icon(Icons.Outlined.LockOpen, contentDescription = null) },
                onClick = { open = false; actions.onRemoveLock(group) },
            )
            DropdownMenuItem(
                text = { Text("Delete group", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; actions.onDelete(group) },
            )
        }
    }
}

/** The name only: nothing here may say how many tabs there are, or which. */
private fun lockedSemantics(group: TabFolder, actions: LockedGroupActions) = Modifier.semantics {
    role = Role.Button
    contentDescription = "Locked tab group ${group.title}"
    onClick(label = "Unlock") { actions.onUnlock(group); true }
    customActions = listOf(
        CustomAccessibilityAction("Remove lock") { actions.onRemoveLock(group); true },
        CustomAccessibilityAction("Delete group") { actions.onDelete(group); true },
    )
}

/** The group's colour with its first letter. Decorative, and a fixed size like [LetterDisc]. */
@Composable
internal fun GroupDisc(group: TabFolder, size: Dp) {
    val letter = with(LocalDensity.current) { (size * 0.46f).toSp() }
    Box(
        Modifier.size(size).clip(CircleShape).background(GroupColor.fromStored(group.color).fill).clearAndSetSemantics { },
        Alignment.Center,
    ) {
        Text(
            group.title.trim().take(1).uppercase(), color = GroupColor.OnFill,
            fontSize = letter, lineHeight = letter, fontWeight = FontWeight.SemiBold,
        )
    }
}

/** A hidden group in the grid, as tall as the cards beside it. */
@Composable
internal fun LockedGroupCard(group: TabFolder, selecting: Boolean, landscape: Boolean, actions: LockedGroupActions, modifier: Modifier) {
    val shape = RoundedCornerShape(ZenRadius.l)
    Column(
        modifier.fillMaxWidth().graphicsLayer { alpha = if (selecting) 0.5f else 1f }.zenRaised(shape).clip(shape)
            .clickable(enabled = !selecting) { actions.onUnlock(group) }.then(lockedSemantics(group, actions)),
    ) {
        Row(
            Modifier.fillMaxWidth().height(40.dp).padding(start = ZenSpacing.s), Arrangement.spacedBy(ZenSpacing.s), Alignment.CenterVertically,
        ) {
            GroupDisc(group, 24.dp)
            Text(
                group.title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!selecting) LockedGroupMenu(group, actions)
        }
        Box(
            Modifier.fillMaxWidth().aspectRatio(if (landscape) 1f else 0.8f)
                .padding(start = ZenSpacing.xs, end = ZenSpacing.xs, bottom = ZenSpacing.xs).zenWell(RoundedCornerShape(ZenRadius.m)),
            Alignment.Center,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, Modifier.size(36.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A hidden group in the list view. */
@Composable
internal fun LockedGroupRow(group: TabFolder, selecting: Boolean, actions: LockedGroupActions, modifier: Modifier) {
    val shape = RoundedCornerShape(ZenRadius.l)
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).graphicsLayer { alpha = if (selecting) 0.5f else 1f }.zenRaised(shape).clip(shape)
            .clickable(enabled = !selecting) { actions.onUnlock(group) }.then(lockedSemantics(group, actions)).padding(start = ZenSpacing.m),
        Arrangement.spacedBy(ZenSpacing.m), Alignment.CenterVertically,
    ) {
        GroupDisc(group, ZenSize.favicon)
        Text(group.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Outlined.Lock, contentDescription = null, Modifier.size(ZenSize.icon), MaterialTheme.colorScheme.onSurfaceVariant)
        if (!selecting) LockedGroupMenu(group, actions)
    }
}

/** The top of an open locked group's sheet. */
@Composable
internal fun OpenLockedGroupHeader(group: TabFolder, onLockNow: () -> Unit) {
    val large = LocalDensity.current.fontScale >= 1.3f
    val lockNow: @Composable (Modifier) -> Unit = { modifier ->
        ZenButton(onLockNow, modifier) {
            Icon(Icons.Outlined.Lock, contentDescription = null, Modifier.size(ZenSize.iconSmall))
            Text("Lock now")
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = ZenSpacing.l, end = ZenSpacing.m, bottom = ZenSpacing.m)) {
        Row(horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m), verticalAlignment = Alignment.CenterVertically) {
            GroupDisc(group, 40.dp)
            Text(
                group.title, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Outlined.LockOpen, contentDescription = "Unlocked", Modifier.size(ZenSize.icon), MaterialTheme.colorScheme.onSurfaceVariant)
            if (!large) lockNow(Modifier)
        }
        // Next to large text the button would leave no room for the name.
        if (large) lockNow(Modifier.fillMaxWidth().padding(top = ZenSpacing.s))
    }
}

/** The heading over the locked private tabs. */
@Composable
internal fun LockedTabsHeader(onHide: () -> Unit) = SectionHeader("Locked", bottomSpace = 0.dp) {
    TextButton(onHide, Modifier.heightIn(min = ZenSize.touchTarget).semantics { contentDescription = "Hide locked tabs now" }) { Text("Hide now") }
}

/** Where the first locked tab will be. */
@Composable
internal fun NoLockedTabs() = Box(Modifier.fillMaxWidth().height(112.dp).zenWell(RoundedCornerShape(ZenRadius.l)))
