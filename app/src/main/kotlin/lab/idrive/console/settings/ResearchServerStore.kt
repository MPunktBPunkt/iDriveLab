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

    fun readTunnelHost(): String = preferences.getString(KEY_TUNNEL_HOST, DEFAULT_TUNNEL_HOST) ?: DEFAULT_TUNNEL_HOST

    fun readTunnelPort(): Int = preferences.getInt(KEY_TUNNEL_PORT, DEFAULT_TUNNEL_PORT)

    fun readPreferredLinkTransport(): String =
        preferences.getString(KEY_LINK_TRANSPORT, TRANSPORT_RFCOMM) ?: TRANSPORT_RFCOMM

    /** AAIdrive-like background connect to 127.0.0.1:400x when myBMW holds BT. */
    fun readAutoMyBmwTunnelConnect(): Boolean =
        preferences.getBoolean(KEY_AUTO_MYBMW_TUNNEL, true)

    fun saveAutoMyBmwTunnelConnect(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_MYBMW_TUNNEL, enabled).apply()
    }

    /** Nach offenem myBMW-TCP (F20-Lab): SAS wie AAIdrive CarProber, ohne UI-Tap. */
    fun readAutoAuthOnTunnelConnect(): Boolean =
        preferences.getBoolean(KEY_AUTO_AUTH_TUNNEL, true)

    fun saveAutoAuthOnTunnelConnect(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_AUTH_TUNNEL, enabled).apply()
    }

    /** Sim / RFCOMM: standard aus (wire-one-shot); per ADB oder Schalter. */
    fun readAutoAuthOnRfcommConnect(): Boolean =
        preferences.getBoolean(KEY_AUTO_AUTH_RFCOMM, false)

    fun saveAutoAuthOnRfcommConnect(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_AUTH_RFCOMM, enabled).apply()
    }

    /** Nach AUTHENTICATED: rhmi_getCapabilities + CDS-Subscribe (zyklische HU-Updates). */
    fun readAutoLiveDataAfterAuth(): Boolean =
        preferences.getBoolean(KEY_AUTO_LIVE_DATA_AFTER_AUTH, true)

    fun saveAutoLiveDataAfterAuth(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_LIVE_DATA_AFTER_AUTH, enabled).apply()
    }

    /** Nach AUTHENTICATED: AM-Register + RHMI-Lab-Menü auf der HU. */
    fun readAutoRegisterHuMenu(): Boolean =
        preferences.getBoolean(KEY_AUTO_REGISTER_HU_MENU, true)

    fun saveAutoRegisterHuMenu(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_REGISTER_HU_MENU, enabled).apply()
    }

    /** RHMI-Tab: welches DESCRIPTION/IMAGEDB-Bündel für Feld-Experimente. */
    fun readRhmiBundleMode(): String =
        preferences.getString(KEY_RHMI_BUNDLE_MODE, RHMI_BUNDLE_LAB_MINIMAL) ?: RHMI_BUNDLE_LAB_MINIMAL

    fun saveRhmiBundleMode(mode: String) {
        preferences.edit().putString(KEY_RHMI_BUNDLE_MODE, mode).apply()
    }

    /** RHMI-Tab: nach Bootstrap AM+Menü anfordern (sonst nur check/set/initialize loggen). */
    fun readRhmiExperimentRegisterMenu(): Boolean =
        preferences.getBoolean(KEY_RHMI_EXPERIMENT_REGISTER_MENU, false)

    fun saveRhmiExperimentRegisterMenu(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_RHMI_EXPERIMENT_REGISTER_MENU, enabled).apply()
    }

    fun saveTunnel(host: String, port: Int) {
        preferences.edit()
            .putString(KEY_TUNNEL_HOST, host.trim().ifBlank { DEFAULT_TUNNEL_HOST })
            .putInt(KEY_TUNNEL_PORT, port.coerceIn(1, 65535))
            .apply()
    }

    fun savePreferredLinkTransport(transport: String) {
        preferences.edit().putString(KEY_LINK_TRANSPORT, transport).apply()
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

    companion object {
        const val TRANSPORT_RFCOMM = "rfcomm"
        const val TRANSPORT_TUNNEL = "mybmw_tunnel"
        private const val PREFS = "research-server"
        const val KEY_HOST = "host"
        const val KEY_PORT = "port"
        const val KEY_USER = "username"
        const val KEY_ALIAS = "idrivelab.research-server"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val KEY_TUNNEL_HOST = "tunnel_host"
        const val KEY_TUNNEL_PORT = "tunnel_port"
        const val KEY_LINK_TRANSPORT = "link_transport"
        const val KEY_AUTO_MYBMW_TUNNEL = "auto_mybmw_tunnel"
        const val KEY_AUTO_AUTH_TUNNEL = "auto_auth_tunnel"
        const val KEY_AUTO_AUTH_RFCOMM = "auto_auth_rfcomm"
        const val KEY_AUTO_LIVE_DATA_AFTER_AUTH = "auto_live_data_after_auth"
        const val KEY_AUTO_REGISTER_HU_MENU = "auto_register_hu_menu"
        const val KEY_RHMI_BUNDLE_MODE = "rhmi_bundle_mode"
        const val KEY_RHMI_EXPERIMENT_REGISTER_MENU = "rhmi_experiment_register_menu"
        const val RHMI_BUNDLE_AUTHORIZED = "authorized"
        const val RHMI_BUNDLE_LAB_MENU = "lab_menu"
        const val RHMI_BUNDLE_LAB_MINIMAL = "lab_minimal"
        const val RHMI_BUNDLE_IMPORTED = "imported"
        const val DEFAULT_TUNNEL_HOST = "127.0.0.1"
        const val DEFAULT_TUNNEL_PORT = 4004
    }
}
