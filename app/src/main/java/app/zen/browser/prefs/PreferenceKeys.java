/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs;

import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesKeys;

/**
 * Java-based preference keys to hide DataStore generics from KAPT.
 * KAPT does not analyze Java generic signatures the same way as Kotlin.
 */
public final class PreferenceKeys {

    private PreferenceKeys() {}

    // General
    public static final Preferences.Key<Boolean> FIRST_RUN_COMPLETE = PreferencesKeys.booleanKey("zen.general.first_run_complete");
    public static final Preferences.Key<Boolean> DEFAULT_BROWSER_CHECKED = PreferencesKeys.booleanKey("zen.general.default_browser_checked");
    public static final Preferences.Key<String> HOMEPAGE = PreferencesKeys.stringKey("zen.general.homepage");
    public static final Preferences.Key<String> SEARCH_ENGINE = PreferencesKeys.stringKey("zen.general.search_engine");
    public static final Preferences.Key<String> THEME = PreferencesKeys.stringKey("zen.general.theme");
    public static final Preferences.Key<Boolean> COMPACT_MODE = PreferencesKeys.booleanKey("zen.general.compact_mode");
    public static final Preferences.Key<Boolean> VERTICAL_TABS = PreferencesKeys.booleanKey("zen.general.vertical_tabs");
    public static final Preferences.Key<Boolean> SHOW_TAB_COUNT = PreferencesKeys.booleanKey("zen.general.show_tab_count");

    // Workspaces (Spaces)
    public static final Preferences.Key<Boolean> WORKSPACES_ENABLED = PreferencesKeys.booleanKey("zen.workspaces.enabled");
    public static final Preferences.Key<String> CURRENT_WORKSPACE_ID = PreferencesKeys.stringKey("zen.workspaces.current_id");
    public static final Preferences.Key<java.util.Set<String>> WORKSPACE_ORDER = PreferencesKeys.stringSetKey("zen.workspaces.order");
    public static final Preferences.Key<Boolean> AUTO_CREATE_WORKSPACE = PreferencesKeys.booleanKey("zen.workspaces.auto_create");

    // Tabs
    public static final Preferences.Key<String> TAB_BEHAVIOR = PreferencesKeys.stringKey("zen.tabs.behavior");
    public static final Preferences.Key<String> CLOSE_TAB_BEHAVIOR = PreferencesKeys.stringKey("zen.tabs.close_behavior");
    public static final Preferences.Key<Integer> PINNED_TAB_COUNT = PreferencesKeys.intKey("zen.tabs.pinned_count");
    public static final Preferences.Key<Integer> MIN_TAB_WIDTH = PreferencesKeys.intKey("zen.tabs.min_width");
    public static final Preferences.Key<Integer> MAX_TAB_WIDTH = PreferencesKeys.intKey("zen.tabs.max_width");
    public static final Preferences.Key<Boolean> SHOW_FAVICONS = PreferencesKeys.booleanKey("zen.tabs.show_favicons");
    public static final Preferences.Key<Boolean> SHOW_CLOSE_BUTTONS = PreferencesKeys.booleanKey("zen.tabs.show_close_buttons");
    public static final Preferences.Key<Boolean> TAB_PREVIEW_ON_HOVER = PreferencesKeys.booleanKey("zen.tabs.preview_on_hover");

    // Glance Mode
    public static final Preferences.Key<Boolean> GLANCE_ENABLED = PreferencesKeys.booleanKey("zen.glance.enabled");
    public static final Preferences.Key<Integer> GLANCE_PREVIEW_DELAY_MS = PreferencesKeys.intKey("zen.glance.preview_delay_ms");
    public static final Preferences.Key<String> GLANCE_PREVIEW_SIZE = PreferencesKeys.stringKey("zen.glance.preview_size");
    public static final Preferences.Key<Boolean> GLANCE_SHOW_ON_LONG_PRESS = PreferencesKeys.booleanKey("zen.glance.show_on_long_press");

