/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.R
import app.zen.browser.onboarding.OnboardingError
import app.zen.browser.onboarding.OnboardingState
import app.zen.browser.onboarding.OnboardingViewModel
import app.zen.browser.ui.theme.ZenSpacing
import java.text.DateFormat
import java.util.Date

/** Composed after BrowserScreen, so its back handler takes precedence over browser navigation. */
@Composable
fun WelcomeScreen(viewModel: OnboardingViewModel) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val onboarding = ui.onboarding ?: return
    if (onboarding == OnboardingState.NONE) return

    val picker = rememberLauncherForActivityResult(ZenMarkerOpenDocument()) { uri ->
        uri?.let(viewModel::picked)
    }
    BackHandler { viewModel.finish() }

    val returning = onboarding as? OnboardingState.WELCOME_BACK
    val title = stringResource(if (returning == null) R.string.onboarding_welcome else R.string.onboarding_welcome_back)
    Surface(
        modifier = Modifier.fillMaxSize().semantics {
            paneTitle = title
            isTraversalGroup = true
        },
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(ZenSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(ZenSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
                Text(
                    text = if (returning == null) stringResource(R.string.onboarding_description)
                    else stringResource(R.string.onboarding_first_used,
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(returning.marker.firstUsedAt))),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                ui.error?.let { error ->
                    Text(
                        stringResource(when (error) {
                            OnboardingError.INVALID_FILE -> R.string.onboarding_invalid_file
                            OnboardingError.SAVE_FAILED -> R.string.onboarding_save_failed
                        }),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                Button(onClick = viewModel::finish, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (returning == null) R.string.onboarding_get_started else R.string.onboarding_continue))
                }
                if (returning == null) {
                    TextButton(
                        onClick = { picker.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                        enabled = !ui.busy,
                    ) { Text(stringResource(R.string.onboarding_used_before)) }
                    Text(
                        stringResource(R.string.onboarding_marker_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private class ZenMarkerOpenDocument : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).apply {
            putExtra(
                DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents/Zen"),
            )
        }
}
