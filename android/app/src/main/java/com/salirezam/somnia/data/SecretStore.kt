package com.salirezam.somnia.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class StoredSecrets(
    val geminiApiKey: String = "",
    val cloudflareAccountId: String = "",
    val cloudflareApiToken: String = ""
) {
    fun hasAny(): Boolean =
        geminiApiKey.isNotBlank() || cloudflareAccountId.isNotBlank() || cloudflareApiToken.isNotBlank()
}

/**
 * Hardware-backed Android Keystore (AES-256-GCM) store for sensitive user credentials
 * (`geminiApiKey`, `cloudflareAccountId`, `cloudflareApiToken`).
 *
 * File format (`somnia_secrets.enc`): `[12-byte GCM IV][AES-256-GCM ciphertext + 128-bit auth tag]`.
 * Keeps API keys out of plaintext `somnia_state.json`.
 */
class SecretStore(private val secretsFile: File) {

    fun load(): StoredSecrets {
        if (!secretsFile.exists() || secretsFile.length() <= IV_LENGTH_BYTES) {
            return StoredSecrets()
        }
        return try {
            val raw = secretsFile.readBytes()
            val iv = raw.copyOfRange(0, IV_LENGTH_BYTES)
            val ciphertext = raw.copyOfRange(IV_LENGTH_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(ciphertext)
            val obj = JSONObject(String(plainBytes, Charsets.UTF_8))
            StoredSecrets(
                geminiApiKey = obj.optString("geminiApiKey", ""),
                cloudflareAccountId = obj.optString("cloudflareAccountId", ""),
                cloudflareApiToken = obj.optString("cloudflareApiToken", "")
            )
        } catch (_: Exception) {
            StoredSecrets()
        }
    }

    fun save(secrets: StoredSecrets): Boolean {
        return try {
            if (!secrets.hasAny()) {
                if (secretsFile.exists()) secretsFile.delete()
                return true
            }
            val payload = JSONObject().apply {
                put("geminiApiKey", secrets.geminiApiKey)
                put("cloudflareAccountId", secrets.cloudflareAccountId)
                put("cloudflareApiToken", secrets.cloudflareApiToken)
            }.toString().toByteArray(Charsets.UTF_8)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(payload)

            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)

            secretsFile.parentFile?.mkdirs()
            val tmpFile = File(secretsFile.parentFile, "${secretsFile.name}.tmp")
            tmpFile.writeBytes(combined)
            if (secretsFile.exists()) secretsFile.delete()
            if (!tmpFile.renameTo(secretsFile)) {
                tmpFile.copyTo(secretsFile, overwrite = true)
                tmpFile.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "somnia_api_secrets_aes_gcm_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}
