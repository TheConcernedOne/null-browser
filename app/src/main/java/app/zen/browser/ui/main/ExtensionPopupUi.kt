/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.gecko.Extensions
import app.zen.browser.ui.theme.ZenSpacing
import org.mozilla.geckoview.GeckoView

/** Only the resumed browser hosts popups; leaving it also drops any private popup content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionPopupUi(extensions: Extensions) {
    val owner = LocalLifecycleOwner.current
    val host = remember(owner) { Any() }
    var resumed by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner, extensions) {
        fun sync() {
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            extensions.setPopupHost(host, resumed)
        }
        val observer = LifecycleEventObserver { _, _ -> sync() }
        owner.lifecycle.addObserver(observer)
        sync()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            extensions.setPopupHost(host, false)
        }
    }
    val pending by extensions.popup.collectAsStateWithLifecycle()
    val popup = pending?.takeIf { resumed } ?: return
    val context = LocalContext.current
    val surface = MaterialTheme.colorScheme.surface.toArgb()
    val view = remember(context, popup.session) { GeckoView(context).apply { isSaveEnabled = false } }
    DisposableEffect(view, popup.session) {
        view.coverUntilFirstPaint(surface)
        view.setSession(popup.session)
        popup.session.setActive(true)
        onDispose {
            if (view.session != null) view.releaseSession()
            extensions.dismissPopup(popup.session)
        }
    }
    ModalBottomSheet(
        onDismissRequest = { extensions.dismissPopup(popup.session) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Text(
            popup.title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s).semantics { heading() },
        )
        AndroidView(
            factory = { view },
            modifier = Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * 0.65f).dp),
        )
    }
}
