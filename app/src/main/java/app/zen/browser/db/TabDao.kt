/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.zen.browser.model.SplitViewState
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.Workspace
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTab(tab: Tab): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTabs(tabs: List<Tab>)

    @Update
    suspend fun updateTab(tab: Tab): Int

    @Update
    suspend fun updateTabs(tabs: List<Tab>): Int

    @Query("DELETE FROM tabs WHERE id = :id")
    suspend fun deleteTab(id: String): Int

    /** Closing a tab: it may have become an Essential since the list was read, and those never close. */
    @Query("DELETE FROM tabs WHERE id = :id AND isEssential = 0")
    suspend fun closeTab(id: String): Int

    @Query("DELETE FROM tabs WHERE workspaceId = :workspaceId")
    suspend fun deleteTabsByWorkspace(workspaceId: String): Int

    @Query("SELECT * FROM tabs WHERE id = :id")
    fun getTab(id: String): Flow<Tab?>

    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId ORDER BY sortOrder ASC, lastAccessed DESC")
    fun getTabsByWorkspace(workspaceId: String): Flow<List<Tab>>

    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId AND parentId IS NULL ORDER BY sortOrder ASC, lastAccessed DESC")
    fun getRootTabsByWorkspace(workspaceId: String): Flow<List<Tab>>

    @Query("SELECT * FROM tabs WHERE parentId = :parentId ORDER BY sortOrder ASC")
    fun getChildTabs(parentId: String): Flow<List<Tab>>

    @Query("SELECT * FROM tabs WHERE isPinned = 1 AND workspaceId = :workspaceId ORDER BY sortOrder ASC")
    fun getPinnedTabs(workspaceId: String): Flow<List<Tab>>

    @Query("SELECT * FROM tabs WHERE isIncognito = 1")
    fun getIncognitoTabs(): Flow<List<Tab>>

    @Query("UPDATE tabs SET lastAccessed = :time WHERE id = :id")
    suspend fun updateLastAccessed(id: String, time: Long): Int

    @Query("UPDATE tabs SET title = :title, url = :url, faviconUrl = :faviconUrl WHERE id = :id")
    suspend fun updateTabInfo(id: String, title: String, url: String, faviconUrl: String?): Int

    // Single-column writes: the in-memory tab list is replaced from the DB on every change,
    // so a full-row write from a stale copy would clobber the other columns.
    @Query("UPDATE tabs SET url = :url, lastAccessed = :time WHERE id = :id")
    suspend fun setTabUrl(id: String, url: String, time: Long): Int

    @Query("UPDATE tabs SET title = :title WHERE id = :id")
    suspend fun setTabTitle(id: String, title: String): Int

    @Query("UPDATE tabs SET faviconUrl = :faviconUrl WHERE id = :id")
    suspend fun setTabFavicon(id: String, faviconUrl: String?): Int

    @Query("UPDATE tabs SET isPinned = :pinned WHERE id = :id")
    suspend fun setTabPinned(id: String, pinned: Boolean): Int

    @Query("UPDATE tabs SET isLoading = :loading WHERE id = :id")
    suspend fun setTabLoading(id: String, loading: Boolean): Int

    @Query("UPDATE tabs SET canGoBack = :back, canGoForward = :forward WHERE id = :id")
    suspend fun updateNavigationState(id: String, back: Boolean, forward: Boolean): Int

    @Query("UPDATE tabs SET scrollX = :x, scrollY = :y WHERE id = :id")
    suspend fun updateScrollPosition(id: String, x: Int, y: Int): Int

    @Query("UPDATE tabs SET zoomLevel = :zoom WHERE id = :id")
    suspend fun updateZoomLevel(id: String, zoom: Float): Int

    @Query("UPDATE tabs SET isDiscarded = :discarded WHERE id = :id")
    suspend fun setTabDiscarded(id: String, discarded: Boolean): Int

    @Query("UPDATE tabs SET customStyles = :styles WHERE id = :id")
    suspend fun updateCustomStyles(id: String, styles: String?): Int

    @Query("UPDATE tabs SET workspaceId = :workspaceId WHERE id = :id")
    suspend fun moveTabToWorkspace(id: String, workspaceId: String): Int

    @Query("UPDATE tabs SET parentId = :parentId WHERE id = :id")
    suspend fun setTabParent(id: String, parentId: String?): Int

    @Query("UPDATE tabs SET parentId = :parentId WHERE id IN (:ids)")
    suspend fun setTabsParent(ids: List<String>, parentId: String?): Int

    @Query("UPDATE tabs SET parentId = NULL WHERE parentId = :groupId")
    suspend fun clearGroup(groupId: String): Int

    /** Which list a tab is in: Essentials, pinned, a group or the plain tabs. One write, so it is never in two. */
    @Query("UPDATE tabs SET isEssential = :isEssential, homeUrl = :homeUrl, isPinned = :isPinned, parentId = :parentId WHERE id = :id")
    suspend fun setTabPlace(id: String, isEssential: Boolean, homeUrl: String?, isPinned: Boolean, parentId: String?): Int

    @Query("SELECT * FROM tabs")
    suspend fun allTabs(): List<Tab>

    @Query("UPDATE tabs SET sortOrder = :order WHERE id = :id")
    suspend fun updateTabOrder(id: String, order: Int): Int

    @Query("SELECT COUNT(*) FROM tabs WHERE workspaceId = :workspaceId")
    suspend fun getTabCount(workspaceId: String): Int

    @Query("SELECT COUNT(*) FROM tabs")
    suspend fun getTotalTabCount(): Int

    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId ORDER BY lastAccessed DESC LIMIT :limit")
    fun getRecentTabs(workspaceId: String, limit: Int): Flow<List<Tab>>

    @Transaction
    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId ORDER BY sortOrder ASC, lastAccessed DESC")
    fun getTabsWithFolders(workspaceId: String): Flow<List<Tab>>
}

