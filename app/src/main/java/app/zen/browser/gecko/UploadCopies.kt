/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.content.Context
import java.io.File

/** Holds one folder for each answered file prompt. */
internal fun uploadRoot(context: Context) = File(context.cacheDir, "upload")

/**
 * The copies of the files one tab's pages were given. Gecko does not say when it has read them, so they stay until the
 * session closes. Main thread only.
 */
internal class UploadCopies(private val delete: (List<File>) -> Unit = ::deleteInBackground) {
    private val folders = mutableListOf<File>()
    private var closed = false

    /** The files are in [folder]. [handed]: the page got them; otherwise nobody will read them. */
    fun settle(folder: File, handed: Boolean) {
        if (handed && !closed) folders += folder else delete(listOf(folder))
    }

    fun close() {
        closed = true
        if (folders.isNotEmpty()) delete(folders.toList())
        folders.clear()
    }
}

/** At process start: no tab is left that could read what the last run copied. Listed at once, so a new copy is never one of them. */
internal fun deleteOldUploads(root: File, delete: (List<File>) -> Unit = ::deleteInBackground) {
    root.listFiles()?.takeIf { it.isNotEmpty() }?.let { delete(it.toList()) }
}

private fun deleteInBackground(folders: List<File>) = Thread { folders.forEach { it.deleteRecursively() } }.start()
