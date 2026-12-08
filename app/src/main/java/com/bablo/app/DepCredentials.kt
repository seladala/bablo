package com.bablo.app

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class DepCredentials(val access: String, val refresh: String, val expiresAt: Long)

internal class DepCredentialStore(private val prefs: SharedPreferences) {
    private var persisted: DepCredentials? = null

    fun load(): DepCredentials {
        val encrypted = prefs.getString(STORAGE_KEY, null)
        if (encrypted != null) {
            try {
                val bytes = Base64.decode(encrypted, Base64.NO_WRAP)
                require(bytes.size >= IV_SIZE + TAG_BITS / 8)
                val key = requireNotNull(existingKey())
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_SIZE))
                val json = JSONObject(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString())
                return DepCredentials(json.getString("access"), json.getString("refresh"), json.getLong("expiresAt"))
                    .also { persisted = it }
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось открыть сессию DEP", e)
                return EMPTY
            }
        }

        val legacy = DepCredentials(
            prefs.getString("depKey", "").orEmpty(),
            prefs.getString("depRefresh", "").orEmpty(),
            prefs.getLong("depExpires", 0L),
        )
        return legacy.also {
            if (it == EMPTY) persisted = EMPTY else save(it)
        }
    }

    fun save(credentials: DepCredentials) {
        if (credentials == persisted) return
        val editor = prefs.edit().remove("depKey").remove("depRefresh").remove("depExpires")
        if (credentials == EMPTY) {
            editor.remove(STORAGE_KEY).apply()
        } else {
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: generateKey())
                require(cipher.iv.size == IV_SIZE)
                val plain = JSONObject()
                    .put("access", credentials.access)
                    .put("refresh", credentials.refresh)
                    .put("expiresAt", credentials.expiresAt)
                    .toString().encodeToByteArray()
                val encrypted = Base64.encodeToString(cipher.iv + cipher.doFinal(plain), Base64.NO_WRAP)
                editor.putString(STORAGE_KEY, encrypted).apply()
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось сохранить сессию DEP", e)
                return
            }
        }
        persisted = credentials
    }

    private fun existingKey(): SecretKey? = KeyStore.getInstance(PROVIDER).run {
        load(null)
        getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun generateKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
        init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        generateKey()
    }

    private companion object {
        const val TAG = "DepCredentialStore"
        const val STORAGE_KEY = "depEncryptedSession"
        const val KEY_ALIAS = "com.bablo.app.dep-session"
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
        val EMPTY = DepCredentials("", "", 0L)
    }
}
