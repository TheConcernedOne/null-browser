/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.onboarding

import android.app.Application
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [29])
class MarkerStoreTest {
    private lateinit var context: Context
    private lateinit var provider: MarkerProvider
    private lateinit var store: MarkerStore
    private val marker = ZenMarker(firstUsedAt = 100, lastSeenAt = 200)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        provider = MarkerProvider(context.cacheDir)
        provider.attachInfo(context, ProviderInfo().apply { authority = "media" })
        ShadowContentResolver.registerProviderInternal("media", provider)
        store = MarkerStore(context)
    }

    @Test
    @Config(sdk = [28])
    fun oldAndroid_writesOnlyInternalCopy() = runTest {
        assertNull(store.readInternal())
        assertTrue(store.write(marker))
        assertEquals(marker, store.readInternal())
        assertEquals(marker, ZenMarker.parse(File(context.filesDir, "zen_identity.json").readText()))
        assertEquals(0, provider.inserts)
    }

    @Test
    fun sharedCopy_usesDocumentsPocketZenAndPublishesCompletedJson() = runTest {
        assertTrue(store.write(marker))
        assertEquals("Documents/Pocket Zen/", provider.insertedValues!!.getAsString(MediaStore.MediaColumns.RELATIVE_PATH))
        assertEquals("application/json", provider.insertedValues!!.getAsString(MediaStore.MediaColumns.MIME_TYPE))
        assertEquals("pocket-zen-identity.json", provider.insertedValues!!.getAsString(MediaStore.MediaColumns.DISPLAY_NAME))
        assertEquals(0, provider.publishedValues!!.getAsInteger(MediaStore.MediaColumns.IS_PENDING).toInt())
        assertEquals(marker, store.readPicked(provider.shared))
        assertEquals(marker, store.readInternal())
    }

    @Test
    fun secondStoreInstance_overwritesExistingSharedEntryWithoutInsertingAgain() = runTest {
        assertTrue(store.write(marker))
        assertEquals(1, provider.inserts)

        val secondStore = MarkerStore(context)
        val updated = marker.copy(lastSeenAt = 300)
        assertTrue(secondStore.write(updated))

        assertEquals(1, provider.inserts)
        assertEquals("wt", provider.lastWriteMode)
        assertEquals(updated, secondStore.readPicked(provider.shared))
        assertEquals(updated, secondStore.readInternal())
    }

    @Test
    fun sharedLookupFailure_fallsBackToInsertion() = runTest {
        provider.failLookup = true
        assertTrue(store.write(marker))
        assertEquals(1, provider.inserts)
        assertEquals(marker, store.readPicked(provider.shared))
        assertEquals(marker, store.readInternal())
    }

    @Test
    fun pickedDocument_isValidatedAndOverwrittenWithoutAnotherInsert() = runTest {
        provider.pickedFile.writeText(marker.toJson())
        assertEquals(marker, store.readPicked(provider.picked))
        val updated = marker.copy(lastSeenAt = 300)
        assertTrue(store.write(updated, provider.picked))
        assertEquals(updated, store.readPicked(provider.picked))
        assertEquals(updated, store.readInternal())
        assertEquals("wt", provider.lastWriteMode)
        assertEquals(0, provider.inserts)
    }

    @Test
    fun readOnlyPickedDocument_fallsBackToNewSharedCopy() = runTest {
        provider.pickedFile.writeText(marker.toJson())
        provider.pickedReadOnly = true
        val updated = marker.copy(lastSeenAt = 300)
        assertEquals(marker, store.readPicked(provider.picked))
        assertTrue(store.write(updated, provider.picked))
        assertEquals(marker, ZenMarker.parse(provider.pickedFile.readText()))
        assertEquals(updated, store.readPicked(provider.shared))
        assertEquals(1, provider.inserts)
    }

    @Test
    fun sharedInsertFailure_doesNotPreventInternalPersistence() = runTest {
        provider.failInsert = true
        assertTrue(store.write(marker))
        assertEquals(marker, store.readInternal())
    }

    @Test
    fun renamedDuplicate_remainsAUsableMarker() = runTest {
        provider.displayName = "pocket-zen-identity (1).json"
        assertTrue(store.write(marker))
        assertEquals(marker, store.readPicked(provider.shared))
    }

    @Test
    fun pickedFilesFromEarlierNames_stillCountAsMarkers() = runTest {
        listOf("null-browser", "zen-android").forEach { id ->
            provider.pickedFile.writeText("""{"app":"$id","version":1,"firstUsedAt":5,"lastSeenAt":9}""")
            assertEquals(id, ZenMarker(firstUsedAt = 5, lastSeenAt = 9), store.readPicked(provider.picked))
        }
    }

    @Test
    fun pickedGarbageOversizedAndUnreadableDocuments_returnNull() = runTest {
        provider.pickedFile.writeText("not a Pocket Zen file")
        assertNull(store.readPicked(provider.picked))
        provider.pickedFile.writeText(" ".repeat(ZenMarker.MAX_CHARACTERS + 1))
        assertNull(store.readPicked(provider.picked))
        assertNull(store.readPicked(Uri.parse("content://media/missing")))
    }

    /** Models provider failures without relying on Robolectric to implement device MediaStore behavior. */
    private class MarkerProvider(directory: File) : ContentProvider() {
        val picked: Uri = Uri.parse("content://media/picked")
        private val collection = MediaStore.Files.getContentUri("external_primary")
        val shared: Uri = ContentUris.withAppendedId(collection, 1)
        val pickedFile = File(directory, "picked-marker.json")
        private val sharedFile = File(directory, "shared-marker.json")
        var pickedReadOnly = false
        var failInsert = false
        var failLookup = false
        var inserts = 0
        var insertedValues: ContentValues? = null
        var publishedValues: ContentValues? = null
        var lastWriteMode: String? = null
        var displayName = "pocket-zen-identity.json"

        override fun onCreate() = true
        override fun getType(uri: Uri) = "application/json"

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            if (uri == picked && pickedReadOnly && mode != "r") throw SecurityException("Read only")
            val file = when (uri) {
                picked -> pickedFile
                shared -> sharedFile
                else -> throw FileNotFoundException()
            }
            if (mode != "r") lastWriteMode = mode
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            if (failInsert) throw SecurityException("Shared storage unavailable")
            inserts++
            insertedValues = ContentValues(requireNotNull(values))
            return shared
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
            publishedValues = ContentValues(requireNotNull(values))
            return 1
        }

        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
            if (uri == collection) {
                if (failLookup) throw SecurityException("Shared storage lookup unavailable")
                assertEquals("${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?", selection)
                assertEquals(listOf("pocket-zen-identity.json", "Documents/Pocket Zen/"), selectionArgs?.toList())
                assertEquals("${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns._ID} DESC", sortOrder)
                return MatrixCursor(arrayOf(MediaStore.MediaColumns._ID)).apply {
                    if (inserts > 0 && displayName == "pocket-zen-identity.json") addRow(arrayOf(1L))
                }
            }
            return MatrixCursor(arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)).apply {
                addRow(arrayOf(displayName))
            }
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }
}
