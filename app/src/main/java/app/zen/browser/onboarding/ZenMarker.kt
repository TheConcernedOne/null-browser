/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.onboarding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.json.JSONObject

data class ZenMarker(
    val app: String = APP_ID,
    val version: Int = 1,
    val firstUsedAt: Long,
    val lastSeenAt: Long,
) {
    fun toJson(): String = JSONObject()
        .put("app", app)
        .put("version", version)
        .put("firstUsedAt", firstUsedAt)
        .put("lastSeenAt", lastSeenAt)
        .toString()

    companion object {
        internal const val MAX_CHARACTERS = 16_384

        /** App id written into new marker files. */
        const val APP_ID = "pocket-zen"

        /** Marker files written under earlier names ("null-browser" from 2026-12-20, "zen-android" before) stay valid. */
        internal val LEGACY_APP_IDS = setOf("null-browser", "zen-android")
        internal val ACCEPTED_APP_IDS = LEGACY_APP_IDS + APP_ID

        /** Strict JSON parsing uses the existing JVM library, independent of Android's org.json stubs. */
        fun parse(text: String): ZenMarker? {
            if (text.length > MAX_CHARACTERS) return null
            return try {
                val json = Json.parseToJsonElement(text) as? JsonObject ?: return null
                val app = json["app"] as? JsonPrimitive ?: return null
                val version = json["version"] as? JsonPrimitive ?: return null
                val first = json["firstUsedAt"] as? JsonPrimitive ?: return null
                val last = json["lastSeenAt"] as? JsonPrimitive ?: return null
                if (!app.isString || app.content !in ACCEPTED_APP_IDS || version.isString ||
                    version.intOrNull != 1 || first.isString || last.isString
                ) return null
                val firstUsedAt = first.longOrNull ?: return null
                val lastSeenAt = last.longOrNull ?: return null
                if (firstUsedAt < 0 || lastSeenAt < firstUsedAt) return null
                ZenMarker(firstUsedAt = firstUsedAt, lastSeenAt = lastSeenAt)
            } catch (_: Exception) {
                null
            }
        }
    }
}
