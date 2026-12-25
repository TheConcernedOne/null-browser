/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.settings

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import app.zen.browser.ui.theme.ZenSnackbarHost
import app.zen.browser.ui.main.MainActivity
import app.zen.browser.R
import app.zen.browser.ui.main.ExtensionPromptUi
import app.zen.browser.ui.history.HistoryActivity
import app.zen.browser.ui.bookmarks.BookmarksActivity
import app.zen.browser.gecko.UBLOCK_EXTENSION_ID
import app.zen.browser.ui.main.PageCardRadius
import app.zen.browser.ui.main.zenGround
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.app.Activity
import android.content.Intent
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import app.zen.browser.gecko.storedPermissionName
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.gecko.CookiePolicy
import app.zen.browser.gecko.EngineConfig
import app.zen.browser.gecko.TrackingProtection
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.ToolbarMode
import app.zen.browser.ui.main.rememberTouchExploration
import app.zen.browser.prefs.hashPasscode
import app.zen.browser.prefs.isValidPasscode
import app.zen.browser.prefs.passcodeMatches
import app.zen.browser.prefs.CloseInactiveTabs
import app.zen.browser.prefs.OpenLinksInApps
import app.zen.browser.ui.main.SearchEngine
import app.zen.browser.ui.main.ToolbarPosition
import app.zen.browser.ui.main.isValidCustomTemplate
import app.zen.browser.ui.theme.AccentSwatches
import app.zen.browser.ui.theme.ThemeMode
import app.zen.browser.ui.theme.ZenAccent
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSegmented
import app.zen.browser.ui.theme.ZenSwitch
import app.zen.browser.ui.theme.ZenTextField
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.InfoButton
import app.zen.browser.ui.theme.SectionLabel
import app.zen.browser.ui.theme.glassSource
import app.zen.browser.ui.theme.rememberGlassSource
import app.zen.browser.ui.theme.zenGlass
import app.zen.browser.ui.theme.zenRaised
import dagger.hilt.android.AndroidEntryPoint
import app.zen.browser.prefs.PreferencesRepository
import javax.inject.Inject
import androidx.lifecycle.asFlow
import kotlin.math.roundToInt

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {

    companion object {
        /** Opens straight into one section, e.g. [SECTION_TABS] from the tab manager. */
        const val EXTRA_SECTION = "section"
        const val SECTION_TABS = "TABS"
        const val EXTRA_CLOSE_ALL_TABS = "close_all_normal_tabs"
        /** A locked tab group is open in the browser, so Settings may mention that there are any. */
        const val EXTRA_LOCKED_GROUPS_OPEN = "locked_groups_open"
    }

    private val viewModel: SettingsViewModel by viewModels()
    private val backup: BackupViewModel by viewModels()
    @Inject lateinit var preferences: PreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_LOCKED_GROUPS_OPEN, false)) backup.lockedGroupsAreOpen()
        setContent {
            ZenTheme {
                ExtensionPromptUi(viewModel.extensionManager)
                SettingsScreen(
                    viewModel = viewModel,
                    backup = backup,
                    onClose = ::finish,
                    initialSection = intent.getStringExtra(EXTRA_SECTION),
                    onDeleteOpenTabs = {
                        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_CLOSE_ALL_TABS, true))
                        finish()
                    },
                )
            }
        }
    }
}

/** Top-level settings categories. Only features that exist in this build are listed. */
private enum class Section(val title: String, val icon: ImageVector) {
    GENERAL("General", Icons.Outlined.Tune),
    TRANSLATIONS("Translation languages", Icons.Outlined.Tune),
    TABS("Tabs", Icons.Outlined.Tab),
    APPEARANCE("Appearance", Icons.Outlined.Palette),
    PRIVACY("Privacy and security", Icons.Outlined.Security),
    PASSWORDS("Passwords", Icons.Outlined.Security),
    EXTENSIONS("Extensions", Icons.Outlined.Extension),
    PERMISSIONS("Site settings", Icons.Outlined.VerifiedUser),
    DATA("Browsing data", Icons.Outlined.DeleteSweep),
    ACCESSIBILITY("Accessibility", Icons.Outlined.Accessibility),
    ABOUT("About", Icons.Outlined.Info),
    // Pages below About: not listed on the Settings home (see [hiddenFromHome]); Back goes to [parent].
    MODS("Mods", Icons.Outlined.Tune),
    LICENSES("Open-source licenses", Icons.Outlined.Info),
    PRIVACY_NOTICE("Privacy notice", Icons.Outlined.Info),
    LICENSE_APACHE("Apache License 2.0", Icons.Outlined.Info),
    LICENSE_MPL("Mozilla Public License 2.0", Icons.Outlined.Info),
    LICENSE_OFL("SIL Open Font License 1.1", Icons.Outlined.Info),
}

private val hiddenFromHome = setOf(
    Section.PASSWORDS, Section.PERMISSIONS, Section.TRANSLATIONS, Section.MODS,
    Section.LICENSES, Section.PRIVACY_NOTICE, Section.LICENSE_APACHE, Section.LICENSE_MPL, Section.LICENSE_OFL,
)

