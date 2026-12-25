/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A stopped download that can go on after a restart. Never written for a download from a private tab or a locked group. */
@Entity(tableName = "download_jobs")
data class DownloadJob(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val url: String,
    val fileName: String,
    val mimeType: String,
    /** The partly written file. */
    val destinationUri: String,
    /** Null when the server did not say. */
    val totalBytes: Long?,
    val bytesDone: Long,
    /** ETag or Last-Modified: tells whether the server's file is still the one we have the start of. */
    val validator: String?,
    val state: DownloadJobState,
    val createdAt: Long = System.currentTimeMillis(),
    /** The tab it came from and the group that tab was last in: locking that group later must still hide it. */
    val sourceTabId: String? = null,
    val sourceGroupId: String? = null,
)

/** Paused, or why it failed. Stored by name. */
enum class DownloadJobState { PAUSED, CONNECTION_LOST, STORAGE_FULL, SERVER_REFUSED, FILE_CHANGED }
