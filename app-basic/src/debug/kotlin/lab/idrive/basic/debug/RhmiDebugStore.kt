@file:Suppress("DEPRECATION")

package lab.idrive.basic.debug

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom
import java.util.Base64

internal enum class RhmiDebugChannelMode { OFF, TRACE, RPC, RAW_ETCH }

internal enum class RhmiDebugTransport { VPN, SSH }

internal class RhmiDebugStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "rhmi_debug_channel",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var channelMode: RhmiDebugChannelMode
        get() = RhmiDebugChannelMode.entries.getOrElse(
            preferences.getInt("mode", 0),
        ) { RhmiDebugChannelMode.OFF }
        set(value) {
            preferences.edit().putInt("mode", value.ordinal).apply()
        }

    var transport: RhmiDebugTransport
        get() = RhmiDebugTransport.entries.getOrElse(
            preferences.getInt("transport", 0),
        ) { RhmiDebugTransport.VPN }
        set(value) {
            preferences.edit().putInt("transport", value.ordinal).apply()
        }

    var listenPort: Int
        get() = preferences.getInt("port", DEFAULT_PORT)
        set(value) {
            preferences.edit().putInt("port", value.coerceIn(1024, 65535)).apply()
        }

    /** When false, debug clients connect without a shared secret (solo lab / trusted LAN). */
    var tokenAuthEnabled: Boolean
        get() = preferences.getBoolean("token_auth", false)
        set(value) {
            preferences.edit().putBoolean("token_auth", value).apply()
        }

    fun ensureToken(): String {
        val existing = preferences.getString("token", null)
        if (!existing.isNullOrBlank()) return existing
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        preferences.edit().putString("token", token).apply()
        return token
    }

    fun readToken(): String = preferences.getString("token", null).orEmpty()

    companion object {
        const val DEFAULT_PORT = 18765
    }
}