/** Where Back goes from [this]; null leaves for the Settings home. */
private fun Section?.parent(): Section? = when (this) {
    Section.PASSWORDS, Section.PERMISSIONS -> Section.PRIVACY
    Section.TRANSLATIONS -> Section.GENERAL
    Section.MODS -> Section.APPEARANCE
    Section.LICENSES, Section.PRIVACY_NOTICE -> Section.ABOUT
    Section.LICENSE_APACHE, Section.LICENSE_MPL, Section.LICENSE_OFL -> Section.LICENSES
    else -> null
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    backup: BackupViewModel,
    onClose: () -> Unit,
    initialSection: String? = null,
    onDeleteOpenTabs: () -> Unit,
) {
    // Opened into a section from elsewhere (the tab manager's "Tab settings"): Back leaves Settings directly.
    val deepLinked = remember { Section.entries.firstOrNull { it.name == initialSection } }
    var section by rememberSaveable { mutableStateOf(deepLinked) }
    val snackbar = remember { SnackbarHostState() }
    val deleting by viewModel.deleting.collectAsStateWithLifecycle()
    val clearResult by viewModel.clearResult.collectAsStateWithLifecycle()
    val glass = rememberGlassSource()
    val release by viewModel.releaseUpdates.available.collectAsStateWithLifecycle()
    val context = LocalContext.current
    BackHandler(enabled = deleting || (section != null && deepLinked == null)) {
        if (!deleting) section = section.parent()
    }
    // Here and not on the General page: a backup may finish after the person has moved on.
    LaunchedEffect(backup) {
        backup.messages.collect { message ->
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(message) }
        }
    }
    LaunchedEffect(clearResult) {
        clearResult?.let { result ->
            if (result.closeTabs && result.failed.isEmpty()) {
                viewModel.consumeClearResult()
                onDeleteOpenTabs()
            } else {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(result.message)
                viewModel.consumeClearResult()
            }
        }
    }

    Scaffold(
        modifier = Modifier.zenGround(),
        // Transparent so the Zen ground shows; the content colour must then be set, or text defaults to black.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            val barShape = RoundedCornerShape(bottomStart = PageCardRadius, bottomEnd = PageCardRadius)
            Row(
                Modifier.fillMaxWidth().zenGlass(glass, barShape)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                    .heightIn(min = ZenSize.toolbar).padding(horizontal = ZenSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (deepLinked != null || section == null) onClose()
                        else section = section.parent()
                    },
                    enabled = !deleting,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(section?.title ?: "Settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            }
        },
        snackbarHost = { ZenSnackbarHost(snackbar) },
    ) { padding ->
        // The page scrolls under the glass bar, so it starts below it and the glass source covers the whole area.
        val pagePadding = PaddingValues(
            start = ZenSpacing.m, end = ZenSpacing.m,
            top = padding.calculateTopPadding() + ZenSpacing.s, bottom = padding.calculateBottomPadding() + ZenSpacing.xl,
        )
        KeepFocusClear(padding.calculateTopPadding(), padding.calculateBottomPadding()) {
        Column(Modifier.fillMaxSize().glassSource(glass).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), horizontalAlignment = Alignment.CenterHorizontally) {
            val content = Modifier.widthIn(max = 640.dp).fillMaxWidth()
            when (val current = section) {
                null -> LazyColumn(content, contentPadding = pagePadding) {
                    release?.let { available ->
                        item(key = "update") {
                            Group {
                                NavRow(null, "Pocket Zen ${available.tag} is available", null) {
                                    openSettingsTab(context, available.url)
                                }
                            }
                        }
                    }
                    item(key = "sections") {
                        Group {
                            Section.entries.filter { it !in hiddenFromHome }.forEach { s ->
                                NavRow(s.icon, s.title, null) { section = s }
                            }
                        }
                    }
                }
                Section.PASSWORDS -> PasswordSettings(viewModel, content, pagePadding)
                // key(): each page gets its own scroll state, so a text page opens at its top.
                else -> key(current) { Column(content.verticalScroll(rememberScrollState()).padding(pagePadding)) {
                    when (current) {
                        Section.GENERAL -> GeneralSettings(viewModel, backup, onLanguages = { section = Section.TRANSLATIONS })
                        Section.TRANSLATIONS -> TranslationSettings(viewModel)
                        Section.TABS -> TabsSettings(viewModel)
                        Section.APPEARANCE -> AppearanceSettings(viewModel, onMods = { section = Section.MODS })
                        Section.MODS -> ModsSettings(viewModel, snackbar)
                        Section.PRIVACY -> PrivacySettings(viewModel,
                            onPasswords = { section = Section.PASSWORDS },
                            onSiteSettings = { section = Section.PERMISSIONS })
                        Section.PASSWORDS -> Unit
                        Section.EXTENSIONS -> ExtensionsSettings(viewModel)
                        Section.PERMISSIONS -> PermissionsSettings(viewModel)
                        Section.DATA -> DataSettings(viewModel)
                        Section.ACCESSIBILITY -> AccessibilitySettings(viewModel)
                        Section.ABOUT -> AboutSettings(viewModel,
                            onPrivacyNotice = { section = Section.PRIVACY_NOTICE },
                            onLicenses = { section = Section.LICENSES })
                        Section.PRIVACY_NOTICE -> PrivacyNoticePage(onLink = { openSettingsTab(context, it) })
                        Section.LICENSES -> LicensesPage(onLink = { openSettingsTab(context, it) },
                            onApache = { section = Section.LICENSE_APACHE }, onMpl = { section = Section.LICENSE_MPL },
                            onOfl = { section = Section.LICENSE_OFL })
                        Section.LICENSE_APACHE -> LicenseTextPage(LegalAssets.APACHE,
                            "Applies to most libraries Pocket Zen is built with, and to the reader's Readability code.")
                        Section.LICENSE_MPL -> LicenseTextPage(LegalAssets.MPL,
                            "Applies to Pocket Zen itself, to GeckoView and to Mozilla's reader code.")
                        Section.LICENSE_OFL -> LicenseTextPage(LegalAssets.OFL,
                            "Applies to the Rethink Sans and Hanken Grotesk fonts.")
                    }
                }
                } // key
            }
        }
        }
    }
}

