package lab.idrive.console.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Host, port and username are ordinary preferences.
 * The password is encrypted with a non-exportable Android Keystore key and is not written anywhere else.
 */
class ResearchServerStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val secretFile = appContext.filesDir.resolve("secrets").resolve("research-server.bin")

    data class Config(
        val host: String,
        val port: Int,
        val username: String,
        val hasPassword: Boolean,
    )

    fun read(): Config {
        return Config(
            host = preferences.getString(KEY_HOST, "") ?: "",
            port = preferences.getInt(KEY_PORT, 22),
            username = preferences.getString(KEY_USER, "") ?: "",
            hasPassword = secretFile.isFile && secretFile.length() > GCM_IV_LENGTH,
        )
    }

    fun save(host: String, port: Int, username: String, password: CharArray?) {
        preferences.edit()
            .putString(KEY_HOST, host.trim())
            .putInt(KEY_PORT, port)
            .putString(KEY_USER, username.trim())
            .apply()
        if (password == null || password.isEmpty()) {
            return
        }
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val encoded = String(password).encodeToByteArray()
            val cipherText = cipher.doFinal(encoded)
            encoded.fill(0)
            secretFile.parentFile?.mkdirs()
            val temporary = secretFile.resolveSibling("research-server.bin.tmp")
            temporary.writeBytes(cipher.iv + cipherText)
            if (!temporary.renameTo(secretFile)) {
                secretFile.writeBytes(temporary.readBytes())
                temporary.delete()
            }
        } finally {
            password.fill('\u0000')
        }
    }

    fun password(): CharArray {
        val stored = secretFile.readBytes()
        check(stored.size > GCM_IV_LENGTH) { "Kein Passwort gespeichert" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(128, stored.copyOfRange(0, GCM_IV_LENGTH)),
        )
        val plain = cipher.doFinal(stored.copyOfRange(GCM_IV_LENGTH, stored.size))
        return try {
            String(plain, Charsets.UTF_8).toCharArray()
        } finally {
            plain.fill(0)
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) {
            return existing
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val PREFS = "research-server"
        const val KEY_HOST = "host"
        const val KEY_PORT = "port"
        const val KEY_USER = "username"
        const val KEY_ALIAS = "idrivelab.research-server"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
    }
}
