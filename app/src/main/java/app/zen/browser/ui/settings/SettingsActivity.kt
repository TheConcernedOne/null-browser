package app.zen.browser.ui.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.DensityMedium
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dagger.hilt.android.AndroidEntryPoint
import app.zen.browser.ui.main.SearchEngine
import app.zen.browser.ui.main.ZenBrowserTheme
import app.zen.browser.ui.main.isValidCustomTemplate

private const val UNAVAILABLE = "Unavailable in this build"

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {

    private val viewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent {
            ZenBrowserTheme {
                SettingsScreen(viewModel = viewModel, onBack = ::finish)
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(text = "Settings") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                SettingsList(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun SettingsList(viewModel: SettingsViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // General Section
        item { SectionHeader(title = "General") }
        item { GeneralSettings(viewModel = viewModel) }

        // Workspaces Section
        item { SectionHeader(title = "Workspaces") }
        item { WorkspaceSettings(viewModel = viewModel) }

        // Tabs Section
        item { SectionHeader(title = "Tabs") }
        item { TabSettings(viewModel = viewModel) }

        // Appearance Section
        item { SectionHeader(title = "Appearance") }
        item { AppearanceSettings(viewModel = viewModel) }

        // Privacy Section
        item { SectionHeader(title = "Privacy & Security") }
        item { PrivacySettings(viewModel = viewModel) }

        // Extensions Section
        item { SectionHeader(title = "Extensions") }
        item { ExtensionSettings(viewModel = viewModel) }

        // Mods Section
        item { SectionHeader(title = "Mods & Boosts") }
        item { ModsSettings(viewModel = viewModel) }

        // Sync Section
        item { SectionHeader(title = "Sync") }
        item { SyncSettings() }

        // Advanced Section
        item { SectionHeader(title = "Advanced") }
        item { AdvancedSettings(viewModel = viewModel) }

        // About Section
        item { SectionHeader(title = "About") }
        item { AboutSettings() }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}

@Composable
fun GeneralSettings(viewModel: SettingsViewModel) {
    val enginePref by viewModel.searchEngine.observeAsState()
    val savedTemplate by viewModel.searchCustomTemplate.observeAsState("")
    val engine = SearchEngine.fromPref(enginePref)
    var showEnginePicker by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingItem(
                title = "Homepage",
                subtitle = "Set your homepage URL",
                icon = Icons.Default.Home,
                onClick = { /* Show homepage dialog */ }
            )
            HorizontalDivider()
            SettingItem(
                title = "Search Engine",
                subtitle = engine.label,
                icon = Icons.Default.Search,
                onClick = { showEnginePicker = true }
            )
            HorizontalDivider()
            SettingItem(
                title = "Default Browser",
                subtitle = "Make Zen your default browser",
                icon = Icons.Default.CheckCircle,
                onClick = { /* Open default browser settings */ }
            )
        }
    }

    if (showEnginePicker) {
        SearchEngineDialog(
            currentEngine = engine,
            savedTemplate = savedTemplate,
            onDismiss = { showEnginePicker = false },
            onSave = { selected, template ->
                if (selected == SearchEngine.CUSTOM) viewModel.setSearchCustomTemplate(template)
                viewModel.setSearchEngine(selected.prefValue)
                showEnginePicker = false
            }
        )
    }
}

@Composable
private fun SearchEngineDialog(
    currentEngine: SearchEngine,
    savedTemplate: String,
    onDismiss: () -> Unit,
    onSave: (SearchEngine, String) -> Unit
) {
    var selected by rememberSaveable(currentEngine) { mutableStateOf(currentEngine) }
    var template by rememberSaveable(savedTemplate) { mutableStateOf(savedTemplate) }
    var showError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search Engine") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Column(modifier = Modifier.selectableGroup()) {
                    SearchEngine.entries.forEach { engine ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected == engine,
                                    role = Role.RadioButton,
                                    onClick = {
                                        selected = engine
                                        showError = false
                                    }
                                )
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected == engine, onClick = null)
                            Text(engine.label, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                if (selected == SearchEngine.CUSTOM) {
                    OutlinedTextField(
                        value = template,
                        onValueChange = {
                            template = it
                            showError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text("https://example.com/search?q=%s", style = MaterialTheme.typography.bodySmall)
                        },
                        isError = showError,
                        supportingText = if (showError) {
                            { Text("Must start with https:// and contain %s") }
                        } else null
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (selected == SearchEngine.CUSTOM && !isValidCustomTemplate(template)) {
                    showError = true
                } else {
                    onSave(selected, template.trim())
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun WorkspaceSettings(viewModel: SettingsViewModel) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitch(
                title = "Enable Workspaces",
                subtitle = "Organize tabs into separate workspaces",
                icon = Icons.Default.Dashboard,
                checked = true, // viewModel.workspacesEnabled
                onCheckedChange = { /* viewModel.setWorkspacesEnabled(it) */ }
            )
            HorizontalDivider()
            SettingItem(
                title = "Manage Workspaces",
                subtitle = "Create, edit, and delete workspaces",
                icon = Icons.Default.Edit,
                onClick = { /* Open workspace manager */ }
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Auto-create Workspace",
                subtitle = "Automatically create workspace for new windows",
                icon = Icons.Default.AddCircle,
                checked = false,
                onCheckedChange = { }
            )
        }
    }
}

@Composable
fun TabSettings(viewModel: SettingsViewModel) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitch(
                title = "Vertical Tabs",
                subtitle = "Show tabs in a vertical sidebar",
                icon = Icons.Default.ViewList,
                checked = true,
                onCheckedChange = { }
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Compact Mode",
                subtitle = "Auto-hide UI elements when scrolling",
                icon = Icons.Default.Compress,
                checked = false,
                onCheckedChange = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "New Tab Behavior",
                subtitle = "Choose where new tabs open",
                icon = Icons.Default.Tab,
                onClick = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Close Tab Behavior",
                subtitle = "Choose which tab to select after closing",
                icon = Icons.Default.Close,
                onClick = { }
            )
        }
    }
}

