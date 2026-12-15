package lab.idrive.console.lab

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * ADB-/Intent-Fernsteuerung für das Lab-Telefon (ohne UI-Taps).
 * [LabCommandActivity] dispatcht hierher; bei kaltem Prozess landen Befehle in der Queue.
 */
interface LabCommands {
    fun executeStartAuth()
    fun executeDisconnect()
    fun executeConnectTunnel(host: String, port: Int, brandHint: String?)
}

object LabCommandBridge {
    @Volatile
    private var handler: LabCommands? = null

    fun bind(commands: LabCommands?) {
        handler = commands
    }

    /** @return true wenn sofort ausgeführt, false wenn in Queue gelegt */
    fun dispatch(context: Context, action: String, host: String? = null, port: Int? = null, brandHint: String? = null): Boolean {
        val current = handler
        if (current != null) {
            runCommand(current, action, host, port, brandHint)
            return true
        }
        LabCommandQueueStore(context).enqueue(action, host, port, brandHint)
        return false
    }

    fun drainPending(context: Context, commands: LabCommands): Int {
        return LabCommandQueueStore(context).drain { item ->
            runCommand(commands, item.action, item.host, item.port, item.brandHint)
        }
    }

    private fun runCommand(
        commands: LabCommands,
        action: String,
        host: String?,
        port: Int?,
        brandHint: String?,
    ) {
        when (action) {
            LabCommandActions.START_AUTH -> commands.executeStartAuth()
            LabCommandActions.DISCONNECT -> commands.executeDisconnect()
            LabCommandActions.CONNECT_TUNNEL -> {
                val h = host?.trim()?.ifBlank { null } ?: DEFAULT_TUNNEL_HOST
                val p = port?.coerceIn(1, 65535) ?: DEFAULT_TUNNEL_PORT
                commands.executeConnectTunnel(h, p, brandHint?.trim()?.ifBlank { null })
            }
            else -> Unit
        }
    }

    const val DEFAULT_TUNNEL_HOST = "127.0.0.1"
    const val DEFAULT_TUNNEL_PORT = 4004
}

object LabCommandActions {
    const val START_AUTH = "start_auth"
    const val DISCONNECT = "disconnect"
    const val CONNECT_TUNNEL = "connect_tunnel"

    fun fromIntentAction(action: String?): String? {
        if (action.isNullOrBlank()) {
            return null
        }
        return when {
            action.endsWith(".START_AUTH") -> START_AUTH
            action.endsWith(".DISCONNECT") -> DISCONNECT
            action.endsWith(".CONNECT_TUNNEL") -> CONNECT_TUNNEL
            else -> null
        }
    }
}

@Serializable
data class QueuedLabCommand(
    val action: String,
    val host: String? = null,
    val port: Int? = null,
    val brandHint: String? = null,
    val enqueuedAt: Long = 0,
)

class LabCommandQueueStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun enqueue(action: String, host: String?, port: Int?, brandHint: String?) {
        val list = read().toMutableList()
        list.add(
            QueuedLabCommand(
                action = action,
                host = host,
                port = port,
                brandHint = brandHint,
                enqueuedAt = System.currentTimeMillis(),
            ),
        )
        write(list)
    }

    fun drain(run: (QueuedLabCommand) -> Unit): Int {
        val list = read()
        if (list.isEmpty()) {
            return 0
        }
        write(emptyList())
        list.forEach(run)
        return list.size
    }

    fun peek(): List<QueuedLabCommand> = read()

    private fun read(): List<QueuedLabCommand> {
        val raw = prefs.getString(KEY_ITEMS, "") ?: ""
        if (raw.isBlank()) {
            return emptyList()
        }
        return runCatching {
            json.decodeFromString<List<QueuedLabCommand>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun write(list: List<QueuedLabCommand>) {
        prefs.edit().putString(KEY_ITEMS, json.encodeToString(list)).apply()
    }

    companion object {
        private const val PREFS = "lab-command-queue"
        private const val KEY_ITEMS = "items"
    }
}