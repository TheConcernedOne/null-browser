/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.zenSheet

/** Over the page while it becomes a PDF; the page stays usable. Solid, because a live page cannot be blurred. */
@Composable
internal fun SavePdfBar(onCancel: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = ZenSpacing.s).widthIn(max = 560.dp).fillMaxWidth()
            .zenSheet(RoundedCornerShape(20.dp)).heightIn(min = 64.dp).padding(start = ZenSpacing.l, end = ZenSpacing.s),
        Arrangement.spacedBy(ZenSpacing.m), Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(22.dp).clearAndSetSemantics { }, strokeWidth = 2.5.dp)
        Text(
            "Saving PDF", Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onCancel, Modifier.heightIn(min = ZenSize.touchTarget).semantics { contentDescription = "Cancel saving PDF" }) { Text("Cancel") }
    }
}
