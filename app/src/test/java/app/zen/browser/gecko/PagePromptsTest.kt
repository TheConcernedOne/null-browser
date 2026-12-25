/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class PagePromptsTest {
    @Test
    fun flattenChoices_preservesGroupsSeparatorsSelectionAndInheritedDisabling() {
        val rows = flattenChoices(listOf(
            PromptChoice("first", "First", selected = true),
            PromptChoice("group", "Group", disabled = true, items = listOf(
                PromptChoice("child", "Child"),
                PromptChoice("nested", "Nested", items = listOf(PromptChoice("deep", "Deep", selected = true))),
            )),
            PromptChoice("separator", "", separator = true),
            PromptChoice("disabled", "Disabled", disabled = true),
            PromptChoice("last", "Last"),
            PromptChoice("empty", "Empty group", items = emptyList()),
        ))
        assertEquals(listOf("first", "group", "child", "nested", "deep", "separator", "disabled", "last", "empty"), rows.map { it.id })
        assertEquals(listOf(0, 0, 1, 1, 2, 0, 0, 0, 0), rows.map { it.depth })
        assertEquals(ChoiceKind.GROUP, rows[1].kind)
        assertEquals(ChoiceKind.GROUP, rows[3].kind)
        assertEquals(ChoiceKind.GROUP, rows.last().kind)
        assertEquals(ChoiceKind.SEPARATOR, rows[5].kind)
        assertEquals(ChoiceKind.OPTION, rows[0].kind)
        assertTrue(rows[0].selected)
        assertTrue(rows[4].selected)
        assertTrue(rows.subList(1, 5).all { it.disabled })
        assertTrue(rows[6].disabled)
        assertFalse(rows[7].disabled)
        assertTrue(flattenChoices(emptyList<PromptChoice>()).isEmpty())
    }

    private val samples = mapOf(
        HtmlDateTimeType.DATE to "2024-02-29",
        HtmlDateTimeType.TIME to "23:07",
        HtmlDateTimeType.DATETIME_LOCAL to "2024-02-29T23:07",
        HtmlDateTimeType.MONTH to "2024-02",
        HtmlDateTimeType.WEEK to "2020-W53",
    )

    @Test
    fun everyDateTimeType_roundTrips() {
        samples.forEach { (type, input) ->
            val date = requireNotNull(parseHtmlDateTime(type, input))
            assertEquals(type.name, input, formatHtmlDateTime(type, date))
        }
    }

    @Test
    fun everyDateTimeType_clampsToBothBoundsAndPreservesInteriorAndEmpty() {
        val ranges = listOf(
            listOf("2024-01-01", "2024-02-01", "2024-03-01", "2024-04-01", "2024-05-01"),
            listOf("08:00", "09:00", "12:30", "17:00", "18:00"),
            listOf("2024-02-29T08:00", "2024-02-29T09:00", "2024-02-29T12:30", "2024-02-29T17:00", "2024-02-29T18:00"),
            listOf("2024-01", "2024-02", "2024-03", "2024-04", "2024-05"),
            listOf("2024-W01", "2024-W02", "2024-W03", "2024-W04", "2024-W05"),
        )
        samples.keys.zip(ranges).forEach { (type, values) ->
            val (before, min, inside, max, after) = values
            assertEquals(type.name, min, clampHtmlDateTime(type, before, min, max))
            assertEquals(type.name, max, clampHtmlDateTime(type, after, min, max))
            assertEquals(type.name, inside, clampHtmlDateTime(type, inside, min, max))
            assertEquals(type.name, min, clampHtmlDateTime(type, min, min, max))
            assertEquals(type.name, max, clampHtmlDateTime(type, max, min, max))
            assertEquals(type.name, "", clampHtmlDateTime(type, "", min, max))
            assertEquals(type.name, inside, clampHtmlDateTime(type, inside, "invalid", ""))
            assertEquals(type.name, min, clampHtmlDateTime(type, before, min, null))
            assertEquals(type.name, max, clampHtmlDateTime(type, after, null, max))
        }
    }

    @Test
    fun invalidAndImpossibleDates_areRejected() {
        samples.keys.forEach { type ->
            assertNull(parseHtmlDateTime(type, ""))
            assertNull(parseHtmlDateTime(type, "nonsense"))
        }
        assertNull(parseHtmlDateTime(HtmlDateTimeType.DATE, "2023-02-29"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.DATE, "2024-13-01"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.DATE, "2024-2-01"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.DATE, "0000-01-01"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.TIME, "24:00"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.TIME, "12:60"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.DATETIME_LOCAL, "2024-02-30T10:00"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.MONTH, "2024-13"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.WEEK, "2021-W53"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.WEEK, "2020-W00"))
        assertNull(parseHtmlDateTime(HtmlDateTimeType.WEEK, "2020-W54"))
    }

    @Test
    fun weekFormatting_usesIsoWeekYearAndMonday() {
        assertEquals("2020-W53", formatHtmlDateTime(HtmlDateTimeType.WEEK, LocalDateTime.of(2021, 1, 1, 12, 0)))
        assertEquals(LocalDateTime.of(2020, 12, 28, 0, 0), parseHtmlDateTime(HtmlDateTimeType.WEEK, "2020-W53"))
        assertEquals("2025-W01", formatHtmlDateTime(HtmlDateTimeType.WEEK, LocalDateTime.of(2024, 12, 30, 0, 0)))
    }

    @Test
    fun timeRanges_canWrapAcrossMidnight() {
        val type = HtmlDateTimeType.TIME
        assertEquals("23:00", clampHtmlDateTime(type, "23:00", "22:00", "02:00"))
        assertEquals("01:00", clampHtmlDateTime(type, "01:00", "22:00", "02:00"))
        assertEquals("02:00", clampHtmlDateTime(type, "03:00", "22:00", "02:00"))
        assertEquals("22:00", clampHtmlDateTime(type, "21:00", "22:00", "02:00"))
    }

    @Test
    fun colourParsingAndFormatting_areStrictAndCanonical() {
        assertEquals(0, parseHtmlColour("#000000"))
        assertEquals(0xffffff, parseHtmlColour("#ffffff"))
        assertEquals(0xa1b2c3, parseHtmlColour("#A1b2C3"))
        assertEquals("#00a1ff", formatHtmlColour(0x00a1ff))
        assertEquals("#a1b2c3", formatHtmlColour(requireNotNull(parseHtmlColour("#A1B2C3"))))
        listOf("", "red", "#fff", "fff000", "#00000000", "#gggggg", " #123456", "#123456\n").forEach {
            assertNull(it, parseHtmlColour(it))
        }
    }

    @Test
    fun hostTitles_excludePathPortAndCredentialsAndHandleNonWebPages() {
        assertEquals("example.com says", pagePromptTitle("https://EXAMPLE.com:8443/path?q=private"))
        assertEquals("example.com says", pagePromptTitle("https://user:password@example.com/path"))
        assertEquals("example.com", pagePromptHost("blob:https://example.com/id"))
        assertEquals("localhost says", pagePromptTitle("http://localhost:8080/"))
        listOf(null, "", "about:blank", "data:text/html,hi", "not a URL").forEach {
            assertEquals("This page says", pagePromptTitle(it))
        }
    }

    @Test
    fun formatting_isIndependentOfDeviceLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            samples.forEach { (type, value) ->
                assertEquals(value, formatHtmlDateTime(type, requireNotNull(parseHtmlDateTime(type, value))))
            }
            assertEquals("#ff0080", formatHtmlColour(0xff0080))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun oneShotCompletion_ignoresRepeatedAndReentrantAnswers() {
        val once = PromptOnce()
        var answers = 0
        once.run {
            answers++
            once.run { answers++ }
        }
        once.run { answers++ }
        assertTrue(once.completed)
        assertEquals(1, answers)
    }

    @Test
    fun uploadNamesAreSafeFileNames() {
        assertEquals("report.pdf", sanitizeUploadName("report.pdf"))
        assertEquals("passwd", sanitizeUploadName("../../etc/passwd"))
        assertEquals("a_b_c.txt", sanitizeUploadName("a:b*c.txt"))
        assertEquals("hidden", sanitizeUploadName(".hidden"))
        assertEquals("upload", sanitizeUploadName(null))
        assertEquals("upload", sanitizeUploadName("   "))
        assertEquals(120, sanitizeUploadName("x".repeat(300)).length)
    }

    private val saved = 0
    private val generated = 1 // Autocomplete.SelectOption.Hint.GENERATED

    @Test
    fun planLoginSelect_savedLoginsAlwaysWinAndHideTheGeneratedOne() {
        assertEquals(LoginSelectPlan.Saved(listOf(0, 2)), planLoginSelect(listOf(saved, generated, saved), offerGenerated = true))
        assertEquals(LoginSelectPlan.Saved(listOf(0)), planLoginSelect(listOf(saved, generated), offerGenerated = false))
    }

    @Test
    fun planLoginSelect_generatedOnlyWhenOfferedAndNothingSaved() {
        assertEquals(LoginSelectPlan.Generate(0), planLoginSelect(listOf(generated or 8, generated), offerGenerated = true)) // extra flag bits do not matter; the first one is used
        assertEquals(LoginSelectPlan.Generate(0), planLoginSelect(listOf(generated), offerGenerated = true))
        assertEquals(LoginSelectPlan.None, planLoginSelect(listOf(generated), offerGenerated = false))
        assertEquals(LoginSelectPlan.None, planLoginSelect(emptyList(), offerGenerated = true))
    }
}
