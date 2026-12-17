/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.zen.browser.model.LoginException
import app.zen.browser.model.SavedLogin
import kotlinx.coroutines.flow.Flow

@Dao
interface LoginDao {
    @Query("SELECT * FROM logins ORDER BY origin, username")
    fun observeAll(): Flow<List<SavedLogin>>

    @Query("SELECT * FROM logins ORDER BY origin, username")
    suspend fun getAll(): List<SavedLogin>

    @Query("SELECT * FROM logins WHERE origin = :origin ORDER BY timeLastUsed DESC")
    suspend fun forOrigin(origin: String): List<SavedLogin>

    @Query("SELECT * FROM logins WHERE guid = :guid")
    suspend fun get(guid: String): SavedLogin?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(login: SavedLogin)

    @Query("UPDATE logins SET timesUsed = timesUsed + 1, timeLastUsed = :now WHERE guid = :guid")
    suspend fun used(guid: String, now: Long)

    @Query("DELETE FROM logins WHERE guid = :guid")
    suspend fun delete(guid: String)

    @Query("DELETE FROM logins")
    suspend fun deleteAll()

    @Query("SELECT origin FROM login_exceptions ORDER BY origin")
    fun observeExceptions(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM login_exceptions WHERE origin = :origin)")
    suspend fun isException(origin: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addException(exception: LoginException)

    @Query("DELETE FROM login_exceptions WHERE origin = :origin")
    suspend fun removeException(origin: String)
}
