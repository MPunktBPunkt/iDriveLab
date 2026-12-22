package lab.idrive.runtime

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.idrive.security.SasAuthEvent
import java.net.Socket

enum class ConnectionState {
    WAITING_MYBMW, WAITING_CAR, CONNECTING, CONNECTED, AUTHENTICATED, ERROR,
}

/**
 * One myBMW tunnel connection for an app. After login it subscribes to exactly
 * [cdsProperties]; nothing else is read from the car.
 */
class IdriveConnection(
    context: Context,
    cdsProperties: Set<String>,
    cdsPolicy: CdsPolicy = CdsPolicy.F20,
    options: ConnectionOptions = ConnectionOptions(),
) {
    private val application = context.applicationContext
    private val events = MutableSharedFlow<CdsEvent>(extraBufferCapacity = 64)
    private val carAccessory = CarAccessoryListener(application)
    @Volatile
    private var activeCds: CdsClient? = null
    private val activeSession = MutableStateFlow<EtchSession?>(null)

    private val loop = TunnelLoop(
        myBmwAvailable = { application.packageManager.myBmwInstalled() },
        login = application as? MyBmwLogin,
        tunnelAnnouncement = { carAccessory.announcement.value },
        retryMs = options.retryMs,
        connectTimeoutMs = options.connectTimeoutMs,
        loginTimeoutMs = options.loginTimeoutMs,
        simulatorOnly = options.simulatorOnly,
        session = { session ->
            val client = CdsClient(session, cdsPolicy)
            activeCds = client
            activeSession.value = session
            try {
                if (cdsProperties.isNotEmpty()) {
                    client.subscribe(cdsProperties).collect { events.emit(it) }
                } else {
                    session.awaitClosed()
                }
            } finally {
                activeSession.value = null
                activeCds = null
            }
        },
    )

    val state: StateFlow<ConnectionState> = loop.state

    /**
     * The authenticated Etch session while it is open, for additional consumers such as
     * the HU menu. Consumers share the single reader and must not close the session.
     */
    val session: StateFlow<EtchSession?> = activeSession.asStateFlow()

    /** Change events of the current connection; nothing is replayed after a reconnect. */
    val cdsEvents: SharedFlow<CdsEvent> = events.asSharedFlow()

    /**
     * SAS login progress when the [android.app.Application] implements [SasAuthEventsProvider]
     * (typical pattern: lazy [MyBmwTunnelSas] in `MyBmwLogin`).
     */
    val sasAuthEvents: SharedFlow<SasAuthEvent> =
        (application as? SasAuthEventsProvider)?.sasAuthEvents ?: emptySasAuthEvents

    /** Ad-hoc CDS read while [state] is [ConnectionState.AUTHENTICATED] and [subscribe] is active. */
    suspend fun readCdsProperty(propertyName: String): CdsEvent? =
        activeCds?.readProperty(propertyName)

    /** One owner at a time. Cancel and join the caller to release the tunnel. */
    suspend fun run() {
        carAccessory.start()
        try {
            loop.run()
        } finally {
            carAccessory.stop()
        }
    }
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

private val emptySasAuthEvents =
    MutableSharedFlow<SasAuthEvent>(extraBufferCapacity = 1).asSharedFlow()

private val myBmwRegions = listOf("row", "eu", "na", "hm", "kr", "cn")

@Suppress("DEPRECATION") // The integer overload also supports Android 8–12.
fun PackageManager.myBmwInstalled(): Boolean = myBmwRegions.any { region ->
    try {
        getApplicationInfo("de.bmw.connected.mobile20.$region", 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
