/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.content.Context
import android.widget.Toast
import app.zen.browser.passwords.LoginInput
import app.zen.browser.passwords.LoginRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.GeckoResult
import javax.inject.Inject
import javax.inject.Singleton

/** Gecko's runtime delegate has no session argument. Only a non-private prompt can authorize a save. */
@Singleton
class LoginStorage @Inject constructor(
    val repository: LoginRepository,
    @ApplicationContext private val context: Context,
) : Autocomplete.StorageDelegate {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val approvals = mutableMapOf<String, Long>()

    override fun onLoginFetch(domain: String): GeckoResult<Array<Autocomplete.LoginEntry>> = fetch(domain)
    override fun onLoginFetch(): GeckoResult<Array<Autocomplete.LoginEntry>> = fetch(null)

    private fun fetch(domain: String?): GeckoResult<Array<Autocomplete.LoginEntry>> {
        val result = GeckoResult<Array<Autocomplete.LoginEntry>>()
        scope.launch {
            val rows = withContext(Dispatchers.IO) { runCatching { repository.fetch(domain).map { it.toGecko() }.toTypedArray() }.getOrDefault(emptyArray()) }
            result.complete(rows)
        }
        return result
    }

    /** Main thread; expires if Gecko cancels the confirmation instead of calling the storage delegate. */
    internal fun approve(entry: Autocomplete.LoginEntry) {
        val now = android.os.SystemClock.elapsedRealtime()
        approvals.entries.removeAll { it.value < now }
        approvals[fingerprint(entry)] = now + 60_000
    }

    override fun onLoginSave(login: Autocomplete.LoginEntry) {
        val expires = approvals.remove(fingerprint(login)) ?: return
        if (expires < android.os.SystemClock.elapsedRealtime()) return
        scope.launch {
            val saved = withContext(Dispatchers.IO) { runCatching { repository.save(login.toInput()) }.getOrDefault(false) }
            if (!saved) Toast.makeText(context, "Couldn't save password", Toast.LENGTH_LONG).show()
        }
    }

    override fun onLoginUsed(login: Autocomplete.LoginEntry, usedFields: Int) {
        scope.launch(Dispatchers.IO) { runCatching { repository.used(login.toInput()) } }
    }

    private fun fingerprint(entry: Autocomplete.LoginEntry): String {
        // Length-prefix each nullable field. Keep only a digest of a short-lived consent, never its plaintext.
        val fields = listOf(entry.origin, entry.formActionOrigin, entry.httpRealm, entry.username, entry.password)
        val bytes = fields.joinToString("") { if (it == null) "-1:" else "${it.length}:$it" }.toByteArray(Charsets.UTF_8)
        return java.util.Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes))
    }
}

internal fun Autocomplete.LoginEntry.toInput() = LoginInput(guid, origin, formActionOrigin, httpRealm, username, password)

private fun LoginInput.toGecko(): Autocomplete.LoginEntry = Autocomplete.LoginEntry.Builder()
    .guid(guid).origin(origin).formActionOrigin(formActionOrigin).httpRealm(httpRealm)
    .username(username).password(password).build()
