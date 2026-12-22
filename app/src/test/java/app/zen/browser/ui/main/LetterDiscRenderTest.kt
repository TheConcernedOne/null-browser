/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The letter has a fixed size, so it must stay in the middle of its disc at every text size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "xhdpi")
class LetterDiscRenderTest {
    @Test fun letterIsCentredAtNormalText() = assertCentred(1f)

    @Test fun letterIsCentredAtLargestText() = assertCentred(2f)

    private fun assertCentred(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            MaterialTheme(darkColorScheme()) { LetterDisc(siteAvatar("https://example.com/", "")) }
        }
        shadowOf(Looper.getMainLooper()).idle()
        val content = activity.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0)
        val size = 56 // 28 dp at xhdpi
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        val letterRows = (0 until size).filter { y -> (0 until size).any { x -> android.graphics.Color.luminance(bitmap.getPixel(x, y)) > 0.6f } }
        assertEquals("letter middle", size / 2f, (letterRows.first() + letterRows.last()) / 2f, 3f)
    }
}
