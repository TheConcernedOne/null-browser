/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import javax.crypto.KeyGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LoginRepositoryTest {
    private lateinit var database: ZenDatabase
    private lateinit var repository: LoginRepository
    private lateinit var prefs: MemoryPrefs

    @Before fun open() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        prefs = MemoryPrefs()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        repository = LoginRepository(database, prefs, PasswordCipher { key })
    }
    @After fun close() { database.close() }

    private fun login(password: String = "secret", guid: String? = null, origin: String = "https://accounts.example.com") =
        LoginInput(guid, origin, "https://accounts.example.com", null, "alice", password)

    @Test fun saveUpdateAndUsedKeepOneEncryptedRowAndMetadata() = runTest {
        assertTrue(repository.save(login(), 100))
        val first = database.loginDao().getAll().single()
        assertFalse(first.encryptedPassword.contains("secret"))
        assertEquals("secret", repository.fetch("example.com").single().password)
        repository.used(login(guid = first.guid), 200)
        assertTrue(repository.save(login("changed", first.guid), 300))
        val updated = database.loginDao().getAll().single()
        assertEquals(first.guid, updated.guid)
        assertEquals(100L, updated.timeCreated)
        assertEquals(200L, updated.timeLastUsed)
        assertEquals(300L, updated.timePasswordChanged)
        assertEquals(1L, updated.timesUsed)
        assertEquals("changed", repository.decrypt(updated))
        repository.save(login("changed", first.guid), 400)
        assertEquals(300L, database.loginDao().getAll().single().timePasswordChanged)
        assertTrue(repository.fetch("https://accounts.example.com:8443").isEmpty())
        assertTrue(repository.fetch("http://accounts.example.com").isEmpty())
    }

    @Test fun updateWithoutGuidMatchesAccountAndAnotherUsernameCreatesAnotherLogin() = runTest {
        repository.save(login(), 100)
        repository.save(login("updated"), 200)
        assertEquals(1, database.loginDao().getAll().size)
        repository.save(LoginInput(null, login().origin, login().formActionOrigin, null, "bob", "other"), 300)
        assertEquals(setOf("alice", "bob"), repository.fetch("example.com").map { it.username }.toSet())
        val original = database.loginDao().getAll().first { it.username == "alice" }
        repository.save(LoginInput(original.guid, original.origin, original.formActionOrigin, null, "renamed", "updated"), 400)
        assertEquals(2, database.loginDao().getAll().size)
        val renamed = database.loginDao().get(original.guid)!!
        assertEquals("renamed", renamed.username)
        assertEquals("updated", repository.decrypt(renamed))
        assertEquals(200L, renamed.timePasswordChanged)
    }

    @Test fun privateModeNeverSavesAndDisablingSaveStillAllowsFill() = runTest {
        assertFalse(repository.canSave(login().origin, privateMode = true))
        repository.save(login(), 100)
        prefs.update(PrefKeys.SAVE_PASSWORDS, false)
        assertFalse(repository.canSave(login().origin, privateMode = false))
        assertFalse(repository.save(login("replacement"), 200))
        assertEquals("secret", repository.fetch().single().password)
        prefs.update(PrefKeys.AUTOFILL_LOGINS, false)
        assertTrue(repository.fetch().isEmpty())
        assertTrue(repository.fetch("example.com").isEmpty())
    }

    @Test fun neverSaveIsPersistentCanonicalAndSpecificToTheOrigin() = runTest {
        repository.save(login(), 100)
        repository.neverSave("HTTPS://ACCOUNTS.EXAMPLE.COM:443/login")
        assertEquals(listOf("https://accounts.example.com"), database.loginDao().observeExceptions().first())
        assertFalse(repository.canSave("https://accounts.example.com/other", false))
        assertFalse(repository.save(login("new"), 200))
        assertTrue(repository.canSave("http://accounts.example.com", false))
        assertTrue(repository.canSave("https://accounts.example.com:8443", false))
        assertTrue(repository.canSave("https://other.example.com", false))
        assertEquals(1, repository.fetch().size)
        repository.removeException("https://accounts.example.com")
        assertTrue(repository.canSave(login().origin, false))
    }

    @Test fun restoredAndCorruptRowsRemainListedAndDeletableButNeverFill() = runTest {
        repository.save(login(), 100)
        val row = database.loginDao().getAll().single()
        val otherKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val restored = LoginRepository(database, prefs, PasswordCipher { otherKey })
        assertNull(restored.decrypt(row))
        assertTrue(restored.fetch().isEmpty())
        assertEquals(1, restored.logins.first().size)
        database.loginDao().put(row.copy(encryptedPassword = "corrupt"))
        assertNull(repository.decrypt(database.loginDao().getAll().single()))
        assertTrue(repository.fetch().isEmpty())
        restored.delete(row.guid)
        assertTrue(restored.logins.first().isEmpty())
    }

    private class MemoryPrefs : PreferencesRepository {
        private val values = mutableMapOf<String, Any?>()
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = MutableLiveData(defaultValue)
        override suspend fun <T> update(key: String, value: T) { values[key] = value }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = (values[key] as? T) ?: defaultValue
    }
}
