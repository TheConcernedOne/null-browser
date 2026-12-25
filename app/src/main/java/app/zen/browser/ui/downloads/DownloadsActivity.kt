/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.zen.browser.ui.downloads

import app.zen.browser.ui.theme.ZenSnackbarHost
import app.zen.browser.ui.theme.ZenMenu
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import app.zen.browser.service.Download as ActiveDownload
import app.zen.browser.service.DownloadAction
import app.zen.browser.service.DownloadItem
import app.zen.browser.service.actions
import app.zen.browser.service.permille
import app.zen.browser.service.statusText
import app.zen.browser.service.Downloads
import app.zen.browser.service.formatFileSize
import app.zen.browser.ui.main.PageCardRadius
import app.zen.browser.ui.main.zenGround
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.SectionLabel
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.zenRaised
import app.zen.browser.ui.theme.zenWell
import app.zen.browser.ui.settings.Group
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@AndroidEntryPoint
class DownloadsActivity : ComponentActivity() {
    private val viewModel: DownloadsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZenTheme { DownloadsScreen(viewModel, ::finish) } }
    }
}

@Composable
private fun DownloadsScreen(viewModel: DownloadsViewModel, onClose: () -> Unit) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val active by viewModel.active.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<DownloadItem?>(null) }
    var cancelling by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    fun message(text: String) { scope.launch { snackbar.showSnackbar(text) } }
    fun open(item: DownloadItem) {
        try { context.startActivity(Downloads.openIntent(Uri.parse(item.uri), item.mimeType)) }
        catch (_: ActivityNotFoundException) { message("No app can open this file") }
        catch (_: SecurityException) { message("No app can open this file") }
    }
    fun share(item: DownloadItem) {
        val uri = Uri.parse(item.uri)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(item.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { context.startActivity(Intent.createChooser(intent, "Share ${item.name}")) }
        catch (_: ActivityNotFoundException) { message("No app can share this file") }
        catch (_: SecurityException) { message("Couldn't share this file") }
    }

    Scaffold(
        modifier = Modifier.zenGround(), containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        snackbarHost = { ZenSnackbarHost(snackbar) },
        topBar = { TopAppBar(title = { Text("Downloads") },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            navigationIcon = { IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            } }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = ZenSpacing.m), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                error != null && entries.isEmpty() && active.isEmpty() -> Column(Modifier.padding(ZenSpacing.l)) {
                    Text(error!!)
                    TextButton(onClick = viewModel::refresh) { Text("Try again") }
                }
                loading && entries.isEmpty() && active.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                entries.isEmpty() && active.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No downloads yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxWidth(), contentPadding = PaddingValues(bottom = ZenSpacing.l)) {
                    error?.let { message -> item(key = "error") {
                        Column(Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s)) {
                            Text(message)
                            TextButton(onClick = viewModel::refresh) { Text("Try again") }
                        }
                    } }
                    if (active.isNotEmpty()) item(key = "now") {
                        Group("Now") {
                            active.forEach { download ->
                                key(download.job.id) {
                                    ActiveRow(download) { action ->
                                        // Cancel deletes what is there, so it asks first.
                                        if (action == DownloadAction.CANCEL) cancelling = download.job.id else viewModel.act(action, download.job.id)
                                    }
                                }
                            }
                        }
                    }
                    if (entries.isNotEmpty()) item(key = "earlier") {
                        SectionLabel("Earlier", Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s))
                    }
                    itemsIndexed(entries, key = { _, item -> item.uri }) { index, item ->
                        // One group, drawn row by row so a long list stays lazy.
                        val top = if (index == 0) PageCardRadius else 0.dp
                        val bottom = if (index == entries.lastIndex) PageCardRadius else 0.dp
                        Box(Modifier.clip(RoundedCornerShape(top, top, bottom, bottom)).background(ZenTheme.chrome.surfaces.raisedLow)) {
                            DownloadRow(item, onOpen = { open(item) }, onShare = { share(item) }, onDelete = { deleting = item })
                        }
                    }
                }
            }
        }
    }
    cancelling?.takeIf { id -> active.any { it.job.id == id } }?.let { id ->
        AlertDialog(onDismissRequest = { cancelling = null }, title = { Text("Delete the partly downloaded file?") },
            confirmButton = { TextButton(onClick = { cancelling = null; viewModel.act(DownloadAction.CANCEL, id) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { cancelling = null }) { Text("Cancel") } })
    }
    deleting?.let { item ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete ${item.name}?") },
            text = { Text("This removes the file from your phone.") },
            confirmButton = { TextButton(onClick = { deleting = null; viewModel.delete(item) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
}

/** A download that is not finished: at least 72dp high, with its buttons beside it. */
@Composable
private fun ActiveRow(download: ActiveDownload, onAction: (DownloadAction) -> Unit) {
    val job = download.job
    val colors = MaterialTheme.colorScheme
    val actions = download.actions()
    val failed = !download.running && job.state != DownloadJobState.PAUSED
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp)
        // A failed one shows only Retry; giving up on it is a long press, like the actions of finished rows.
        .then(if (failed) Modifier.combinedClickable(onClick = { onAction(DownloadAction.RETRY) }, onClickLabel = "Retry",
            onLongClick = { onAction(DownloadAction.CANCEL) }, onLongClickLabel = "Cancel") else Modifier)
        .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
        Box(Modifier.size(40.dp).zenWell(RoundedCornerShape(ZenRadius.m)), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, contentDescription = null, tint = colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(download.name, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!failed) DownloadBar(job, download.running)
            Text(job.statusText(download.running), style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp, fontWeight = if (failed) FontWeight.SemiBold else FontWeight.Normal),
                color = if (failed) colors.error else colors.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
            actions.forEach { action ->
                val shape = RoundedCornerShape(14.dp)
                Box(Modifier.size(ZenSize.touchTarget).zenRaised(shape).clip(shape).clickable(role = Role.Button) { onAction(action) },
                    contentAlignment = Alignment.Center) {
                    Icon(action.icon(), contentDescription = "${action.label} ${download.name}", Modifier.size(22.dp))
                }
            }
        }
    }
}

private fun DownloadAction.icon() = when (this) {
    DownloadAction.PAUSE -> Icons.Filled.Pause
    DownloadAction.RESUME -> Icons.Filled.PlayArrow
    DownloadAction.RETRY -> Icons.Filled.Refresh
    DownloadAction.CANCEL -> Icons.Filled.Close
}

/** 8dp high; muted and still while paused. */
@Composable
private fun DownloadBar(job: DownloadJob, running: Boolean) {
    val colors = MaterialTheme.colorScheme
    val permille = job.permille
    val bar = Modifier.padding(top = ZenSpacing.s, bottom = 6.dp).fillMaxWidth().height(8.dp).clip(CircleShape)
    if (running && permille == null) {
        LinearProgressIndicator(bar, color = colors.primary, trackColor = ZenTheme.chrome.surfaces.well)
    } else {
        Box(bar.zenWell(CircleShape).semantics {
            if (permille != null) progressBarRangeInfo = ProgressBarRangeInfo(permille / 1000f, 0f..1f)
        }) {
            Box(Modifier.fillMaxWidth((permille ?: 0) / 1000f).fillMaxHeight().background(if (running) colors.primary else colors.onSurfaceVariant, CircleShape))
        }
    }
}

@Composable
private fun DownloadRow(item: DownloadItem, onOpen: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
        .combinedClickable(onClick = onOpen, onLongClick = { menu = true }, onLongClickLabel = "Download actions")
        .padding(start = ZenSpacing.l, end = ZenSpacing.xs, top = ZenSpacing.s, bottom = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = ZenSpacing.m)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${item.size?.let(::formatFileSize) ?: "Unknown size"} · ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.dateMillis))}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Download actions") }
            ZenMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; onOpen() })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; onShare() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}
