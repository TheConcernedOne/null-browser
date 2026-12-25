/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The .zbk format: what is written comes back, and nothing else is accepted. */
class BackupFileTest {
    @get:Rule val tmp = TemporaryFolder()

    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val header = "header".toByteArray()
    private val sealedChunk = BACKUP_CHUNK_BYTES + BACKUP_TAG_BYTES

    private fun seal(plain: ByteArray): ByteArray = ByteArrayOutputStream().also { out ->
        EncryptingOutputStream(out, key, header).apply { write(plain, 0, plain.size); finish() }
    }.toByteArray()

    private fun open(sealed: ByteArray, header: ByteArray = this.header): ByteArray =
        DecryptingInputStream(ByteArrayInputStream(sealed), key, header).readBytes()

    private fun assertDamaged(name: String, block: () -> Unit) =
        assertEquals(name, BackupError.DAMAGED, assertThrows(name, BackupException::class.java) { block() }.error)

    private fun plain(size: Int) = ByteArray(size) { (it * 31).toByte() }

    @Test fun sealedDataComesBackAtEverySize() {
        for (size in listOf(0, 1, BACKUP_CHUNK_BYTES - 1, BACKUP_CHUNK_BYTES, BACKUP_CHUNK_BYTES + 1, 3 * BACKUP_CHUNK_BYTES, 200_000)) {
            assertArrayEquals("$size bytes", plain(size), open(seal(plain(size))))
        }
    }

    @Test fun changedSealedDataIsRefused() {
        val sealed = seal(plain(3 * BACKUP_CHUNK_BYTES + 100))
        for (at in listOf(0, sealedChunk - 1, sealedChunk + 5, sealed.size - 1)) {
            assertDamaged("flipped byte $at") { open(sealed.copyOf().also { it[at] = (it[at].toInt() xor 1).toByte() }) }
        }
        assertDamaged("cut inside a chunk") { open(sealed.copyOf(sealed.size - 50)) }
        assertDamaged("cut between chunks") { open(sealed.copyOf(2 * sealedChunk)) }
        assertDamaged("nothing left") { open(ByteArray(0)) }
        val swapped = sealed.copyOfRange(sealedChunk, 2 * sealedChunk) + sealed.copyOfRange(0, sealedChunk) + sealed.copyOfRange(2 * sealedChunk, sealed.size)
        assertDamaged("reordered chunks") { open(swapped) }
        assertDamaged("chunk left out") { open(sealed.copyOfRange(0, sealedChunk) + sealed.copyOfRange(2 * sealedChunk, sealed.size)) }
        assertDamaged("data added") { open(sealed + ByteArray(40)) }
        assertDamaged("changed header") { open(sealed, "Header".toByteArray()) }
    }

    @Test fun noByteOfAChangedChunkIsHandedOut() {
        val sealed = seal(plain(2 * BACKUP_CHUNK_BYTES)).also { it[sealedChunk] = (it[sealedChunk].toInt() xor 1).toByte() }
        val input = DecryptingInputStream(ByteArrayInputStream(sealed), key, header)
        val first = ByteArray(BACKUP_CHUNK_BYTES)
        assertEquals(BACKUP_CHUNK_BYTES, input.read(first, 0, first.size))
        assertDamaged("second chunk") { input.read() }
    }

    // Files

    private fun sources(): List<File> = tmp.newFolder().let { dir ->
        listOf(
            // Does not compress, so it fills several chunks.
            File(dir, DbBackup.DB_NAME).apply { writeBytes(Random(1).nextBytes(150_000)) },
            File(dir, DbBackup.PREFERENCES_NAME).apply { writeBytes(plain(300)) },
        )
    }

