/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zenPreferences by preferencesDataStore(name = "zen_preferences")
private const val TAG = "ZenPrefs"

class PreferencesRepositoryImpl internal constructor(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {
    constructor(context: Context) : this(context.applicationContext.zenPreferences)

    private val readablePreferences
        get() = dataStore.data.catch { exception ->
            if (exception !is IOException) throw exception
            Log.w(TAG, "Could not read preferences, using defaults", exception)
            emit(emptyPreferences())
        }

    override fun <T> observe(key: String, defaultValue: T): LiveData<T> {
        val preference = typedKey(key, defaultValue)
        return readablePreferences.map { it[preference] ?: defaultValue }
            .distinctUntilChanged()
            .asLiveData()
    }

    override suspend fun <T> update(key: String, value: T) {
        try {
            updateOrThrow(key, value)
        } catch (exception: IOException) {
            Log.w(TAG, "Could not write preferences", exception)
        }
    }

    override suspend fun <T> updateOrThrow(key: String, value: T) {
        val preference = typedKey(key, value)
        dataStore.edit { it[preference] = value }
    }

    override suspend fun <T> get(key: String, defaultValue: T): T =
        readablePreferences.first()[typedKey(key, defaultValue)] ?: defaultValue

    override suspend fun <T> getOrNull(key: String, defaultValue: T): T? = try {
        dataStore.data.first()[typedKey(key, defaultValue)] ?: defaultValue
    } catch (exception: IOException) {
        Log.w(TAG, "Could not read preferences", exception)
        null
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> typedKey(name: String, value: T): Preferences.Key<T> {
        return when (value) {
            is String -> stringPreferencesKey(name)
            is Boolean -> booleanPreferencesKey(name)
            is Int -> intPreferencesKey(name)
            is Long -> longPreferencesKey(name)
            is Float -> floatPreferencesKey(name)
            is Set<*> -> stringSetPreferencesKey(name)
            else -> throw IllegalArgumentException("Unsupported preference type for $name")
        } as Preferences.Key<T>
    }
}