// -------------------------------------------------------------------------------------------------------------
// Sections
// -------------------------------------------------------------------------------------------------------------

@Composable
private fun GeneralSettings(viewModel: SettingsViewModel, backup: BackupViewModel, onLanguages: () -> Unit) {
    val context = LocalContext.current
    val backgroundMedia by viewModel.playMediaInBackground.collectAsStateWithLifecycle()
    val enginePref by viewModel.searchEngine.collectAsStateWithLifecycle()
    val template by viewModel.searchCustomTemplate.collectAsStateWithLifecycle()
    val appLinks by viewModel.openLinksInApps.collectAsStateWithLifecycle()
    val translationsSupported by viewModel.translations.supported.collectAsStateWithLifecycle()
    val offerTranslation by viewModel.offerTranslation.collectAsStateWithLifecycle()
    val engine = SearchEngine.fromPref(enginePref)
    var picker by rememberSaveable { mutableStateOf(false) }

    Group {
        NavRow(null, "Import from Firefox", null) {
            context.startActivity(Intent(context, ImportFirefoxActivity::class.java))
        }
        NavRow(null, "Search engine", engine.label) { picker = true }
        NavRow(null, "Default browser app", null) {
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
        }
    }
    BackupSettings(backup)
    Group {
        SwitchRow("Play media in background", backgroundMedia, { viewModel.set(PrefKeys.PLAY_MEDIA_IN_BACKGROUND, it) })
        if (translationsSupported) {
            SwitchRow("Offer to translate pages", offerTranslation, { viewModel.set(PrefKeys.OFFER_TRANSLATION, it) })
            NavRow(null, "Translation languages", null) { onLanguages() }
        }
    }
    Group("Open links in apps", info = "With Never, Pocket Zen opens a web page when one is available.") {
        SegmentedGroup(
            options = OpenLinksInApps.entries.map { it.pref to it.label },
            selected = OpenLinksInApps.fromPref(appLinks).pref,
            onSelect = { viewModel.set(PrefKeys.OPEN_LINKS_IN_APPS, it) },
        )
    }
    Group {
        NavRow(null, "Show welcome screen again", null) {
            context.startActivity(
                Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_REPLAY_WELCOME),
            )
            (context as? Activity)?.finish()
        }
    }
    if (picker) {
        SearchEngineDialog(
            currentEngine = engine,
            savedTemplate = template,
            onDismiss = { picker = false },
            onSave = { selected, newTemplate ->
                if (selected == SearchEngine.CUSTOM) viewModel.set(PrefKeys.SEARCH_CUSTOM_TEMPLATE, newTemplate)
                viewModel.set(PrefKeys.SEARCH_ENGINE, selected.prefValue)
                picker = false
            },
        )
    }
}

@Composable
private fun TabsSettings(viewModel: SettingsViewModel) {
    val close by viewModel.closeTabBehavior.collectAsStateWithLifecycle()
    val view by viewModel.tabView.collectAsStateWithLifecycle()
    val inactive by viewModel.closeInactiveTabs.collectAsStateWithLifecycle()
    Group("Tab view") {
        SegmentedGroup(
            options = listOf(
                SettingsViewModel.TAB_VIEW_GRID to "Grid",
                SettingsViewModel.TAB_VIEW_LIST to "List",
            ),
            selected = view,
            onSelect = { viewModel.set(PrefKeys.TAB_VIEW, it) },
        )
    }
    Group("After closing the current tab, show") {
        RadioGroup(
            options = listOf(
                SettingsViewModel.CLOSE_SELECT_PREVIOUS to "The previous tab",
                SettingsViewModel.CLOSE_SELECT_NEXT to "The next tab",
            ),
            selected = close,
            onSelect = { viewModel.set(PrefKeys.CLOSE_TAB_BEHAVIOR, it) },
        )
    }
    Group("Close inactive tabs", info = "Keeps your current tab and private tabs. A month is 30 days.") {
        RadioGroup(
            options = CloseInactiveTabs.entries.map { it.pref to it.label },
            selected = CloseInactiveTabs.fromPref(inactive).pref,
            onSelect = { viewModel.set(PrefKeys.CLOSE_INACTIVE_TABS, it) },
        )
        // It closes tabs at once, so this stays visible.
        Note("Old tabs close as soon as you choose, and each time Pocket Zen starts. Tap Undo to bring them back.")
    }
}

