/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import androidx.room.withTransaction
import app.zen.browser.db.ZenDatabase
import app.zen.browser.importer.FirefoxLogin
import app.zen.browser.importer.ImportResult
import app.zen.browser.importer.LoginImportKey
import app.zen.browser.importer.ParsedImport
import app.zen.browser.model.SavedLogin
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Deliberately not a data class: generated toString() must not expose a password. */
class LoginInput(
    val guid: String?, val origin: String, val formActionOrigin: String?, val httpRealm: String?,
    val username: String, val password: String,
)

@Singleton
class LoginRepository internal constructor(
    private val database: ZenDatabase,
    private val prefs: PreferencesRepository,
    private val cipher: PasswordCipher,
) {
    @Inject constructor(database: ZenDatabase, prefs: PreferencesRepository) : this(database, prefs, PasswordCipher())

    private val dao get() = database.loginDao()
    val logins get() = dao.observeAll()
    val exceptions get() = dao.observeExceptions()

    suspend fun canSave(origin: String, privateMode: Boolean): Boolean {
        val normalized = loginOrigin(origin) ?: return false
        return !privateMode && prefs.get(PrefKeys.SAVE_PASSWORDS, true) && !dao.isException(normalized)
    }

    /** Sites from the former "Never for this site" button; they are still honoured. */
    suspend fun removeException(origin: String) = dao.removeException(origin)
    suspend fun delete(guid: String) = dao.delete(guid)

    fun decrypt(row: SavedLogin): String? = cipher.decrypt(row.encryptedPassword, binding(row.guid, row.origin, row.username))

    suspend fun fetch(domain: String? = null): List<LoginInput> {
        if (!prefs.get(PrefKeys.AUTOFILL_LOGINS, true)) return emptyList()
        val rows = if (domain != null && domain.contains("://")) {
            loginOrigin(domain)?.let { dao.forOrigin(it) } ?: emptyList()
        } else dao.getAll().filter { domain == null || loginMatchesFetch(it.origin, domain) }
        return rows.mapNotNull { row ->
            decrypt(row)?.let { LoginInput(row.guid, row.origin, row.formActionOrigin, row.httpRealm, row.username, it) }
        }
    }

    suspend fun existing(input: LoginInput): SavedLogin? {
        val origin = loginOrigin(input.origin) ?: return null
        val byGuid = input.guid?.let { dao.get(it) }
        if (byGuid != null && byGuid.origin == origin) return byGuid
        val rows = dao.forOrigin(origin)
        val action = actionOrigin(input.formActionOrigin)
        fun sameForm(row: SavedLogin) = row.httpRealm == input.httpRealm && row.formActionOrigin == action
        // A generated password has neither user name nor action yet: only the same password makes it the same login, or a
        // second suggestion for the site would replace the first.
        val generated = input.username.isEmpty() && action == "" && input.httpRealm == null
        if (!generated) rows.firstOrNull { it.username == input.username && sameForm(it) }?.let { return it }
        // A generated password is saved before the user name and the form's action are known (an empty action); when the
        // form is sent with them it is the same login.
        return rows.firstOrNull {
            it.username.isEmpty() && (sameForm(it) || it.formActionOrigin == "" && input.httpRealm == null) && decrypt(it) == input.password
        }
    }

    /** Called only after explicit save consent; recheck preferences/exceptions in case Settings changed. */
    suspend fun save(input: LoginInput, now: Long = System.currentTimeMillis()): Boolean = database.withTransaction {
        if (!canSave(input.origin, privateMode = false)) return@withTransaction false
        val origin = loginOrigin(input.origin) ?: return@withTransaction false
        val old = existing(input)
        val guid = old?.guid ?: UUID.randomUUID().toString()
        val changed = old == null || decrypt(old) != input.password
        dao.put(SavedLogin(
            guid, origin, actionOrigin(input.formActionOrigin), input.httpRealm, input.username,
            encryptPassword(guid, origin, input.username, input.password),
            old?.timesUsed ?: 0, old?.timeCreated ?: now, old?.timeLastUsed ?: 0,
            if (changed) now else old!!.timePasswordChanged,
        ))
        true
    }

    /** The user's explicit import consent is independent of automatic save preferences/exceptions. */
    suspend fun importLogins(parsed: ParsedImport<FirefoxLogin>): ImportResult = withContext(Dispatchers.IO) {
        database.withTransaction {
            val identities = dao.getAll().mapNotNull {
                LoginImportKey.of(it.origin, it.username, it.httpRealm, it.formActionOrigin)
            }.toMutableSet()
            var imported = 0
            var duplicates = 0
            var invalid = parsed.invalid
            for (row in parsed.rows) {
                val key = LoginImportKey.of(row.origin, row.username, row.httpRealm, row.formActionOrigin)
                if (key == null || row.password.isEmpty()) { invalid++; continue }
                if (!identities.add(key)) { duplicates++; continue }
                // Generate a local GUID so Firefox GUID collisions can never replace a different login.
                val guid = UUID.randomUUID().toString()
                dao.put(SavedLogin(guid, key.origin, key.formActionOrigin, key.httpRealm, key.username,
                    encryptPassword(guid, key.origin, key.username, row.password), 0,
                    row.timeCreated, row.timeLastUsed, row.timePasswordChanged))
                imported++
            }
            ImportResult(imported, duplicates, invalid)
        }
    }

    suspend fun used(input: LoginInput, now: Long = System.currentTimeMillis()) {
        val row = existing(input) ?: return
        dao.used(row.guid, now)
    }

    private fun actionOrigin(value: String?): String? = when (value) {
        null -> null
        "" -> ""
        else -> requireNotNull(loginOrigin(value)) { "Invalid form action origin" }
    }

    private fun binding(guid: String, origin: String, username: String) = "$guid\u0000$origin\u0000$username"

    private fun encryptPassword(guid: String, origin: String, username: String, password: String) =
        cipher.encrypt(password, binding(guid, origin, username))
}
