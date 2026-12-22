/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.zen.browser.ui.theme.ZenSpacing
import androidx.compose.ui.unit.dp
import java.io.IOException

/** Bundled legal texts under `assets/legal/`. NOTICE.md and PRIVACY.md are copies of the root files (LegalAssetsTest keeps them equal). */
internal object LegalAssets {
    const val NOTICE = "legal/NOTICE.md"
    const val PRIVACY = "legal/PRIVACY.md"
    const val APACHE = "legal/Apache-2.0.txt"
    const val MPL = "legal/MPL-2.0.txt"
    const val OFL = "legal/OFL-1.1.txt"
}

private fun Context.legalText(path: String): String =
    try { assets.open(path).bufferedReader().use { it.readText() } } catch (e: IOException) { "This page could not be loaded." }

/** The page body without its first `# Title`, which the top bar already shows. */
private fun pageBlocks(markdown: String): List<MdBlock> =
    parseMarkdown(markdown).let { if ((it.firstOrNull() as? MdBlock.Heading)?.level == 1) it.drop(1) else it }

@Composable
internal fun PrivacyNoticePage(onLink: (String) -> Unit) {
    val context = LocalContext.current
    val blocks = remember { pageBlocks(context.legalText(LegalAssets.PRIVACY)) }
    Column { MarkdownBlocks(blocks, onLink) }
}

/** NOTICE.md as a page, with the two full licence texts as rows just before its closing "Design" note. */
@Composable
internal fun LicensesPage(onLink: (String) -> Unit, onApache: () -> Unit, onMpl: () -> Unit, onOfl: () -> Unit) {
    val context = LocalContext.current
    val blocks = remember { pageBlocks(context.legalText(LegalAssets.NOTICE)) }
    val design = blocks.indexOfFirst { it is MdBlock.Heading && it.text == "Design" }.let { if (it < 0) blocks.size else it }
    Column {
        MarkdownBlocks(blocks.take(design), onLink)
        Text(
            "License texts",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = ZenSpacing.l).padding(top = ZenSpacing.l, bottom = ZenSpacing.xs)
                .semantics { heading() },
        )
        TextRow("Apache License 2.0", onApache)
        TextRow("Mozilla Public License 2.0", onMpl)
        TextRow("SIL Open Font License 1.1", onOfl)
        MarkdownBlocks(blocks.drop(design), onLink)
    }
}

@Composable
private fun TextRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A full licence text as one block, so TalkBack reads it by line or paragraph instead of stopping on every line. */
@Composable
internal fun LicenseTextPage(asset: String, appliesTo: String) {
    val context = LocalContext.current
    val text = remember(asset) { context.legalText(asset) }
    Column(Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m)) {
        Text(appliesTo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = ZenSpacing.m))
    }
}
