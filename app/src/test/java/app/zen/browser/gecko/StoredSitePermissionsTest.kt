/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.*
import org.junit.Test
import org.mozilla.geckoview.GeckoSession.PermissionDelegate

class StoredSitePermissionsTest {
    @Test fun everyGecko162StoredPermissionHasAPlainName() {
        val expected = mapOf(
            PermissionDelegate.PERMISSION_GEOLOCATION to "Location",
            PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION to "Notifications",
            PermissionDelegate.PERMISSION_PERSISTENT_STORAGE to "Persistent storage",
            PermissionDelegate.PERMISSION_XR to "Virtual and augmented reality",
            PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE to "Autoplay (silent)",
            PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE to "Autoplay (sound)",
            PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS to "Media key system access",
            PermissionDelegate.PERMISSION_TRACKING to "Tracking protection exceptions",
            PermissionDelegate.PERMISSION_STORAGE_ACCESS to "Cross-site storage access",
            PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS to "Local device access",
            PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS to "Local network access",
        )
        expected.forEach { (kind, label) -> assertEquals(label, storedPermissionName(kind)) }
        assertEquals("Other permission (999)", storedPermissionName(999))
    }

    @Test fun onlyMediaPermissionsKeepTabLifetime() {
        assertFalse(SitePermission.CAMERA.canRemember)
        assertFalse(SitePermission.MICROPHONE.canRemember)
        assertTrue(SitePermission.LOCATION.canRemember)
        assertTrue(SitePermission.NOTIFICATIONS.canRemember)
    }
}
