/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.history

import app.zen.browser.ui.main.PageCardRadius
import app.zen.browser.ui.main.PageCardInset
import app.zen.browser.ui.main.zenGround
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.asFlow
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.model.HistoryEntry
import app.zen.browser.ui.bookmarks.BookmarksActivity
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import androidx.compose.foundation.border
import dagger.hilt.android.AndroidEntryPoint
import java.time.ZoneId
import javax.inject.Inject

@AndroidEntryPoint
class HistoryActivity : ComponentActivity() {
    companion object {
        const val EXTRA_URL = "history_url"
        const val EXTRA_PRIVATE_TAB = "history_private_tab"
    }

    private val viewModel: HistoryViewModel by viewModels()
    @Inject lateinit var prefs: PreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val passcode = prefs.observe(PrefKeys.PRIVATE_TABS_PASSCODE, "").asFlow()
        setContent {
            ZenTheme {
                // Hide the action until the preference has loaded as well.
                val storedPasscode by passcode.collectAsStateWithLifecycle(initialValue = null)
                HistoryScreen(viewModel, allowPrivate = storedPasscode == "", onClose = ::finish, onOpen = { url, newTab, privateTab ->
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_URL, url)
                        .putExtra(BookmarksActivity.EXTRA_NEW_TAB, newTab)
                        .putExtra(EXTRA_PRIVATE_TAB, privateTab))
                    finish()
                })
            }
        }
    }
}

@Composable
private fun HistoryScreen(viewModel: HistoryViewModel, allowPrivate: Boolean, onClose: () -> Unit, onOpen: (String, Boolean, Boolean) -> Unit) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val hasHistory by viewModel.hasHistory.collectAsStateWithLifecycle()
    val deleting by viewModel.deleting.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()

    Scaffold(
        modifier = Modifier.zenGround(),
        // Transparent so the Zen ground shows; the content colour must then be set, or text defaults to black.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text("History") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (hasHistory) {
                        IconButton(onClick = { confirmDelete = true }, enabled = !deleting) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete history")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(start = PageCardInset, end = PageCardInset, bottom = PageCardInset)
                .clip(RoundedCornerShape(PageCardRadius))
                // The same hairline as the page card, so the card still reads against the dark ground.
                .border(1.dp, ZenTheme.chrome.cardEdge, RoundedCornerShape(PageCardRadius))
                .background(MaterialTheme.colorScheme.surface),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::search,
                label = { Text("Search history") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(ZenSpacing.l),
            )
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isBlank()) "No history yet" else "No matches",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = ZenSpacing.l),
                ) {
                    entries.groupBy { historyBucket(it.lastVisitedAt, now, zone) }.forEach { (bucket, visits) ->
                        item(key = bucket) {
                            Text(
                                bucket.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                // Labels are not pressable, so they stay out of the accent colour.
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m)
                                    .semantics { heading() },
                            )
                        }
                        items(visits, key = { it.url }) { entry ->
                            HistoryRow(entry,
                                allowPrivate = allowPrivate,
                                onOpen = { newTab, privateTab -> onOpen(entry.url, newTab, privateTab) },
                                onCopy = {
                                    context.getSystemService(ClipboardManager::class.java)
                                        ?.setPrimaryClip(ClipData.newPlainText("Link", entry.url))
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
                                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                                },
                                onShare = {
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, entry.url)
                                        entry.title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                                    }, null))
                                },
                                onDelete = { viewModel.delete(entry.url) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete history?") },
            text = {
                Column {
                    Text("Choose a time range. This can't be undone.")
                    HistoryDeleteRange.entries.forEach { range ->
                        TextButton(
                            onClick = {
                                confirmDelete = false
                                viewModel.deleteRange(range) { success ->
                                    Toast.makeText(
                                        context,
                                        if (success) "History deleted" else "Couldn't delete history. Try again.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !deleting,
                        ) { Text(range.title) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    allowPrivate: Boolean,
    onOpen: (Boolean, Boolean) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val host = Uri.parse(entry.url).host ?: entry.url
    Row(
        Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
            .combinedClickable(onClick = { onOpen(false, false) }, onLongClick = { menuOpen = true }, onLongClickLabel = "History actions")
            .padding(start = ZenSpacing.l, end = ZenSpacing.xs, top = ZenSpacing.s, bottom = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.title?.takeIf { it.isNotBlank() } ?: host,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                entry.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Close, contentDescription = "Delete")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Open in new tab") }, onClick = { menuOpen = false; onOpen(true, false) })
                if (allowPrivate) DropdownMenuItem(text = { Text("Open in private tab") }, onClick = { menuOpen = false; onOpen(true, true) })
                DropdownMenuItem(text = { Text("Copy link") }, onClick = { menuOpen = false; onCopy() })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menuOpen = false; onShare() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; onDelete() })
            }
        }
    }
}
