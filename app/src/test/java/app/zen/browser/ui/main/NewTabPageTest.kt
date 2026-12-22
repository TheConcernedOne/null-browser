/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import app.zen.browser.model.Tab
import java.time.Duration
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** On a page taller than the screen, the tiles above the bottom toolbar stay in view when they load and when a row is added. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w360dp-h400dp-xhdpi")
class NewTabPageTest {
    private var tiles by mutableStateOf<List<EssentialTile>?>(null)

    @Test fun lastTileStaysInView() {
        RuntimeEnvironment.setFontScale(2f)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            MaterialTheme {
                NewTabPage(emptyList(), {}, tiles, false, EssentialActions({}, {}, {}, {}), bottomSpace = 56.dp)
            }
        }
        val content = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        for (count in listOf(6, 8)) {
            settle()
            tiles = essentialTiles((1..count).map { Tab(id = "$it", title = "Site$it", url = "https://s$it.example/", isEssential = true) })
            settle()
            val root = (content.getChildAt(0) as RootForTest).semanticsOwner.unmergedRootSemanticsNode
            val last = all(root).first { node ->
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { "Site$count" in it }
            }
            assertTrue("$count tiles: ${last.boundsInRoot}", last.boundsInRoot.height >= last.size.height - 1f)
        }
    }

    private fun settle() = repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200)) }

    private fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
}
