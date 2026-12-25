/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import android.app.Application
import android.os.Looper
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.Observer
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class PreferencesRepositoryImplTest {
    @Test fun getUsesDefaultWhenPreferencesFileDisappears() = runTest {
        val repository = PreferencesRepositoryImpl(FailingDataStore(FileNotFoundException("missing file")))

        assertEquals("about:blank", repository.get("homepage", "about:blank"))
        assertEquals(Log.WARN, ShadowLog.getLogsForTag("ZenPrefs").single().type)
    }

    @Test fun observeEmitsDefaultOnReadIoFailure() {
        val repository = PreferencesRepositoryImpl(FailingDataStore(IOException("read failed")))
        val liveData = repository.observe("homepage", "about:blank")
        val observed = mutableListOf<String?>()
        val observer = Observer<String> { observed.add(it) }

        liveData.observeForever(observer)
        try {
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(listOf("about:blank"), observed)
            assertEquals(Log.WARN, ShadowLog.getLogsForTag("ZenPrefs").single().type)
        } finally {
            liveData.removeObserver(observer)
        }
    }

    @Test fun getOrNullIsNullOnReadIoFailure() = runTest {
        val repository = PreferencesRepositoryImpl(FailingDataStore(IOException("read failed")))
        assertEquals(null, repository.getOrNull("homepage", "about:blank"))
        assertEquals(PASSCODE_UNREADABLE, repository.readPasscodeFailClosed())
    }

    @Test fun getOrNullPropagatesNonIoFailure() {
        val failure = IllegalStateException("read failed")
        val repository = PreferencesRepositoryImpl(FailingDataStore(failure))

        val thrown = assertThrows(IllegalStateException::class.java) { runTest { repository.getOrNull("k", "") } }
        assertSame(failure, thrown)
    }

    @Test fun getOrNullReturnsStoredValueOrDefaultWhenReadable() = runTest {
        val repository = PreferencesRepositoryImpl(ReadableDataStore(mapOf("homepage" to "https://example.com")))
        assertEquals("https://example.com", repository.getOrNull("homepage", "about:blank"))
        assertEquals("", repository.readPasscodeFailClosed())
    }

    @Test fun getPropagatesNonIoFailure() {
        val failure = IllegalStateException("read failed")
        val repository = PreferencesRepositoryImpl(FailingDataStore(failure))

        val thrown = assertThrows(IllegalStateException::class.java) {
            runTest { repository.get("homepage", "about:blank") }
        }
        assertSame(failure, thrown)
    }

    @Test fun updateLogsAndReturnsOnWriteIoFailure() = runTest {
        val repository = PreferencesRepositoryImpl(FailingDataStore(IOException("write failed")))

        repository.update("homepage", "https://example.com")

        assertEquals(Log.WARN, ShadowLog.getLogsForTag("ZenPrefs").single().type)
    }

    /** Swallowed, the caller went on to lock a group that opened without a passcode after a restart. */
    @Test fun aPasscodeThatCannotBeStoredThrows() {
        val failure = IOException("disk full")
        for (hash in listOf("hash", "")) {
            val thrown = assertThrows(IOException::class.java) {
                runTest { PreferencesRepositoryImpl(FailingDataStore(failure)).savePasscode(hash) }
            }
            assertEquals("disk full", thrown.message)
        }
    }

    @Test fun updatePropagatesNonIoFailure() {
        val failure = IllegalStateException("write failed")
        val repository = PreferencesRepositoryImpl(FailingDataStore(failure))

        val thrown = assertThrows(IllegalStateException::class.java) {
            runTest { repository.update("homepage", "https://example.com") }
        }
        assertSame(failure, thrown)
    }

    private class ReadableDataStore(values: Map<String, String>) : DataStore<Preferences> {
        private val prefs = mutablePreferencesOf().apply { values.forEach { (k, v) -> this[stringPreferencesKey(k)] = v } }
        override val data = flowOf<Preferences>(prefs)

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = transform(prefs)
    }

    private class FailingDataStore(private val failure: Exception) : DataStore<Preferences> {
        override val data = flow<Preferences> { throw failure }

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            throw failure
        }
    }
}
