package com.mnbresearch.vaani.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the API key encrypted with an AES-256-GCM key that lives in the
 * Android Keystore and never leaves it. Only the ciphertext is written to
 * this app's private preferences, which are excluded from backups.
 */
class KeyVault(context: Context) {
    private val prefs = context.getSharedPreferences("vaani_vault", Context.MODE_PRIVATE)

    fun save(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) { clear(); return }
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val sealed = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(K_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(K_DATA, Base64.encodeToString(sealed, Base64.NO_WRAP))
            .apply()
    }

    fun load(): String {
        val iv = prefs.getString(K_IV, null) ?: return ""
        val data = prefs.getString(K_DATA, null) ?: return ""
        return try {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Exception) {
            "" // Key was reset (for example after restoring to a new phone): ask the user again.
        }
    }

    fun hasKey(): Boolean = prefs.contains(K_DATA)

    fun clear() { prefs.edit().clear().apply() }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private companion object {
        const val ALIAS = "vaani_api_key"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val K_IV = "iv"
        const val K_DATA = "data"
    }
}