@Composable
fun AppearanceSettings(viewModel: SettingsViewModel) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingItem(
                title = "Theme",
                subtitle = "Light, Dark, System, or Zen",
                icon = Icons.Default.Palette,
                onClick = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Accent Color",
                subtitle = "Customize the browser accent color",
                icon = Icons.Default.ColorLens,
                onClick = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Font Size",
                subtitle = "Adjust text size",
                icon = Icons.Default.TextFields,
                onClick = { }
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Rounded Corners",
                subtitle = "Apply rounded corners to UI elements",
                icon = Icons.Default.RoundedCorner,
                checked = true,
                onCheckedChange = { }
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Animations",
                subtitle = "Enable UI animations and transitions",
                icon = Icons.Default.Animation,
                checked = true,
                onCheckedChange = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Density",
                subtitle = "Compact, Normal, or Comfortable",
                icon = Icons.Default.DensityMedium,
                onClick = { }
            )
        }
    }
}

@Composable
fun PrivacySettings(viewModel: SettingsViewModel) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitch(
                title = "Block Trackers",
                subtitle = "Always enabled in this build",
                icon = Icons.Default.Shield,
                checked = true
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Block Third-Party Cookies",
                subtitle = "Always enabled in this build",
                icon = Icons.Default.Cookie,
                checked = true
            )
            HorizontalDivider()
            SettingSwitch(
                title = "HTTPS Only",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Lock,
                checked = false
            )
            HorizontalDivider()
            SettingItem(
                title = "DNS over HTTPS",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Dns
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Clear on Exit",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.DeleteSweep,
                checked = false
            )
        }
    }
}

@Composable
fun ExtensionSettings(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitch(
                title = "Enable Extensions",
                subtitle = "Global switch unavailable in this build",
                icon = Icons.Default.Extension,
                checked = true
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Allow Unknown Sources",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Security,
                checked = false
            )
            HorizontalDivider()
            SettingItem(
                title = "Manage Extensions",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Settings
            )
            HorizontalDivider()
            SettingItem(
                title = "Browse Extension Store",
                subtitle = "Discover extensions from AMO",
                icon = Icons.Default.Store,
                onClick = { context.startActivity(Intent(context, ExtensionStoreActivity::class.java)) }
            )
        }
    }
}

@Composable
fun ModsSettings(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitch(
                title = "Enable Mods",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Tune,
                checked = false
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Auto-update Mods",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.SystemUpdate,
                checked = false
            )
            HorizontalDivider()
            SettingItem(
                title = "Browse Mod Marketplace",
                subtitle = "Discover community mods",
                icon = Icons.Default.Explore,
                onClick = { context.startActivity(Intent(context, ModMarketplaceActivity::class.java)) }
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Enable Boosts",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Speed,
                checked = false
            )
        }
    }
}

@Composable
fun SyncSettings() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingItem(
                title = "Firefox Sync",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Sync
            )
        }
    }
}

@Composable
fun AdvancedSettings(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingSwitch(
                title = "Developer Options",
                subtitle = "Enable advanced developer features",
                icon = Icons.Default.DeveloperMode,
                checked = false,
                onCheckedChange = { }
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Remote Debugging",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.BugReport,
                checked = false
            )
            HorizontalDivider()
            SettingSwitch(
                title = "Show Performance",
                subtitle = "Display performance metrics",
                icon = Icons.Default.Speed,
                checked = false,
                onCheckedChange = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Custom User Agent",
                subtitle = UNAVAILABLE,
                icon = Icons.Default.Code
            )
            HorizontalDivider()
            SettingItem(
                title = "Import from Desktop",
                subtitle = "Import bookmarks, history, and settings from Zen Desktop",
                icon = Icons.Default.ImportExport,
                onClick = { context.startActivity(Intent(context, ImportProfileActivity::class.java)) }
            )
        }
    }
}

@Composable
fun AboutSettings() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SettingItem(
                title = "Version",
                subtitle = "1.0.0-alpha",
                icon = Icons.Default.Info,
                onClick = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "License",
                subtitle = "Mozilla Public License 2.0",
                icon = Icons.Default.Description,
                onClick = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Privacy Policy",
                subtitle = "View our privacy policy",
                icon = Icons.Default.PrivacyTip,
                onClick = { }
            )
            HorizontalDivider()
            SettingItem(
                title = "Report an Issue",
                subtitle = "Help us improve Zen Browser",
                icon = Icons.Default.BugReport,
                onClick = { }
            )
        }
    }
}

@Composable
fun SettingItem(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val interaction = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(interaction),
        leadingContent = icon?.let { image ->
            { Icon(imageVector = image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        headlineContent = {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        },
        supportingContent = subtitle?.let {
            { Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        trailingContent = onClick?.let {
            {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
    )
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .toggleable(
                value = checked,
                enabled = onCheckedChange != null,
                role = Role.Switch,
                onValueChange = { onCheckedChange?.invoke(it) }
            ),
        leadingContent = icon?.let { image ->
            { Icon(imageVector = image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        headlineContent = {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        },
        supportingContent = subtitle?.let {
            { Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = onCheckedChange != null
            )
        }
    )
}
