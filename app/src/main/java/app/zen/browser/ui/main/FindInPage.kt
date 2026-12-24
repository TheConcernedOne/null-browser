/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import app.zen.browser.gecko.FindResult
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTextField

@Composable
fun FindInPage(result: FindResult, onQuery: (String) -> Unit, onNext: (Boolean) -> Unit, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val close = { keyboard?.hide(); onClose() }
    BackHandler(onBack = close)
    LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    Row(Modifier.fillMaxWidth().height(ZenSize.toolbar), verticalAlignment = Alignment.CenterVertically) {
        ZenTextField(query, { query = it; onQuery(it) },
            Modifier.weight(1f).padding(horizontal = ZenSpacing.s).focusRequester(focus),
            placeholder = "Find in page", keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotEmpty()) onNext(false) }))
        Text(if (query.isEmpty()) "" else if (!result.found || result.total <= 0) "No matches" else "${result.current}/${result.total}",
            style = MaterialTheme.typography.labelSmall)
        IconButton(onClick = { onNext(true) }, enabled = result.total > 0) { Icon(Icons.Default.KeyboardArrowUp, "Previous match") }
        IconButton(onClick = { onNext(false) }, enabled = result.total > 0) { Icon(Icons.Default.KeyboardArrowDown, "Next match") }
        IconButton(onClick = close) { Icon(Icons.Default.Close, "Close find in page") }
    }
}
