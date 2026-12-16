/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Zen Browser Preferences Keys
 * Mirrors the desktop zen.yaml preferences structure.
 * Uses type-erased references to hide DataStore generics from KAPT.
 */
object ZenPrefs {

    // General
    object General {
        @Suppress("UNCHECKED_CAST")
        val FIRST_RUN_COMPLETE: Any = PreferenceKeys.FIRST_RUN_COMPLETE
        @Suppress("UNCHECKED_CAST")
        val DEFAULT_BROWSER_CHECKED: Any = PreferenceKeys.DEFAULT_BROWSER_CHECKED
        @Suppress("UNCHECKED_CAST")
        val HOMEPAGE: Any = PreferenceKeys.HOMEPAGE
        @Suppress("UNCHECKED_CAST")
        val SEARCH_ENGINE: Any = PreferenceKeys.SEARCH_ENGINE
        @Suppress("UNCHECKED_CAST")
        val THEME: Any = PreferenceKeys.THEME
        @Suppress("UNCHECKED_CAST")
        val COMPACT_MODE: Any = PreferenceKeys.COMPACT_MODE
        @Suppress("UNCHECKED_CAST")
        val VERTICAL_TABS: Any = PreferenceKeys.VERTICAL_TABS
        @Suppress("UNCHECKED_CAST")
        val SHOW_TAB_COUNT: Any = PreferenceKeys.SHOW_TAB_COUNT
    }

    // Workspaces (Spaces)
    object Workspaces {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.WORKSPACES_ENABLED
        @Suppress("UNCHECKED_CAST")
        val CURRENT_WORKSPACE_ID: Any = PreferenceKeys.CURRENT_WORKSPACE_ID
        @Suppress("UNCHECKED_CAST")
        val WORKSPACE_ORDER: Any = PreferenceKeys.WORKSPACE_ORDER
        @Suppress("UNCHECKED_CAST")
        val AUTO_CREATE_WORKSPACE: Any = PreferenceKeys.AUTO_CREATE_WORKSPACE
    }

    // Tabs
    object Tabs {
        @Suppress("UNCHECKED_CAST")
        val TAB_BEHAVIOR: Any = PreferenceKeys.TAB_BEHAVIOR
        @Suppress("UNCHECKED_CAST")
        val CLOSE_TAB_BEHAVIOR: Any = PreferenceKeys.CLOSE_TAB_BEHAVIOR
        @Suppress("UNCHECKED_CAST")
        val PINNED_TAB_COUNT: Any = PreferenceKeys.PINNED_TAB_COUNT
        @Suppress("UNCHECKED_CAST")
        val MIN_TAB_WIDTH: Any = PreferenceKeys.MIN_TAB_WIDTH
        @Suppress("UNCHECKED_CAST")
        val MAX_TAB_WIDTH: Any = PreferenceKeys.MAX_TAB_WIDTH
        @Suppress("UNCHECKED_CAST")
        val SHOW_FAVICONS: Any = PreferenceKeys.SHOW_FAVICONS
        @Suppress("UNCHECKED_CAST")
        val SHOW_CLOSE_BUTTONS: Any = PreferenceKeys.SHOW_CLOSE_BUTTONS
        @Suppress("UNCHECKED_CAST")
        val TAB_PREVIEW_ON_HOVER: Any = PreferenceKeys.TAB_PREVIEW_ON_HOVER
    }

    // Glance Mode
    object Glance {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.GLANCE_ENABLED
        @Suppress("UNCHECKED_CAST")
        val PREVIEW_DELAY_MS: Any = PreferenceKeys.GLANCE_PREVIEW_DELAY_MS
        @Suppress("UNCHECKED_CAST")
        val PREVIEW_SIZE: Any = PreferenceKeys.GLANCE_PREVIEW_SIZE
        @Suppress("UNCHECKED_CAST")
        val SHOW_ON_LONG_PRESS: Any = PreferenceKeys.GLANCE_SHOW_ON_LONG_PRESS
    }

    // Split View
    object SplitView {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.SPLIT_VIEW_ENABLED
        @Suppress("UNCHECKED_CAST")
        val DEFAULT_LAYOUT: Any = PreferenceKeys.SPLIT_VIEW_DEFAULT_LAYOUT
        @Suppress("UNCHECKED_CAST")
        val REMEMBER_LAYOUT: Any = PreferenceKeys.SPLIT_VIEW_REMEMBER_LAYOUT
    }

    // Compact Mode
    object CompactMode {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.COMPACT_ENABLED
        @Suppress("UNCHECKED_CAST")
        val AUTO_HIDE_TOOLBAR: Any = PreferenceKeys.COMPACT_AUTO_HIDE_TOOLBAR
        @Suppress("UNCHECKED_CAST")
        val AUTO_HIDE_SIDEBAR: Any = PreferenceKeys.COMPACT_AUTO_HIDE_SIDEBAR
        @Suppress("UNCHECKED_CAST")
        val TRIGGER_THRESHOLD_DP: Any = PreferenceKeys.COMPACT_TRIGGER_THRESHOLD_DP
        @Suppress("UNCHECKED_CAST")
        val ANIMATION_DURATION_MS: Any = PreferenceKeys.COMPACT_ANIMATION_DURATION_MS
    }

    // Mods System
    object Mods {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.MODS_ENABLED
        @Suppress("UNCHECKED_CAST")
        val AUTO_UPDATE: Any = PreferenceKeys.MODS_AUTO_UPDATE
        @Suppress("UNCHECKED_CAST")
        val INSTALLED_MODS: Any = PreferenceKeys.INSTALLED_MODS
        @Suppress("UNCHECKED_CAST")
        val ENABLED_MODS: Any = PreferenceKeys.ENABLED_MODS
    }

