package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object CryptoVault {
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val KEY_ALIAS = "nova_ai_memory_aes_key"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val TAG_LENGTH_BITS = 128
  private const val PREFIX = "ENC_V1:"

  private fun getOrCreateKey(): SecretKey? {
    return try {
      val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
      val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
      if (existing != null) return existing

      val keyGenerator =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
      val spec =
        KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
          .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
          .setKeySize(256)
          .build()
      keyGenerator.init(spec)
      keyGenerator.generateKey()
    } catch (_: Throwable) {
      null
    }
  }

  fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return plaintext
    val key = getOrCreateKey() ?: return plaintext
    return try {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key)
      val iv = cipher.iv
      val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
      val combined = ByteArray(1 + iv.size + cipherBytes.size)
      combined[0] = iv.size.toByte()
      System.arraycopy(iv, 0, combined, 1, iv.size)
      System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
      PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    } catch (_: Throwable) {
      plaintext
    }
  }

  fun decrypt(stored: String): String {
    if (!stored.startsWith(PREFIX)) return stored
    val key = getOrCreateKey() ?: return ""
    return try {
      val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
      val ivLen = raw[0].toInt() and 0xFF
      val iv = raw.copyOfRange(1, 1 + ivLen)
      val cipherBytes = raw.copyOfRange(1 + ivLen, raw.size)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
      String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    } catch (_: Throwable) {
      stored
    }
  }
}
