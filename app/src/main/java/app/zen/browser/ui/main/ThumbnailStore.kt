/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Small page pictures for the tab tray's grid. Like Firefox, a tab's thumbnail is taken from what was on screen
 * when the user last left it (opening the tray or switching tabs), so it can be stale but never blank. Kept in a
 * memory cache and in the app's cache folder, which Android may clear; a missing one falls back to the tab's
 * letter avatar.
 *
 * One instance per process ([app.zen.browser.ZenBrowserApp.thumbnails]): a second one would not see the first one's
 * lock and deletions, so a picture saved during a clear would stay on disk.
 */
class ThumbnailStore(
    context: Context,
    private val decode: (String) -> Bitmap? = BitmapFactory::decodeFile,
) {
    private val dir = File(context.cacheDir, "thumbnails")
    private val operations = Mutex()
    // A capture already in flight must never recreate a permanently deleted tab's picture.
    private val deleted = mutableSetOf<String>()
    /** The last [deleteExcept]; a new object each time, so a save can tell whether one ran while it waited. */
    private class Sweep(val kept: Set<String>)
    @Volatile private var lastSweep: Sweep? = null
    /** How often [forget] ran for a tab, so a save can tell whether it did while it waited. */
    private val forgotten = ConcurrentHashMap<String, Int>()
    private val memory = object : LruCache<String, ImageBitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    /** Changes whenever a thumbnail is saved or deleted, so the tray reloads the ones it shows. */
    private val _versions = MutableStateFlow<Map<String, Long>>(emptyMap())
    val versions: StateFlow<Map<String, Long>> = _versions.asStateFlow()

    suspend fun save(tabId: String, page: Bitmap) {
        val file = fileFor(tabId) ?: return
        val tmp = fileFor(tabId, "tmp") ?: return
        val sweepBefore = lastSweep // read before waiting: a save asked for after a sweep is a new picture and stays
        val forgottenBefore = forgotten[tabId]
        withContext(Dispatchers.IO) {
            operations.withLock {
                if (tabId in deleted || forgotten[tabId] != forgottenBefore) return@withLock
                val sweep = lastSweep
                if (sweep != null && sweep !== sweepBefore && tabId !in sweep.kept) return@withLock
                val scaled = scaleToWidth(page, WIDTH_PX)
                // The full-size capture is only needed to make the small copy; free its pixels now, not at the next GC.
                if (scaled !== page) page.recycle()
                memory.put(tabId, scaled.asImageBitmap())
                runCatching {
                    dir.mkdirs()
                    tmp.outputStream().use { scaled.compress(Bitmap.CompressFormat.WEBP_LOSSY, QUALITY, it) }
                    tmp.renameTo(file)
                }
                _versions.update { it + (tabId to System.nanoTime()) }
            }
        }
    }

    suspend fun load(tabId: String): ImageBitmap? = withContext(Dispatchers.IO) {
        memory.get(tabId)?.let { return@withContext it }
        // Decode outside the lock, so the tray's cards load side by side and never wait for a save.
        val version = _versions.value[tabId]
        val file = fileFor(tabId) ?: return@withContext null
        val decoded = if (file.exists()) runCatching { decode(file.path)?.asImageBitmap() }.getOrNull() else null
        var outdated = false
        val picture = operations.withLock {
            if (tabId in deleted) return@withLock null
            // A picture saved meanwhile is newer than the decoded one.
            outdated = _versions.value[tabId] != version
            memory.get(tabId)?.also { outdated = false } ?: decoded?.takeUnless { outdated }?.also { memory.put(tabId, it) }
        }
        if (outdated) load(tabId) else picture
    }

    /** Drops the picture cache from memory; the files stay, so the tray decodes them again when it needs them. */
    fun trimMemory() = memory.evictAll()

    suspend fun delete(tabId: String): Boolean = withContext(Dispatchers.IO) {
        operations.withLock {
            deleted += tabId
            remove(tabId)
        }
    }

    /**
     * Deletes the pictures of open tabs that became locked, and refuses the saves already waiting for them. Unlike
     * [delete], a tab that leaves the lock is pictured again.
     */
    suspend fun forget(tabIds: Set<String>): Boolean = withContext(Dispatchers.IO) {
        operations.withLock {
            tabIds.map { id ->
                forgotten.merge(id, 1, Int::plus)
                remove(id)
            }.all { it }
        }
    }

    /** Call with the lock held. */
    private fun remove(tabId: String): Boolean {
        memory.remove(tabId)
        val removed = listOfNotNull(fileFor(tabId), fileFor(tabId, "tmp")).map { file -> !file.exists() || file.delete() }
        _versions.update { it - tabId }
        return removed.all { it }
    }

    /**
     * Deletes every picture that belongs to none of [tabIds], such as those of closed tabs, and refuses the saves
     * that were already waiting for them. False when one is left.
     */
    suspend fun deleteExcept(tabIds: Set<String>): Boolean = withContext(Dispatchers.IO) {
        operations.withLock {
            lastSweep = Sweep(tabIds)
            memory.snapshot().keys.filter { it !in tabIds }.forEach { memory.remove(it) }
            _versions.update { versions -> versions.filterKeys { it in tabIds } }
            dir.listFiles().orEmpty().filter { it.nameWithoutExtension !in tabIds }.map { it.delete() }.all { it }
        }
    }

    /** Null for an id that is more than a plain file name: it could reach outside [dir]. */
    private fun fileFor(tabId: String, type: String = "webp"): File? = "$tabId.$type".let { name -> File(dir, name).takeIf { it.name == name } }

    private fun scaleToWidth(source: Bitmap, width: Int): Bitmap {
        if (source.width <= width) return source
        val height = (source.height.toLong() * width / source.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    private companion object {
        const val WIDTH_PX = 360
        const val QUALITY = 70
        const val MEMORY_BYTES = 16 * 1024 * 1024
    }
}
