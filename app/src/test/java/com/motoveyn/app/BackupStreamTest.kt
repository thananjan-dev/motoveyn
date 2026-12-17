package com.motoveyn.app

import com.motoveyn.app.data.BackupStream
import com.motoveyn.app.data.VaultCrypto
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class BackupStreamTest {
    private val manifest = "private manifest".toByteArray()
    private val bytes = ByteArray(700001) { (it % 239).toByte() }
    private fun archive() = ByteArrayOutputStream().also { out ->
        BackupStream.write(out, "test password", manifest, listOf({ bytes.inputStream() }, { manifest.inputStream() }))
    }.toByteArray()

    @Test fun multiFrameDocumentsAndMetadataRoundTrip() {
        val original = archive()
        assertFalse(String(original).contains("private manifest"))
        val first = ByteArrayOutputStream()
        val second = ByteArrayOutputStream()
        assertNull(BackupStream.read(original.inputStream(), "test password") {
            assertArrayEquals(manifest, it)
            listOf({ first }, { second })
        })
        assertArrayEquals(bytes, first.toByteArray())
        assertArrayEquals(manifest, second.toByteArray())
    }

    @Test fun rejectsWrongPasswordTruncationTamperingAndTrailingData() {
        val good = archive()
        fun rejected(payload: ByteArray, password: String = "test password") {
            assertThrows(Exception::class.java) {
                BackupStream.read(payload.inputStream(), password) {
                    List(2) { { ByteArrayOutputStream() } }
                }
            }
        }
        rejected(good, "bad password")
        rejected(good.copyOf(good.size - 1))
        rejected(good.copyOf().apply { this[500] = (this[500].toInt() xor 1).toByte() })
        rejected(good + 1.toByte())
    }

    @Test fun restoresLegacyEncryption() {
        val old = VaultCrypto.encrypt(manifest, "1234")
        val restored = BackupStream.read(old.inputStream(), "1234") { error("Legacy is not a v3 manifest") }
        assertArrayEquals(manifest, restored)
    }

    @Test fun emptyVaultIsValidButEmptyDocumentFails() {
        val out = ByteArrayOutputStream()
        BackupStream.write(out, "1234", manifest, emptyList())
        assertNull(BackupStream.read(out.toByteArray().inputStream(), "1234") { emptyList() })
        assertThrows(IllegalStateException::class.java) {
            BackupStream.write(out, "1234", manifest, listOf({ byteArrayOf().inputStream() }))
        }
    }
}
