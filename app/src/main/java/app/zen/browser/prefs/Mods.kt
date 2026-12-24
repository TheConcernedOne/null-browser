/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import androidx.lifecycle.asFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Settings > Appearance > Mods. The first entry of every enum is today's behaviour; unknown stored values read as it. */
enum class ToolbarHeight(val pref: String, val label: String, val dp: Int) {
    REGULAR("regular", "Regular", 56), SNUG("snug", "Snug", 48);

    companion object { fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: REGULAR }
}

enum class AddressShape(val pref: String, val label: String) {
    PILL("pill", "Pill"), SQUARE("square", "Square");

    companion object { fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: PILL }
}

/** The three reader enums are the only values the reader extension is ever sent; it checks them again on its side. */
enum class ReaderFont(val pref: String, val label: String) {
    SERIF("serif", "Serif"), SANS("sans", "Sans"), MONO("mono", "Mono");

    companion object { fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: SERIF }
}

enum class ReaderSpacing(val pref: String, val label: String) {
    // Listed in the order shown on screen; the default is NORMAL.
    TIGHT("tight", "Tight"), NORMAL("normal", "Normal"), LOOSE("loose", "Loose");

    companion object { fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: NORMAL }
}

enum class ReaderWidth(val pref: String, val label: String) {
    NARROW("narrow", "Narrow"), MEDIUM("medium", "Medium"), WIDE("wide", "Wide");

    companion object { fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: MEDIUM }
}

data class ReaderOptions(
    val font: ReaderFont = ReaderFont.SERIF,
    val spacing: ReaderSpacing = ReaderSpacing.NORMAL,
    val width: ReaderWidth = ReaderWidth.MEDIUM,
)

data class ModsOptions(
    val toolbarHeight: ToolbarHeight = ToolbarHeight.REGULAR,
    val addressShape: AddressShape = AddressShape.PILL,
    val reader: ReaderOptions = ReaderOptions(),
    val tabSwipe: Boolean = true,
    val pullToRefresh: Boolean = true,
    val haptics: Boolean = true,
) {
    companion object {
        /** The 8 keys Reset writes and nothing else, each with its default. */
        val defaults: Map<String, Any> = linkedMapOf(
            PrefKeys.MODS_TOOLBAR_HEIGHT to ToolbarHeight.REGULAR.pref,
            PrefKeys.MODS_ADDRESS_SHAPE to AddressShape.PILL.pref,
            PrefKeys.MODS_READER_FONT to ReaderFont.SERIF.pref,
            PrefKeys.MODS_READER_SPACING to ReaderSpacing.NORMAL.pref,
            PrefKeys.MODS_READER_WIDTH to ReaderWidth.MEDIUM.pref,
            PrefKeys.TAB_SWIPE to true,
            PrefKeys.MODS_PULL_TO_REFRESH to true,
            PrefKeys.MODS_HAPTICS to true,
        )

        /** Missing, wrong-typed or unknown values fall back to the default. */
        fun of(values: Map<String, Any?>) = ModsOptions(
            ToolbarHeight.fromPref(values[PrefKeys.MODS_TOOLBAR_HEIGHT] as? String),
            AddressShape.fromPref(values[PrefKeys.MODS_ADDRESS_SHAPE] as? String),
            ReaderOptions(
                ReaderFont.fromPref(values[PrefKeys.MODS_READER_FONT] as? String),
                ReaderSpacing.fromPref(values[PrefKeys.MODS_READER_SPACING] as? String),
                ReaderWidth.fromPref(values[PrefKeys.MODS_READER_WIDTH] as? String),
            ),
            values[PrefKeys.TAB_SWIPE] as? Boolean ?: true,
            values[PrefKeys.MODS_PULL_TO_REFRESH] as? Boolean ?: true,
            values[PrefKeys.MODS_HAPTICS] as? Boolean ?: true,
        )
    }
}

/** The 8 Mods keys as one value; each key is read on its own, so one unreadable key cannot hide the others. */
fun modsOptionsFlow(prefs: PreferencesRepository): Flow<ModsOptions> {
    val keys = ModsOptions.defaults.entries.toList()
    return combine(keys.map { (key, default) -> prefs.observe(key, default).asFlow() }) { values ->
        ModsOptions.of(keys.indices.associate { keys[it].key to values[it] })
    }.distinctUntilChanged()
}

/** Writes the 8 defaults and returns what was stored just before, so Undo can put it back. Touches no other key. */
suspend fun PreferencesRepository.resetMods(): Map<String, Any> {
    val before = ModsOptions.defaults.mapValues { (key, default) -> try { get(key, default) } catch (e: CancellationException) { throw e } catch (_: Exception) { default } }
    ModsOptions.defaults.forEach { (key, default) -> update(key, default) }
    return before
}

suspend fun PreferencesRepository.restoreMods(snapshot: Map<String, Any>) {
    ModsOptions.defaults.keys.forEach { key -> snapshot[key]?.let { update(key, it) } }
}

/** Only the reading choices, which are pushed to the reader extension. */
fun readerOptionsFlow(prefs: PreferencesRepository): Flow<ReaderOptions> =
    modsOptionsFlow(prefs).map { it.reader }.distinctUntilChanged()