@Dao
interface FolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: TabFolder): Long

    @Update
    suspend fun updateFolder(folder: TabFolder): Int

    @Query("DELETE FROM tab_folders WHERE id = :id")
    suspend fun deleteFolder(id: String): Int

    @Query("SELECT * FROM tab_folders WHERE id = :id")
    fun getFolder(id: String): Flow<TabFolder?>

    @Query("SELECT * FROM tab_folders WHERE workspaceId = :workspaceId AND parentId IS NULL ORDER BY sortOrder ASC")
    fun getRootFolders(workspaceId: String): Flow<List<TabFolder>>

    @Query("SELECT * FROM tab_folders WHERE parentId = :parentId ORDER BY sortOrder ASC")
    fun getChildFolders(parentId: String): Flow<List<TabFolder>>

    @Query("SELECT * FROM tab_folders WHERE workspaceId = :workspaceId ORDER BY sortOrder ASC")
    fun getAllFolders(workspaceId: String): Flow<List<TabFolder>>

    @Query("UPDATE tab_folders SET isExpanded = :expanded WHERE id = :id")
    suspend fun setFolderExpanded(id: String, expanded: Boolean): Int

    @Query("UPDATE tab_folders SET sortOrder = :order WHERE id = :id")
    suspend fun updateFolderOrder(id: String, order: Int): Int

    @Query("UPDATE tab_folders SET parentId = :parentId WHERE id = :id")
    suspend fun moveFolder(id: String, parentId: String?): Int

    @Query("UPDATE tab_folders SET title = :title, color = :color WHERE id = :id")
    suspend fun setFolderInfo(id: String, title: String, color: String): Int

    @Query("UPDATE tab_folders SET isLocked = :locked WHERE id = :id")
    suspend fun setFolderLocked(id: String, locked: Boolean): Int

    @Query("SELECT id FROM tab_folders WHERE isLocked = 1")
    suspend fun lockedFolderIds(): List<String>

    @Query("UPDATE tab_folders SET isLocked = 0 WHERE isLocked = 1")
    suspend fun unlockAllFolders(): Int

    /** Tab groups left without tabs (see TabGroups.kt). */
    @Query("DELETE FROM tab_folders WHERE id NOT IN (SELECT parentId FROM tabs WHERE parentId IS NOT NULL)")
    suspend fun deleteEmptyFolders(): Int
}

@Dao
interface WorkspaceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspace(workspace: Workspace): Long

    @Update
    suspend fun updateWorkspace(workspace: Workspace): Int

    @Query("DELETE FROM workspaces WHERE id = :id")
    suspend fun deleteWorkspace(id: String): Int

    @Query("UPDATE workspaces SET name = :name, icon = :icon WHERE id = :id")
    suspend fun renameWorkspace(id: String, name: String, icon: String?): Int

    @Query("SELECT * FROM workspaces WHERE id = :id")
    fun getWorkspace(id: String): Flow<Workspace?>

    @Query("SELECT * FROM workspaces ORDER BY sortOrder ASC, createdAt ASC")
    fun getAllWorkspaces(): Flow<List<Workspace>>

    @Query("SELECT * FROM workspaces WHERE isDefault = 1 LIMIT 1")
    fun getDefaultWorkspace(): Flow<Workspace?>

    @Query("UPDATE workspaces SET lastAccessed = :time WHERE id = :id")
    suspend fun updateLastAccessed(id: String, time: Long): Int

    @Query("UPDATE workspaces SET sortOrder = :order WHERE id = :id")
    suspend fun updateWorkspaceOrder(id: String, order: Int): Int

    @Query("UPDATE workspaces SET settingsJson = :json WHERE id = :id")
    suspend fun updateWorkspaceSettings(id: String, json: String): Int
}