    // Boosts (Per-domain CSS)
    object Boosts {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.BOOSTS_ENABLED
        @Suppress("UNCHECKED_CAST")
        val CUSTOM_BOOSTS: Any = PreferenceKeys.CUSTOM_BOOSTS
    }

    // Space Routing
    object SpaceRouting {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.SPACE_ROUTING_ENABLED
        @Suppress("UNCHECKED_CAST")
        val RULES: Any = PreferenceKeys.SPACE_ROUTING_RULES
    }

    // Live Folders
    object LiveFolders {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.LIVE_FOLDERS_ENABLED
        @Suppress("UNCHECKED_CAST")
        val SOURCES: Any = PreferenceKeys.LIVE_FOLDERS_SOURCES
        @Suppress("UNCHECKED_CAST")
        val REFRESH_INTERVAL_MIN: Any = PreferenceKeys.LIVE_FOLDERS_REFRESH_INTERVAL_MIN
    }

    // Extensions
    object Extensions {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.EXTENSIONS_ENABLED
        @Suppress("UNCHECKED_CAST")
        val INSTALLED_EXTENSIONS: Any = PreferenceKeys.INSTALLED_EXTENSIONS
        @Suppress("UNCHECKED_CAST")
        val ALLOW_UNKNOWN_SOURCES: Any = PreferenceKeys.ALLOW_UNKNOWN_SOURCES
    }

    // Privacy & Security
    object Privacy {
        @Suppress("UNCHECKED_CAST")
        val BLOCK_TRACKERS: Any = PreferenceKeys.BLOCK_TRACKERS
        @Suppress("UNCHECKED_CAST")
        val BLOCK_THIRD_PARTY_COOKIES: Any = PreferenceKeys.BLOCK_THIRD_PARTY_COOKIES
        @Suppress("UNCHECKED_CAST")
        val HTTPS_ONLY: Any = PreferenceKeys.HTTPS_ONLY
        @Suppress("UNCHECKED_CAST")
        val DNS_OVER_HTTPS: Any = PreferenceKeys.DNS_OVER_HTTPS
        @Suppress("UNCHECKED_CAST")
        val CLEAR_ON_EXIT: Any = PreferenceKeys.CLEAR_ON_EXIT
        @Suppress("UNCHECKED_CAST")
        val CLEAR_ON_EXIT_DATA: Any = PreferenceKeys.CLEAR_ON_EXIT_DATA
    }

    // Appearance
    object Appearance {
        @Suppress("UNCHECKED_CAST")
        val ACCENT_COLOR: Any = PreferenceKeys.ACCENT_COLOR
        @Suppress("UNCHECKED_CAST")
        val FONT_SIZE: Any = PreferenceKeys.FONT_SIZE
        @Suppress("UNCHECKED_CAST")
        val FONT_FAMILY: Any = PreferenceKeys.FONT_FAMILY
        @Suppress("UNCHECKED_CAST")
        val ROUNDED_CORNERS: Any = PreferenceKeys.ROUNDED_CORNERS
        @Suppress("UNCHECKED_CAST")
        val ANIMATIONS_ENABLED: Any = PreferenceKeys.ANIMATIONS_ENABLED
        @Suppress("UNCHECKED_CAST")
        val DENSITY: Any = PreferenceKeys.DENSITY
    }

    // Sync
    object Sync {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.SYNC_ENABLED
        @Suppress("UNCHECKED_CAST")
        val ACCOUNT_EMAIL: Any = PreferenceKeys.ACCOUNT_EMAIL
        @Suppress("UNCHECKED_CAST")
        val SYNC_TABS: Any = PreferenceKeys.SYNC_TABS
        @Suppress("UNCHECKED_CAST")
        val SYNC_HISTORY: Any = PreferenceKeys.SYNC_HISTORY
        @Suppress("UNCHECKED_CAST")
        val SYNC_BOOKMARKS: Any = PreferenceKeys.SYNC_BOOKMARKS
        @Suppress("UNCHECKED_CAST")
        val SYNC_PREFERENCES: Any = PreferenceKeys.SYNC_PREFERENCES
        @Suppress("UNCHECKED_CAST")
        val SYNC_EXTENSIONS: Any = PreferenceKeys.SYNC_EXTENSIONS
        @Suppress("UNCHECKED_CAST")
        val LAST_SYNC_TIME: Any = PreferenceKeys.LAST_SYNC_TIME
    }

    // Developer
    object Developer {
        @Suppress("UNCHECKED_CAST")
        val ENABLED: Any = PreferenceKeys.DEVELOPER_ENABLED
        @Suppress("UNCHECKED_CAST")
        val REMOTE_DEBUGGING: Any = PreferenceKeys.REMOTE_DEBUGGING
        @Suppress("UNCHECKED_CAST")
        val SHOW_PERFORMANCE: Any = PreferenceKeys.SHOW_PERFORMANCE
        @Suppress("UNCHECKED_CAST")
        val CUSTOM_USER_AGENT: Any = PreferenceKeys.CUSTOM_USER_AGENT
    }

    // Migration
    object Migration {
        @Suppress("UNCHECKED_CAST")
        val DESKTOP_PROFILE_IMPORTED: Any = PreferenceKeys.DESKTOP_PROFILE_IMPORTED
        @Suppress("UNCHECKED_CAST")
        val IMPORTED_BOOKMARKS: Any = PreferenceKeys.IMPORTED_BOOKMARKS
        @Suppress("UNCHECKED_CAST")
        val IMPORTED_HISTORY: Any = PreferenceKeys.IMPORTED_HISTORY
        @Suppress("UNCHECKED_CAST")
        val IMPORTED_PASSWORDS: Any = PreferenceKeys.IMPORTED_PASSWORDS
    }
}

