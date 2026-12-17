package lab.idrive.runtime

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import lab.idrive.console.link.MyBmwTunnelPorts
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketTimeoutException

internal class TunnelLoop(
    private val myBmwAvailable: () -> Boolean,
    private val login: MyBmwLogin?,
    private val telemetry: MutableStateFlow<CarTelemetry>? = null,
    private val newSocket: () -> Socket = { Socket(Proxy.NO_PROXY) },
    private val retryMs: Long = 3_000,
    private val loginTimeoutMs: Long = 15_000,
) {
    private val owner = Mutex()
    private val status = MutableStateFlow(ConnectionState.WAITING_MYBMW)
    val state = status.asStateFlow()

    suspend fun run() = withContext(Dispatchers.IO) {
        check(owner.tryLock()) { "BasicConnection is already running" }
        try {
            while (isActive) {
                val next = try {
                    if (myBmwAvailable()) waitForTunnel() else ConnectionState.WAITING_MYBMW
                } catch (_: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    ConnectionState.ERROR // Only the client cancelled its own request.
                } catch (failure: Exception) {
                    ConnectionDiagLog.event(
                        "loop",
                        "error",
                        mapOf("type" to failure::class.java.simpleName),
                    )
                    ConnectionState.ERROR
                }
                setStatus(next)
                // Never turn a rejection, unavailable client or ambiguous login into
                // repeated login attempts. A new run requires an explicit restart.
                if (status.value == ConnectionState.ERROR) awaitCancellation()
                delay(retryMs)
            }
        } finally {
            setStatus(ConnectionState.WAITING_MYBMW)
            owner.unlock()
        }
    }

    private fun setStatus(next: ConnectionState) {
        val previous = status.value
        if (previous != next) {
            ConnectionDiagLog.event("state", next.name, mapOf("from" to previous.name))
        }
        status.value = next
    }

    private suspend fun waitForTunnel(): ConnectionState {
        setStatus(ConnectionState.CONNECTING)
        for (port in MyBmwTunnelPorts.PROBE_ORDER) {
            currentCoroutineContext().ensureActive()
            newSocket().use { socket ->
                try {
                    socket.closeOnCancellation {
                        socket.connect(InetSocketAddress("127.0.0.1", port), 750)
                    }
                } catch (_: ConnectException) {
                    return@use
                } catch (_: SocketTimeoutException) {
                    return@use
                }
                // Keep the first connected socket. A separate probe would open a
                // second connection to the car and race with the actual login.
                ConnectionDiagLog.event("tunnel", "port_open", mapOf("port" to port.toString()))
                setStatus(ConnectionState.CONNECTED)
                return serve(socket)
            }
        }
        ConnectionDiagLog.event("tunnel", "no_port")
        return ConnectionState.WAITING_CAR
    }

    private suspend fun serve(socket: Socket): ConnectionState {
        val client = login ?: run {
            ConnectionDiagLog.event("login", "client_missing")
            return ConnectionState.ERROR
        }
        // An interrupted login is ambiguous. Only reconnect after confirmed success.
        ConnectionDiagLog.event("login", "start")
        val accepted = withTimeoutOrNull(loginTimeoutMs) {
            socket.closeOnCancellation { client.authenticate(socket) }
        }
        when (accepted) {
            null -> ConnectionDiagLog.event("login", "timeout")
            false -> ConnectionDiagLog.event("login", "rejected")
            true -> ConnectionDiagLog.event("login", "accepted")
        }
        if (accepted != true) return ConnectionState.ERROR

        currentCoroutineContext().ensureActive()
        setStatus(ConnectionState.AUTHENTICATED)
        try {
            socket.closeOnCancellation {
                val live = telemetry
                if (live != null) {
                    runBasicCdsTelemetry(socket, live)
                } else {
                    val input = socket.getInputStream()
                    val discard = ByteArray(4096)
                    while (currentCoroutineContext().isActive && input.read(discard) != -1) {
                        // observe EOF only
                    }
                }
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
        } finally {
            telemetry?.value = CarTelemetry()
        }
        return ConnectionState.WAITING_CAR
    }
}

// Cancelling a coroutine alone cannot interrupt a blocking Socket.read(). The
// awaiting parent closes the socket before coroutineScope waits for its I/O child.
private suspend fun <T> Socket.closeOnCancellation(block: suspend () -> T): T = coroutineScope {
    val operation = async(Dispatchers.IO) {
        try {
            block()
        } catch (failure: IOException) {
            // Closing a blocked socket on timeout must not look like a peer reset.
            currentCoroutineContext().ensureActive()
            throw failure
        }
    }
    try {
        operation.await()
    } finally {
        if (!isActive) runCatching { close() }
    }
}
