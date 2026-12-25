/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/*
 * A password-protected backup: AES-256-GCM with a key from PBKDF2-HMAC-SHA256 and a random salt per file.
 *
 * The data is sealed in chunks, so a large file needs no large memory and no byte leaves [DecryptingInputStream] before
 * its tag is checked. A chunk's nonce holds its number and whether it is the last one: moving, dropping or adding
 * chunks fails the check. Nonces repeat between files, keys never do (new salt each time). The readable header is the
 * associated data of every chunk, so it cannot be changed either.
 */

/** PBKDF2 rounds for new files. Stored in the file, so it can be raised later. */
internal const val BACKUP_ITERATIONS = 600_000
/** Fewer is not one of our files; more would only hang the phone. */
internal val BACKUP_ITERATION_RANGE = 210_000..2_000_000
internal const val BACKUP_SALT_BYTES = 16
internal const val BACKUP_TAG_BYTES = 16
internal const val BACKUP_CHUNK_BYTES = 64 * 1024

/** The caller wipes [password]. */
internal fun backupKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKey {
    val spec = PBEKeySpec(password, salt, iterations, 256)
    try {
        return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    } finally {
        spec.clearPassword()
    }
}

private fun gcm(mode: Int, key: SecretKey, nonce: ByteArray): Cipher =
    Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(BACKUP_TAG_BYTES * 8, nonce)) }

private fun nonce(chunk: Long, last: Int): ByteArray = ByteBuffer.allocate(12).putLong(chunk).putInt(last).array()

/** The tag of an empty message under a nonce no chunk uses: tells a wrong password from a damaged file. */
internal fun passwordCheck(key: SecretKey): ByteArray = gcm(Cipher.ENCRYPT_MODE, key, nonce(-1, -1)).doFinal()

/** Seals what is written to it into [out]. [finish] must be called once at the end; [out] stays open. */
internal class EncryptingOutputStream(private val out: OutputStream, private val key: SecretKey, private val header: ByteArray) : OutputStream() {
    private val plain = ByteArray(BACKUP_CHUNK_BYTES)
    private var size = 0
    private var chunk = 0L

    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(b: ByteArray, off: Int, len: Int) {
        var from = off
        while (from < off + len) {
            if (size == plain.size) seal(last = false)
            val count = minOf(plain.size - size, off + len - from)
            b.copyInto(plain, size, from, from + count)
            size += count
            from += count
        }
    }

    fun finish() = seal(last = true)

    private fun seal(last: Boolean) {
        val cipher = gcm(Cipher.ENCRYPT_MODE, key, nonce(chunk++, if (last) 1 else 0))
        cipher.updateAAD(header)
        out.write(cipher.doFinal(plain, 0, size))
        size = 0
    }
}

/** Reads what [EncryptingOutputStream] wrote. Only at its end is it certain that nothing is missing. */
internal class DecryptingInputStream(source: InputStream, private val key: SecretKey, private val header: ByteArray) : InputStream() {
    private val source = PushbackInputStream(source, 1)
    private val sealed = ByteArray(BACKUP_CHUNK_BYTES + BACKUP_TAG_BYTES)
    private var plain = ByteArray(0)
    private var position = 0
    private var chunk = 0L
    private var ended = false

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xff
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        while (position == plain.size) if (!next()) return -1
        val count = minOf(len, plain.size - position)
        plain.copyInto(b, off, position, position + count)
        position += count
        return count
    }

    private fun next(): Boolean {
        if (ended) return false
        var size = 0
        while (size < sealed.size) {
            val count = source.read(sealed, size, sealed.size - size)
            if (count < 0) break
            size += count
        }
        val following = source.read()
        if (following >= 0) source.unread(following) else ended = true
        if (size < BACKUP_TAG_BYTES) throw BackupException(BackupError.DAMAGED)
        try {
            val cipher = gcm(Cipher.DECRYPT_MODE, key, nonce(chunk++, if (ended) 1 else 0))
            cipher.updateAAD(header)
            plain = cipher.doFinal(sealed, 0, size)
        } catch (error: GeneralSecurityException) {
            throw BackupException(BackupError.DAMAGED, error)
        }
        position = 0
        return true
    }
}
