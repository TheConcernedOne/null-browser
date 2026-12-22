/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.onboarding

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class ZenMarkerTest {
    private val marker = ZenMarker(firstUsedAt = 1_734_393_600_000, lastSeenAt = 1_734_480_000_000)

    @Test
    fun roundTrip_preservesAllFields() {
        assertEquals(marker, ZenMarker.parse(marker.toJson()))
    }

    @Test
    fun parse_rejectsGarbageAndNonObjects() {
        listOf("", "garbage", "{", "[]", "null", "42", "\"zen-android\"", "{}",
            "${marker.toJson()} trailing", " ".repeat(ZenMarker.MAX_CHARACTERS + 1),
            "{app:zen-android,version:1,firstUsedAt:0,lastSeenAt:1}",
        ).forEach { assertNull(it.take(100), ZenMarker.parse(it)) }
    }

    @Test
    fun parse_requiresEveryField() {
        listOf("app", "version", "firstUsedAt", "lastSeenAt").forEach { missing ->
            val json = org.json.JSONObject(marker.toJson()).apply { remove(missing) }.toString()
            assertNull("Missing $missing", ZenMarker.parse(json))
        }
    }

    @Test
    fun parse_rejectsWrongAppAndVersion() {
        assertNull(ZenMarker.parse(marker.toJson().replace("pocket-zen", "other-app")))
        assertNull(ZenMarker.parse(marker.copy(version = 2).toJson()))
    }

    @Test
    fun parse_rejectsInvalidFieldTypesAndTimestamps() {
        listOf(
            """{"app":"zen-android","version":"1","firstUsedAt":0,"lastSeenAt":1}""",
            """{"app":"zen-android","version":1,"firstUsedAt":"0","lastSeenAt":1}""",
            """{"app":"zen-android","version":1,"firstUsedAt":0,"lastSeenAt":null}""",
            """{"app":"zen-android","version":1,"firstUsedAt":true,"lastSeenAt":1}""",
            """{"app":"zen-android","version":1,"firstUsedAt":0,"lastSeenAt":{}}""",
            """{"app":"zen-android","version":1,"firstUsedAt":0.5,"lastSeenAt":1}""",
            """{"app":"zen-android","version":1,"firstUsedAt":0,"lastSeenAt":9223372036854775808}""",
            marker.copy(firstUsedAt = -1).toJson(),
            marker.copy(lastSeenAt = marker.firstUsedAt - 1).toJson(),
        ).forEach { assertNull(it, ZenMarker.parse(it)) }
    }

    @Test
    fun parse_acceptsEpochAndAdditionalFields() {
        assertEquals(ZenMarker(firstUsedAt = 0, lastSeenAt = 1), ZenMarker.parse(
            """{"app":"zen-android","version":1,"firstUsedAt":0,"lastSeenAt":1,"extra":true}"""
        ))
    }

    @Test
    fun newMarkers_writeThePocketZenId() {
        assertEquals("pocket-zen", org.json.JSONObject(marker.toJson()).getString("app"))
    }

    @Test
    fun parse_acceptsBothCurrentAndLegacyAppIds() {
        listOf("pocket-zen", "null-browser", "zen-android").forEach { id ->
            val parsed = ZenMarker.parse("""{"app":"$id","version":1,"firstUsedAt":5,"lastSeenAt":9}""")
            assertEquals(id, ZenMarker(firstUsedAt = 5, lastSeenAt = 9), parsed)
        }
    }

    @Test
    fun parse_legacyMarkerIsRewrittenWithTheNewId() {
        val parsed = ZenMarker.parse("""{"app":"zen-android","version":1,"firstUsedAt":5,"lastSeenAt":9}""")!!
        assertEquals("pocket-zen", parsed.app)
    }
}
