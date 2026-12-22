/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.onboarding

import android.app.backup.BackupManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.AtomicFile
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.Reader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class MarkerStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val internalFile by lazy { AtomicFile(File(context.filesDir, "zen_identity.json")) }
    private val resolver = context.contentResolver
    private var sharedUri: Uri? = null

    suspend fun readInternal(): ZenMarker? = withContext(Dispatchers.IO) {
        try {
            internalFile.openRead().bufferedReader(Charsets.UTF_8).use(::readMarker)
        } catch (_: FileNotFoundException) {
            null
        } catch (error: Exception) {
            Log.w(TAG, "Could not read the internal Pocket Zen marker", error)
            null
        }
    }

    suspend fun readPicked(uri: Uri): ZenMarker? = withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use(::readMarker)
        } catch (error: Exception) {
            Log.w(TAG, "Could not read the picked Pocket Zen marker", error)
            null
        }
    }

    /** Shared storage and backup are best effort; completion requires a durable internal copy. */
    suspend fun write(marker: ZenMarker, pickedUri: Uri? = null): Boolean = withContext(Dispatchers.IO) {
        val text = marker.toJson()
        val saved = writeInternal(text)
        // On O/P no shared storage is written, even if the user picked a document.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val target = pickedUri ?: sharedUri ?: findShared()
            if (target != null && overwrite(target, text)) sharedUri = target
            else insertShared(text)
        }
        saved
    }

    private fun readMarker(reader: Reader): ZenMarker? {
        // A user can pick any document: never load an unbounded file into memory.
        val buffer = CharArray(ZenMarker.MAX_CHARACTERS + 1)
        var size = 0
        while (size < buffer.size) {
            val count = reader.read(buffer, size, buffer.size - size)
            if (count < 0) break
            size += count
        }
        return if (size > ZenMarker.MAX_CHARACTERS) null else ZenMarker.parse(String(buffer, 0, size))
    }

    private fun writeInternal(text: String): Boolean {
        try {
            val stream = internalFile.startWrite()
            try {
                stream.write(text.toByteArray(Charsets.UTF_8))
                internalFile.finishWrite(stream)
            } catch (error: Exception) {
                internalFile.failWrite(stream)
                throw error
            }
        } catch (error: Exception) {
            Log.w(TAG, "Could not write the internal Pocket Zen marker", error)
            return false
        }
        try {
            BackupManager(context).dataChanged()
        } catch (error: Exception) {
            Log.w(TAG, "Could not request a Pocket Zen marker backup", error)
        }
        return true
    }

    private fun overwrite(uri: Uri, text: String): Boolean = try {
        val stream = resolver.openOutputStream(uri, "wt") ?: error("No document output stream")
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
        true
    } catch (error: Exception) {
        Log.w(TAG, "Could not update the shared Pocket Zen marker; trying a new copy", error)
        false
    }

    private fun findShared(): Uri? = try {
        val collection = MediaStore.Files.getContentUri("external_primary")
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(SHARED_NAME, "${Environment.DIRECTORY_DOCUMENTS}/Pocket Zen/"),
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns._ID} DESC",
        )?.use { cursor ->
            if (cursor.moveToFirst()) ContentUris.withAppendedId(collection, cursor.getLong(0)) else null
        }
    } catch (error: Exception) {
        Log.w(TAG, "Could not find the shared Pocket Zen marker; trying a new copy", error)
        null
    }

    private fun insertShared(text: String) {
        var inserted: Uri? = null
        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, SHARED_NAME)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/Pocket Zen/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Files.getContentUri("external_primary"), values)
                ?: error("MediaStore did not create a Pocket Zen marker")
            inserted = uri
            check(overwrite(uri, text)) { "Could not write the new shared Pocket Zen marker" }
            check(resolver.update(uri, ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }, null, null) > 0) { "Could not publish the shared Pocket Zen marker" }
            sharedUri = uri
            inserted = null
            resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && cursor.getString(0) != SHARED_NAME) {
                    Log.w(TAG, "MediaStore created the Pocket Zen marker with a duplicate name")
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Could not create the shared Pocket Zen marker", error)
        } finally {
            inserted?.let { uri ->
                try {
                    resolver.delete(uri, null, null)
                } catch (error: Exception) {
                    Log.w(TAG, "Could not remove an incomplete Pocket Zen marker", error)
                }
            }
        }
    }

    private companion object {
        const val TAG = "ZenMarker"
        const val SHARED_NAME = "pocket-zen-identity.json"
    }
}
