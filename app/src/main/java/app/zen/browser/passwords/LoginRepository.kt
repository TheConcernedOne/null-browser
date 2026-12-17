/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import androidx.room.withTransaction
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.LoginException
import app.zen.browser.model.SavedLogin
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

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

    suspend fun neverSave(origin: String) {
        loginOrigin(origin)?.let { dao.addException(LoginException(it)) }
    }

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
        return dao.forOrigin(origin).firstOrNull {
            it.username == input.username && it.httpRealm == input.httpRealm && it.formActionOrigin == actionOrigin(input.formActionOrigin)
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
            cipher.encrypt(input.password, binding(guid, origin, input.username)),
            old?.timesUsed ?: 0, old?.timeCreated ?: now, old?.timeLastUsed ?: 0,
            if (changed) now else old!!.timePasswordChanged,
        ))
        true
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
}
