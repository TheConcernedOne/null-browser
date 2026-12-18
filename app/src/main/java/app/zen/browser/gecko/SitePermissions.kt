/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import android.Manifest
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import java.net.URI
import java.util.Locale

enum class SitePermission(val label: String, val androidPermissions: List<String> = emptyList()) {
    LOCATION("location", listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)),
    NOTIFICATIONS("notifications"), XR("XR"), DRM("protected media (DRM)"),
    CAMERA("camera", listOf(Manifest.permission.CAMERA)),
    MICROPHONE("microphone", listOf(Manifest.permission.RECORD_AUDIO));

    val canRemember: Boolean get() = this != CAMERA && this != MICROPHONE

    companion object {
        fun fromContent(value: Int): SitePermission? = when (value) {
            PermissionDelegate.PERMISSION_GEOLOCATION -> LOCATION
            PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> NOTIFICATIONS
            PermissionDelegate.PERMISSION_XR -> XR
            PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> DRM
            else -> null
        }
        fun fromAndroid(value: String): SitePermission? = entries.firstOrNull { value in it.androidPermissions }
    }
}

fun permissionHost(uri: String): String? = runCatching { URI(uri).host?.lowercase(Locale.ROOT) }.getOrNull()
fun blockedPermissionMessage(host: String, permission: SitePermission) = "Blocked ${permission.label} for $host"

/** Owned by the tab, so suspending an engine session keeps allowances; closing the tab drops them. */
class SitePermissionState {
    private val allowed = mutableSetOf<Pair<String, SitePermission>>()
    private val notified = mutableSetOf<Pair<String, SitePermission>>()
    var page: Long = 0
        private set
    fun pageStarted() { page++; notified.clear() }
    fun allows(host: String, permission: SitePermission) = host to permission in allowed
    fun allow(host: String, permission: SitePermission) { allowed += host to permission }
    fun shouldNotify(host: String, permission: SitePermission) = notified.add(host to permission)
}
