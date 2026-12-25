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

@Dao
interface DownloadJobDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: DownloadJob)

    @Query("SELECT * FROM download_jobs ORDER BY createdAt DESC, id ASC")
    fun observeAll(): Flow<List<DownloadJob>>

    @Query("SELECT * FROM download_jobs WHERE id = :id")
    suspend fun get(id: String): DownloadJob?

    /** Does nothing for a download that is not stored. */
    @Query("UPDATE download_jobs SET sourceGroupId = :groupId WHERE id = :id")
    suspend fun setSourceGroup(id: String, groupId: String?)

    /** The downloads of locked groups. An open tab's own group counts; a closed tab keeps the group it was last in. */
    @Query("SELECT job.id FROM download_jobs AS job LEFT JOIN tabs AS source ON source.id = job.sourceTabId " +
        "WHERE (CASE WHEN source.id IS NULL THEN job.sourceGroupId ELSE source.parentId END) IN (SELECT id FROM tab_folders WHERE isLocked = 1)")
    suspend fun idsInLockedGroups(): List<String>

    @Query("DELETE FROM download_jobs WHERE id = :id")
    suspend fun delete(id: String): Int
}