@Dao
interface ModDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMod(mod: app.zen.browser.model.Mod): Long

    @Update
    suspend fun updateMod(mod: app.zen.browser.model.Mod): Int

    @Query("DELETE FROM mods WHERE id = :id")
    suspend fun deleteMod(id: String): Int

    @Query("SELECT * FROM mods WHERE id = :id")
    fun getMod(id: String): Flow<app.zen.browser.model.Mod?>

    @Query("SELECT * FROM mods ORDER BY installedAt DESC")
    fun getAllMods(): Flow<List<app.zen.browser.model.Mod>>

    @Query("SELECT * FROM mods WHERE isEnabled = 1 ORDER BY installedAt DESC")
    fun getEnabledMods(): Flow<List<app.zen.browser.model.Mod>>
}

@Dao
interface BoostDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBoost(boost: app.zen.browser.model.Boost): Long

    @Update
    suspend fun updateBoost(boost: app.zen.browser.model.Boost): Int

    @Query("DELETE FROM boosts WHERE id = :id")
    suspend fun deleteBoost(id: String): Int

    @Query("SELECT * FROM boosts WHERE domain = :domain")
    fun getBoostForDomain(domain: String): Flow<app.zen.browser.model.Boost?>

    @Query("SELECT * FROM boosts ORDER BY createdAt DESC")
    fun getAllBoosts(): Flow<List<app.zen.browser.model.Boost>>

    @Query("SELECT * FROM boosts WHERE isEnabled = 1")
    fun getEnabledBoosts(): Flow<List<app.zen.browser.model.Boost>>
}

@Dao
interface SpaceRoutingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: app.zen.browser.model.SpaceRoutingRule): Long

    @Update
    suspend fun updateRule(rule: app.zen.browser.model.SpaceRoutingRule): Int

    @Query("DELETE FROM spaceroutingrules WHERE id = :id")
    suspend fun deleteRule(id: String): Int

    @Query("SELECT * FROM spaceroutingrules WHERE isEnabled = 1 ORDER BY priority DESC")
    fun getEnabledRules(): Flow<List<app.zen.browser.model.SpaceRoutingRule>>

    @Query("SELECT * FROM spaceroutingrules ORDER BY priority DESC")
    fun getAllRules(): Flow<List<app.zen.browser.model.SpaceRoutingRule>>
}

@Dao
interface LiveFolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: app.zen.browser.model.LiveFolderSource): Long

    @Update
    suspend fun updateSource(source: app.zen.browser.model.LiveFolderSource): Int

    @Query("DELETE FROM livefoldersources WHERE id = :id")
    suspend fun deleteSource(id: String): Int

    @Query("SELECT * FROM livefoldersources WHERE id = :id")
    fun getSource(id: String): Flow<app.zen.browser.model.LiveFolderSource?>

    @Query("SELECT * FROM livefoldersources WHERE isEnabled = 1")
    fun getEnabledSources(): Flow<List<app.zen.browser.model.LiveFolderSource>>

    @Query("SELECT * FROM livefoldersources WHERE targetFolderId = :folderId")
    fun getSourcesForFolder(folderId: String): Flow<List<app.zen.browser.model.LiveFolderSource>>

    @Query("UPDATE livefoldersources SET lastRefresh = :time WHERE id = :id")
    suspend fun updateLastRefresh(id: String, time: Long): Int
}

@Dao
interface ExtensionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtension(extension: app.zen.browser.model.Extension): Long

    @Update
    suspend fun updateExtension(extension: app.zen.browser.model.Extension): Int

    @Query("DELETE FROM extensions WHERE id = :id")
    suspend fun deleteExtension(id: String): Int

    @Query("SELECT * FROM extensions WHERE id = :id")
    fun getExtension(id: String): Flow<app.zen.browser.model.Extension?>

    @Query("SELECT * FROM extensions ORDER BY installedAt DESC")
    fun getAllExtensions(): Flow<List<app.zen.browser.model.Extension>>

    @Query("SELECT * FROM extensions WHERE isEnabled = 1")
    fun getEnabledExtensions(): Flow<List<app.zen.browser.model.Extension>>
}
