/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Evidence for the per-keystroke history scan (instr over every row). Opt-in: set ZEN_BENCH=1 (50k inserts are slow). Timings are printed, never asserted. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HistorySuggestBenchmarkTest {
    @Test fun suggestOver50kRowsReturnsTheLimitedRankedPrefixAndPrintsTimings() = runBlocking { // not runTest: its virtual-time timeout could cut a 50k insert short
        assumeTrue(System.getenv("ZEN_BENCH") != null)
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val sql = db.openHelper.writableDatabase
            sql.beginTransaction()
            try {
                repeat(50_000) { i ->
                    sql.execSQL("INSERT INTO history(url, title, lastVisitedAt, visitCount) VALUES (?, ?, ?, ?)",
                        arrayOf<Any>("https://site$i.example/page/$i", "Title number $i", i.toLong(), 1 + i % 7))
                }
                sql.execSQL("INSERT INTO history(url, title, lastVisitedAt, visitCount) VALUES ('https://zenith.example/', 'Zenith', 1, 99)")
                sql.setTransactionSuccessful()
            } finally { sql.endTransaction() }
            val dao = db.historyDao()
            dao.suggest("zen", 6) // warm up
            for (q in listOf("z", "zen", "site4", "e", "number 49")) {
                val t = System.nanoTime()
                val rows = dao.suggest(q, 12)
                println("ZEN-BENCH history.suggest 50k rows, query '$q': ${(System.nanoTime() - t) / 1e6} ms, ${rows.size} rows")
                if (q == "e") assertEquals(12, rows.size) // matches every row, so this pins the LIMIT
            }
            assertEquals("https://zenith.example/", dao.suggest("zen", 6).first().url)
        } finally { db.close() }
    }
}
