package com.motoveyn.app.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/** v3 uses bounded authenticated frames so even a large vault never needs to fit in RAM.
 * Each backup has a fresh salt and key. The counter binds frame order and the empty
 * authenticated frame terminates each file. The encrypted manifest fixes the file count.
 */
internal class BackupStream private constructor(password: String, salt: ByteArray) {
    companion object {
        private val magic = "PNAV3".toByteArray()
        private const val BLOCK = 256 * 1024
        private const val MAX_MANIFEST = 16 * 1024 * 1024

        fun write(out: OutputStream, password: String, manifest: ByteArray, files: List<() -> InputStream>) {
            require(manifest.size in 1..MAX_MANIFEST)
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            out.write(magic)
            out.write(salt)
            val stream = BackupStream(password, salt)
            val data = DataOutputStream(out)
            fun frame(bytes: ByteArray, size: Int) {
                val encrypted = stream.crypt(Cipher.ENCRYPT_MODE, bytes, size)
                data.writeInt(encrypted.size)
                data.write(encrypted)
            }
            frame(manifest, manifest.size)
            val buffer = ByteArray(BLOCK)
            for (open in files) {
                open().use { input ->
                    var hasData = false
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        check(count > 0)
                        hasData = true
                        frame(buffer, count)
                    }
                    check(hasData) { "Empty vault file" }
                    frame(buffer, 0)
                }
            }
            data.flush()
        }

        /** The callback only stages files. Apply preferences after this returns successfully. */
        fun read(input: InputStream, password: String, stage: (ByteArray) -> List<() -> OutputStream>): ByteArray? {
            val data = DataInputStream(input.buffered())
            data.mark(magic.size + 1)
            if (!ByteArray(magic.size).also(data::readFully).contentEquals(magic)) {
                data.reset()
                val payload = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(BLOCK)
                while (true) {
                    val n = data.read(buffer)
                    if (n < 0) break
                    require(n > 0 && payload.size() + n <= MAX_MANIFEST)
                    payload.write(buffer, 0, n)
                }
                return VaultCrypto.decrypt(payload.toByteArray(), password)
            }
            val stream = BackupStream(password, ByteArray(16).also(data::readFully))
            fun frame(limit: Int): ByteArray {
                val size = data.readInt()
                require(size in 16..limit + 16)
                return stream.crypt(Cipher.DECRYPT_MODE, ByteArray(size).also(data::readFully), size)
            }
            val outputs = stage(frame(MAX_MANIFEST))
            for (open in outputs) {
                open().use { out ->
                    var hasData = false
                    while (true) {
                        val block = frame(BLOCK)
                        if (block.isEmpty()) break
                        out.write(block)
                        hasData = true
                    }
                    require(hasData)
                }
            }
            require(data.read() == -1)
            return null
        }
    }

    private val key = VaultCrypto.deriveKey(password, salt, 600_000)
    private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    private val nonceBuf = ByteBuffer.allocate(12)
    private var sequence = 0L

    private fun crypt(mode: Int, bytes: ByteArray, length: Int): ByteArray {
        nonceBuf.clear()
        val nonce = nonceBuf.putInt(3).putLong(sequence++).array()
        cipher.init(mode, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(magic)
        return cipher.doFinal(bytes, 0, length)
    }
}
