/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

/** Least space between a segment's label and its tile edge, on each side (owner, 2026-12-24). */
internal const val SEGMENT_LABEL_PADDING_DP = 12

/**
 * Widths for segments sized by their label, or null when they do not fit on one line and must stack.
 * [labelWidths] are the labels alone (no padding); every segment gets [pad] each side, and any spare room is shared equally.
 */
internal fun segmentWidths(labelWidths: List<Int>, available: Int, gap: Int, pad: Int): List<Int>? {
    if (labelWidths.isEmpty()) return emptyList()
    val natural = labelWidths.map { it + 2 * pad }
    val spare = available - natural.sum() - gap * (labelWidths.size - 1)
    if (spare < 0) return null
    val extra = spare / labelWidths.size
    return natural.mapIndexed { i, w -> w + extra + if (i < spare % labelWidths.size) 1 else 0 }
}
