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

/**
 * Downloads as plain files in [dir] (Android 8-9). Partly written ones are in a folder of their own, not marked by an
 * ending: a site can give a finished file any ending, but not this folder's name ([sanitizeFileName] removes the dot).
 */
internal class DownloadFolder(private val dir: File) {
    private val partial = File(dir, ".partial")

    // Two downloads can ask for the same name at once, each through a DownloadFolder of its own: one at a time.
    fun create(name: String): File = synchronized(NAMES) {
        partial.mkdirs()
        val file = File(partial, uniqueFileName(name) { File(partial, it).exists() })
        if (!file.createNewFile()) throw IOException("Could not create the file")
        file
    }

    fun publish(file: File, name: String): File = synchronized(NAMES) {
        val target = File(dir, uniqueFileName(name) { File(dir, it).exists() })
        if (!file.renameTo(target)) throw IOException("Could not move the finished file")
        target
    }

    fun finished(): List<File> = dir.listFiles().orEmpty().filter { it.isFile }

    fun deleteOrphans(keep: Collection<File>) = partial.listFiles().orEmpty().filter { it !in keep }.forEach { it.delete() }

    private companion object { val NAMES = Any() }
}

/**
 * The files behind downloads. Android 10+: a pending MediaStore row, which only this app sees and Android removes after
 * 7 days. Android 8-9: a file in the app's own Downloads folder ([DownloadFolder]).
 */
internal class DownloadFiles(private val context: Context) : PartialFiles {
    private val resolver get() = context.contentResolver
    private val mediaStore = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    private val folder get() = DownloadFolder(downloadDir(context))

    override fun create(job: DownloadJob): String {
        if (!mediaStore) return Uri.fromFile(folder.create(job.fileName)).toString()
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, job.fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, job.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        // MediaStore adds " (1)" itself when the name is taken.
        return resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)?.toString() ?: throw IOException("MediaStore refused the file")
    }

    /** Null for a finished file too: it is the person's now, so no job may write to it again. */
    override fun size(uri: String): Long? = if (uri.isEmpty()) null else try {
        val parsed = Uri.parse(uri)
        if (isPublished(parsed)) null else resolver.openFileDescriptor(parsed, "r")?.use { it.statSize.takeIf { size -> size >= 0 } }
    } catch (_: FileNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** On Android 8-9 a finished file has another address than its partial one. */
    private fun isPublished(uri: Uri): Boolean = uri.scheme == "content" &&
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.IS_PENDING), null, null, null)?.use { it.moveToFirst() && it.getInt(0) == 0 } == true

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
            val file = folder.publish(File(uri.path.orEmpty()), job.fileName)
            return file.name to FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val updated = resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        if (updated == 0) throw IOException("The finished file is gone")
        val name = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        return (name ?: job.fileName) to uri
    }

    /** Deletes a partial file, never a finished one. Never throws: a file that stays behind goes with the next [deleteOrphans]. */
    fun delete(uri: String) {
        if (uri.isEmpty()) return
        runCatching {
            val parsed = Uri.parse(uri)
            if (parsed.scheme == "file") File(parsed.path.orEmpty()).delete() else resolver.delete(parsed, "${MediaStore.MediaColumns.IS_PENDING} = 1", null)
        }
    }

    /** Deletes the partial files that belong to none of the addresses in [keep]. Only while no download runs. */
    fun deleteOrphans(keep: Collection<String>) {
        if (mediaStore) return deletePendingRows(keep.mapNotNull { Uri.parse(it).lastPathSegment }.toSet())
        folder.deleteOrphans(keep.map { File(Uri.parse(it).path.orEmpty()) })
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
