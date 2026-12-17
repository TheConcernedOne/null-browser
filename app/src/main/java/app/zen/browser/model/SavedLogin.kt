/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Only ciphertext goes into Room, its WAL, or database backups. */
@Entity(tableName = "logins", indices = [Index("origin")])
data class SavedLogin(
    @PrimaryKey val guid: String,
    val origin: String,
    val formActionOrigin: String?,
    val httpRealm: String?,
    val username: String,
    val encryptedPassword: String,
    val timesUsed: Long,
    val timeCreated: Long,
    val timeLastUsed: Long,
    val timePasswordChanged: Long,
)

@Entity(tableName = "login_exceptions")
data class LoginException(@PrimaryKey val origin: String)
