/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import androidx.lifecycle.LiveData

/**
 * Repository for type-safe preference access.
 * Isolates DataStore implementation from KAPT-visible ViewModel declarations.
 * Uses String keys to avoid KAPT dependency on DataStore types.
 */
interface PreferencesRepository {

    /**
     * Creates a LiveData transformation for a specific preference key.
     * @param key The preference key name (e.g., "zen.general.homepage")
     * @param defaultValue The default value if key is not set
     * @param <T> The value type (String, Boolean, Int, Long, Float, Set<String>)
     */
    fun <T> observe(key: String, defaultValue: T): LiveData<T>

    /**
     * Updates a preference value.
     * @param key The preference key name
     * @param value The new value
     */
    suspend fun <T> update(key: String, value: T)

    /** [update], but a value that could not be stored throws, for a caller that must not go on as if it was. */
    suspend fun <T> updateOrThrow(key: String, value: T) = update(key, value)

    /** Reads the current value once (for start-up configuration that must not wait for an observer). */
    suspend fun <T> get(key: String, defaultValue: T): T

    /**
     * Like [get], but null when the store could not be read, so a caller guarding something (the private-tab
     * passcode) can fail closed instead of treating a read error as "not set".
     */
    suspend fun <T> getOrNull(key: String, defaultValue: T): T? = get(key, defaultValue)
}