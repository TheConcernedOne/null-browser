/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.*
import org.junit.Test
import org.mozilla.geckoview.GeckoSession.PermissionDelegate

class SitePermissionsTest {
    @Test fun labelsDescribeBlockedCapabilities() {
        assertEquals("Blocked location for maps.google.com", blockedPermissionMessage("maps.google.com", SitePermission.LOCATION))
        assertEquals(listOf("location", "notifications", "XR", "protected media (DRM)", "camera", "microphone"),
            SitePermission.entries.map { it.label })
    }

    @Test fun mapsOnlyUserFacingContentPermissions() {
        assertEquals(SitePermission.LOCATION, SitePermission.fromContent(PermissionDelegate.PERMISSION_GEOLOCATION))
        assertEquals(SitePermission.NOTIFICATIONS, SitePermission.fromContent(PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION))
        assertEquals(SitePermission.XR, SitePermission.fromContent(PermissionDelegate.PERMISSION_XR))
        assertEquals(SitePermission.DRM, SitePermission.fromContent(PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS))
        listOf(PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE, PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
            PermissionDelegate.PERMISSION_PERSISTENT_STORAGE, PermissionDelegate.PERMISSION_STORAGE_ACCESS).forEach {
            assertNull(SitePermission.fromContent(it))
        }
    }

    @Test fun normalizesHostsAndRejectsHostlessUris() {
        assertEquals("maps.google.com", permissionHost("https://Maps.Google.com:443/path"))
        assertNull(permissionHost("about:blank"))
        assertNull(permissionHost("not a uri"))
    }

    @Test fun noticesAreOncePerHostAndCapabilityPerLoad() {
        val state = SitePermissionState()
        state.pageStarted()
        assertTrue(state.shouldNotify("a.com", SitePermission.LOCATION))
        assertFalse(state.shouldNotify("a.com", SitePermission.LOCATION))
        assertTrue(state.shouldNotify("b.com", SitePermission.LOCATION))
        assertTrue(state.shouldNotify("a.com", SitePermission.CAMERA))
        state.pageStarted()
        assertEquals(2L, state.page)
        assertTrue(state.shouldNotify("a.com", SitePermission.LOCATION))
    }

    @Test fun allowancesSurviveReloadButStayWithinTheirHostCapabilityAndTab() {
        val state = SitePermissionState()
        state.allow("a.com", SitePermission.LOCATION)
        state.pageStarted()
        assertTrue(state.allows("a.com", SitePermission.LOCATION))
        assertFalse(state.allows("b.com", SitePermission.LOCATION))
        assertFalse(state.allows("a.com", SitePermission.CAMERA))
        assertFalse(SitePermissionState().allows("a.com", SitePermission.LOCATION))
    }
}
