package io.github.agaruppa.minisphoto.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive Vault metadata (such as `vault_index.json`) at rest using an
 * AndroidKeyStore-backed AES-256-GCM key.
 *
 * Wire format:
 *   [6 bytes magic "MPVI1\0"][12 bytes GCM IV][ciphertext + 16-byte GCM auth tag]
 *
 * Legacy plaintext UTF-8 JSON payloads remain transparently readable and are upgraded
 * on the next write.
 */
internal object VaultStorageCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "minisphoto_vault_index_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private val MAGIC = byteArrayOf(
        'M'.code.toByte(),
        'P'.code.toByte(),
        'V'.code.toByte(),
        'I'.code.toByte(),
        '1'.code.toByte(),
        0,
    )

    fun isEncryptedPayload(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC.size + GCM_IV_BYTES + 16) return false
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) return false
        }
        return true
    }

    fun encrypt(plainUtf8: ByteArray): ByteArray {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        if (iv == null || iv.size != GCM_IV_BYTES) {
            throw IOException("Unexpected GCM IV length: ${iv?.size}")
        }
        val encrypted = cipher.doFinal(plainUtf8)
        val out = ByteArray(MAGIC.size + iv.size + encrypted.size)
        System.arraycopy(MAGIC, 0, out, 0, MAGIC.size)
        System.arraycopy(iv, 0, out, MAGIC.size, iv.size)
        System.arraycopy(encrypted, 0, out, MAGIC.size + iv.size, encrypted.size)
        return out
    }

    fun decrypt(payload: ByteArray): ByteArray {
        if (!isEncryptedPayload(payload)) return payload
        val key = getExistingKey() ?: throw IOException("Vault storage key unavailable")
        val iv = payload.copyOfRange(MAGIC.size, MAGIC.size + GCM_IV_BYTES)
        val cipherOffset = MAGIC.size + GCM_IV_BYTES
        val cipherLen = payload.size - cipherOffset
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(payload, cipherOffset, cipherLen)
    }

    @Synchronized
    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
