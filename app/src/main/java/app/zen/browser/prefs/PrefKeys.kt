/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

/**
 * Preference keys that the app actually reads. Every setting shown in Settings must be listed here and have
 * a consumer; keys from the old desktop-mirroring list (PreferenceKeys.java) that nothing reads are not exposed.
 */
object PrefKeys {
    const val ONBOARDING_DONE = "zen.onboarding.done"

    // General
    const val SEARCH_ENGINE = "zen.general.search_engine"
    const val SEARCH_CUSTOM_TEMPLATE = "zen.general.search_custom_template"
    const val OPEN_LINKS_IN_APPS = "zen.general.open_links_in_apps"
    const val PLAY_MEDIA_IN_BACKGROUND = "zen.general.play_media_in_background"
    const val OFFER_TRANSLATION = "zen.general.offer_translation"

    // Appearance
    /** "dark" (default) | "system" | "light". Shown as Settings > Appearance > Theme. */
    const val THEME = "zen.general.theme"
    /** Accent colour, a [app.zen.browser.ui.theme.ZenAccent] pref: "peach" (default) | "sage" | "sky" | "lavender" | "rose". */
    const val PALETTE = "zen.appearance.palette"
    /** Colour dial: one to three "hue:strength" dots joined by ";" (ui/theme/ColourDial.kt). Empty: the plain ground and [PALETTE]. */
    const val COLOUR_DOTS = "zen.appearance.colour_dots"
    /** Speckle on the ground, 0 (default) to 100. */
    const val COLOUR_GRAIN = "zen.appearance.colour_grain"
    /** "bottom" | "top" */
    const val TOOLBAR_POSITION = "zen.appearance.toolbar_position"
    const val HIDE_TOOLBAR_WHILE_SCROLLING = "zen.appearance.hide_toolbar_while_scrolling"
    const val FULLSCREEN_BROWSING = "zen.appearance.fullscreen_browsing"
    /** Swipe the address bar sideways to switch tabs. Default on. */
    const val TAB_SWIPE = "zen.appearance.tab_swipe"
    /** The one-time "Swipe the address bar to switch tabs." card has been shown (or dismissed). */
    const val TAB_SWIPE_HINT_SEEN = "zen.appearance.tab_swipe_hint_seen"
    // Compact mode: replaces the two switches above (HIDE_TOOLBAR_WHILE_SCROLLING, FULLSCREEN_BROWSING), which nothing reads now.
    /** "always" | "scroll" (default) | "compact". */
    const val TOOLBAR_MODE = "zen.appearance.toolbar_mode"
    /** The compact handle's first-use bubble has been shown. */
    const val COMPACT_HINT_SEEN = "zen.appearance.compact_hint_seen"
    /** The old switches were folded into TOOLBAR_MODE (once). */
    const val TOOLBAR_MODE_MIGRATED = "zen.migration.toolbar_mode"

    // Mods (Settings > Appearance > Mods). Tab swipe above is the eighth Mods key.
    /** "regular" (default) | "snug" */
    const val MODS_TOOLBAR_HEIGHT = "zen.mods.toolbar_height"
    /** "pill" (default) | "square" */
    const val MODS_ADDRESS_SHAPE = "zen.mods.address_shape"
    /** "serif" (default) | "sans" | "mono" */
    const val MODS_READER_FONT = "zen.mods.reader_font"
    /** "normal" (default) | "tight" | "loose" */
    const val MODS_READER_SPACING = "zen.mods.reader_spacing"
    /** "medium" (default) | "narrow" | "wide" */
    const val MODS_READER_WIDTH = "zen.mods.reader_width"
    const val MODS_PULL_TO_REFRESH = "zen.mods.pull_to_refresh"
    const val MODS_HAPTICS = "zen.mods.haptics"

