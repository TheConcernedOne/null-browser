/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zenPreferences by preferencesDataStore(name = "zen_preferences")

class PreferencesRepositoryImpl(context: Context) : PreferencesRepository {
    private val dataStore = context.applicationContext.zenPreferences

    override fun <T> observe(key: String, defaultValue: T): LiveData<T> {
        val preference = typedKey(key, defaultValue)
        return dataStore.data.map { it[preference] ?: defaultValue }
            .distinctUntilChanged()
            .asLiveData()
    }

    override suspend fun <T> update(key: String, value: T) {
        val preference = typedKey(key, value)
        dataStore.edit { it[preference] = value }
    }

    override suspend fun <T> get(key: String, defaultValue: T): T =
        dataStore.data.first()[typedKey(key, defaultValue)] ?: defaultValue

    @Suppress("UNCHECKED_CAST")
    private fun <T> typedKey(name: String, value: T): Preferences.Key<T> {
        return when (value) {
            is String -> stringPreferencesKey(name)
            is Boolean -> booleanPreferencesKey(name)
            is Int -> intPreferencesKey(name)
            is Long -> longPreferencesKey(name)
            is Float -> floatPreferencesKey(name)
            else -> throw IllegalArgumentException("Unsupported preference type for $name")
        } as Preferences.Key<T>
    }
}