    // Split View
    public static final Preferences.Key<Boolean> SPLIT_VIEW_ENABLED = PreferencesKeys.booleanKey("zen.splitview.enabled");
    public static final Preferences.Key<String> SPLIT_VIEW_DEFAULT_LAYOUT = PreferencesKeys.stringKey("zen.splitview.default_layout");
    public static final Preferences.Key<Boolean> SPLIT_VIEW_REMEMBER_LAYOUT = PreferencesKeys.booleanKey("zen.splitview.remember_layout");

    // Compact Mode
    public static final Preferences.Key<Boolean> COMPACT_ENABLED = PreferencesKeys.booleanKey("zen.compact.enabled");
    public static final Preferences.Key<Boolean> COMPACT_AUTO_HIDE_TOOLBAR = PreferencesKeys.booleanKey("zen.compact.auto_hide_toolbar");
    public static final Preferences.Key<Boolean> COMPACT_AUTO_HIDE_SIDEBAR = PreferencesKeys.booleanKey("zen.compact.auto_hide_sidebar");
    public static final Preferences.Key<Integer> COMPACT_TRIGGER_THRESHOLD_DP = PreferencesKeys.intKey("zen.compact.trigger_threshold_dp");
    public static final Preferences.Key<Integer> COMPACT_ANIMATION_DURATION_MS = PreferencesKeys.intKey("zen.compact.animation_duration_ms");

    // Mods System
    public static final Preferences.Key<Boolean> MODS_ENABLED = PreferencesKeys.booleanKey("zen.mods.enabled");
    public static final Preferences.Key<Boolean> MODS_AUTO_UPDATE = PreferencesKeys.booleanKey("zen.mods.auto_update");
    public static final Preferences.Key<java.util.Set<String>> INSTALLED_MODS = PreferencesKeys.stringSetKey("zen.mods.installed");
    public static final Preferences.Key<java.util.Set<String>> ENABLED_MODS = PreferencesKeys.stringSetKey("zen.mods.enabled_ids");

    // Boosts (Per-domain CSS)
    public static final Preferences.Key<Boolean> BOOSTS_ENABLED = PreferencesKeys.booleanKey("zen.boosts.enabled");
    public static final Preferences.Key<String> CUSTOM_BOOSTS = PreferencesKeys.stringKey("zen.boosts.custom");

    // Space Routing
    public static final Preferences.Key<Boolean> SPACE_ROUTING_ENABLED = PreferencesKeys.booleanKey("zen.spacerouting.enabled");
    public static final Preferences.Key<String> SPACE_ROUTING_RULES = PreferencesKeys.stringKey("zen.spacerouting.rules");

    // Live Folders
    public static final Preferences.Key<Boolean> LIVE_FOLDERS_ENABLED = PreferencesKeys.booleanKey("zen.livefolders.enabled");
    public static final Preferences.Key<String> LIVE_FOLDERS_SOURCES = PreferencesKeys.stringKey("zen.livefolders.sources");
    public static final Preferences.Key<Integer> LIVE_FOLDERS_REFRESH_INTERVAL_MIN = PreferencesKeys.intKey("zen.livefolders.refresh_interval_min");

    // Extensions
    public static final Preferences.Key<Boolean> EXTENSIONS_ENABLED = PreferencesKeys.booleanKey("zen.extensions.enabled");
    public static final Preferences.Key<String> INSTALLED_EXTENSIONS = PreferencesKeys.stringKey("zen.extensions.installed");
    public static final Preferences.Key<Boolean> ALLOW_UNKNOWN_SOURCES = PreferencesKeys.booleanKey("zen.extensions.allow_unknown_sources");