    // Bookmark folders on the new tab (see BookmarkPrefs.kt)
    /** Id of the folder the new tab shows, "" for none. */
    const val BOOKMARKS_NEWTAB_FOLDER = "zen.bookmarks.newtab_folder"
    /** Id of the folder the star saves to, "" for the top level. Never written from a private tab. */
    const val BOOKMARKS_LAST_FOLDER = "zen.bookmarks.last_folder"

    // Tabs and workspaces
    /** "select_previous" | "select_next" */
    const val CLOSE_TAB_BEHAVIOR = "zen.tabs.close_behavior"
    const val ACTIVE_WORKSPACE = "zen.workspaces.active"
    /** Tab manager layout: "grid" (default, like Firefox) | "list" */
    const val TAB_VIEW = "zen.tabs.view"
    /** "essentials" (default) | "bookmarks" | "blank" */
    const val NEW_TAB_PAGE = "zen.tabs.new_tab_page"
    const val CLOSE_INACTIVE_TABS = "zen.tabs.close_inactive"

    // Privacy and security (applied to the GeckoRuntime by EngineSettings)
    /** "standard" | "strict" */
    const val TRACKING_PROTECTION = "zen.privacy.tracking_protection"
    /** "isolate" (total cookie protection) | "block_third_party" | "allow_all" */
    const val COOKIE_POLICY = "zen.privacy.cookie_policy"
    const val HTTPS_ONLY = "zen.privacy.https_only_mode"
    const val GLOBAL_PRIVACY_CONTROL = "zen.privacy.gpc"
    /** Empty when off; otherwise a salted passcode hash. */
    const val PRIVATE_TABS_PASSCODE = "zen.privacy.private_tabs_passcode"
    /**
     * Default on, and no effect without a passcode: so private tabs that a passcode hid before this setting existed
     * stay hidden. Off: only the tabs opened as locked private tabs are (ui/main/TabLocks.kt).
     */
    const val LOCK_ALL_PRIVATE_TABS = "zen.privacy.lock_all_private_tabs"
    const val SAVE_PASSWORDS = "zen.passwords.save"
    const val AUTOFILL_LOGINS = "zen.passwords.autofill"
    /** Lets system autofill services (Google Password Manager, Bitwarden) see page fields. Off: only Zen fills. */
    const val ANDROID_AUTOFILL = "zen.passwords.android_autofill"

    // Small wins: sites that keep the desktop layout (newline-separated hosts, oldest first; never written from private tabs)
    const val DESKTOP_SITES = "zen.sites.desktop"

    // Small wins: Clear on exit (bool) and what it clears (string set of ExitClearItem.pref; never passwords or bookmarks)
    const val CLEAR_ON_EXIT = "zen.privacy.clear_on_exit"
    const val CLEAR_ON_EXIT_DATA = "zen.privacy.clear_on_exit_data"

    // Accessibility (applied by EngineSettings)
    /** Web content text scale in percent; ignored while FONT_FOLLOW_SYSTEM is on. */
    const val FONT_SCALE_PERCENT = "zen.a11y.font_scale_percent"
    const val FONT_FOLLOW_SYSTEM = "zen.a11y.font_follow_system"
    const val FORCE_ZOOM = "zen.a11y.force_zoom"
    /** App animations; the system "Remove animations" setting also turns them off. */
    const val REDUCE_MOTION = "zen.a11y.reduce_motion"

    // Advanced
    const val CHECK_FOR_UPDATES = "zen.updates.enabled"
    const val UPDATES_LAST_ATTEMPT = "zen.updates.last_attempt"
    const val UPDATE_AVAILABLE_TAG = "zen.updates.available_tag"
    const val UPDATE_AVAILABLE_URL = "zen.updates.available_url"
    const val UPDATES_NOTIFIED_TAG = "zen.updates.notified_tag"
    const val EXTENSIONS_LAST_UPDATE_ATTEMPT = "zen.extensions.last_update_attempt"
    const val REMOTE_DEBUGGING = "zen.developer.remote_debugging"
}
