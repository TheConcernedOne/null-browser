/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.R
import app.zen.browser.prefs.AddressShape
import app.zen.browser.prefs.ModsOptions
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.ReaderFont
import app.zen.browser.prefs.ReaderSpacing
import app.zen.browser.prefs.ReaderWidth
import app.zen.browser.prefs.ToolbarHeight
import app.zen.browser.ui.main.PageCardRadius
import app.zen.browser.ui.main.height
import app.zen.browser.ui.main.radius
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.zenRaised
import app.zen.browser.ui.theme.zenWell
import kotlinx.coroutines.launch

/** Settings > Appearance > Mods: eight built-in options, a live preview and Reset (with Undo). */
@Composable
internal fun ModsSettings(viewModel: SettingsViewModel, snackbar: SnackbarHostState) {
    val mods by viewModel.mods.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val resetDone = stringResource(R.string.mods_reset_done)
    val undo = stringResource(R.string.mods_undo)
    ModsPreview(mods)
    Group(stringResource(R.string.mods_group_layout)) {
        ModRow(stringResource(R.string.mods_toolbar_height), stringResource(R.string.mods_toolbar_height_info)) {
            SegmentedGroup(
                ToolbarHeight.entries.map { it.pref to it.label }, mods.toolbarHeight.pref,
                { viewModel.set(PrefKeys.MODS_TOOLBAR_HEIGHT, it) },
            )
        }
        ModRow(stringResource(R.string.mods_address_bar)) {
            SegmentedGroup(
                AddressShape.entries.map { it.pref to it.label }, mods.addressShape.pref,
                { viewModel.set(PrefKeys.MODS_ADDRESS_SHAPE, it) },
            )
        }
    }
    Group(stringResource(R.string.mods_group_reading)) {
        ModRow(stringResource(R.string.mods_reader_font), stringResource(R.string.mods_reader_font_info)) {
            SegmentedGroup(
                ReaderFont.entries.map { it.pref to it.label }, mods.reader.font.pref,
                { viewModel.set(PrefKeys.MODS_READER_FONT, it) },
            )
        }
        ModRow(stringResource(R.string.mods_line_spacing)) {
            SegmentedGroup(
                ReaderSpacing.entries.map { it.pref to it.label }, mods.reader.spacing.pref,
                { viewModel.set(PrefKeys.MODS_READER_SPACING, it) },
            )
        }
        ModRow(stringResource(R.string.mods_text_width)) {
            SegmentedGroup(
                ReaderWidth.entries.map { it.pref to it.label }, mods.reader.width.pref,
                { viewModel.set(PrefKeys.MODS_READER_WIDTH, it) },
            )
        }
    }
    Group(stringResource(R.string.mods_group_gestures)) {
        SwitchRow(stringResource(R.string.mods_tab_swipe), mods.tabSwipe, { viewModel.set(PrefKeys.TAB_SWIPE, it) },
            info = stringResource(R.string.mods_tab_swipe_info))
        SwitchRow(stringResource(R.string.mods_pull_to_refresh), mods.pullToRefresh, { viewModel.set(PrefKeys.MODS_PULL_TO_REFRESH, it) })
        SwitchRow(stringResource(R.string.mods_haptics), mods.haptics, { viewModel.set(PrefKeys.MODS_HAPTICS, it) },
            info = stringResource(R.string.mods_haptics_info))
    }
    // Disabled while everything is already default. Reset touches the 8 Mods keys only.
    TextButton(
        onClick = {
            scope.launch {
                val before = viewModel.resetMods()
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(resetDone, actionLabel = undo, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) viewModel.restoreMods(before)
            }
        },
        enabled = mods != ModsOptions(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text(stringResource(R.string.mods_reset)) }
}

/** A title (with an optional (i)) above its control, inside a Group. */
@Composable
private fun ModRow(title: String, info: String? = null, control: @Composable () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = ZenSpacing.l, end = ZenSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) { RowTitle(title, info) }
        control()
    }
}

/** The chrome constants (bar height, address shape) and the three reader values, so it follows rows 1-5 as they change. */
@Composable
private fun ModsPreview(mods: ModsOptions) {
    val colors = MaterialTheme.colorScheme
    val chrome = ZenTheme.chrome
    val motion = ZenTheme.motion
    val shape = RoundedCornerShape(PageCardRadius)
    val font = when (mods.reader.font) {
        ReaderFont.SERIF -> FontFamily.Serif
        ReaderFont.SANS -> FontFamily.SansSerif
        ReaderFont.MONO -> FontFamily.Monospace
    }
    val lineHeight = when (mods.reader.spacing) {
        ReaderSpacing.TIGHT -> 1.4f
        ReaderSpacing.NORMAL -> 1.65f
        ReaderSpacing.LOOSE -> 1.95f
    }
    val widthFraction by animateFloatAsState(
        when (mods.reader.width) { ReaderWidth.NARROW -> 0.7f; ReaderWidth.MEDIUM -> 0.85f; ReaderWidth.WIDE -> 1f },
        motion.standard(), label = "previewWidth",
    )
    val description = stringResource(R.string.mods_preview_description)
    Column(
        Modifier.padding(vertical = ZenSpacing.xs).fillMaxWidth().zenWell(shape).clip(shape)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Box(Modifier.fillMaxWidth().padding(ZenSpacing.l), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.fillMaxWidth(widthFraction)) {
                Text(stringResource(R.string.mods_preview_title), fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = (18 * 1.2f).sp)
                Text(stringResource(R.string.mods_preview_body), fontFamily = font, fontSize = 14.sp, lineHeight = (14 * lineHeight).sp,
                    modifier = Modifier.padding(top = ZenSpacing.xs))
            }
        }
        // The same height and address shape the real toolbar uses.
        Row(
            Modifier.fillMaxWidth().height(mods.toolbarHeight.height()).padding(horizontal = ZenSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(48.dp).padding(12.dp), tint = colors.onSurfaceVariant)
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(mods.addressShape.radius())).background(chrome.layer)
                    .padding(horizontal = ZenSpacing.m),
                contentAlignment = Alignment.CenterStart,
            ) { Text(stringResource(R.string.mods_preview_address), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(28.dp).zenRaised(CircleShape), contentAlignment = Alignment.Center) {
                    Text("3", style = MaterialTheme.typography.labelMedium)
                }
            }
            Icon(Icons.Filled.MoreVert, null, Modifier.size(48.dp).padding(12.dp), tint = colors.onSurfaceVariant)
        }
    }
}
