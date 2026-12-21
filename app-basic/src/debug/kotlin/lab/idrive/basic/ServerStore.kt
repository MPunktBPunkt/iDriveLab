@file:Suppress("DEPRECATION")

package lab.idrive.basic

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

// Debug-only: connection fields and SSH password in EncryptedSharedPreferences (Android Keystore).
internal class ServerStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "development_target",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun read(): Server {
        val defaults = Server()
        val loaded = Server(
            host = preferences.getString("host", null).orEmpty(),
            port = preferences.getString("port", null) ?: defaults.port,
            user = preferences.getString("user", null).orEmpty(),
            hostKey = preferences.getString("host_key", null).orEmpty(),
            path = preferences.getString("path", null) ?: defaults.path,
        )
        return LabServerDefaults.applyIfEmpty(loaded).trimmed()
    }

    fun hasPassword(): Boolean = preferences.contains("password")

    fun readPassword(): String = preferences.getString("password", null).orEmpty()

    fun save(server: Server, password: String? = null) {
        val trimmed = server.trimmed()
        require(trimmed.valid)
        val edit = preferences.edit()
            .putString("host", trimmed.host)
            .putString("port", trimmed.port)
            .putString("user", trimmed.user)
            .putString("host_key", trimmed.hostKey)
            .putString("path", trimmed.path)
        password?.takeIf { it.isNotEmpty() }?.let { edit.putString("password", it) }
        check(edit.commit())
    }

    /** Typed entry overrides the stored password when non-empty. */
    fun resolvePassword(entry: String): String = entry.ifEmpty { readPassword() }
}

internal fun initialAccent(context: Context): Accent {
    val name = context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getString("accent", null)
    return Accent.entries.firstOrNull { it.name == name } ?: Accent.ICE
}
