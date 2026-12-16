/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.room.TypeConverter
import app.zen.browser.model.SplitPane
import app.zen.browser.model.SplitViewState
import kotlinx.datetime.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class Converters {
    companion object {
        @JvmStatic
        @TypeConverter
        fun fromInstant(value: Long?): Instant? = value?.let { Instant.fromEpochMilliseconds(it) }

        @JvmStatic
        @TypeConverter
        fun toInstant(value: Instant?): Long? = value?.toEpochMilliseconds()

        @JvmStatic
        @TypeConverter
        fun fromSplitViewState(value: String?): SplitViewState? = value?.let {
            Json.decodeFromString(SplitViewState.serializer(), it)
        }

        @JvmStatic
        @TypeConverter
        fun toSplitViewState(value: SplitViewState?): String? = value?.let {
            Json.encodeToString(SplitViewState.serializer(), it)
        }

        @JvmStatic
        @TypeConverter
        fun fromSplitPaneList(value: String?): List<SplitPane>? = value?.let {
            Json.decodeFromString(ListSerializer(SplitPane.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun toSplitPaneList(value: List<SplitPane>?): String? = value?.let {
            Json.encodeToString(ListSerializer(SplitPane.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun fromStringList(value: String?): List<String>? = value?.let {
            Json.decodeFromString(ListSerializer(String.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun toStringList(value: List<String>?): String? = value?.let {
            Json.encodeToString(ListSerializer(String.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun fromStringSet(value: String?): Set<String>? = value?.let {
            Json.decodeFromString(SetSerializer(String.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun toStringSet(value: Set<String>?): String? = value?.let {
            Json.encodeToString(SetSerializer(String.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun fromMap(value: String?): Map<String, String>? = value?.let {
            Json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), it)
        }

        @JvmStatic
        @TypeConverter
        fun toMap(value: Map<String, String>?): String? = value?.let {
            Json.encodeToString(MapSerializer(String.serializer(), String.serializer()), it)
        }
    }
}