@Composable
private fun AppearanceSettings(viewModel: SettingsViewModel, onMods: () -> Unit) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val toolbar by viewModel.toolbarPosition.collectAsStateWithLifecycle()
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    Group(stringResource(R.string.onboarding_theme_label), info = "Websites get the same light or dark preference.") {
        SegmentedGroup(
            options = ThemeMode.entries.map { it.pref to it.label },
            selected = ThemeMode.fromPref(theme).pref,
            onSelect = { viewModel.set(PrefKeys.THEME, it) },
        )
    }
    Group(stringResource(R.string.onboarding_accent_label)) {
        AccentSwatches(
            selected = ZenAccent.fromPref(accent),
            onSelect = { viewModel.set(PrefKeys.PALETTE, it.pref) },
            modifier = Modifier.padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.s),
        )
    }
    val toolbarMode by viewModel.toolbarMode.collectAsStateWithLifecycle()
    Group(
        stringResource(R.string.toolbar_setting),
        info = stringResource(if (rememberTouchExploration()) R.string.toolbar_info_talkback else R.string.toolbar_info),
    ) {
        SegmentedGroup(
            options = listOf(
                ToolbarMode.ALWAYS.pref to stringResource(R.string.toolbar_always),
                ToolbarMode.SCROLL.pref to stringResource(R.string.toolbar_scroll),
                ToolbarMode.COMPACT.pref to stringResource(R.string.toolbar_compact),
            ),
            selected = ToolbarMode.fromPref(toolbarMode).pref,
            onSelect = { viewModel.set(PrefKeys.TOOLBAR_MODE, it) },
        )
    }
    Group("Toolbar position") {
        SegmentedGroup(
            options = listOf(ToolbarPosition.BOTTOM.pref to "Bottom", ToolbarPosition.TOP.pref to "Top"),
            selected = ToolbarPosition.fromPref(toolbar).pref,
            onSelect = { viewModel.set(PrefKeys.TOOLBAR_POSITION, it) },
        )
    }
    Group { NavRow(null, stringResource(R.string.mods), null, onClick = onMods) }
}

@Composable
private fun PrivacySettings(viewModel: SettingsViewModel, onPasswords: () -> Unit, onSiteSettings: () -> Unit) {
    val tracking by viewModel.trackingProtection.collectAsStateWithLifecycle()
    val cookies by viewModel.cookiePolicy.collectAsStateWithLifecycle()
    val httpsOnly by viewModel.httpsOnly.collectAsStateWithLifecycle()
    val gpc by viewModel.globalPrivacyControl.collectAsStateWithLifecycle()
    val privatePasscode by viewModel.privateTabsPasscode.collectAsStateWithLifecycle()
    var passcodeDialog by remember { mutableStateOf(false) }
    Group {
        NavRow(icon = null, title = "Passwords", value = null, onClick = onPasswords)
        NavRow(null, "Site settings", null) { onSiteSettings() }
    }
    Group("Tracking protection", info = "Strict also blocks fingerprinters, and some sites may break. Changes apply to pages you load from now on.") {
        SegmentedGroup(
            options = TrackingProtection.entries.map { it.pref to it.label },
            selected = TrackingProtection.fromPref(tracking).pref,
            onSelect = { viewModel.set(PrefKeys.TRACKING_PROTECTION, it) },
        )
    }
    Group("Third-party cookies", info = "Blocking all of them is most private, but sign-in that relies on another site may fail.") {
        RadioGroup(
            options = CookiePolicy.entries.map { it.pref to it.label },
            selected = CookiePolicy.fromPref(cookies).pref,
            onSelect = { viewModel.set(PrefKeys.COOKIE_POLICY, it) },
        )
    }
    Group {
        SwitchRow(
            title = "HTTPS-Only mode",
            checked = httpsOnly,
            onChange = { viewModel.set(PrefKeys.HTTPS_ONLY, it) },
            info = "If a site doesn't support HTTPS, Pocket Zen explains that instead of loading it insecurely.",
        )
        SwitchRow(
            title = "Tell websites not to sell or share my data",
            checked = gpc,
            onChange = { viewModel.set(PrefKeys.GLOBAL_PRIVACY_CONTROL, it) },
            info = "Sends the Global Privacy Control signal. Sites decide whether to honour it.",
        )
        NavRow(
            icon = null,
            title = "Hide private tabs with a passcode",
            value = if (privatePasscode.isEmpty()) "Off" else "On",
            onClick = { passcodeDialog = true },
            info = "Type the passcode in the address bar to show private tabs.",
        )
    }
    ClearOnExitGroup(viewModel)
    if (passcodeDialog) PrivatePasscodeDialog(
        stored = privatePasscode,
        onDismiss = { passcodeDialog = false },
        onSave = { hash ->
            viewModel.set(PrefKeys.PRIVATE_TABS_PASSCODE, hash)
            passcodeDialog = false
        },
    )
}

