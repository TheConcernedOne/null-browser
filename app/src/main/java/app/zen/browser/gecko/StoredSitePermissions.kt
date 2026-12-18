/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission

/** GeckoView 162 exposes these content permission kinds; camera/mic use its separate media callback. */
internal fun storedPermissionName(permission: Int): String = when (permission) {
    PermissionDelegate.PERMISSION_GEOLOCATION -> "Location"
    PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "Notifications"
    PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "Persistent storage"
    PermissionDelegate.PERMISSION_XR -> "Virtual and augmented reality"
    PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> "Autoplay (silent)"
    PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> "Autoplay (sound)"
    PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "Media key system access"
    PermissionDelegate.PERMISSION_TRACKING -> "Tracking protection exceptions"
    PermissionDelegate.PERMISSION_STORAGE_ACCESS -> "Cross-site storage access"
    PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS -> "Local device access"
    PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> "Local network access"
    else -> "Other permission ($permission)"
}

data class StoredSitePermissions(val host: String, val permissions: List<ContentPermission>)

internal fun groupStoredPermissions(permissions: List<ContentPermission>): List<StoredSitePermissions> =
    permissions.filterNot { it.privateMode }.groupBy { permissionHost(it.uri) ?: it.uri }
        .toSortedMap().map { (host, entries) ->
            StoredSitePermissions(host, entries.sortedWith(compareBy({ storedPermissionName(it.permission) }, { it.uri })))
        }
