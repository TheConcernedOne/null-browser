/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "tabs")
data class Tab(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val workspaceId: String = "default",
    val parentId: String? = null, // For folder hierarchy
    val title: String = "New Tab",
    val url: String = "about:blank",
    val faviconUrl: String? = null,
    val isPinned: Boolean = false,
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val scrollX: Int = 0,
    val scrollY: Int = 0,
    val zoomLevel: Float = 1.0f,
    val lastAccessed: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
    val isDiscarded: Boolean = false, // For memory management
    val userAgent: String? = null,
    val customStyles: String? = null, // Per-tab CSS (boosts)
    /** One of the fixed tiles (see Essentials.kt). Such a tab is in no other tab list. */
    @ColumnInfo(defaultValue = "0") val isEssential: Boolean = false,
    /** The page an Essential stands for and returns to; null for every other tab. */
    val homeUrl: String? = null,
)

@Serializable
@Entity(tableName = "tab_folders")
data class TabFolder(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val workspaceId: String = "default",
    val parentId: String? = null,
    val title: String,
    val color: String? = null, // Hex color
    val icon: String? = null, // Material icon name
    val isExpanded: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "workspaces")
data class Workspace(
    @PrimaryKey val id: String = "default",
    val name: String = "Default",
    val icon: String? = null,
    val color: String? = null,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAccessed: Long = System.currentTimeMillis(),
    val settingsJson: String = "{}", // Workspace-specific settings
)

@Serializable
data class SplitViewState(
    val layout: SplitLayout = SplitLayout.HORIZONTAL,
    val panes: List<SplitPane> = emptyList(),
    val activePaneIndex: Int = 0,
)

@Serializable
enum class SplitLayout {
    HORIZONTAL, VERTICAL, GRID_2X2, GRID_3X1
}

@Serializable
data class SplitPane(
    val id: String = java.util.UUID.randomUUID().toString(),
    val tabId: String? = null,
    val weight: Float = 1.0f,
)

@Serializable
data class GlancePreview(
    val tabId: String,
    @kotlinx.serialization.Transient val bitmap: Any? = null,
    val title: String,
    val url: String,
    val timestamp: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "mods")
data class Mod(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val author: String,
    val version: String,
    val sourceUrl: String,
    val isEnabled: Boolean = false,
    val installedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val css: String? = null,
    val js: String? = null,
    val matches: List<String> = emptyList(), // URL patterns
)

@Serializable
@Entity(tableName = "boosts")
data class Boost(
    @PrimaryKey val id: String,
    val domain: String,
    val name: String,
    val css: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "spaceroutingrules")
data class SpaceRoutingRule(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val pattern: String, // URL pattern or regex
    val workspaceId: String,
    val isRegex: Boolean = false,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
)

@Serializable
@Entity(tableName = "livefoldersources")
data class LiveFolderSource(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val type: LiveFolderType,
    val configJson: String, // Type-specific config
    val targetFolderId: String,
    val isEnabled: Boolean = true,
    val lastRefresh: Long = 0,
    val refreshIntervalMin: Int = 60,
)

enum class LiveFolderType {
    GITHUB_STARS, GITHUB_REPOS, RSS_FEED, BOOKMARKS, HISTORY, CUSTOM
}

@Serializable
@Entity(tableName = "extensions")
data class Extension(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val description: String,
    val iconUrl: String? = null,
    val isEnabled: Boolean = true,
    val permissions: List<String> = emptyList(),
    val source: ExtensionSource = ExtensionSource.STORE,
    val installedAt: Long = System.currentTimeMillis(),
)

enum class ExtensionSource {
    STORE, FILE, DEVELOPER
}