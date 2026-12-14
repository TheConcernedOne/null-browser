@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import app.zen.browser.model.Workspace
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing

/** What the workspace switcher can ask the browser to do. Workspaces give way to tab groups in a later batch. */
class WorkspaceActions(
    val onSelectWorkspace: (String) -> Unit,
    val onCreateWorkspace: (name: String, icon: String?) -> Unit,
    val onRenameWorkspace: (id: String, name: String, icon: String?) -> Unit,
    val onDeleteWorkspace: (String) -> Unit,
)

/** The workspace pill in the tab manager's top bar, with its menu and dialogs. */
@Composable
fun WorkspaceSwitcher(workspaces: List<Workspace>, currentWorkspaceId: String, actions: WorkspaceActions) {
    var dialog by remember { mutableStateOf<WorkspaceDialog?>(null) }
    WorkspaceHeader(workspaces, currentWorkspaceId, actions.onSelectWorkspace) { dialog = it }
    dialog?.let { d -> WorkspaceDialogs(d, workspaces.size, actions, onDismiss = { dialog = null }) }
}

@Composable
private fun WorkspaceHeader(
    workspaces: List<Workspace>,
    currentWorkspaceId: String,
    onSelect: (String) -> Unit,
    onDialog: (WorkspaceDialog) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val current = workspaces.firstOrNull { it.id == currentWorkspaceId }
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { menuOpen = true },
            shape = RoundedCornerShape(ZenRadius.pill),
            color = colors.surfaceContainerHigh,
            modifier = Modifier
                .heightIn(min = ZenSize.touchTarget)
                .semantics { contentDescription = "Workspace: ${current?.name ?: "none"}. Switch workspace" },
        ) {
            Row(
                modifier = Modifier.padding(start = ZenSpacing.l, end = ZenSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZenSpacing.s),
            ) {
                current?.icon?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                Text(
                    current?.name ?: "Workspace",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            workspaces.forEach { ws ->
                DropdownMenuItem(
                    text = { Text(listOfNotNull(ws.icon, ws.name).joinToString("  "), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = if (ws.id == currentWorkspaceId) {
                        { Icon(Icons.Default.Check, contentDescription = "Current") }
                    } else null,
                    onClick = {
                        menuOpen = false
                        onSelect(ws.id)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("New workspace") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = { menuOpen = false; onDialog(WorkspaceDialog.Create) },
            )
            current?.let { ws ->
                DropdownMenuItem(
                    text = { Text("Rename workspace") },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = { menuOpen = false; onDialog(WorkspaceDialog.Rename(ws)) },
                )
                DropdownMenuItem(
                    text = { Text("Delete workspace") },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    enabled = workspaces.size > 1,
                    onClick = { menuOpen = false; onDialog(WorkspaceDialog.Delete(ws)) },
                )
            }
        }
    }
}

private sealed interface WorkspaceDialog {
    data object Create : WorkspaceDialog
    data class Rename(val workspace: Workspace) : WorkspaceDialog
    data class Delete(val workspace: Workspace) : WorkspaceDialog
}

@Composable
private fun WorkspaceDialogs(dialog: WorkspaceDialog, workspaceCount: Int, actions: WorkspaceActions, onDismiss: () -> Unit) {
    when (dialog) {
        WorkspaceDialog.Create -> WorkspaceEditDialog(
            title = "New workspace",
            confirmLabel = "Create",
            initialName = "",
            initialIcon = "",
            onConfirm = { name, icon -> actions.onCreateWorkspace(name, icon); onDismiss() },
            onDismiss = onDismiss,
        )
        is WorkspaceDialog.Rename -> WorkspaceEditDialog(
            title = "Rename workspace",
            confirmLabel = "Save",
            initialName = dialog.workspace.name,
            initialIcon = dialog.workspace.icon.orEmpty(),
            onConfirm = { name, icon -> actions.onRenameWorkspace(dialog.workspace.id, name, icon); onDismiss() },
            onDismiss = onDismiss,
        )
        is WorkspaceDialog.Delete -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Delete “${dialog.workspace.name}”?") },
            text = { Text("All of its tabs will be closed. This can't be undone.") },
            confirmButton = {
                TextButton(
                    enabled = workspaceCount > 1,
                    onClick = { actions.onDeleteWorkspace(dialog.workspace.id); onDismiss() },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WorkspaceEditDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialIcon: String,
    onConfirm: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it.take(8) },
                    label = { Text("Emoji (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name, icon.ifBlank { null }) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
