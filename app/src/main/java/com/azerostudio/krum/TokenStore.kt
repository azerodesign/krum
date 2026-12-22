package com.azerostudio.krum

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
 * Penyimpanan token pairing terenkripsi di perangkat (v1.1.0).
 *
 * AES-256-GCM dengan kunci di Android Keystore (tidak bisa diekstrak dari
 * HP). Yang disimpan di SharedPreferences cuma ciphertext base64
 * "v1:<iv>:<ciphertext>". Token plaintext lama (v1.0.0) dimigrasikan
 * sekali lalu dihapus. Kalau dekripsi gagal (kunci hilang/reset), token
 * dianggap tidak ada — user pairing ulang, app tidak crash.
 *
 * Ini enkripsi at-rest di HP saja; transport ke server tetap urusan
 * alamat yang dipakai (https / Tailscale / SSH tunnel disarankan,
 * http polos = password basic-auth bisa disadap di jaringan).
 */
object TokenStore {
    private const val KEY_ALIAS = "krum_token_key"
    private const val PREFIX = "v1:"

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$PREFIX$iv:$ct"
    }

    fun decrypt(stored: String): String? {
        if (!stored.startsWith(PREFIX)) return null
        return try {
            val parts = stored.removePrefix(PREFIX).split(":", limit = 2)
            if (parts.size != 2) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, secretKey(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)),
            )
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Baca token lane dari prefs. Nilai lama plaintext (tanpa prefix v1:)
     * dimigrasikan ke bentuk terenkripsi dan plaintext-nya ditimpa.
     */
    fun read(context: Context, lane: String): String {
        val prefs = context.getSharedPreferences("krum", Context.MODE_PRIVATE)
        val key = lane + "_token"
        val stored = prefs.getString(key, "") ?: ""
        if (stored.isBlank()) return ""
        if (stored.startsWith(PREFIX)) return decrypt(stored) ?: ""
        // Migrasi v1.0.0 plaintext -> terenkripsi.
        return try {
            prefs.edit().putString(key, encrypt(stored)).apply()
            stored
        } catch (_: Exception) {
            stored
        }
    }

    fun has(context: Context, lane: String): Boolean = read(context, lane).isNotBlank()

    fun write(context: Context, lane: String, token: String) {
        val prefs = context.getSharedPreferences("krum", Context.MODE_PRIVATE)
        if (token.isBlank()) {
            prefs.edit().remove(lane + "_token").apply()
        } else {
            prefs.edit().putString(lane + "_token", encrypt(token)).apply()
        }
    }

    fun clear(context: Context, lane: String) {
        context.getSharedPreferences("krum", Context.MODE_PRIVATE)
            .edit().remove(lane + "_token").apply()
    }
}
