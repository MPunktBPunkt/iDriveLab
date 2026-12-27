package lab.idrive.basic.debug

import android.content.Context
import android.util.Log
import com.jcraft.jsch.JSch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.idrive.basic.LabServerDefaults
import lab.idrive.basic.ServerStore
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.feature.rhmi.RhmiDebugPort
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference

/** Thin lab layer: trace tap + allowlisted RPC. Does not own the Etch session. */
internal class RhmiDebugChannel(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = RhmiDebugStore(context)
    val labOperatorCoordinator = RhmiLabOperatorCoordinator(
        sendWire = { line -> activeClient.get()?.sendLabWireLine(line) },
    )
    private val activeClient = AtomicReference<RhmiDebugSession?>(null)
    private val debugPort = AtomicReference<RhmiDebugPort?>(null)
    private var serverJob: Job? = null
    private var sshJob: Job? = null
    private var localServer: ServerSocket? = null

    private val _live = MutableStateFlow(RhmiDebugLiveStatus(
        hostReachable = false,
        channelConnected = false,
        rhmiPhase = "OFF",
        rxCount = 0,
        txCount = 0,
        lastEvent = null,
        lastActionId = null,
        debugSessionId = "",
    ))
    val liveStatus: StateFlow<RhmiDebugLiveStatus> = _live.asStateFlow()

    private var rhmiPhaseProvider: () -> String = { "OFF" }

    fun settings(): RhmiDebugStore = store

    fun bindRhmiPhase(provider: () -> String) {
        rhmiPhaseProvider = provider
    }

    fun attachMenuDebugPort(port: RhmiDebugPort?) {
        debugPort.set(port)
    }

    fun onFieldEvent(event: BasicFieldEvent) {
        val session = activeClient.get() ?: return
        session.onFieldEvent(event)
        _live.value = session.statusFlow.value
        refreshLabMeta()
    }

    private fun refreshLabMeta() {
        val live = _live.value
        labOperatorCoordinator.bindMeta(
            cursorConnected = live.channelConnected,
            debugChannelOpen = isRunning(),
            debugMode = store.channelMode.name,
            rhmiPhase = live.rhmiPhase,
            lastEvent = live.lastEvent,
        )
    }

    fun isRunning(): Boolean = serverJob?.isActive == true

    fun start(mode: RhmiDebugChannelMode, transport: RhmiDebugTransport) {
        stop()
        if (mode == RhmiDebugChannelMode.OFF) return
        store.channelMode = mode
        store.transport = transport
        val tokenAuth = store.tokenAuthEnabled
        val token = if (tokenAuth) store.ensureToken() else ""
        val port = store.listenPort
        serverJob = scope.launch {
            runLocalServer(mode, transport, token, tokenAuth, port)
        }
        refreshLabMeta()
        if (transport == RhmiDebugTransport.SSH) {
            sshJob = scope.launch {
                runSshReverseForward(localPort = port)
            }
        }
    }

    fun stop() {
        sshJob?.cancel()
        sshJob = null
        serverJob?.cancel()
        serverJob = null
        activeClient.getAndSet(null)
        runCatching { localServer?.close() }
        localServer = null
        _live.value = _live.value.copy(
            hostReachable = false,
            channelConnected = false,
            debugSessionId = "",
        )
        refreshLabMeta()
    }

    fun readTokenForUi(): String {
        if (!store.tokenAuthEnabled) return ""
        return store.readToken().ifEmpty { store.ensureToken() }
    }

    private suspend fun runLocalServer(
        mode: RhmiDebugChannelMode,
        transport: RhmiDebugTransport,
        token: String,
        tokenAuth: Boolean,
        port: Int,
    ) {
        withContext(Dispatchers.IO) {
            val bindHost = if (transport == RhmiDebugTransport.VPN) {
                "0.0.0.0"
            } else {
                "127.0.0.1"
            }
            val server = ServerSocket(port, 2, InetAddress.getByName(bindHost))
            localServer = server
            _live.value = _live.value.copy(hostReachable = true)
            refreshLabMeta()
            Log.i(TAG, "RHMI debug listening on $bindHost:$port mode=$mode transport=$transport tokenAuth=$tokenAuth")
            if (tokenAuth) {
                Log.i(TAG, "RHMI debug lab token (logcat only, do not forward): $token")
            }
            while (isActive) {
                val socket = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                if (activeClient.get() != null) {
                    runCatching {
                        socket.getOutputStream().write(
                            """{"protocol":1,"type":"debug_reject","reason":"duplicate_client"}""".toByteArray(),
                        )
                        socket.close()
                    }
                    continue
                }
                val session = RhmiDebugSession(
                    socket = socket,
                    expectedToken = token,
                    tokenAuthRequired = tokenAuth,
                    mode = mode,
                    transport = transport,
                    rawEtchActive = { store.channelMode == RhmiDebugChannelMode.RAW_ETCH },
                    rhmiPhase = rhmiPhaseProvider,
                    debugPort = { debugPort.get() },
                    labOperator = labOperatorCoordinator,
                )
                activeClient.set(session)
                _live.value = session.statusFlow.value
                refreshLabMeta()
                scope.launch {
                    handleClient(session, socket)
                    activeClient.compareAndSet(session, null)
                    _live.value = _live.value.copy(channelConnected = false)
                    refreshLabMeta()
                }
            }
        }
    }

    private suspend fun handleClient(session: RhmiDebugSession, socket: Socket) {
        socket.soTimeout = 120_000
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        session.attachWriter(writer)
        session.run(reader, writer)
    }

    private suspend fun runSshReverseForward(localPort: Int) {
        val serverStore = ServerStore(context)
        val target = runCatching { serverStore.read() }.getOrNull() ?: return
        if (target.host != LabServerDefaults.HOST) {
            Log.w(TAG, "SSH debug transport skipped: host is not lab default")
            return
        }
        val password = serverStore.readPassword()
        if (password.isEmpty()) {
            Log.w(TAG, "SSH debug transport skipped: no stored password")
            return
        }
        val remotePort = localPort
        withContext(Dispatchers.IO) {
            val jsch = JSch()
            val session = jsch.getSession(target.user, target.host, target.port.toInt())
            session.setConfig("StrictHostKeyChecking", "no")
            session.setConfig("PreferredAuthentications", "password")
            session.setPassword(password)
            session.connect(15_000)
            try {
                session.setPortForwardingR(remotePort, "127.0.0.1", localPort)
                Log.i(TAG, "SSH reverse forward ${target.host}:$remotePort -> 127.0.0.1:$localPort")
                while (isActive && serverJob?.isActive == true) {
                    Thread.sleep(2_000)
                }
            } finally {
                runCatching { session.disconnect() }
            }
        }
    }

    companion object {
        private const val TAG = "RhmiDebugChannel"
    }
}