/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import app.zen.browser.importer.copyCapped
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

enum class BackupError { NOT_A_BACKUP, WRONG_PASSWORD, DAMAGED }

class BackupException(val error: BackupError, cause: Throwable? = null) : IOException(error.name, cause)

/** The readable part of a backup file. With a password it is authenticated, but only once the data is read. */
class BackupManifest(val schema: Int, val appVersion: String, val createdAt: Long, val lock: Lock? = null, val format: Int = FORMAT) {
    class Lock(val iterations: Int, val salt: ByteArray, val check: ByteArray)

    /** Made by an app whose files this one cannot read. */
    fun isNewerThan(schema: Int): Boolean = format > FORMAT || this.schema > schema

    fun toJson(): ByteArray = buildJsonObject {
        put("app", APP)
        put("format", format)
        put("schema", schema)
        put("appVersion", appVersion)
        put("createdAt", createdAt)
        put("encrypted", lock != null)
        if (lock != null) {
            put("kdf", KDF)
            put("iterations", lock.iterations)
            put("salt", Base64.getEncoder().encodeToString(lock.salt))
            put("check", Base64.getEncoder().encodeToString(lock.check))
        }
    }.toString().toByteArray()

    companion object {
        private const val APP = "pocket-zen"
        private const val FORMAT = 1
        private const val KDF = "PBKDF2-HMAC-SHA256"
        private val VERSION = Regex("[0-9][0-9.]{0,15}")

        fun parse(bytes: ByteArray): BackupManifest {
            val text = String(bytes)
            // Our header is flat: refusing lists keeps a deeply nested one away from the parser's recursion.
            val json = try {
                if ('[' in text) null else Json.parseToJsonElement(text) as? JsonObject
            } catch (_: Exception) { null } ?: throw BackupException(BackupError.NOT_A_BACKUP)
            fun field(name: String) = try { json[name]?.jsonPrimitive } catch (_: IllegalArgumentException) { null }
            if (field("app")?.contentOrNull != APP) throw BackupException(BackupError.NOT_A_BACKUP)
            val format = field("format")?.intOrNull ?: throw BackupException(BackupError.DAMAGED)
            val schema = field("schema")?.intOrNull ?: throw BackupException(BackupError.DAMAGED)
            // Shown in a dialog, so nothing but a version number gets through.
            val version = field("appVersion")?.contentOrNull?.takeIf(VERSION::matches).orEmpty()
            val created = field("createdAt")?.longOrNull?.coerceAtLeast(0) ?: 0
            if (format > FORMAT) return BackupManifest(schema, version, created, format = format)
            val lock = when (field("encrypted")?.booleanOrNull) {
                false -> null
                true -> {
                    val rounds = field("iterations")?.intOrNull?.takeIf { it in BACKUP_ITERATION_RANGE }
                    val salt = decode(field("salt")?.contentOrNull, BACKUP_SALT_BYTES)
                    val check = decode(field("check")?.contentOrNull, BACKUP_TAG_BYTES)
                    if (rounds == null || salt == null || check == null || field("kdf")?.contentOrNull != KDF) {
                        throw BackupException(BackupError.DAMAGED)
                    }
                    Lock(rounds, salt, check)
                }
                null -> throw BackupException(BackupError.DAMAGED)
            }
            return BackupManifest(schema, version, created, lock, format)
        }

        private fun decode(value: String?, size: Int): ByteArray? =
            try { value?.let(Base64.getDecoder()::decode)?.takeIf { it.size == size } } catch (_: IllegalArgumentException) { null }
    }
}

/**
 * A `.zbk` file: a zip with `manifest.json`, then `data`. `data` is a zip of the sanitised database and settings
 * ([DbBackup.stageSanitised]), sealed as a whole when there is a password (BackupCrypto.kt).
 * Reading takes nothing on trust: two fixed entry names, and a size limit on everything that is unpacked.
 */
object BackupFile {
    private const val MANIFEST = "manifest.json"
    private const val DATA = "data"
    private const val MAX_MANIFEST_BYTES = 2048
    private const val MAX_TAIL_BYTES = 64 * 1024
    private const val MAX_DATABASE_BYTES = 256L * 1024 * 1024
    private val ENTRY_LIMITS = mapOf(DbBackup.DB_NAME to MAX_DATABASE_BYTES, DbBackup.PREFERENCES_NAME to 1024L * 1024)
    /** A whole file: what it holds hardly grows when it does not compress. */
    const val MAX_FILE_BYTES = MAX_DATABASE_BYTES + 8L * 1024 * 1024

