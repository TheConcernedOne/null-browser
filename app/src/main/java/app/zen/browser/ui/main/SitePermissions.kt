/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import app.zen.browser.gecko.SitePermission

data class PermissionNotice(val tabId: String, val host: String, val permission: SitePermission, val page: Long)
class AndroidPermissionRequest(val permissions: List<String>, val complete: (Map<String, Boolean>) -> Unit)

/** Registered even without a visible notice, so runtime results survive Activity recreation. */
@Composable
fun SitePermissionRequests(viewModel: MainViewModel) {
    val request by viewModel.androidPermissionRequest.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.androidPermissionsReturned(result)
    }
    LaunchedEffect(request) {
        request?.takeUnless { viewModel.androidPermissionLaunched }?.let {
            viewModel.androidPermissionLaunched = true
            launcher.launch(it.permissions.toTypedArray())
        }
    }
}
