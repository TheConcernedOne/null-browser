/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

data class DownloadItem(
    val uri: String,
    val name: String,
    val size: Long?,
    val dateMillis: Long,
    val mimeType: String,
    val filePath: String? = null,
)

/** Android's DATE_ADDED is seconds; unknown sizes and MIME types stay usable in the list. */
internal fun mapDownload(uri: String, name: String?, size: Long?, dateSeconds: Long, mime: String?) = DownloadItem(
    uri = uri,
    name = name?.takeIf { it.isNotBlank() } ?: "Download",
    size = size?.takeIf { it >= 0 },
    dateMillis = dateSeconds.coerceAtLeast(0) * 1000,
    mimeType = mime?.takeIf { it.isNotBlank() } ?: "application/octet-stream",
)

internal fun newestDownloads(items: List<DownloadItem>): List<DownloadItem> =
    items.sortedWith(compareByDescending<DownloadItem> { it.dateMillis }.thenBy { it.name }.thenBy { it.uri })

/** Only Zen-owned entries: scoped MediaStore on Q+, our app's download directory on O/P. Call on IO. */
object DownloadList {
    fun query(context: Context): List<DownloadItem> {
        val items = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.MIME_TYPE)
            buildList {
                context.contentResolver.query(collection, columns,
                    "${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0",
                    arrayOf(context.packageName), null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        add(mapDownload(ContentUris.withAppendedId(collection, cursor.getLong(0)).toString(),
                            cursor.getString(1), if (cursor.isNull(2)) null else cursor.getLong(2),
                            cursor.getLong(3), cursor.getString(4)))
                    }
                }
            }
        } else {
            val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "Download")
            directory.listFiles().orEmpty().filter { it.isFile }.map { file ->
                DownloadItem(
                    uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).toString(),
                    name = file.name, size = file.length(), dateMillis = file.lastModified(),
                    mimeType = Downloads.mimeLookup.mimeFor(file.extension.lowercase()) ?: "application/octet-stream",
                    filePath = file.absolutePath,
                )
            }
        }
        return newestDownloads(items)
    }

    fun delete(context: Context, item: DownloadItem): Boolean = if (item.filePath != null) {
        File(item.filePath).delete()
    } else {
        context.contentResolver.delete(Uri.parse(item.uri), null, null) > 0
    }
}
