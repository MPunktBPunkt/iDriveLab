package lab.idrive.runtime

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Socket

enum class ConnectionState {
    WAITING_MYBMW, WAITING_CAR, CONNECTING, CONNECTED, AUTHENTICATED, ERROR,
}

class BasicConnection(context: Context) {
    private val application = context.applicationContext
    private val telemetryState = MutableStateFlow(CarTelemetry())
    private val loop = TunnelLoop(
        myBmwAvailable = { application.packageManager.myBmwInstalled() },
        login = application as? MyBmwLogin,
        telemetry = telemetryState,
    )

    val state: StateFlow<ConnectionState> = loop.state
    val telemetry: StateFlow<CarTelemetry> = telemetryState.asStateFlow()

    /** One owner at a time. Cancel and join the caller to release the tunnel. */
    suspend fun run() = loop.run()
}

/**
 * Optional application-side adapter for an authorized myBMW client. Package visibility
 * and a loopback connection alone do not authenticate the peer. The adapter must verify
 * the peer, use only its own approved identity and return true only on confirmed login.
 * It must release client resources on cancellation and not retain the borrowed socket.
 * Without this adapter the runtime never writes to the tunnel.
 */
fun interface MyBmwLogin {
    suspend fun authenticate(tunnel: Socket): Boolean
}

private val myBmwRegions = listOf("row", "eu", "na", "hm", "kr", "cn")

@Suppress("DEPRECATION") // The integer overload also supports Android 8–12.
internal fun PackageManager.myBmwInstalled(): Boolean = myBmwRegions.any { region ->
    try {
        getApplicationInfo("de.bmw.connected.mobile20.$region", 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
