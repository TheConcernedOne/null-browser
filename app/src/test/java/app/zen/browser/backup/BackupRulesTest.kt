/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * BUG-021: the backup rules must name the files where the app really keeps them. Gradle runs unit tests with the
 * module directory (`app/`) as the working directory.
 */
class BackupRulesTest {
    private data class Rule(val tag: String, val domain: String, val path: String)

    private fun parse(file: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(file)).documentElement

    private fun rules(parent: Element) = (0 until parent.childNodes.length)
        .mapNotNull { parent.childNodes.item(it) as? Element }
        .filter { it.tagName == "include" || it.tagName == "exclude" }
        .map { Rule(it.tagName, it.getAttribute("domain"), it.getAttribute("path")) }

    private fun section(root: Element, name: String) = root.getElementsByTagName(name).item(0) as Element

    // Domain `file` is Context.filesDir, domain `database` is the databases dir (Auto Backup docs, "IncludingFiles").
    private val expectedIncludes = listOf(
        Rule("include", "database", DbBackup.DB_NAME),
        Rule("include", "file", DbBackup.PREFERENCES_PATH),
        Rule("include", "file", "zen_identity.json"),
    )
    private val expectedExcludes = listOf(
        Rule("exclude", "database", "${DbBackup.DB_NAME}-wal"),
        Rule("exclude", "database", "${DbBackup.DB_NAME}-shm"),
    )

    private fun assertRules(actual: List<Rule>) {
        assertEquals(expectedIncludes, actual.filter { it.tag == "include" })
        assertEquals(expectedExcludes, actual.filter { it.tag == "exclude" })
    }

    @Test fun fullBackupContentNamesTheRealFiles() {
        val root = parse("src/main/res/xml/backup_rules.xml")
        assertEquals("full-backup-content", root.tagName)
        assertRules(rules(root))
    }

    @Test fun dataExtractionRulesCoverCloudBackupAndDeviceTransfer() {
        val root = parse("src/main/res/xml/data_extraction_rules.xml")
        assertEquals("data-extraction-rules", root.tagName)
        assertRules(rules(section(root, "cloud-backup")))
        assertRules(rules(section(root, "device-transfer")))
    }

    @Test fun datastorePathIsNeverUnderTheSharedprefDomain() {
        listOf("backup_rules.xml", "data_extraction_rules.xml").forEach {
            assertTrue(it, !File("src/main/res/xml/$it").readText().contains("sharedpref"))
        }
    }

    @Test fun manifestUsesAutoBackupRulesAndTheAgent() {
        val application = parse("src/main/AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        fun attr(name: String) = application.getAttribute("android:$name")
        assertEquals("true", attr("allowBackup"))
        assertEquals("true", attr("fullBackupOnly"))
        assertEquals(".backup.ZenBackupAgent", attr("backupAgent"))
        assertEquals("@xml/backup_rules", attr("fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", attr("dataExtractionRules"))
    }
}
