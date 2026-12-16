/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import app.zen.browser.gecko.LinkContext
import app.zen.browser.ui.theme.ZenSpacing

@Composable
fun LinkContextMenu(context: LinkContext, isPrivate: Boolean, onOpen: (String, Boolean) -> Unit,
    onCopy: (String) -> Unit, onShare: (String) -> Unit, onDownload: (String) -> Unit, onDismiss: () -> Unit,
    privateHidden: Boolean = false) {
    fun act(url: String, action: (String) -> Unit) { onDismiss(); action(url) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = ZenSpacing.s)) {
            Column(Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s)) {
                Text(context.linkUri?.takeIf { it.isNotBlank() } ?: context.srcUri.orEmpty(), maxLines = 2,
                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                context.altText?.takeIf { it.isNotBlank() }?.let {
                    Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider()
            context.linkUri?.takeIf { it.isNotBlank() }?.let { url ->
                if (!isPrivate) ContextMenuItem(Icons.Outlined.OpenInNew, "Open in new tab") { act(url) { onOpen(it, false) } }
                if (!privateHidden) ContextMenuItem(Icons.Outlined.VisibilityOff, if (isPrivate) "Open in new private tab" else "Open in private tab") {
                    act(url) { onOpen(it, true) }
                }
                ContextMenuItem(Icons.Outlined.ContentCopy, "Copy link") { act(url, onCopy) }
                ContextMenuItem(Icons.Outlined.Share, "Share link") { act(url, onShare) }
                ContextMenuItem(Icons.Outlined.Download, "Download link") { act(url, onDownload) }
            }
            context.srcUri?.takeIf { it.isNotBlank() }?.let { url ->
                if (!context.linkUri.isNullOrBlank()) HorizontalDivider()
                ContextMenuItem(Icons.Outlined.Image, "Open image in new tab") { act(url) { onOpen(it, isPrivate) } }
                ContextMenuItem(Icons.Outlined.ContentCopy, "Copy image address") { act(url, onCopy) }
                ContextMenuItem(Icons.Outlined.Download, "Save image") { act(url, onDownload) }
                ContextMenuItem(Icons.Outlined.Share, "Share image address") { act(url, onShare) }
            }
        }
    }
}

@Composable
private fun ContextMenuItem(icon: ImageVector, label: String, action: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = action),
    )
}