    private fun backup(password: String?, files: List<File> = sources()): File = tmp.newFile().also { file ->
        file.outputStream().use {
            BackupFile.write(it, files, schema = 7, appVersion = "1.2.0", createdAt = 1234, password = password?.toCharArray(), iterations = BACKUP_ITERATION_RANGE.first)
        }
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> for ((name, bytes) in entries) { zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() } }
    }.toByteArray()

    private fun manifest(extra: String = "\"encrypted\":false") =
        """{"app":"pocket-zen","format":1,"schema":7,"appVersion":"1.2.0","createdAt":5,$extra}""".toByteArray()

    private fun file(bytes: ByteArray) = tmp.newFile().apply { writeBytes(bytes) }

    private fun errorOf(file: File, password: String? = null) =
        assertThrows(BackupException::class.java) { BackupFile.extract(file, password?.toCharArray(), tmp.newFolder()) }.error

    @Test fun aBackupComesBackWithAndWithoutAPassword() {
        for (password in listOf(null, "correct horse")) {
            val sources = sources()
            val file = backup(password, sources)
            val manifest = BackupFile.readManifest(file)
            assertEquals(7, manifest.schema)
            assertEquals("1.2.0", manifest.appVersion)
            assertEquals(1234, manifest.createdAt)
            assertEquals(password != null, manifest.lock != null)
            val into = tmp.newFolder()
            BackupFile.extract(file, password?.toCharArray(), into)
            assertEquals(sources.map { it.name }.sorted(), into.list()!!.sorted())
            sources.forEach { assertArrayEquals(it.name, it.readBytes(), File(into, it.name).readBytes()) }
        }
    }

    @Test fun aWrongPasswordIsToldApartFromADamagedFile() {
        val file = backup("correct horse")
        assertEquals(BackupError.WRONG_PASSWORD, errorOf(file, "Correct horse"))
        assertEquals(BackupError.WRONG_PASSWORD, errorOf(file, null))
        val bytes = file.readBytes()
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 1).toByte()
        assertEquals(BackupError.DAMAGED, errorOf(file(bytes), "correct horse"))
        assertEquals(BackupError.DAMAGED, errorOf(file(file.readBytes().copyOf(bytes.size - 20_000)), "correct horse"))
    }

    @Test fun twoFilesWithOnePasswordShareNoKey() {
        val salts = List(2) { BackupFile.readManifest(backup("correct horse")).lock!!.salt.toList() }
        assertFalse(salts[0] == salts[1])
    }

    @Test fun otherFilesAreNotBackups() {
        for (bytes in listOf(ByteArray(0), "text".toByteArray(), zip("other" to ByteArray(3)), zip("manifest.json" to "[[[[".toByteArray()),
            zip("manifest.json" to """{"app":"other"}""".toByteArray()), zip("manifest.json" to ByteArray(5000) { ' '.code.toByte() }))) {
            assertEquals(BackupError.NOT_A_BACKUP, assertThrows(BackupException::class.java) { BackupFile.readManifest(file(bytes)) }.error)
        }
    }

    @Test fun onlyTheTwoKnownFilesAreUnpacked() {
        val db = DbBackup.DB_NAME to ByteArray(10)
        fun with(vararg inner: Pair<String, ByteArray>) = errorOf(file(zip("manifest.json" to manifest(), "data" to zip(*inner))))
        assertEquals(BackupError.DAMAGED, with(db, "../evil" to ByteArray(1)))
        assertEquals(BackupError.DAMAGED, with(db, "zen_identity.json" to ByteArray(1)))
        assertEquals(BackupError.DAMAGED, with(DbBackup.PREFERENCES_NAME to ByteArray(1)))
        assertEquals("no data", BackupError.DAMAGED, errorOf(file(zip("manifest.json" to manifest()))))
        assertTrue(tmp.root.walk().none { it.name == "evil" })
    }

    @Test fun aZipBombStopsAtTheLimit() {
        val bomb = zip("manifest.json" to manifest(), "data" to zip(DbBackup.DB_NAME to ByteArray(10), DbBackup.PREFERENCES_NAME to ByteArray(5_000_000)))
        assertTrue(bomb.size < 100_000)
        assertEquals(BackupError.DAMAGED, errorOf(file(bomb)))
    }

    @Test fun theHeaderIsBounded() {
        fun lock(rounds: Any, salt: String = "AAAAAAAAAAAAAAAAAAAAAA==") =
            manifest(""""encrypted":true,"kdf":"PBKDF2-HMAC-SHA256","iterations":$rounds,"salt":"$salt","check":"AAAAAAAAAAAAAAAAAAAAAA=="""")
        assertEquals(600_000, BackupManifest.parse(lock(600_000)).lock!!.iterations)
        for (bad in listOf(lock(1), lock(2_000_000_000), lock("\"x\""), lock(600_000, "AA=="), manifest("\"encrypted\":\"maybe\""), manifest("\"x\":1"))) {
            assertDamaged(String(bad)) { BackupManifest.parse(bad) }
        }
    }

    @Test fun aNewerFileSaysWhichVersionMadeIt() {
        val newer = BackupManifest.parse("""{"app":"pocket-zen","format":1,"schema":9,"appVersion":"1.4.0","createdAt":5,"encrypted":false}""".toByteArray())
        assertTrue(newer.isNewerThan(7))
        assertEquals("1.4.0", newer.appVersion)
        assertFalse(BackupManifest.parse(manifest()).isNewerThan(7))
        val format = BackupManifest.parse("""{"app":"pocket-zen","format":2,"schema":7,"appVersion":"Call 555","createdAt":-5}""".toByteArray())
        assertTrue("a new format is newer whatever the schema", format.isNewerThan(7))
        assertEquals("only a version number is shown", "", format.appVersion)
        assertEquals(0, format.createdAt)
        assertNull(format.lock)
    }
}
