package dev.tornax.gokapi.data.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Credentials(val serverUrl: String, val apiKey: String)

private val Context.dataStore by preferencesDataStore(name = "gokapi_settings")

/**
 * Persists server URL and API key. The key is encrypted with an AES/GCM key that lives in the
 * Android Keystore and never leaves the device.
 */
class CredentialStore(private val context: Context) {

    val credentials: Flow<Credentials?> = context.dataStore.data.map { prefs ->
        val url = prefs[KEY_URL]
        val encrypted = prefs[KEY_API_KEY]
        if (url.isNullOrBlank() || encrypted.isNullOrBlank()) {
            null
        } else {
            runCatching { Credentials(url, decrypt(encrypted)) }.getOrNull()
        }
    }

    suspend fun current(): Credentials? = credentials.first()

    suspend fun save(credentials: Credentials) {
        val encrypted = encrypt(credentials.apiKey)
        context.dataStore.edit { prefs ->
            prefs[KEY_URL] = credentials.serverUrl
            prefs[KEY_API_KEY] = encrypted
        }
    }

    /** Keeps the server URL so the login screen can prefill it. */
    suspend fun clearApiKey() {
        context.dataStore.edit { it.remove(KEY_API_KEY) }
    }

    suspend fun lastServerUrl(): String? = context.dataStore.data.first()[KEY_URL]

    // --- Keystore ----------------------------------------------------------------------------

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val cipherText = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + cipherText, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val data = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = data.copyOfRange(0, IV_LENGTH)
        val cipherText = data.copyOfRange(IV_LENGTH, data.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }

    private companion object {
        val KEY_URL = stringPreferencesKey("server_url")
        val KEY_API_KEY = stringPreferencesKey("api_key_encrypted")
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "gokapi_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
    }
}