    // Privacy & Security
    public static final Preferences.Key<Boolean> BLOCK_TRACKERS = PreferencesKeys.booleanKey("zen.privacy.block_trackers");
    public static final Preferences.Key<Boolean> BLOCK_THIRD_PARTY_COOKIES = PreferencesKeys.booleanKey("zen.privacy.block_third_party_cookies");
    public static final Preferences.Key<Boolean> HTTPS_ONLY = PreferencesKeys.booleanKey("zen.privacy.https_only");
    public static final Preferences.Key<String> DNS_OVER_HTTPS = PreferencesKeys.stringKey("zen.privacy.doh");
    public static final Preferences.Key<Boolean> CLEAR_ON_EXIT = PreferencesKeys.booleanKey("zen.privacy.clear_on_exit");
    public static final Preferences.Key<java.util.Set<String>> CLEAR_ON_EXIT_DATA = PreferencesKeys.stringSetKey("zen.privacy.clear_on_exit_data");

    // Appearance
    public static final Preferences.Key<String> ACCENT_COLOR = PreferencesKeys.stringKey("zen.appearance.accent_color");
    public static final Preferences.Key<Integer> FONT_SIZE = PreferencesKeys.intKey("zen.appearance.font_size");
    public static final Preferences.Key<String> FONT_FAMILY = PreferencesKeys.stringKey("zen.appearance.font_family");
    public static final Preferences.Key<Boolean> ROUNDED_CORNERS = PreferencesKeys.booleanKey("zen.appearance.rounded_corners");
    public static final Preferences.Key<Boolean> ANIMATIONS_ENABLED = PreferencesKeys.booleanKey("zen.appearance.animations");
    public static final Preferences.Key<String> DENSITY = PreferencesKeys.stringKey("zen.appearance.density");

    // Sync
    public static final Preferences.Key<Boolean> SYNC_ENABLED = PreferencesKeys.booleanKey("zen.sync.enabled");
    public static final Preferences.Key<String> ACCOUNT_EMAIL = PreferencesKeys.stringKey("zen.sync.account_email");
    public static final Preferences.Key<Boolean> SYNC_TABS = PreferencesKeys.booleanKey("zen.sync.tabs");
    public static final Preferences.Key<Boolean> SYNC_HISTORY = PreferencesKeys.booleanKey("zen.sync.history");
    public static final Preferences.Key<Boolean> SYNC_BOOKMARKS = PreferencesKeys.booleanKey("zen.sync.bookmarks");
    public static final Preferences.Key<Boolean> SYNC_PREFERENCES = PreferencesKeys.booleanKey("zen.sync.preferences");
    public static final Preferences.Key<Boolean> SYNC_EXTENSIONS = PreferencesKeys.booleanKey("zen.sync.extensions");
    public static final Preferences.Key<Long> LAST_SYNC_TIME = PreferencesKeys.longKey("zen.sync.last_sync_time");

    // Developer
    public static final Preferences.Key<Boolean> DEVELOPER_ENABLED = PreferencesKeys.booleanKey("zen.developer.enabled");
    public static final Preferences.Key<Boolean> REMOTE_DEBUGGING = PreferencesKeys.booleanKey("zen.developer.remote_debugging");
    public static final Preferences.Key<Boolean> SHOW_PERFORMANCE = PreferencesKeys.booleanKey("zen.developer.show_performance");
    public static final Preferences.Key<String> CUSTOM_USER_AGENT = PreferencesKeys.stringKey("zen.developer.custom_user_agent");

    // Migration
    public static final Preferences.Key<Boolean> DESKTOP_PROFILE_IMPORTED = PreferencesKeys.booleanKey("zen.migration.desktop_imported");
    public static final Preferences.Key<Boolean> IMPORTED_BOOKMARKS = PreferencesKeys.booleanKey("zen.migration.imported_bookmarks");
    public static final Preferences.Key<Boolean> IMPORTED_HISTORY = PreferencesKeys.booleanKey("zen.migration.imported_history");
    public static final Preferences.Key<Boolean> IMPORTED_PASSWORDS = PreferencesKeys.booleanKey("zen.migration.imported_passwords");
}