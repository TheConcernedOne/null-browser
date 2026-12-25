/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.widget

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.R
import app.zen.browser.ui.main.ShortcutActivity
import app.zen.browser.ui.main.ShortcutRequest
import app.zen.browser.ui.main.shortcutRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SearchWidgetTest {
    @Test fun widthPicksTheLayout() {
        assertEquals(WidgetSize.Narrow, widgetSize(130))
        assertEquals(WidgetSize.Narrow, widgetSize(179))
        assertEquals(WidgetSize.Medium, widgetSize(203))
        assertEquals(WidgetSize.Medium, widgetSize(231))
        assertEquals(WidgetSize.Wide, widgetSize(232))
        assertEquals(WidgetSize.Wide, widgetSize(276))
        assertEquals(R.layout.widget_search_narrow, widgetLayout(WidgetSize.Narrow))
        assertEquals(R.layout.widget_search_icon, widgetLayout(WidgetSize.Medium))
        assertEquals(R.layout.widget_search, widgetLayout(WidgetSize.Wide))
    }

    @Test fun everyTapIsAnExplicitIntentForTheShortcutActivityThatItForwards() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        WidgetTap.entries.forEach { tap ->
            val intent = widgetIntent(context, tap)
            assertEquals(ShortcutActivity::class.java.name, intent.component?.className)
            assertEquals(context.packageName, intent.component?.packageName)
            assertNull(intent.data)
            assertNull(intent.extras)
            assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
            assertNotNull(shortcutRequest(intent.action, 0))
        }
        assertEquals(ShortcutRequest.FocusAddress, shortcutRequest(WidgetTap.Search.action, 0))
        assertEquals(ShortcutRequest.NewPrivateTab, shortcutRequest(WidgetTap.NewPrivateTab.action, 0))
    }

    @Test fun requestCodesAreDistinct() =
        assertEquals(WidgetTap.entries.size, WidgetTap.entries.map { it.requestCode }.toSet().size)
}