@Composable
private fun ExtensionsSettings(viewModel: SettingsViewModel) {
    val manager = viewModel.extensionManager
    val extensions by manager.extensions.collectAsStateWithLifecycle()
    val installing by manager.installing.collectAsStateWithLifecycle()
    val installError by manager.installError.collectAsStateWithLifecycle()
    val refreshing by manager.refreshing.collectAsStateWithLifecycle()
    val listError by manager.listError.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = installing || refreshing || extensions.any { it.isBusy }

    Group {
        NavRow(null, "Find more add-ons", null) {
            openSettingsTab(context, "https://addons.mozilla.org/android/")
        }
        if (refreshing) {
            Row(
                Modifier.fillMaxWidth().padding(ZenSpacing.l),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            ) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text("Loading extensions")
            }
        }
        listError?.let { error ->
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = ZenSpacing.l))
            ZenButton(onClick = manager::refresh, enabled = !busy, modifier = Modifier.padding(ZenSpacing.m)) { Text("Retry") }
        }
        if (!refreshing && listError == null && extensions.none { it.id == UBLOCK_EXTENSION_ID }) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            ) {
                Text("uBlock Origin", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (installing) CircularProgressIndicator(Modifier.size(24.dp))
                ZenButton(onClick = manager::installUblock, enabled = !busy) {
                    Text(if (installing) "Installing" else "Install")
                }
            }
            installError?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s))
            }
        }
    }
    extensions.forEach { extension ->
        Group(extension.name) {
            InfoRow("Version", extension.version)
            if (extension.isBusy) {
                CircularProgressIndicator(Modifier.padding(horizontal = ZenSpacing.l).size(24.dp))
            }
            SwitchRow("Enabled", extension.enabled, { manager.setEnabled(extension.id, it) }, enabled = !busy)
            SwitchRow("Allow in private tabs", extension.allowedInPrivate, { manager.setAllowedInPrivate(extension.id, it) }, enabled = !busy)
            Row(Modifier.padding(ZenSpacing.m), horizontalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                extension.optionsPageUrl?.let { url ->
                    ZenButton(onClick = {
                        // Use the same activity result contract as History/Bookmarks, always in a normal tab.
                        (context as? Activity)?.let { activity ->
                            activity.setResult(Activity.RESULT_OK, Intent()
                                .putExtra(HistoryActivity.EXTRA_URL, url)
                                .putExtra(BookmarksActivity.EXTRA_NEW_TAB, true)
                                .putExtra(HistoryActivity.EXTRA_PRIVATE_TAB, false))
                            activity.finish()
                        }
                    }, enabled = !busy) { Text("Settings") }
                }
                ZenButton(onClick = { removeId = extension.id }, enabled = !busy) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
            extension.error?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s))
            }
        }
    }
    extensions.firstOrNull { it.id == removeId }?.let { extension ->
        AlertDialog(
            onDismissRequest = { removeId = null },
            title = { Text("Remove ${extension.name}?") },
            text = { Text("This removes the extension and its saved settings.") },
            confirmButton = {
                TextButton(onClick = { removeId = null; manager.uninstall(extension.id) }, enabled = !busy) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { removeId = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PrivatePasscodeDialog(stored: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var changing by remember(stored) { mutableStateOf(stored.isEmpty()) }
    var current by remember(stored) { mutableStateOf("") }
    var passcode by remember(stored) { mutableStateOf("") }
    var confirm by remember(stored) { mutableStateOf("") }
    var wrong by remember(stored) { mutableStateOf(false) }
    // PBKDF2 runs off the main thread; the scope dies with the dialog, so dismissing mid-hash drops the result.
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun hashing(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { try { block() } finally { busy = false } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hide private tabs with a passcode") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                if (changing) {
                    PasscodeField("Passcode", passcode, { passcode = it }, enabled = !busy)
                    PasscodeField("Confirm", confirm, { confirm = it }, enabled = !busy)
                    Text("Use at least 4 characters. Letters, digits and symbols are allowed.",
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    PasscodeField("Current passcode", current, { current = it; wrong = false }, isError = wrong, enabled = !busy)
                    if (wrong) Text("Wrong passcode", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (changing) {
                TextButton(
                    enabled = !busy && isValidPasscode(passcode) && passcode.trim() == confirm.trim(),
                    onClick = { hashing { onSave(withContext(Dispatchers.Default) { hashPasscode(passcode) }) } },
                ) { Text(if (busy) "Saving…" else "Save") }
            } else {
                Row {
                    TextButton(enabled = !busy, onClick = {
                        hashing {
                            if (withContext(Dispatchers.Default) { passcodeMatches(current, stored) }) {
                                changing = true
                                current = ""
                                wrong = false
                            } else wrong = true
                        }
                    }) { Text(if (busy) "Checking…" else "Change") }
                    TextButton(enabled = !busy, onClick = {
                        hashing {
                            if (withContext(Dispatchers.Default) { passcodeMatches(current, stored) }) onSave("") else wrong = true
                        }
                    }) { Text("Turn off") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PasscodeField(label: String, value: String, onChange: (String) -> Unit, isError: Boolean = false, enabled: Boolean = true) {
    ZenTextField(
        value = value,
        enabled = enabled,
        onValueChange = onChange,
        label = label,
        singleLine = true,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PermissionsSettings(viewModel: SettingsViewModel) {
    val sites by viewModel.sites.collectAsStateWithLifecycle()
    val busy by viewModel.permissionsBusy.collectAsStateWithLifecycle()
    val error by viewModel.permissionsError.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var clearAll by rememberSaveable { mutableStateOf(false) }
    val desktopSites by viewModel.desktopSites.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refreshSitePermissions() }

    SectionLabel(
        "Sites", Modifier.padding(horizontal = ZenSpacing.l),
        info = "Changes apply when you reload a site. Camera and microphone access lasts until the tab closes. Private sites aren't listed.",
    )
    if (busy) CircularProgressIndicator(Modifier.padding(ZenSpacing.l).size(24.dp))
    error?.let {
        Note(it)
        ZenButton(onClick = viewModel::refreshSitePermissions, enabled = !busy, modifier = Modifier.padding(horizontal = ZenSpacing.m)) { Text("Retry") }
    }
    if (!busy && error == null && sites.isEmpty() && desktopSites.isEmpty()) Note("No saved site settings yet.")
    sites.forEach { site ->
        Group {
            NavRow(null, site.host, null, modifier = Modifier.semantics { stateDescription = if (expanded == site.host) "Expanded" else "Collapsed" }) {
                expanded = if (expanded == site.host) null else site.host
            }
            if (expanded == site.host) {
                site.permissions.forEach { permission ->
                    Text(
                        storedPermissionName(permission.permission),
                        Modifier.padding(start = ZenSpacing.l, end = ZenSpacing.l, top = ZenSpacing.s).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Note(permission.uri)
                    permission.thirdPartyOrigin?.takeIf { it.isNotBlank() }?.let { Note("Embedded site: $it") }
                    permission.contextId?.takeIf { it.isNotBlank() }?.let { Note("Container: $it") }
                    val choices = listOf(ContentPermission.VALUE_ALLOW to "Allow", ContentPermission.VALUE_DENY to "Block") +
                        if (permission.permission == PermissionDelegate.PERMISSION_TRACKING) emptyList()
                        else listOf(ContentPermission.VALUE_PROMPT to "Ask")
                    ZenSegmented(
                        choices.map { it.first }, permission.value, { viewModel.setSitePermission(permission, it) },
                        Modifier.padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.s), enabled = !busy,
                    ) { value -> Text(choices.first { it.first == value }.second) }
                }
                ZenButton(onClick = { viewModel.resetSitePermissions(site.host) }, enabled = !busy,
                    modifier = Modifier.padding(ZenSpacing.m)) { Text("Reset") }
            }
        }
    }
    desktopSites.forEach { host ->
        Group {
            Text(host, Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s), style = MaterialTheme.typography.bodyLarge)
            Note(stringResource(R.string.site_desktop_layout))
            ZenButton(onClick = { viewModel.forgetDesktopSite(host) },
                modifier = Modifier.padding(ZenSpacing.m)) { Text(stringResource(R.string.site_forget)) }
        }
    }
    ZenButton(onClick = { clearAll = true }, enabled = !busy && (sites.isNotEmpty() || desktopSites.isNotEmpty()),
        modifier = Modifier.padding(ZenSpacing.m)) { Text("Clear all site settings") }
    if (clearAll) AlertDialog(
        onDismissRequest = { clearAll = false },
        title = { Text("Clear all site settings?") },
        text = { Text("Saved site permissions and desktop layouts will be reset. Sites can request permission again.") },
        confirmButton = { TextButton(onClick = { clearAll = false; viewModel.resetSitePermissions() }) { Text("Clear all") } },
        dismissButton = { TextButton(onClick = { clearAll = false }) { Text("Cancel") } },
    )
}

@Composable
private fun DataSettings(viewModel: SettingsViewModel) {
    val openTabs by viewModel.openTabsSummary.collectAsStateWithLifecycle()
    val historyCount by viewModel.historyCount.collectAsStateWithLifecycle()
    val deleting by viewModel.deleting.collectAsStateWithLifecycle()
    var selected by remember {
        mutableStateOf(setOf(
            SettingsViewModel.ClearTarget.HISTORY,
            SettingsViewModel.ClearTarget.SITE_DATA,
            SettingsViewModel.ClearTarget.CACHE,
        ))
    }
    var confirm by remember { mutableStateOf(false) }
    Group {
        SettingsViewModel.ClearTarget.entries.forEach { target ->
            // Counts and what a deletion costs you stay visible; plain explanations do not.
            val summary = when (target) {
                SettingsViewModel.ClearTarget.OPEN_TABS -> openTabs
                SettingsViewModel.ClearTarget.HISTORY -> if (historyCount == 1) "1 address" else "$historyCount addresses"
                SettingsViewModel.ClearTarget.PASSWORDS -> "Deletes all saved logins from this device"
                SettingsViewModel.ClearTarget.SITE_DATA -> "You'll be signed out of most sites"
                SettingsViewModel.ClearTarget.CACHE -> null
                SettingsViewModel.ClearTarget.PERMISSIONS -> null
            }
            Row(
                Modifier.fillMaxWidth().toggleable(
                    value = target in selected,
                    enabled = !deleting,
                    role = Role.Checkbox,
                    onValueChange = { checked -> selected = if (checked) selected + target else selected - target },
                ).padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            ) {
                Checkbox(checked = target in selected, onCheckedChange = null, enabled = !deleting)
                Column(Modifier.weight(1f)) {
                    Text(target.title, style = MaterialTheme.typography.bodyLarge)
                    summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
    ZenButton(
        onClick = { confirm = true },
        enabled = selected.isNotEmpty() && !deleting,
        modifier = Modifier.padding(vertical = ZenSpacing.s).fillMaxWidth(),
    ) { Text("Delete browsing data", color = MaterialTheme.colorScheme.error) }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete browsing data?") },
            text = {
                Text(
                    "Delete the following for all sites?\n\n" +
                        SettingsViewModel.ClearTarget.entries.filter { it in selected }.joinToString("\n") { it.title } +
                        (if (SettingsViewModel.ClearTarget.OPEN_TABS in selected) "\n\n" + stringResource(R.string.delete_open_tabs_note) else "") +
                        "\n\nThis can't be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    viewModel.clearData(selected)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AccessibilitySettings(viewModel: SettingsViewModel) {
    val follow by viewModel.fontFollowSystem.collectAsStateWithLifecycle()
    val scale by viewModel.fontScalePercent.collectAsStateWithLifecycle()
    val forceZoom by viewModel.forceZoom.collectAsStateWithLifecycle()
    val reduceMotion by viewModel.reduceMotion.collectAsStateWithLifecycle()

    Group {
        SwitchRow("Use Android's text size for websites", follow, { viewModel.set(PrefKeys.FONT_FOLLOW_SYSTEM, it) })
        if (!follow) {
            var draft by remember(scale) { mutableFloatStateOf(scale.toFloat()) }
            val percent = (draft / 10f).roundToInt() * 10
            Column(Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s)) {
                Text("Website text size: $percent%", style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = draft,
                    onValueChange = { draft = it },
                    onValueChangeFinished = { viewModel.set(PrefKeys.FONT_SCALE_PERCENT, percent) },
                    valueRange = EngineConfig.MIN_FONT_PERCENT.toFloat()..EngineConfig.MAX_FONT_PERCENT.toFloat(),
                    steps = (EngineConfig.MAX_FONT_PERCENT - EngineConfig.MIN_FONT_PERCENT) / 10 - 1,
                    modifier = Modifier.semantics { stateDescription = "$percent percent" },
                )
                Text(
                    "The quick brown fox jumps over the lazy dog.",
                    fontSize = (16 * percent / 100f).sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    Group {
        SwitchRow("Allow zooming on all websites", forceZoom, { viewModel.set(PrefKeys.FORCE_ZOOM, it) })
        SwitchRow(
            "Reduce motion", reduceMotion, { viewModel.set(PrefKeys.REDUCE_MOTION, it) },
            info = "Turns off Pocket Zen's animations. Android's \"Remove animations\" setting does this too.",
        )
    }
}

@Composable
private fun AboutSettings(viewModel: SettingsViewModel, onPrivacyNotice: () -> Unit, onLicenses: () -> Unit) {
    val remote by viewModel.remoteDebugging.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val updatesEnabled by viewModel.checkForUpdates.collectAsStateWithLifecycle()
    val checking by viewModel.releaseUpdates.checking.collectAsStateWithLifecycle()
    val updateResult by viewModel.releaseUpdates.result.collectAsStateWithLifecycle()
    val release by viewModel.releaseUpdates.available.collectAsStateWithLifecycle()
    Group("Pocket Zen", info = stringResource(R.string.about_welcome_file)) {
        InfoRow("Pocket Zen", "Version ${app.zen.browser.BuildConfig.VERSION_NAME}")
        InfoRow("Web engine", "GeckoView ${org.mozilla.geckoview.BuildConfig.MOZILLA_VERSION}")
    }
    Group {
        SwitchRow("Check for updates", updatesEnabled, { viewModel.set(PrefKeys.CHECK_FOR_UPDATES, it) },
            info = "Checks GitHub once a day when you open Pocket Zen. No usage data is sent.")
        ZenButton(onClick = { viewModel.releaseUpdates.check(manual = true) }, enabled = !checking,
            modifier = Modifier.padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.s)) {
            Text(if (checking) "Checking for updates…" else "Check now")
        }
        updateResult?.let { Note(it) }
        release?.let { available ->
            NavRow(null, "Pocket Zen ${available.tag} is available", null) {
                openSettingsTab(context, available.url)
            }
        }
    }
    Group {
        NavRow(null, "Website", null) { openSettingsTab(context, WEBSITE_URL) }
        NavRow(null, Section.PRIVACY_NOTICE.title, null,
            info = "Pocket Zen has no account and sends no usage data. Searches go to the search engine you choose.") { onPrivacyNotice() }
        NavRow(null, Section.LICENSES.title, null) { onLicenses() }
    }
    // The attribution stays visible: it says who Pocket Zen is not.
    Note("Pocket Zen is an independent community project. Its design is inspired by Zen Browser. It is not made, endorsed or supported by the Zen Browser team or by Mozilla. Open source under the Mozilla Public License 2.0.")
    Group("For developers") {
        SwitchRow(
            title = "Remote debugging via USB",
            checked = remote,
            onChange = { viewModel.set(PrefKeys.REMOTE_DEBUGGING, it) },
            info = "Lets Firefox on a connected computer inspect pages open in Pocket Zen. Leave it off when you're not using it.",
        )
    }
}

// -------------------------------------------------------------------------------------------------------------
// Building blocks
// -------------------------------------------------------------------------------------------------------------

private val GroupShape = RoundedCornerShape(PageCardRadius)

/** A raised card of rows on the ground, with an optional section label above it. */
@Composable
internal fun Group(label: String? = null, info: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (label != null) SectionLabel(label, Modifier.padding(start = ZenSpacing.l, end = ZenSpacing.xs, top = ZenSpacing.s).heightIn(min = ZenSize.touchTarget), info)
    Column(
        Modifier.padding(vertical = ZenSpacing.xs).fillMaxWidth().zenRaised(GroupShape).clip(GroupShape).padding(vertical = ZenSpacing.xs),
        content = content,
    )
}

/** The row title, with an (i) right after it when the name alone is not enough. */
@Composable
internal fun RowScope.RowTitle(title: String, info: String?) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge)
        if (info != null) InfoButton(info, title)
    }
}

@Composable
internal fun NavRow(icon: ImageVector?, title: String, value: String?, modifier: Modifier = Modifier, info: String? = null, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(ZenSpacing.l))
        }
        RowTitle(title, info)
        value?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true, info: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowTitle(title, info)
        ZenSwitch(checked, enabled = enabled)
    }
}

@Composable
private fun RadioGroup(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.selectableGroup()) {
        options.forEach { (value, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ZenSize.touchTarget + ZenSpacing.s)
                    .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) })
                    .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label, Modifier.padding(start = ZenSpacing.l), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Two to four short choices as a pressed-in track with the chosen one raised. */
@Composable
internal fun SegmentedGroup(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    ZenSegmented(
        options.map { it.first }, selected, onSelect,
        Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.s),
    ) { value -> Text(options.first { it.first == value }.second) }
}

/** A short line of data or an error, not help: help goes in an (i). */
@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
    )
}

@Composable
private fun InfoRow(title: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val WEBSITE_URL = "https://pocket-zen.pages.dev/"

private fun openSettingsTab(context: Context, url: String) {
    (context as? Activity)?.let { activity ->
        activity.setResult(Activity.RESULT_OK, Intent()
            .putExtra(HistoryActivity.EXTRA_URL, url)
            .putExtra(BookmarksActivity.EXTRA_NEW_TAB, true)
            .putExtra(HistoryActivity.EXTRA_PRIVATE_TAB, false))
        activity.finish()
    }
}

@Composable
private fun SearchEngineDialog(
    currentEngine: SearchEngine,
    savedTemplate: String,
    onDismiss: () -> Unit,
    onSave: (SearchEngine, String) -> Unit,
) {
    var selected by rememberSaveable(currentEngine) { mutableStateOf(currentEngine) }
    var template by rememberSaveable(savedTemplate) { mutableStateOf(savedTemplate) }
    var showError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search engine") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZenSpacing.xs)) {
                Column(Modifier.selectableGroup()) {
                    SearchEngine.entries.forEach { engine ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected == engine,
                                    role = Role.RadioButton,
                                    onClick = { selected = engine; showError = false },
                                )
                                .heightIn(min = ZenSize.touchTarget),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected == engine, onClick = null)
                            Text(engine.label, modifier = Modifier.padding(start = ZenSpacing.m))
                        }
                    }
                }
                if (selected == SearchEngine.CUSTOM) {
                    ZenTextField(
                        value = template,
                        onValueChange = { template = it; showError = false },
                        modifier = Modifier.fillMaxWidth(),
                        label = "Search address",
                        placeholder = "https://example.com/search?q=%s",
                        isError = showError,
                        supportingText = if (showError) { { Text("Must start with https:// and contain %s") } } else null,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (selected == SearchEngine.CUSTOM && !isValidCustomTemplate(template)) showError = true
                else onSave(selected, template.trim())
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
