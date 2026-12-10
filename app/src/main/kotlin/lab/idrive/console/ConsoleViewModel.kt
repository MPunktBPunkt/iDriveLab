package lab.idrive.console

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import lab.idrive.capture.CapturePipeline
import lab.idrive.console.bluetooth.BluetoothCatalog
import lab.idrive.console.bluetooth.BtDevice
import lab.idrive.console.bluetooth.LinkPorts
import lab.idrive.console.bluetooth.RfcommLink
import lab.idrive.console.bluetooth.RfcommSockets
import lab.idrive.console.capture.CaptureForegroundService
import lab.idrive.console.settings.ResearchServerStore
import lab.idrive.domain.BluetoothEndpoint
import lab.idrive.domain.Direction
import lab.idrive.domain.PhoneInfo
import lab.idrive.domain.SessionEventRecord
import lab.idrive.session.LayerState
import lab.idrive.session.NewSession
import lab.idrive.session.SessionStore
import lab.idrive.session.SessionSummary
import lab.idrive.session.StoredSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

enum class ConsoleTab { LINK, SESSIONS, SERVER }

enum class LinkPhase { IDLE, CONNECTING, CONNECTED, DISCONNECTING, ENDED, FAULT }

data class LinkPeer(
    val name: String,
    val address: String,
    val viaChannel: Boolean,
)

data class ConsoleUiState(
    val tab: ConsoleTab = ConsoleTab.LINK,
    val devices: List<BtDevice> = emptyList(),
    val scanning: Boolean = false,
    val phase: LinkPhase = LinkPhase.IDLE,
    val peer: LinkPeer? = null,
    val lastEvent: String = "",
    val live: List<String> = emptyList(),
    val sessions: List<SessionSummary> = emptyList(),
    val openSession: StoredSession? = null,
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val hasPassword: Boolean = false,
    val notice: String = "",
)

class ConsoleViewModel(app: Application) : AndroidViewModel(app) {
    private val catalog = BluetoothCatalog(app)
    private val settings = ResearchServerStore(app)
    private val store = SessionStore(app.filesDir.toPath().resolve("sessions"))
    private val uiState = MutableStateFlow(ConsoleUiState())
    val ui: StateFlow<ConsoleUiState> = uiState

