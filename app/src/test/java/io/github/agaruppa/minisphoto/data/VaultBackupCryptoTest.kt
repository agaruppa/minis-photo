package io.github.agaruppa.minisphoto.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class VaultBackupCryptoTest {

    @Test
    fun roundTripMultiChunkPayloadSucceeds() {
        val payload = ByteArray(150_000) { (it * 31 and 0xFF).toByte() }
        val password = "correct-horse-battery".toCharArray()

        val encryptedOut = ByteArrayOutputStream()
        ChunkedGcmOutputStream(encryptedOut, password).use { gcmOut ->
            gcmOut.write(payload)
        }
        val archive = encryptedOut.toByteArray()
        assertTrue(VaultBackupCrypto.isVaultBackupHeader(ByteArrayInputStream(archive)))

        val decryptedOut = ByteArrayOutputStream()
        ChunkedGcmInputStream(ByteArrayInputStream(archive), password).use { gcmIn ->
            gcmIn.copyTo(decryptedOut)
            gcmIn.verifyEndOfStream()
        }
        assertArrayEquals(payload, decryptedOut.toByteArray())
    }

    @Test
    fun wrongPasswordThrowsVaultWrongPasswordException() {
        val encryptedOut = ByteArrayOutputStream()
        ChunkedGcmOutputStream(encryptedOut, "StrongPass123!".toCharArray()).use { gcmOut ->
            gcmOut.write("hello vault".toByteArray())
        }
        val archive = encryptedOut.toByteArray()
        try {
            ChunkedGcmInputStream(ByteArrayInputStream(archive), "WrongPass999!".toCharArray()).use { gcmIn ->
                gcmIn.readBytes()
            }
            fail("Expected VaultWrongPasswordException")
        } catch (_: VaultWrongPasswordException) {
            // expected
        }
    }

    @Test
    fun trailingBytesAfterFinalChunkAreRejected() {
        val encryptedOut = ByteArrayOutputStream()
        ChunkedGcmOutputStream(encryptedOut, "StrongPass123!".toCharArray()).use { gcmOut ->
            gcmOut.write("secret".toByteArray())
        }
        val tampered = encryptedOut.toByteArray() + byteArrayOf(0x42, 0x43)
        try {
            ChunkedGcmInputStream(ByteArrayInputStream(tampered), "StrongPass123!".toCharArray()).use { gcmIn ->
                gcmIn.readBytes()
                gcmIn.verifyEndOfStream()
            }
            fail("Expected VaultInvalidArchiveException on trailing bytes")
        } catch (_: VaultInvalidArchiveException) {
            // expected
        }
    }
}