    /** Leaves [out] open. The caller wipes [password], and deletes the file if this throws. */
    fun write(
        out: OutputStream, files: List<File>, schema: Int, appVersion: String, createdAt: Long,
        password: CharArray?, iterations: Int = BACKUP_ITERATIONS,
    ) {
        // A file that could not be restored must not be written.
        files.forEach { check(it.length() <= ENTRY_LIMITS.getValue(it.name)) { "${it.name} is too large for a backup" } }
        val salt = ByteArray(BACKUP_SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val key = password?.let { backupKey(it, salt, iterations) }
        val header = BackupManifest(schema, appVersion, createdAt, key?.let { BackupManifest.Lock(iterations, salt, passwordCheck(it)) }).toJson()
        val zip = ZipOutputStream(out)
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write(header)
        zip.closeEntry()
        zip.setLevel(Deflater.NO_COMPRESSION) // what is inside is compressed already
        zip.putNextEntry(ZipEntry(DATA))
        val sealed = key?.let { EncryptingOutputStream(zip, it, header) }
        val data = ZipOutputStream(sealed ?: zip)
        for (file in files) {
            data.putNextEntry(ZipEntry(file.name))
            file.inputStream().use { it.copyTo(data) }
            data.closeEntry()
        }
        data.finish()
        sealed?.finish()
        zip.closeEntry()
        zip.finish()
    }

    fun readManifest(file: File): BackupManifest = file.inputStream().buffered().use { BackupManifest.parse(readHeader(ZipInputStream(it))) }

    private fun readHeader(zip: ZipInputStream): ByteArray = try {
        if (zip.nextEntry?.name != MANIFEST) throw BackupException(BackupError.NOT_A_BACKUP)
        val bytes = ByteArray(MAX_MANIFEST_BYTES + 1)
        var size = 0
        while (size < bytes.size) {
            val count = zip.read(bytes, size, bytes.size - size)
            if (count < 0) break
            size += count
        }
        if (size > MAX_MANIFEST_BYTES) throw BackupException(BackupError.NOT_A_BACKUP)
        bytes.copyOf(size)
    } catch (error: BackupException) {
        throw error
    } catch (error: Exception) {
        throw BackupException(BackupError.NOT_A_BACKUP, error)
    }

    /**
     * Unpacks the files into the empty directory [into]. They are the backup's only when this returns: after a throw
     * the caller deletes them. The caller wipes [password].
     */
    fun extract(file: File, password: CharArray?, into: File) = file.inputStream().buffered().use { input ->
        val zip = ZipInputStream(input)
        val header = readHeader(zip)
        val key = BackupManifest.parse(header).lock?.let { lock ->
            val key = backupKey(password ?: throw BackupException(BackupError.WRONG_PASSWORD), lock.salt, lock.iterations)
            if (!MessageDigest.isEqual(passwordCheck(key), lock.check)) throw BackupException(BackupError.WRONG_PASSWORD)
            key
        }
        try {
            if (zip.nextEntry?.name != DATA) throw BackupException(BackupError.DAMAGED)
            val data: InputStream = if (key == null) zip else DecryptingInputStream(zip, key, header)
            val files = ZipInputStream(data)
            val seen = HashSet<String>()
            while (true) {
                val name = (files.nextEntry ?: break).name
                val limit = ENTRY_LIMITS[name]
                if (limit == null || !seen.add(name)) throw BackupException(BackupError.DAMAGED)
                File(into, name).outputStream().use { copyCapped(files, it, limit) }
            }
            // The unzipper stops before the end, and the end is what proves that nothing was cut off.
            val rest = ByteArray(1024)
            var tail = 0
            while (true) {
                val count = data.read(rest)
                if (count < 0) break
                tail += count
                if (tail > MAX_TAIL_BYTES) throw BackupException(BackupError.DAMAGED)
            }
            if (DbBackup.DB_NAME !in seen) throw BackupException(BackupError.DAMAGED)
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException(BackupError.DAMAGED, error)
        }
    }
}