    private var receiver: BroadcastReceiver? = null
    private var linkJob: Job? = null
    private var link: RfcommLink? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            reloadSettings()
            refreshSessions()
        }
    }

    fun selectTab(tab: ConsoleTab) {
        uiState.update { it.copy(tab = tab) }
        if (tab == ConsoleTab.SESSIONS) {
            viewModelScope.launch(Dispatchers.IO) { refreshSessions() }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBonded() {
        viewModelScope.launch(Dispatchers.IO) {
            val devices = runCatching { catalog.bonded() }.getOrElse { error ->
                uiState.update { it.copy(notice = error.message ?: "Bluetooth nicht lesbar") }
                emptyList()
            }
            uiState.update { it.copy(devices = devices.sortedBy { device -> device.name }) }
        }
    }

    @SuppressLint("MissingPermission")
    fun scan() {
        val adapter = catalog.adapter()
        if (adapter == null) {
            uiState.update { it.copy(notice = "Kein Bluetooth-Adapter") }
            return
        }
        stopScan()
        val found = catalog.discoveryReceiver(
            onDevice = { device -> upsert(device) },
            onFinished = { uiState.update { it.copy(scanning = false) } },
        )
        receiver = found
        catalog.register(found)
        uiState.update { it.copy(scanning = true, notice = "") }
        val started = runCatching { adapter.startDiscovery() }.getOrDefault(false)
        if (!started) {
            stopScan()
            uiState.update { it.copy(notice = "Suche wurde nicht gestartet") }
        }
    }

    fun connect(address: String, byChannel: Boolean) {
        val adapter = catalog.adapter()
        if (adapter == null) {
            uiState.update { it.copy(notice = "Kein Bluetooth-Adapter") }
            return
        }
        if (linkJob?.isActive == true) {
            uiState.update { it.copy(notice = "Es läuft schon eine Verbindung") }
            return
        }
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            uiState.update { it.copy(notice = "Gerät nicht gefunden") }
            return
        }
        stopScan()
        linkJob = viewModelScope.launch {
            var recording: lab.idrive.session.RecordingSession? = null
            try {
                uiState.update {
                    it.copy(
                        phase = LinkPhase.CONNECTING,
                        peer = LinkPeer(
                            name = device.displayName(),
                            address = address,
                            viaChannel = byChannel,
                        ),
                        lastEvent = "",
                        live = emptyList(),
                        notice = "",
                    )
                }
                val created = store.create(
                    NewSession(
                        phone = PhoneInfo(
                            manufacturer = android.os.Build.MANUFACTURER,
                            model = android.os.Build.MODEL,
                            sdkInt = android.os.Build.VERSION.SDK_INT,
                        ),
                        bluetooth = BluetoothEndpoint(
                            name = device.displayName(),
                            address = address,
                        ),
                        appVersion = BuildConfig.VERSION_NAME,
                        startedAt = Instant.now(),
                    ),
                )
                recording = created
                val opened = CapturePipeline(created)
                opened.onEvent = { event ->
                    uiState.update { state ->
                        state.copy(
                            live = (state.live + formatLive(event)).takeLast(200),
                            lastEvent = event.name,
                        )
                    }
                }
                opened.bluetoothConnected(device.displayName(), address)
                val socket = if (byChannel) {
                    RfcommSockets.openChannel(device, LinkPorts.RFCOMM_CHANNEL)
                } else {
                    RfcommSockets.openSppRecord(device)
                }
                val current = RfcommLink(
                    adapter = adapter,
                    device = device,
                    socket = socket,
                    channel = if (byChannel) LinkPorts.RFCOMM_CHANNEL else null,
                    pipeline = opened,
                    onOpen = {
                        uiState.update { it.copy(phase = LinkPhase.CONNECTED) }
                        CaptureForegroundService.start(getApplication())
                    },
                )
                link = current
                current.run()
                uiState.update { state ->
                    if (state.phase == LinkPhase.CONNECTED || state.phase == LinkPhase.DISCONNECTING) {
                        state.copy(phase = LinkPhase.ENDED)
                    } else {
                        state.copy(
                            phase = LinkPhase.FAULT,
                            notice = state.notice.ifBlank { "RFCOMM hat sich nicht geöffnet." },
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                uiState.update { it.copy(phase = LinkPhase.ENDED) }
                throw cancelled
            } catch (error: Exception) {
                uiState.update {
                    it.copy(phase = LinkPhase.FAULT, notice = error.message ?: error.javaClass.simpleName)
                }
            } finally {
                link = null
                runCatching { recording?.close(Instant.now()) }
                CaptureForegroundService.stop(getApplication())
                refreshSessions()
            }
        }
    }

    fun disconnect() {
        val active = link != null || linkJob?.isActive == true
        link?.close()
        linkJob?.cancel()
        if (active) {
            uiState.update { it.copy(phase = LinkPhase.DISCONNECTING) }
        }
    }

    fun openSession(sessionId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val stored = runCatching { store.read(sessionId) }.getOrElse { error ->
                uiState.update { it.copy(notice = error.message ?: "Session nicht lesbar") }
                return@launch
            }
            uiState.update { it.copy(openSession = stored, tab = ConsoleTab.SESSIONS) }
        }
    }

    fun closeSession() {
        uiState.update { it.copy(openSession = null) }
    }

    fun saveServer(host: String, portText: String, username: String, password: CharArray) {
        val port = portText.toIntOrNull()
        if (port == null || port !in 1..65535) {
            password.fill('\u0000')
            uiState.update { it.copy(notice = "Port ist keine Zahl zwischen 1 und 65535.") }
            return
        }
        if (password.isNotEmpty() && password.size < 8) {
            password.fill('\u0000')
            uiState.update {
                it.copy(notice = "Passwort braucht mindestens 8 Zeichen, damit es aus Texten entfernt werden kann.")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                settings.save(host, port, username, password.takeIf { it.isNotEmpty() })
                reloadSettings()
                uiState.update {
                    it.copy(notice = "Gespeichert. Ein SSH-Client ist in dieser Version nicht enthalten.")
                }
            } catch (error: Exception) {
                uiState.update { it.copy(notice = error.message ?: "Speichern fehlgeschlagen") }
            }
        }
    }

    fun showSshUnavailable() {
        uiState.update {
            it.copy(notice = "SSH ist nicht implementiert. Die Aufnahme auf dem Telefon braucht es nicht.")
        }
    }

    override fun onCleared() {
        stopScan()
        link?.close()
        linkJob?.cancel()
        CaptureForegroundService.stop(getApplication())
        super.onCleared()
    }

    private fun stopScan() {
        receiver?.let { catalog.unregister(it) }
        receiver = null
        runCatching { catalog.adapter()?.cancelDiscovery() }
        uiState.update { it.copy(scanning = false) }
    }

    private fun upsert(device: BtDevice) {
        uiState.update { state ->
            val rest = state.devices.filterNot { it.address == device.address }
            state.copy(devices = (rest + device).sortedBy { it.name })
        }
    }

    private fun reloadSettings() {
        val config = settings.read()
        uiState.update {
            it.copy(
                host = config.host,
                port = config.port.toString(),
                username = config.username,
                hasPassword = config.hasPassword,
            )
        }
    }

    private fun refreshSessions() {
        val sessions = runCatching { store.list() }.getOrDefault(emptyList())
        uiState.update { it.copy(sessions = sessions) }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.displayName(): String {
        return runCatching { name }.getOrNull()?.takeIf { it.isNotBlank() } ?: address
    }
}

fun formatLive(event: SessionEventRecord): String {
    val clock = event.timestamp.substringAfter('T').removeSuffix("Z").take(12)
    val direction = when (event.direction) {
        Direction.HU_TO_PHONE -> "HU→Phone"
        Direction.PHONE_TO_HU -> "Phone→HU"
        else -> "lokal"
    }
    val detail = event.semantic.entries.take(4).joinToString(" ") { (key, value) -> "$key=$value" }
    val unknown = if (event.unknown) " UNKNOWN" else ""
    return "$clock  $direction  ${event.name}$unknown  $detail".trim()
}

fun layerWord(value: String): String = when (value) {
    LayerState.SEEN -> "gesehen"
    LayerState.FAULT -> "Fehler"
    else -> "nicht gesehen"
}
