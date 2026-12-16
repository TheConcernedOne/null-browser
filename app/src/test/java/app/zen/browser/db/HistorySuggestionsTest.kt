/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.model.HistoryEntry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HistorySuggestionsTest {
    @Test fun suggestRanksHostPrefixesBeforeVisitsAndRecencyAndHonorsLimit() = runTest {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.historyDao()
            listOf(HistoryEntry("https://other.com/", "Git tutorial", 1000, 100),
                HistoryEntry("https://www.github.com/path", lastVisitedAt = 10, visitCount = 10),
                HistoryEntry("https://gitlab.com/", lastVisitedAt = 20, visitCount = 2),
                HistoryEntry("https://git.example/", lastVisitedAt = 30, visitCount = 2)).forEach { dao.insertVisit(it) }
            assertEquals(listOf("https://www.github.com/path", "https://git.example/", "https://gitlab.com/", "https://other.com/"),
                dao.suggest("GIT", 6).map { it.url })
            assertEquals(2, dao.suggest("git", 2).size)
            assertEquals(emptyList<HistoryEntry>(), dao.suggest("%", 6))
        } finally { db.close() }
    }
}
