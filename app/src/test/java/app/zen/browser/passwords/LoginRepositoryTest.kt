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
import app.zen.browser.gecko.generatedEntry
import app.zen.browser.gecko.toInput
import app.zen.browser.importer.FirefoxLoginsCsv
import app.zen.browser.importer.ImportResult
import app.zen.browser.model.LoginException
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

    @Test fun aUserNameThatComesAfterAGeneratedPasswordUpdatesTheSameLogin() = runTest {
        val form = "https://accounts.example.com"
        assertTrue(repository.save(LoginInput(null, form, form, null, "", "Gen-3rat-ed77-Pass"), 100))
        val first = database.loginDao().getAll().single()
        assertTrue(repository.save(LoginInput(null, form, form, null, "sam", "Gen-3rat-ed77-Pass"), 200))
        val row = database.loginDao().getAll().single()
        assertEquals(first.guid, row.guid)
        assertEquals("sam", row.username)
        assertEquals("Gen-3rat-ed77-Pass", repository.decrypt(row))
        // A different password for a named account is a different login, as before.
        repository.save(LoginInput(null, form, form, null, "lee", "Other-2pass-xx88"), 300)
        assertEquals(2, database.loginDao().getAll().size)
    }

    /** BUG-086: Gecko's option has no site, so the entry is built from the page; the sent form then completes the same login. */
    @Test fun aGeneratedPasswordIsSavedForThePageAndCompletedByTheSentForm() = runTest {
        val site = "https://accounts.example.com"
        val entry = generatedEntry(site, "Gen-3rat-ed77-Pass")
        assertTrue(repository.canSave(entry.origin, privateMode = false))
        assertTrue(repository.save(entry.toInput(), 100))
        val first = database.loginDao().getAll().single()
        assertEquals(site, first.origin)
        assertEquals("", first.formActionOrigin)
        assertTrue(repository.save(LoginInput(null, site, "https://login.example.com", null, "sam", "Gen-3rat-ed77-Pass"), 200))
        val row = database.loginDao().getAll().single()
        assertEquals(first.guid, row.guid)
        assertEquals("sam", row.username)
        assertEquals("https://login.example.com", row.formActionOrigin)
        // Another password on the same site stays a login of its own.
        repository.save(entry.toInput(), 300)
        repository.save(LoginInput(null, site, "https://login.example.com", null, "lee", "Other-2pass-xx88"), 400)
        assertEquals(3, database.loginDao().getAll().size)
    }

    /** BUG-105: two sign-up pages of one site can each have a suggestion waiting. */
    @Test fun aSecondGeneratedPasswordNeverReplacesTheFirst() = runTest {
        val site = "https://accounts.example.com"
        repository.save(generatedEntry(site, "First-1111-aaaa-bbbb").toInput(), 100)
        repository.save(generatedEntry(site, "Second-2222-cccc-dddd").toInput(), 200)
        repository.save(generatedEntry(site, "Second-2222-cccc-dddd").toInput(), 250) // Gecko's own callback for the same one
        assertEquals(setOf("First-1111-aaaa-bbbb", "Second-2222-cccc-dddd"), repository.fetch().map { it.password }.toSet())
        repository.save(LoginInput(null, site, site, null, "sam", "First-1111-aaaa-bbbb"), 300)
        repository.save(LoginInput(null, site, site, null, "lee", "Second-2222-cccc-dddd"), 400)
        assertEquals(mapOf("sam" to "First-1111-aaaa-bbbb", "lee" to "Second-2222-cccc-dddd"), repository.fetch().associate { it.username to it.password })
        assertEquals(2, database.loginDao().getAll().size)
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

    @Test fun aNeverSaveSiteIsHonouredForItsOriginOnlyAndCanBeRemoved() = runTest {
        repository.save(login(), 100)
        database.loginDao().addException(LoginException("https://accounts.example.com"))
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

    @Test fun firefoxImportEncryptsPreservesTimesFillsAndSkipsDuplicates() = runTest {
        val csv = "url,username,password,httpRealm,formActionOrigin,timeCreated,timeLastUsed,timePasswordChanged\n" +
            "HTTPS://ACCOUNTS.EXAMPLE.COM:443/login,alice,imported,,https://accounts.example.com/form,100,200,300\n"
        val parsed = FirefoxLoginsCsv.parse(csv.reader())
        assertEquals(ImportResult(imported = 1), repository.importLogins(parsed))
        val row = database.loginDao().getAll().single()
        assertNotEquals("imported", row.encryptedPassword)
        assertEquals("imported", repository.fetch("example.com").single().password)
        assertEquals(100L, row.timeCreated)
        assertEquals(200L, row.timeLastUsed)
        assertEquals(300L, row.timePasswordChanged)
        assertEquals(ImportResult(duplicates = 1), repository.importLogins(parsed))
        assertEquals(row, database.loginDao().getAll().single())
    }

    @Test fun firefoxImportNeverOverwritesSavedPasswordAndDeduplicatesWithinFile() = runTest {
        repository.save(login(), 10)
        val original = database.loginDao().getAll().single()
        val parsed = FirefoxLoginsCsv.parse(("url,username,password,httpRealm,formActionOrigin\n" +
            "https://accounts.example.com,alice,replacement,,https://accounts.example.com/other\n" +
            "https://accounts.example.com,bob,new,,https://accounts.example.com\n" +
            "https://accounts.example.com,bob,duplicate,,https://accounts.example.com\n").reader())
        assertEquals(ImportResult(imported = 1, duplicates = 2), repository.importLogins(parsed))
        assertEquals(original, database.loginDao().get(original.guid))
        assertEquals("new", repository.fetch().single { it.username == "bob" }.password)
    }

    @Test fun encryptionFailureRollsBackWholePasswordImport() = runTest {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        var encryptions = 0
        val failing = LoginRepository(database, prefs, PasswordCipher {
            check(++encryptions < 2) { "Simulated keystore failure" }
            key
        })
        val parsed = FirefoxLoginsCsv.parse(("url,username,password\n" +
            "https://example.com,alice,one\nhttps://example.com,bob,two").reader())
        var failed = false
        try { failing.importLogins(parsed) } catch (_: IllegalStateException) { failed = true }
        assertTrue(failed)
        assertTrue(database.loginDao().getAll().isEmpty())
    }

    private class MemoryPrefs : PreferencesRepository {
        private val values = mutableMapOf<String, Any?>()
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = MutableLiveData(defaultValue)
        override suspend fun <T> update(key: String, value: T) { values[key] = value }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = (values[key] as? T) ?: defaultValue
    }
}
