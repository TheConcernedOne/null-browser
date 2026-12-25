/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.zen.browser.model.DownloadJob
import kotlinx.coroutines.flow.Flow

/**
 * Every stored download gets the group its tab is in now; one whose tab is closed keeps what it has. Belongs in each
 * write that closes tabs, before they go: locking that group later must still hide the download.
 */
internal const val KEEP_SOURCE_GROUPS = "UPDATE download_jobs SET sourceGroupId = " +
    "(SELECT tabs.parentId FROM tabs WHERE tabs.id = download_jobs.sourceTabId) WHERE sourceTabId IN (SELECT id FROM tabs)"

@Dao
interface DownloadJobDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: DownloadJob)

    @Query("SELECT * FROM download_jobs ORDER BY createdAt DESC, id ASC")
    fun observeAll(): Flow<List<DownloadJob>>

    @Query("SELECT * FROM download_jobs WHERE id = :id")
    suspend fun get(id: String): DownloadJob?

    @Query(KEEP_SOURCE_GROUPS)
    suspend fun keepSourceGroups()

    /** The downloads of locked groups. An open tab's own group counts; a closed tab keeps the group it was last in. */
    @Query("SELECT job.id FROM download_jobs AS job LEFT JOIN tabs AS source ON source.id = job.sourceTabId " +
        "WHERE (CASE WHEN source.id IS NULL THEN job.sourceGroupId ELSE source.parentId END) IN (SELECT id FROM tab_folders WHERE isLocked = 1)")
    suspend fun idsInLockedGroups(): List<String>

    @Query("DELETE FROM download_jobs WHERE id = :id")
    suspend fun delete(id: String): Int
}
