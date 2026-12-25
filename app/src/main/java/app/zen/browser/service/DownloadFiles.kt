/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import app.zen.browser.model.DownloadJob
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream

/** Ending of a partly written file on Android 8-9, where nothing else hides it from the list. */
internal const val PARTIAL_SUFFIX = ".zenpart"

/**
 * The files behind downloads. Android 10+: a pending MediaStore row, which only this app sees and Android removes after
 * 7 days. Android 8-9: a `.zenpart` file in the app's own Downloads folder, renamed when it is complete.
 */
internal class DownloadFiles(private val context: Context) : PartialFiles {
    private val resolver get() = context.contentResolver
    private val mediaStore = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    override fun create(job: DownloadJob): String {
        if (!mediaStore) {
            val dir = downloadDir(context).apply { mkdirs() }
            val file = File(dir, uniqueFileName(job.fileName + PARTIAL_SUFFIX) { File(dir, it).exists() })
            if (!file.createNewFile()) throw IOException("Could not create the file")
            return Uri.fromFile(file).toString()
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, job.fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, job.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        // MediaStore adds " (1)" itself when the name is taken.
        return resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)?.toString() ?: throw IOException("MediaStore refused the file")
    }

    override fun size(uri: String): Long? = if (uri.isEmpty()) null else try {
        resolver.openFileDescriptor(Uri.parse(uri), "r")?.use { it.statSize.takeIf { size -> size >= 0 } }
    } catch (_: FileNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }

    override fun open(uri: String, offset: Long): OutputStream {
        val file = resolver.openFileDescriptor(Uri.parse(uri), "rw") ?: throw FileNotFoundException("The partial file is gone")
        val output = ParcelFileDescriptor.AutoCloseOutputStream(file)
        try {
            output.channel.truncate(offset).position(offset)
        } catch (error: Exception) {
            output.close()
            throw error
        }
        return output
    }

    /** Makes the complete file visible; returns its final name and address. */
    fun publish(job: DownloadJob): Pair<String, Uri> {
        val uri = Uri.parse(job.destinationUri)
        if (!mediaStore) {
            val partial = File(uri.path.orEmpty())
            val dir = partial.parentFile ?: throw IOException("No download folder")
            val file = File(dir, uniqueFileName(job.fileName) { File(dir, it).exists() })
            if (!partial.renameTo(file)) throw IOException("Could not rename the finished file")
            return file.name to FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val updated = resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        if (updated == 0) throw IOException("The finished file is gone")
        val name = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        return (name ?: job.fileName) to uri
    }

    /** Never throws: a file that stays behind goes with the next [deleteOrphans]. */
    fun delete(uri: String) {
        if (uri.isEmpty()) return
        runCatching {
            val parsed = Uri.parse(uri)
            if (parsed.scheme == "file") File(parsed.path.orEmpty()).delete() else resolver.delete(parsed, null, null)
        }
    }

    /** Deletes the partial files that belong to none of the addresses in [keep]. Only while no download runs. */
    fun deleteOrphans(keep: Collection<String>) {
        if (mediaStore) return deletePendingRows(keep.mapNotNull { Uri.parse(it).lastPathSegment }.toSet())
        val kept = keep.map { Uri.parse(it).path }
        downloadDir(context).listFiles().orEmpty().filter { it.name.endsWith(PARTIAL_SUFFIX) && it.path !in kept }.forEach { it.delete() }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deletePendingRows(keepIds: Set<String>) {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val columns = arrayOf(MediaStore.MediaColumns._ID)
        val own = "${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 1"
        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            resolver.query(collection, columns, Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, own)
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(context.packageName))
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_ONLY)
            }, null)
        } else {
            @Suppress("DEPRECATION") // the only way on Android 10
            resolver.query(MediaStore.setIncludePending(collection), columns, own, arrayOf(context.packageName), null)
        }
        val ids = cursor?.use { rows -> generateSequence { if (rows.moveToNext()) rows.getLong(0) else null }.toList() }.orEmpty()
        ids.filter { it.toString() !in keepIds }.forEach { resolver.delete(ContentUris.withAppendedId(collection, it), null, null) }
    }
}

internal fun downloadDir(context: Context): File =
    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "Download")
