package lab.idrive.console

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import lab.idrive.capture.CapturePipeline
import lab.idrive.console.bluetooth.BluetoothCatalog
import lab.idrive.console.labagent.LabAgentClient
import lab.idrive.console.bluetooth.BtDevice
import lab.idrive.console.bluetooth.LabRfcommPreflight
import lab.idrive.console.bluetooth.LinkPorts
import lab.idrive.console.bluetooth.RfcommLink
import lab.idrive.console.bluetooth.RfcommSockets
import lab.idrive.console.link.LinkTransport
import lab.idrive.console.link.MyBmwTunnelPorts
import lab.idrive.console.link.ResearchLink
import lab.idrive.console.lab.LabRhmiIds
import lab.idrive.console.lab.LabRhmiMenu
import lab.idrive.console.tunnel.CarAccessoryListener
import lab.idrive.console.tunnel.TcpTunnelLink
import lab.idrive.console.capture.CaptureForegroundService
import lab.idrive.console.settings.ResearchServerStore
import lab.idrive.console.ssh.ApkInstall
import lab.idrive.console.ssh.LabPaths
import lab.idrive.console.ssh.ResearchSftp
import lab.idrive.console.ssh.fetchFirstExisting
import lab.idrive.console.ssh.ensureDrop
import lab.idrive.console.ssh.fetch
import lab.idrive.console.ssh.missingFile
import lab.idrive.console.ssh.putText
import lab.idrive.console.ssh.putTree
import lab.idrive.domain.AppStatusApp
import lab.idrive.domain.AppStatusLink
import lab.idrive.domain.AppStatusProbe
import lab.idrive.domain.AppStatusRegister
import lab.idrive.domain.AppStatusReport
import lab.idrive.domain.AppStatusServer
import lab.idrive.domain.AppStatusSession
import lab.idrive.domain.AppStatusReports
import lab.idrive.domain.BluetoothEndpoint
import lab.idrive.domain.CdsOutcome
import lab.idrive.domain.Direction
import lab.idrive.domain.PhoneInfo
import lab.idrive.domain.CdsSubscribeCadence
import lab.idrive.domain.ProbePlan
import lab.idrive.console.security.CertReferenceCompare
import lab.idrive.console.security.SasWireReference
import lab.idrive.console.security.CertStrategy
import lab.idrive.console.security.OemSecurityBridge
import lab.idrive.console.security.WireQueuePlanner
import lab.idrive.console.ui.appendChartPoint
import lab.idrive.console.ui.extractChartSample
import lab.idrive.protocol.bcl.BclPhoneBootstrap
import lab.idrive.protocol.etch.KnownRegisters
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.SasCalls
import lab.idrive.protocol.stream.StreamMode
import java.net.InetSocketAddress
import java.net.Socket
import lab.idrive.domain.SessionEventRecord
import lab.idrive.session.LayerState
import lab.idrive.session.LinkPeerProfile
import lab.idrive.session.LinkProfiles
import lab.idrive.session.NewSession
import lab.idrive.session.SessionStore
import lab.idrive.session.SessionSummary
import lab.idrive.session.StoredSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

enum class ConsoleTab { LAB, DATA, SESSIONS, HOST }

data class InstalledPackageRow(
    val packageName: String,
    val versionName: String,
)

data class SettingsSnapshot(
    val appVersion: String = "",
    val versionCode: Int = 0,
    val timeZoneId: String = "",
    val probePresent: Boolean = false,
    val probeLabel: String = "",
    val oemPackages: List<InstalledPackageRow> = emptyList(),
    val sasSecretsSummary: String = "",
)

enum class LinkPhase { IDLE, CONNECTING, CONNECTED, DISCONNECTING, ENDED, FAULT }

enum class AuthPhase { IDLE, CERT_SENT, SIGNING, AUTHENTICATED, REJECTED }

data class CarAccessorySnapshot(
    val brand: String = "",
    val host: String = "",
    val port: Int = 0,
    val instanceId: Int = -1,
) {
    val attached: Boolean get() = host.isNotBlank() && port > 0
}

data class LinkPeer(
    val name: String,
    val address: String,
    val viaChannel: Boolean,
    val transport: LinkTransport = LinkTransport.RFCOMM,
    val tunnelPort: Int? = null,
    /** Set after RFCOMM connect (primary 6, fallback 10). */
    val rfcommChannel: Int? = null,
)

data class RegisterRow(
    val name: String,
    val outcome: String,
    val reading: String,
)

/** Last wire PKCS#7 and HU challenge for inspection in Kontext (copy-friendly hex). */
data class SasMaterialSnapshot(
    val challengeHex: String = "",
    /** Last 16-byte challenge from the HU (kept across reconnect for Kontext sign re-test). */
    val huChallengeHex: String = "",
    val certHex: String = "",
    val certSha256Prefix: String = "",
    val certByteLength: Int = 0,
    val strategyId: String = "",
    val appNameUsed: String = "",
    val certificateError: String = "",
    val referenceSha256Prefix: String = "",
    val referenceCompare: String = "",
    val signTestB3: String = "",
    val signTestHu: String = "",
    /** Full 512-B signChallenge response as hex (desk test / offline verify). */
    val signResponseB3Hex: String = "",
    val signResponseHuHex: String = "",
)

private val defaultChartPins = setOf(
    "driving.speedActual",
    "sensors.temperatureExterior",
)

data class ConsoleUiState(
    val tab: ConsoleTab = ConsoleTab.LAB,
    val devices: List<BtDevice> = emptyList(),
    val scanning: Boolean = false,
    val phase: LinkPhase = LinkPhase.IDLE,
    val peer: LinkPeer? = null,
    /** Android „verbunden“ (ACL) zum Peer zum Connect-Zeitpunkt; RFCOMM kann trotzdem laufen. */
    val btAclUp: Boolean = false,
    val lastEvent: String = "",
    val live: List<String> = emptyList(),
    val sessions: List<SessionSummary> = emptyList(),
    val openSession: StoredSession? = null,
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val hasPassword: Boolean = false,
    val notice: String = "",
    val authPhase: AuthPhase = AuthPhase.IDLE,
    val authDetail: String = "",
    /** `idrivesim`, `vehicle-bmw`, `unknown` — gesetzt beim Connect. */
    val linkProfile: String = LinkProfiles.UNKNOWN,
    /** Aktives Wire-/OEM-Zertifikat (Strategie, Länge, SHA-Präfix). */
    val authCredentialLine: String = "",
    val sasMaterial: SasMaterialSnapshot = SasMaterialSnapshot(),
    val registers: List<RegisterRow> = defaultRegisters(),
    val settings: SettingsSnapshot = SettingsSnapshot(),
    val preferredLinkTransport: LinkTransport = LinkTransport.RFCOMM,
    val tunnelHost: String = "127.0.0.1",
    val tunnelPort: String = "4004",
    val carAccessory: CarAccessorySnapshot = CarAccessorySnapshot(),
    /** Lab Agent (`lab.mobile.agent`) auf 127.0.0.1:18765 — siehe mobile/android-lab/AGENT-APK.md */
    val labAgentLine: String = "",
    val labAgentOk: Boolean = false,
    /** Runtime BLUETOOTH_CONNECT/SCAN (Android 12+). Without this, bonded list stays empty. */
    val bluetoothPermissionsOk: Boolean = false,
    /** SPP competitor apps + optional Agent RFCOMM probe summary for the Link tab. */
    val rfcommPreflightLine: String = "",
    /** Scan 127.0.0.1:4004–4008 when idle (AAIdrive CarProber pattern). */
    val autoMyBmwTunnelConnect: Boolean = true,
    /** SAS nach myBMW-TCP CONNECTED (AAIdrive-ähnlich). */
    val autoAuthOnTunnelConnect: Boolean = true,
    /** SAS nach RFCOMM+BCL CONNECTED (Sim-Lab; Vorsicht wire-one-shot). */
    val autoAuthOnRfcommConnect: Boolean = false,
    /** Nach AUTHENTICATED: Capabilities + CDS-Subscribe (F20-Labor). */
    val autoLiveDataAfterAuth: Boolean = true,
    /** Nach AUTHENTICATED: iDriveLab in HU-App-Liste + RHMI-Lab-Menü. */
    val autoRegisterHuMenu: Boolean = true,
    /** CDS-Sparklines — Keys sind propertyName. */
    val chartPinned: Set<String> = defaultChartPins,
    val chartHistory: Map<String, List<Float>> = emptyMap(),
)

private fun defaultRegisters(): List<RegisterRow> {
    return KnownRegisters.READ.map { RegisterRow(it.name, CdsOutcome.UNKNOWN, "") }
}

private val STATUS_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss'Z'")

class ConsoleViewModel(app: Application) : AndroidViewModel(app) {
    private val catalog = BluetoothCatalog(app)
    private val settings = ResearchServerStore(app)
    private val store = SessionStore(app.filesDir.toPath().resolve("sessions"))
    private val sftp = ResearchSftp(File(app.filesDir, "secrets/known_hosts"))
    private val probeFile = File(app.filesDir, "probe.json")
    private val security = OemSecurityBridge(app)
    private val carAccessory = CarAccessoryListener(app)
    private val uiState = MutableStateFlow(ConsoleUiState())
    val ui: StateFlow<ConsoleUiState> = uiState

    private var receiver: BroadcastReceiver? = null
    private var linkJob: Job? = null
    private var link: ResearchLink? = null
    private var activeLinkEncoding = LinkEncoding.BCL_RFCOMM
    private var watchdogJob: Job? = null
    private var liveRecording: lab.idrive.session.RecordingSession? = null
    private val traffic = Any()
    private var bclBootstrapDone = false
    private var huHandshakeSeen = false
    private var nextMessageId = 1L
    private var amHandle: Int? = null
    private var cdsHandle: Int? = null
    private var rhmiHandle: Int? = null
    private var wantMenu = false
    private var wantRegisters = false
    private var pendingRegisterSubscribeHandle: Int? = null
    private var wantRhmi = false
    private var wantAuth = false
    private var pendingLoginResponse = false
    private var sasAttemptId: String? = null
    private var certWireStrategies: List<CertStrategy> = emptyList()
    private var certWireIndex: Int = 0
    private var certWireActive: Boolean = false
    private var persistedHuChallengeHex: String = ""
    private var deskJournalRecording: lab.idrive.session.RecordingSession? = null
    private var deskJournalCapture: CapturePipeline? = null
    private val sasJournalLock = Any()
    private var probe = ProbePlan.EMPTY
    private var transfer: Job? = null
    private var tunnelAutoJob: Job? = null
    private var autoAuthJob: Job? = null
    private var autoLiveDataJob: Job? = null
    private var autoLiveDataStarted = false
    private var autoHuMenuStarted = false
    private var wantLabRhmiSurface = false
    private var labRhmiReady = false
    /** After lab DESCRIPTION rejection, upload [rhmi_minimal_description.xml] once. */
    private var labRhmiUseMinimalDescription = false
    private var labRhmiMinimalShell = false
    private var bundledF20ProbePlan: ProbePlan? = null
    private var labLogoPng: ByteArray? = null
    private var lastHuValuesPushMs = 0L
    private var labCommandsBinding: lab.idrive.console.lab.LabCommands? = null

    init {
        carAccessory.start()
        viewModelScope.launch {
            carAccessory.announcement.collect { ann ->
                uiState.update {
                    it.copy(
                        carAccessory = if (ann == null) {
                            CarAccessorySnapshot()
                        } else {
                            CarAccessorySnapshot(
                                brand = ann.brand,
                                host = ann.host,
                                port = ann.port,
                                instanceId = ann.instanceId,
                            )
                        },
                    )
                }
                if (ann != null) {
                    maybeAutoConnectMyBmwTunnel(ann.host, ann.port, ann.brand, fromAnnouncement = true)
                }
            }
        }
        refreshBondedIfPermitted()
        viewModelScope.launch(Dispatchers.IO) {
            security.ensureBundledSasAppIfMissing()
            refreshSettingsSnapshot()
            loadProbe()
            reloadSettings()
            refreshSessions()
            refreshLinkPreflight()
            restartTunnelAutoWatcher()
            uiState.update { state ->
                if (state.registers.all { it.reading.isEmpty() }) {
                    state.copy(registers = registerRows())
                } else {
                    state
                }
            }
        }
    }

    fun selectTab(tab: ConsoleTab) {
        uiState.update { it.copy(tab = tab) }
        when (tab) {
            ConsoleTab.LAB -> {
                refreshBondedIfPermitted()
                refreshLabAgent()
                refreshLinkPreflight()
            }
            ConsoleTab.SESSIONS -> viewModelScope.launch(Dispatchers.IO) { refreshSessions() }
            ConsoleTab.HOST -> refreshSettingsSnapshot()
            else -> Unit
        }
    }

    fun toggleChartPin(name: String) {
        if (name.isBlank()) {
            return
        }
        uiState.update { state ->
            val nextPins = if (name in state.chartPinned) {
                state.chartPinned - name
            } else {
                state.chartPinned + name
            }
            state.copy(chartPinned = nextPins)
        }
    }

    fun onBluetoothPermissionsResult(granted: Boolean) {
        uiState.update { it.copy(bluetoothPermissionsOk = granted) }
        if (granted) {
            refreshBonded()
            refreshLinkPreflight()
        } else {
            uiState.update { it.copy(devices = emptyList(), rfcommPreflightLine = "") }
        }
    }

    fun refreshBondedIfPermitted() {
        val app = getApplication<Application>()
        val ok = LabRfcommPreflight.hasBluetoothRuntimePermissions(app)
        uiState.update { it.copy(bluetoothPermissionsOk = ok) }
        if (ok) {
            refreshBonded()
        } else {
            uiState.update { it.copy(devices = emptyList()) }
        }
    }

    fun refreshLinkPreflight(peerAddress: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            if (!LabRfcommPreflight.hasBluetoothRuntimePermissions(app)) {
                uiState.update {
                    it.copy(rfcommPreflightLine = "Bluetooth-Berechtigung fehlt — gekoppelte Geräte werden nicht geladen.")
                }
                return@launch
            }
            val competitors = LabRfcommPreflight.competitorPackagesRunning(app)
            val conflict = LabRfcommPreflight.sppConflictMessage(competitors)
            val address = peerAddress ?: LabAgentClient.HU_MAC_BMW_38304
            val probeLine = if (uiState.value.preferredLinkTransport == LinkTransport.RFCOMM) {
                LabAgentClient.rfcommProbe(address).fold(
                    onSuccess = { it },
                    onFailure = { e -> "RFCOMM-Probe: ${e.message ?: "fehlgeschlagen"}" },
                )
            } else {
                ""
            }
            val simHint = if (LabRfcommPreflight.isIdriveSimHu(address)) {
                "iDriveSim CSR: Host-Bridge/A2DP auf .108; ACL „verbunden“ hilft bei Stub-Antwort."
            } else {
                ""
            }
            val line = listOfNotNull(conflict, probeLine.takeIf { it.isNotBlank() }, simHint.takeIf { it.isNotBlank() })
                .joinToString(" · ")
            uiState.update { it.copy(rfcommPreflightLine = line) }
        }
    }

    fun sasCertTestEnabled(): Boolean = security.installedOemPackages().isNotEmpty()

    fun testCertificate() {
        if (!sasCertTestEnabled()) {
            showNotice(
                "SAS-Test braucht sichtbare myBMW-App (signChallenge läuft nur über OEM).",
            )
            return
        }
        val auth = uiState.value.authPhase
        if (certWireActive || auth == AuthPhase.CERT_SENT || auth == AuthPhase.SIGNING) {
            showNotice("Anmeldung läuft — SAS-Test kurz warten oder abbrechen.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            logSasAuth(
                "sas_test_started",
                mapOf("localOnly" to "true", "source" to "kontext"),
            )
            uiState.update {
                it.copy(notice = "Lokaler SAS-Test: PKCS#7 + signChallenge (ohne HU)…")
            }
            val strategy = security.prepareLocalTestCertificate().getOrElse { error ->
                logSasAuth(
                    "cert_test_local_failed",
                    mapOf("error" to (error.message ?: error.javaClass.simpleName).take(180)),
                )
                uiState.update {
                    it.copy(notice = error.message ?: "SAS-Test: Zertifikat fehlgeschlagen")
                }
                return@launch
            }
            logSasAuth(
                "sas_test_cert_ready",
                strategy.toSemantic() + mapOf("localOnly" to "true"),
            )
            logLocalCertProbes()
            val b3ChallengeHex = SasWireReference.B3_EXAMPLE_CHALLENGE_HEX
            val huChallengeHex = persistedHuChallengeHex
            mergeSasMaterialFromCert(
                cert = strategy.certBytes,
                certSha256Prefix = strategy.certSha256Prefix,
                certByteLength = strategy.certByteLength,
                strategyId = strategy.strategyId,
                appNameUsed = strategy.appName,
            )
            publishSasChallenge(b3ChallengeHex, fromHu = false)
            publishHuChallengeSnapshot(huChallengeHex)
            val extra = linkedMapOf(
                "challengeHex" to b3ChallengeHex,
                "challengeSource" to SasWireReference.B3_CHALLENGE_SOURCE,
                "localOnly" to "true",
            )
            if (huChallengeHex.isNotBlank()) {
                extra["huChallengeHex"] = huChallengeHex
            }
            extra.putAll(strategy.toSemantic())
            extra.putAll(certDiagnostics())
            val reference = CertReferenceCompare.referenceBytes(getApplication<Application>().filesDir)
            if (reference != null) {
                val refMeta = CertReferenceCompare.compare(strategy.certBytes, reference)
                logSasAuth("cert_reference_compare", refMeta)
                extra.putAll(refMeta)
            }
            logSasAuth("cert_test_local", extra)

            logSasAuth(
                "sign_test_local_started",
                mapOf(
                    "challengeHex" to b3ChallengeHex,
                    "challengeSource" to SasWireReference.B3_CHALLENGE_SOURCE,
                    "localOnly" to "true",
                ),
            )
            val signB3 = runLocalSignTest(b3ChallengeHex, SasWireReference.B3_CHALLENGE_SOURCE)
            val signHu = if (huChallengeHex.isNotBlank() && !huChallengeHex.equals(b3ChallengeHex, true)) {
                runLocalSignTest(huChallengeHex, "hu_last_wire")
            } else {
                null
            }
            uiState.update {
                it.copy(
                    sasMaterial = it.sasMaterial.copy(
                        signTestB3 = signB3.summary,
                        signResponseB3Hex = signB3.responseHex,
                        signTestHu = signHu?.summary ?: if (huChallengeHex.isBlank()) {
                            "— (keine HU-Challenge gespeichert)"
                        } else {
                            "— (identisch mit B3-Beispiel)"
                        },
                        signResponseHuHex = signHu?.responseHex.orEmpty(),
                    ),
                )
            }

            val refLine = uiState.value.sasMaterial.referenceCompare
            val b3Ok = signB3.summary.startsWith("OK ")
            val huOk = signHu?.summary?.startsWith("OK ") == true
            val notice = buildString {
                append("PKCS#7 ${strategy.certByteLength} B · ${strategy.strategyId}")
                if (refLine.isNotBlank()) append(" · Ref $refLine")
                append(". B3-sign: ")
                append(if (b3Ok) signB3.summary else "FEHLER (${signB3.summary})")
                if (huChallengeHex.isNotBlank() && signHu != null) {
                    append(" · HU-sign: ")
                    append(if (huOk) signHu.summary else "FEHLER (${signHu.summary})")
                }
                if (!b3Ok) {
                    append(" — Ohne OEM-Signatur kein sinnvoller F20/Sim-Login.")
                }
            }
            logSasMaterialSnapshot("cert_test_local")
            uiState.update { it.copy(notice = notice) }
        }
    }

    private data class LocalSignResult(
        val summary: String,
        val responseHex: String = "",
    )

    private fun runLocalSignTest(challengeHex: String, challengeSource: String): LocalSignResult {
        val challenge = hexToBytes(challengeHex).getOrElse { error ->
            val msg = error.message ?: "Challenge ungültig"
            logSasAuth(
                "sign_test_local_failed",
                mapOf(
                    "challengeSource" to challengeSource,
                    "challengeHex" to challengeHex,
                    "error" to msg.take(180),
                ),
            )
            return LocalSignResult("FEHLER: $msg")
        }
        val signature = security.signChallenge(challenge).getOrElse { error ->
            val msg = error.message ?: error.javaClass.simpleName
            logSasAuth(
                "sign_test_local_failed",
                mapOf(
                    "challengeSource" to challengeSource,
                    "challengeHex" to challengeHex,
                    "error" to msg.take(180),
                ) + certDiagnostics(),
            )
            return LocalSignResult("FEHLER: ${msg.take(120)}")
        }
        val responseHex = signature.joinToString("") { byte -> "%02x".format(byte) }
        logSasAuth(
            "sign_test_local",
            mapOf(
                "challengeHex" to challengeHex,
                "challengeSource" to challengeSource,
                "responseByteLength" to signature.size.toString(),
                "responseSha256Prefix" to lab.idrive.console.security.sha256Prefix(signature),
                "responseHex" to responseHex,
                "localOnly" to "true",
            ) + certDiagnostics(),
        )
        return LocalSignResult(
            summary = "OK ${signature.size} B · SHA ${lab.idrive.console.security.sha256Prefix(signature)}…",
            responseHex = responseHex,
        )
    }

    fun showNotice(message: String) {
        uiState.update { it.copy(notice = message) }
    }

    fun setPreferredLinkTransport(transport: LinkTransport) {
        settings.savePreferredLinkTransport(
            when (transport) {
                LinkTransport.RFCOMM -> ResearchServerStore.TRANSPORT_RFCOMM
                LinkTransport.MYBMW_TUNNEL -> ResearchServerStore.TRANSPORT_TUNNEL
            },
        )
        uiState.update { it.copy(preferredLinkTransport = transport) }
        restartTunnelAutoWatcher()
    }

    fun setAutoMyBmwTunnelConnect(enabled: Boolean) {
        settings.saveAutoMyBmwTunnelConnect(enabled)
        uiState.update { it.copy(autoMyBmwTunnelConnect = enabled) }
        restartTunnelAutoWatcher()
    }

    fun setAutoAuthOnTunnelConnect(enabled: Boolean) {
        settings.saveAutoAuthOnTunnelConnect(enabled)
        uiState.update { it.copy(autoAuthOnTunnelConnect = enabled) }
    }

    fun setAutoAuthOnRfcommConnect(enabled: Boolean) {
        settings.saveAutoAuthOnRfcommConnect(enabled)
        uiState.update { it.copy(autoAuthOnRfcommConnect = enabled) }
    }

    fun setAutoLiveDataAfterAuth(enabled: Boolean) {
        settings.saveAutoLiveDataAfterAuth(enabled)
        uiState.update { it.copy(autoLiveDataAfterAuth = enabled) }
    }

    fun setAutoRegisterHuMenu(enabled: Boolean) {
        settings.saveAutoRegisterHuMenu(enabled)
        uiState.update { it.copy(autoRegisterHuMenu = enabled) }
    }

    fun bindLabCommandBridge() {
        if (labCommandsBinding != null) {
            return
        }
        val binding = object : lab.idrive.console.lab.LabCommands {
            override fun executeStartAuth() {
                startAuth()
            }

            override fun executeDisconnect() {
                disconnect()
            }

            override fun executeConnectTunnel(host: String, port: Int, brandHint: String?) {
                setPreferredLinkTransport(LinkTransport.MYBMW_TUNNEL)
                connectMyBmwTunnel(host, port, brandHint)
            }
        }
        labCommandsBinding = binding
        lab.idrive.console.lab.LabCommandBridge.bind(binding)
        val drained = lab.idrive.console.lab.LabCommandBridge.drainPending(getApplication(), binding)
        if (drained > 0) {
            uiState.update { it.copy(notice = "Lab-ADB: $drained Befehl(e) aus Queue verarbeitet.") }
        }
    }

    fun unbindLabCommandBridge() {
        if (labCommandsBinding != null) {
            lab.idrive.console.lab.LabCommandBridge.bind(null)
            labCommandsBinding = null
        }
    }

    private fun scheduleAutoAuthIfEnabled(trigger: String) {
        val tunnel = activeLinkEncoding == LinkEncoding.TCP_ETCH
        val rfcomm = activeLinkEncoding == LinkEncoding.BCL_RFCOMM
        val enabled = when {
            tunnel -> uiState.value.autoAuthOnTunnelConnect
            rfcomm -> uiState.value.autoAuthOnRfcommConnect
            else -> false
        }
        if (!enabled) {
            return
        }
        if (uiState.value.phase != LinkPhase.CONNECTED) {
            return
        }
        if (uiState.value.authPhase != AuthPhase.IDLE) {
            return
        }
        autoAuthJob?.cancel()
        autoAuthJob = viewModelScope.launch {
            kotlinx.coroutines.delay(1_200)
            if (uiState.value.phase != LinkPhase.CONNECTED) {
                return@launch
            }
            if (uiState.value.authPhase != AuthPhase.IDLE) {
                return@launch
            }
            uiState.update {
                it.copy(notice = "Auto-Anmelden ($trigger) — SAS wie AAIdrive nach Connect.")
            }
            startAuth()
        }
    }

    private fun scheduleAutoLiveDataIfEnabled(trigger: String) {
        if (!settings.readAutoLiveDataAfterAuth()) {
            return
        }
        if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
            return
        }
        if (uiState.value.phase != LinkPhase.CONNECTED) {
            return
        }
        if (autoLiveDataStarted) {
            return
        }
        autoLiveDataJob?.cancel()
        autoLiveDataJob = viewModelScope.launch {
            kotlinx.coroutines.delay(1_000)
            if (uiState.value.authPhase != AuthPhase.AUTHENTICATED ||
                uiState.value.phase != LinkPhase.CONNECTED
            ) {
                return@launch
            }
            if (autoLiveDataStarted) {
                return@launch
            }
            autoLiveDataStarted = true
            uiState.update {
                it.copy(
                    notice = "Auto-Daten ($trigger): Capabilities, dann CDS-Live " +
                        "(Intervall aus probe.json, Standard 1 s).",
                )
            }
            logCdsProbeOverlayIfAny("auto_live_data")
            requestCapabilitiesWithRetry("auto_live_data")
            kotlinx.coroutines.delay(800)
            if (uiState.value.authPhase == AuthPhase.AUTHENTICATED) {
                readRegisters()
            }
            scheduleAutoHuMenuIfEnabled(trigger)
        }
    }

    private fun scheduleAutoHuMenuIfEnabled(trigger: String) {
        if (!settings.readAutoRegisterHuMenu()) {
            return
        }
        if (autoHuMenuStarted) {
            return
        }
        if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
            return
        }
        if (uiState.value.phase != LinkPhase.CONNECTED) {
            return
        }
        autoHuMenuStarted = true
        viewModelScope.launch {
            kotlinx.coroutines.delay(1_500)
            if (uiState.value.authPhase != AuthPhase.AUTHENTICATED ||
                uiState.value.phase != LinkPhase.CONNECTED
            ) {
                return@launch
            }
            registerHuLabSurface(trigger)
        }
    }

    private fun registerHuLabSurface(trigger: String) {
        val current = link
        if (current == null || uiState.value.phase != LinkPhase.CONNECTED) {
            return
        }
        if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            labLogoPng = labLogoPng ?: loadLabLogoPng()
            wantLabRhmiSurface = true
            val outbound = synchronized(traffic) {
                val frames = ArrayList<ByteArray>()
                if (amHandle == null) {
                    wantMenu = true
                    frames += MenuCalls.amCreate(nextMessageId++, activeLinkEncoding)
                } else {
                    frames += menuFrames(amHandle!!)
                }
                when {
                    rhmiHandle == null -> {
                        wantRhmi = true
                        frames += RhmiCalls.rhmiCreate(nextMessageId++, activeLinkEncoding)
                    }
                    labRhmiReady -> {
                        frames += labRhmiContentFrames(rhmiHandle!!)
                    }
                    else -> {
                        frames += rhmiDescriptionFrames(rhmiHandle!!)
                    }
                }
                frames
            }
            if (outbound.isNotEmpty() && writeFrames(current, outbound)) {
                uiState.update {
                    it.copy(
                        notice = "Auto-HU-Menü ($trigger): iDriveLab registrieren (AM + RHMI)…",
                    )
                }
            }
        }
    }

    private fun loadLabLogoPng(): ByteArray {
        return getApplication<Application>().assets.open(LabRhmiMenu.LOGO_ASSET).use { it.readBytes() }
    }

    private fun canAutoTunnelConnect(): Boolean {
        if (!uiState.value.autoMyBmwTunnelConnect) {
            return false
        }
        if (uiState.value.preferredLinkTransport != LinkTransport.MYBMW_TUNNEL) {
            return false
        }
        return when (uiState.value.phase) {
            LinkPhase.IDLE, LinkPhase.ENDED, LinkPhase.FAULT -> linkJob?.isActive != true
            else -> false
        }
    }

    private fun maybeAutoConnectMyBmwTunnel(
        host: String,
        port: Int,
        brand: String?,
        fromAnnouncement: Boolean,
    ) {
        if (!canAutoTunnelConnect()) {
            return
        }
        connectMyBmwTunnel(host, port, brand)
        if (fromAnnouncement) {
            uiState.update {
                it.copy(notice = "Auto-Tunnel: myBMW-Ankündigung → $host:$port")
            }
        }
    }

    private fun restartTunnelAutoWatcher() {
        tunnelAutoJob?.cancel()
        tunnelAutoJob = null
        if (!settings.readAutoMyBmwTunnelConnect()) {
            return
        }
        if (uiState.value.preferredLinkTransport != LinkTransport.MYBMW_TUNNEL) {
            return
        }
        tunnelAutoJob = viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(2_000)
                if (!canAutoTunnelConnect()) {
                    continue
                }
                val snap = uiState.value.carAccessory
                if (snap.attached) {
                    maybeAutoConnectMyBmwTunnel(snap.host, snap.port, snap.brand.takeIf { it.isNotBlank() }, false)
                    continue
                }
                val host = uiState.value.tunnelHost.ifBlank { "127.0.0.1" }
                val found = withContext(Dispatchers.IO) {
                    MyBmwTunnelPorts.PROBE_ORDER.firstOrNull { probeTcpPort(host, it) }
                }
                if (found != null) {
                    maybeAutoConnectMyBmwTunnel(host, found, uiState.value.carAccessory.brand.takeIf { it.isNotBlank() }, false)
                }
            }
        }
    }

    fun updateTunnelEndpoint(host: String, portText: String) {
        val port = portText.trim().toIntOrNull() ?: 4004
        settings.saveTunnel(host, port)
        uiState.update {
            it.copy(
                tunnelHost = host.trim().ifBlank { "127.0.0.1" },
                tunnelPort = port.toString(),
            )
        }
    }

    fun connectMyBmwTunnelFromAnnouncement() {
        val snap = uiState.value.carAccessory
        if (!snap.attached) {
            uiState.update {
                it.copy(notice = "Keine myBMW-Ankündigung (Car Accessory). App am Fahrzeug verbunden?")
            }
            return
        }
        connectMyBmwTunnel(snap.host, snap.port, snap.brand)
    }

    fun connectMyBmwTunnelManual() {
        val host = uiState.value.tunnelHost.ifBlank { "127.0.0.1" }
        val port = uiState.value.tunnelPort.toIntOrNull() ?: 4004
        connectMyBmwTunnel(host, port, uiState.value.carAccessory.brand.takeIf { it.isNotBlank() })
    }

    fun scanAndConnectMyBmwTunnel() {
        val host = uiState.value.tunnelHost.ifBlank { "127.0.0.1" }
        connectMyBmwTunnelScan(host)
    }

    fun refreshSettingsSnapshot() {
        val app = getApplication<Application>()
        val manager = app.packageManager
        val oem = security.installedOemPackages().map { packageName ->
            val version = runCatching {
                @Suppress("DEPRECATION")
                manager.getPackageInfo(packageName, 0).versionName
            }.getOrNull().orEmpty().ifBlank { "?" }
            InstalledPackageRow(packageName, version)
        }
        val zone = ZoneId.systemDefault()
        uiState.update {
            it.copy(
                settings = SettingsSnapshot(
                    appVersion = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE,
                    timeZoneId = zone.id,
                    probePresent = probeFile.isFile,
                    probeLabel = probe.label,
                    oemPackages = oem,
                    sasSecretsSummary = security.secretsOperatorSummary(),
                ),
            )
        }
    }

    private fun syncAuthCredentialLine() {
        val strategy = security.activeStrategy
        val material = uiState.value.sasMaterial
        val line = when {
            strategy != null ->
                "${strategy.strategyId} · ${strategy.certByteLength} B · SHA ${strategy.certSha256Prefix}"
            material.certByteLength > 0 && material.strategyId.isNotBlank() ->
                "${material.strategyId} · ${material.certByteLength} B · SHA ${material.certSha256Prefix}"
            else -> ""
        }
        if (line != uiState.value.authCredentialLine) {
            uiState.update { it.copy(authCredentialLine = line) }
        }
    }

    fun refreshLabAgent() {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = LabAgentClient.health()
            uiState.update {
                it.copy(
                    labAgentOk = snap.reachable,
                    labAgentLine = if (snap.reachable) {
                        "Lab Agent ${snap.version} · ${snap.detail}"
                    } else {
                        snap.detail
                    },
                )
            }
        }
    }

    fun labAgentBondBmw() {
        viewModelScope.launch(Dispatchers.IO) {
            uiState.update { it.copy(notice = "Lab Agent: Kopplung BMW…") }
            val result = LabAgentClient.bondBmw()
            repeat(8) {
                LabAgentClient.confirmPairing()
                kotlinx.coroutines.delay(1000)
            }
            refreshBonded()
            refreshLabAgent()
            uiState.update {
                it.copy(
                    notice = result.fold(
                        onSuccess = { ok -> "Lab Agent bond-bmw: $ok" },
                        onFailure = { e -> "Lab Agent: ${e.message}" },
                    ),
                )
            }
        }
    }

    fun labAgentRfcommProbe() {
        viewModelScope.launch(Dispatchers.IO) {
            val address = uiState.value.peer?.address ?: LabAgentClient.HU_MAC_BMW_38304
            val result = LabAgentClient.rfcommProbe(address)
            uiState.update {
                it.copy(
                    notice = result.fold(
                        onSuccess = { msg -> "Lab Agent RFCOMM: $msg" },
                        onFailure = { e -> "Lab Agent RFCOMM: ${e.message}" },
                    ),
                )
            }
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
        resetTrafficState()
        watchdogJob?.cancel()
        watchdogJob = null
        security.release()
        linkJob = viewModelScope.launch {
            var recording: lab.idrive.session.RecordingSession? = null
            try {
                CaptureForegroundService.start(getApplication())
                val competitors = LabRfcommPreflight.competitorPackagesRunning(getApplication())
                LabRfcommPreflight.sppConflictMessage(competitors)?.let { warning ->
                    uiState.update { state ->
                        state.copy(notice = warning)
                    }
                }
                if (byChannel) {
                    withContext(Dispatchers.IO) {
                        LabAgentClient.rfcommProbe(address).onFailure { err ->
                            uiState.update { state ->
                                val extra = "RFCOMM-Probe vor Connect: ${err.message ?: err}"
                                state.copy(
                                    notice = if (state.notice.isBlank()) extra else "${state.notice} $extra",
                                )
                            }
                        }
                    }
                }
                uiState.update {
                    it.copy(
                        phase = LinkPhase.CONNECTING,
                        peer = LinkPeer(
                            name = device.displayName(),
                            address = address,
                            viaChannel = byChannel,
                            transport = LinkTransport.RFCOMM,
                        ),
                        lastEvent = "",
                        live = emptyList(),
                        notice = "",
                        authPhase = AuthPhase.IDLE,
                        authDetail = "",
                        sasMaterial = SasMaterialSnapshot(huChallengeHex = persistedHuChallengeHex),
                        registers = registerRows(),
                        chartHistory = emptyMap(),
                        btAclUp = false,
                        linkProfile = LinkProfiles.UNKNOWN,
                        authCredentialLine = "",
                    )
                }
                finalizeDeskJournalSession("connect_started")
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
                liveRecording = created
                refreshSessions()
                val aclUp = catalog.aclConnected(device)
                val peerClass = LinkPeerProfile.classify(
                    BluetoothEndpoint(name = device.displayName(), address = address),
                )
                uiState.update {
                    it.copy(btAclUp = aclUp, linkProfile = peerClass.linkProfile)
                }
                if (!aclUp) {
                    val hint = if (peerClass.linkProfile == LinkProfiles.IDRIVESIM) {
                        "System-Bluetooth: nur gekoppelt (ACL aus). " +
                            "iDriveSim antwortet oft erst mit A2DP + „verbunden“ am Host-Bridge; " +
                            "RFCOMM allein reicht dann nicht (15 s Timeout)."
                    } else {
                        "System-Bluetooth: nur gekoppelt (kein ACL „verbunden“). " +
                            "RFCOMM kann trotzdem gehen; in den Einstellungen ggf. zuerst verbinden."
                    }
                    uiState.update { it.copy(notice = hint) }
                }
                val opened = CapturePipeline(created)
                opened.labDiag(
                    linkedMapOf(
                        "step" to "connect_preflight",
                        "btAclUp" to aclUp.toString(),
                        "linkProfile" to peerClass.linkProfile,
                        "peerName" to device.displayName(),
                        "peerAddress" to address,
                        "viaChannel" to byChannel.toString(),
                        "headUnitEvidence" to peerClass.headUnit.evidence,
                    ),
                )
                wirePipelineEvents(opened)
                opened.bluetoothConnected(device.displayName(), address)
                val (socket, channelUsed, socketAlreadyConnected) = if (byChannel) {
                    var connected: Pair<android.bluetooth.BluetoothSocket, Int>? = null
                    var lastFault: Exception? = null
                    for (ch in LinkPorts.RFCOMM_CHANNELS) {
                        val candidate = RfcommSockets.openChannel(device, ch)
                        try {
                            withContext(Dispatchers.IO) {
                                withTimeout(15_000) { candidate.connect() }
                            }
                            connected = candidate to ch
                            break
                        } catch (error: Exception) {
                            lastFault = error
                            runCatching { candidate.close() }
                        }
                    }
                    val pair = connected
                        ?: throw (lastFault ?: IllegalStateException("RFCOMM Kanal 6 und 10 fehlgeschlagen"))
                    if (pair.second != LinkPorts.RFCOMM_CHANNEL) {
                        uiState.update {
                            it.copy(
                                notice = "RFCOMM über Kanal ${pair.second} " +
                                    "(Kanal ${LinkPorts.RFCOMM_CHANNEL} hat nicht geöffnet).",
                            )
                        }
                    }
                    Triple(pair.first, pair.second, true)
                } else {
                    Triple(RfcommSockets.openSppRecord(device), null, false)
                }
                uiState.update { state ->
                    val peer = state.peer ?: return@update state
                    state.copy(peer = peer.copy(rfcommChannel = channelUsed))
                }
                val current = RfcommLink(
                    adapter = adapter,
                    device = device,
                    socket = socket,
                    channel = channelUsed,
                    pipeline = opened,
                    socketAlreadyConnected = socketAlreadyConnected,
                    onOpen = {
                        uiState.update {
                            it.copy(
                                notice = if (it.notice.isNotBlank()) {
                                    it.notice
                                } else {
                                    "RFCOMM steht. INIT ist raus. Warte auf Antwort der Head Unit…"
                                },
                            )
                        }
                        CaptureForegroundService.start(getApplication())
                    },
                )
                activeLinkEncoding = LinkEncoding.BCL_RFCOMM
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
                watchdogJob?.cancel()
                watchdogJob = null
                link = null
                liveRecording = null
                security.release()
                runCatching { recording?.close(Instant.now()) }
                CaptureForegroundService.stop(getApplication())
                refreshSessions()
            }
        }
    }

    private fun connectMyBmwTunnelScan(host: String) {
        if (linkJob?.isActive == true) {
            uiState.update { it.copy(notice = "Es läuft schon eine Verbindung") }
            return
        }
        linkJob = viewModelScope.launch {
            uiState.update { it.copy(notice = "Scanne Tunnel-Ports ${MyBmwTunnelPorts.PROBE_ORDER.joinToString()} auf $host…") }
            val found = withContext(Dispatchers.IO) {
                for (port in MyBmwTunnelPorts.PROBE_ORDER) {
                    if (probeTcpPort(host, port)) {
                        return@withContext port
                    }
                }
                null
            }
            if (found == null) {
                uiState.update {
                    it.copy(
                        notice = "Kein offener Tunnel-Port auf $host. myBMW muss am Fahrzeug verbunden sein.",
                    )
                }
                return@launch
            }
            stopScan()
            resetTrafficState()
            watchdogJob?.cancel()
            watchdogJob = null
            security.release()
            runMyBmwTunnelSession(host, found, uiState.value.carAccessory.brand.takeIf { it.isNotBlank() })
        }
    }

    private fun probeTcpPort(host: String, port: Int, timeoutMs: Int = 150): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun connectMyBmwTunnel(host: String, port: Int, brandHint: String?) {
        if (linkJob?.isActive == true) {
            uiState.update { it.copy(notice = "Es läuft schon eine Verbindung") }
            return
        }
        stopScan()
        resetTrafficState()
        watchdogJob?.cancel()
        watchdogJob = null
        security.release()
        linkJob = viewModelScope.launch {
            val portOpen = withContext(Dispatchers.IO) { probeTcpPort(host, port) }
            LabRfcommPreflight.myBmwTunnelBlockReason(getApplication(), host, port, portOpen)?.let { block ->
                uiState.update { it.copy(notice = block) }
                return@launch
            }
            LabRfcommPreflight.myBmwTunnelSoftHint(getApplication())?.let { hint ->
                uiState.update { it.copy(notice = hint) }
            }
            runMyBmwTunnelSession(host, port, brandHint)
        }
    }

    private suspend fun runMyBmwTunnelSession(host: String, port: Int, brandHint: String?) {
            var recording: lab.idrive.session.RecordingSession? = null
            try {
                val fgsOk = CaptureForegroundService.startSafely(getApplication())
                if (!fgsOk) {
                    uiState.update {
                        it.copy(
                            notice = "Hintergrund-Dienst blockiert (Android). iDriveLab im Vordergrund lassen " +
                                "und Verbinden erneut tippen.",
                        )
                    }
                }
                val label = buildString {
                    append("myBMW-Tunnel ")
                    if (!brandHint.isNullOrBlank()) {
                        append(brandHint)
                        append(' ')
                    }
                    append("$host:$port")
                }
                val linkProfile = LinkProfiles.VEHICLE_BMW
                uiState.update {
                    it.copy(
                        phase = LinkPhase.CONNECTING,
                        peer = LinkPeer(
                            name = label,
                            address = "$host:$port",
                            viaChannel = false,
                            transport = LinkTransport.MYBMW_TUNNEL,
                            tunnelPort = port,
                        ),
                        lastEvent = "",
                        live = emptyList(),
                        notice = "",
                        authPhase = AuthPhase.IDLE,
                        authDetail = "",
                        sasMaterial = SasMaterialSnapshot(huChallengeHex = persistedHuChallengeHex),
                        registers = registerRows(),
                        chartHistory = emptyMap(),
                        btAclUp = false,
                        linkProfile = linkProfile,
                        authCredentialLine = "",
                    )
                }
                finalizeDeskJournalSession("tunnel_connect_started")
                val created = store.create(
                    NewSession(
                        phone = PhoneInfo(
                            manufacturer = android.os.Build.MANUFACTURER,
                            model = android.os.Build.MODEL,
                            sdkInt = android.os.Build.VERSION.SDK_INT,
                        ),
                        bluetooth = BluetoothEndpoint(
                            name = label,
                            address = "$host:$port",
                            channel = null,
                        ),
                        appVersion = BuildConfig.VERSION_NAME,
                        startedAt = Instant.now(),
                    ),
                )
                recording = created
                liveRecording = created
                refreshSessions()
                val opened = CapturePipeline(created, StreamMode.TCP_ETCH)
                wirePipelineEvents(opened)
                opened.labDiag(
                    linkedMapOf(
                        "step" to "tunnel_preflight",
                        "host" to host,
                        "port" to port.toString(),
                        "brandHint" to (brandHint ?: ""),
                        "linkProfile" to linkProfile,
                        "transport" to "mybmw_tunnel",
                    ),
                )
                opened.bluetoothConnected(label, "$host:$port")
                val current = TcpTunnelLink(
                    host = host,
                    port = port,
                    brandHint = brandHint,
                    pipeline = opened,
                    onOpen = {
                        synchronized(traffic) { bclBootstrapDone = true }
                        CaptureForegroundService.startSafely(getApplication())
                        val skipPreflightPing = linkProfile == LinkProfiles.VEHICLE_BMW
                        val hu = catalog.vehicleHeadUnitForAcl()
                        val aclUp = hu?.let { catalog.aclConnected(it) } == true
                        uiState.update {
                            it.copy(
                                phase = LinkPhase.CONNECTED,
                                btAclUp = aclUp || it.btAclUp,
                                notice = if (skipPreflightPing) {
                                    "TCP-Tunnel steht ($host:$port). Jetzt **Anmelden** — kein RHMI-Ping vor SAS."
                                } else {
                                    "TCP-Tunnel steht ($host:$port). Etch-Ping läuft …"
                                },
                            )
                        }
                        if (!skipPreflightPing) {
                            viewModelScope.launch(Dispatchers.IO) { sendTunnelEtchPing() }
                        }
                        scheduleAutoAuthIfEnabled("tunnel_open")
                    },
                )
                activeLinkEncoding = LinkEncoding.TCP_ETCH
                link = current
                current.run()
                uiState.update { state ->
                    if (state.phase == LinkPhase.CONNECTED || state.phase == LinkPhase.DISCONNECTING) {
                        state.copy(phase = LinkPhase.ENDED)
                    } else {
                        state.copy(
                            phase = LinkPhase.FAULT,
                            notice = state.notice.ifBlank { "TCP-Tunnel hat sich nicht geöffnet." },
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
                watchdogJob?.cancel()
                watchdogJob = null
                link = null
                liveRecording = null
                security.release()
                runCatching { recording?.close(Instant.now()) }
                CaptureForegroundService.stop(getApplication())
                refreshSessions()
            }
    }

    private fun resetTrafficState() {
        autoLiveDataJob?.cancel()
        autoLiveDataJob = null
        autoLiveDataStarted = false
        autoHuMenuStarted = false
        labRhmiReady = false
        labRhmiUseMinimalDescription = false
        labRhmiMinimalShell = false
        wantLabRhmiSurface = false
        synchronized(traffic) {
            nextMessageId = 1
            amHandle = null
            cdsHandle = null
            rhmiHandle = null
            wantMenu = false
            wantRegisters = false
            wantRhmi = false
            wantAuth = false
            pendingLoginResponse = false
            certWireStrategies = emptyList()
            certWireIndex = 0
            certWireActive = false
            bclBootstrapDone = false
            huHandshakeSeen = false
        }
    }

    private fun wirePipelineEvents(opened: CapturePipeline) {
        opened.onEvent = { event ->
            val more = followUp(event)
            val subscribeHandle = synchronized(traffic) {
                pendingRegisterSubscribeHandle.also { pendingRegisterSubscribeHandle = null }
            }
            if (subscribeHandle != null) {
                val target = link
                if (target != null) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val count = registerNames().size
                        if (writeRegisterSubscriptionsBatched(target, subscribeHandle)) {
                            uiState.update {
                                it.copy(
                                    notice = "CDS-Subscribe für $count Properties (Kit-Katalog) ist raus — Werte unter Tab Daten.",
                                )
                            }
                        }
                    }
                }
            }
            var becameConnected = false
            uiState.update { state ->
                val withLive = if (
                    event.direction == Direction.HU_TO_PHONE &&
                    state.phase == LinkPhase.CONNECTING &&
                    (event.name == "HANDSHAKE" || event.protocol["layer"] == "ETCH")
                ) {
                    becameConnected = true
                    state.copy(phase = LinkPhase.CONNECTED)
                } else {
                    state
                }
                applyReading(
                    withLive.copy(
                        live = (withLive.live + formatLive(event)).takeLast(200),
                        lastEvent = event.name,
                    ),
                    event,
                )
            }
            if (becameConnected) {
                scheduleAutoAuthIfEnabled("bcl_handshake")
            }
            if (more.isNotEmpty()) {
                val target = link
                viewModelScope.launch(Dispatchers.IO) {
                    if (target != null && writeFrames(target, more)) {
                        val note = when (event.name) {
                            "_result_am_create" -> menuSentNotice()
                            "_result_rhmi_create", "_result_rhmi_create_version" ->
                                "RHMI: DESCRIPTION hochladen (Handle ${rhmiHandle})…"
                            "_result_rhmi_setResource" ->
                                "RHMI: initialize + Event-Handler…"
                            "_result_rhmi_initialize" ->
                                "RHMI-Lab-Menü aktiv — Logo, Values, Control auf der HU."
                            else ->
                                "CDS-Subscribe und Leseanfragen sind raus. Werte erscheinen bei Änderung."
                        }
                        uiState.update { it.copy(notice = note) }
                    }
                }
            }
            maybeFinishSas(event)
            handleBclSideEffects(event)
            if (event.name == "am_onAppEvent") {
                val detail = event.semantic["amEventDetail"].orEmpty()
                logRhmiDiag(
                    linkedMapOf(
                        "step" to "hu_am_onAppEvent",
                        "amAppId" to event.semantic["amAppId"].orEmpty(),
                        "amEventCode" to event.semantic["amEventCode"].orEmpty(),
                        "amEventDetail" to detail,
                        "labRhmiReady" to labRhmiReady.toString(),
                        "rhmiHandle" to (rhmiHandle?.toString() ?: ""),
                    ),
                )
                if (detail.isNotBlank()) {
                    uiState.update { it.copy(notice = "AM-Ereignis: $detail") }
                }
                if (!labRhmiReady) {
                    logRhmiDiag(
                        mapOf(
                            "step" to "hu_menu_blocked",
                            "reason" to "lab_rhmi_not_ready",
                            "hint" to "rhmi_initialize or setResource failed — check _result_rhmi_* in session",
                        ),
                    )
                    uiState.update {
                        it.copy(
                            notice = "HU fordert App-Start (am_onAppEvent), aber RHMI ist nicht bereit — " +
                                "Session prüfen (_result_rhmi_setResource / initialize).",
                        )
                    }
                } else {
                    openHuLabSurfaceIfReady("am_onAppEvent")
                }
            }
            if (event.name == "_result_rhmi_setResource" && event.semantic["exceptionText"] != null) {
                labRhmiReady = false
                val fallbackNote = when {
                    more.isNotEmpty() -> " Fallback: minimales DESCRIPTION wird hochgeladen…"
                    labRhmiUseMinimalDescription -> " Minimal-DESCRIPTION ebenfalls abgelehnt."
                    else -> ""
                }
                uiState.update {
                    it.copy(
                        notice = "RHMI DESCRIPTION abgelehnt: ${event.semantic["exceptionText"]}$fallbackNote",
                    )
                }
            }
            if (event.name == "_result_rhmi_initialize" && event.semantic["exceptionText"] != null) {
                labRhmiReady = false
                uiState.update {
                    it.copy(
                        notice = "RHMI initialize fehlgeschlagen: ${event.semantic["exceptionText"]}",
                    )
                }
            }
            if (event.name == "rhmi_onActionEvent") {
                logRhmiDiag(
                    linkedMapOf(
                        "step" to "hu_rhmi_onActionEvent",
                        "actionId" to event.semantic["actionId"].orEmpty(),
                        "ident" to event.semantic["ident"].orEmpty(),
                        "labRhmiReady" to labRhmiReady.toString(),
                    ),
                )
                handleRhmiActionEvent(event.semantic["actionId"]?.toIntOrNull())
            }
            if (event.name == "rhmi_onHmiEvent") {
                logRhmiDiag(
                    linkedMapOf(
                        "step" to "hu_rhmi_onHmiEvent",
                        "componentId" to event.semantic["componentId"].orEmpty(),
                        "eventId" to event.semantic["eventId"].orEmpty(),
                        "hmiEventDetail" to event.semantic["hmiEventDetail"].orEmpty(),
                    ),
                )
            }
            if (event.name == "_result_rhmi_getCapabilities") {
                val count = event.semantic["capabilityEntries"]
                if (count != null) {
                    viewModelScope.launch(Dispatchers.IO) { refreshSessions() }
                    uiState.update {
                        it.copy(notice = "Capabilities dekodiert: $count Merkmale in capabilities.json.")
                    }
                } else if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
                    uiState.update {
                        it.copy(
                            notice = "Etch-Ping: HU antwortete auf rhmi_getCapabilities, aber noch keine " +
                                "Capability-Map (z. B. „param handle is invalid“ — **normal vor Anmelden/SAS**). " +
                                "Tunnel ist lebendig → **Anmelden** (Zertifikat wie AAIdrive).",
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startAuth() {
        val current = link
        if (current == null || uiState.value.phase != LinkPhase.CONNECTED) {
            uiState.update {
                it.copy(notice = "Anmeldung erst nach offenem Socket. Zuerst verbinden.")
            }
            return
        }
        val oem = security.installedOemPackages()
        if (oem.isEmpty()) {
            uiState.update {
                it.copy(
                    notice = "Keine myBMW-App in der Paket-Sichtbarkeit (iDriveLab ${BuildConfig.VERSION_NAME}). " +
                        "myBMW installiert und eingeloggt? Nach einem Update ohne neue APK die App neu starten. " +
                        "Typische Pakete: de.bmw.connected.mobile20.eu oder .row.",
                )
            }
            return
        }
        if (uiState.value.authPhase == AuthPhase.AUTHENTICATED) {
            uiState.update {
                it.copy(
                    notice = "Bereits AUTHENTICATED — kein zweiter SAS-Versuch am F20. " +
                        "Jetzt Capabilities, Menü oder Register; bei Auto-Anmelden den Button nicht erneut tippen.",
                )
            }
            return
        }
        if (uiState.value.authPhase == AuthPhase.REJECTED) {
            uiState.update {
                it.copy(
                    notice = "Zertifikat wurde abgelehnt. Bitte trennen, neu verbinden, dann erneut anmelden.",
                )
            }
            return
        }
        if (certWireActive || uiState.value.authPhase == AuthPhase.CERT_SENT) {
            uiState.update {
                it.copy(notice = "Anmeldung läuft bereits (Zertifikats-Wire-Sweep).")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
            sasAttemptId = "sas-${Instant.now().toEpochMilli()}"
            pendingLoginResponse = false
            uiState.update {
                it.copy(
                    authPhase = AuthPhase.CERT_SENT,
                    authDetail = "Zertifikat wird vorbereitet (${oem.first()})…",
                    notice = "",
                )
            }
            val peer = uiState.value.peer
            val profile = uiState.value.linkProfile
            val vehicleSweep = profile == LinkProfiles.VEHICLE_BMW
            if (peer != null) {
                val btDevice = catalog.remoteDeviceOrNull(peer.address)
                    ?: if (peer.transport == LinkTransport.MYBMW_TUNNEL) {
                        catalog.vehicleHeadUnitForAcl()
                    } else {
                        null
                    }
                val refreshedAcl = btDevice?.let { catalog.aclConnected(it) }
                if (refreshedAcl != null && refreshedAcl != uiState.value.btAclUp) {
                    uiState.update { it.copy(btAclUp = refreshedAcl) }
                }
            }
            if (vehicleSweep && !uiState.value.btAclUp) {
                uiState.update {
                    it.copy(
                        notice = "F20: Bluetooth-System zeigt „nur gekoppelt“. " +
                            "Vor Anmelden im System-Bluetooth „verbunden“ prüfen; " +
                            "AAIdrive nicht parallel am SPP.",
                    )
                }
            }
            if (profile == LinkProfiles.IDRIVESIM && !uiState.value.btAclUp) {
                uiState.update {
                    it.copy(
                        notice = "iDriveSim: ACL aus — Zertifikat kann hängen bis Host/A2DP verbunden ist " +
                            "(2. Versuch nach „verbunden“ hat oft funktioniert).",
                    )
                }
            }
            if (vehicleSweep && !security.hasManualBundle()) {
                if (!security.hasExternalAppBundle()) {
                    val msg =
                        "F20 SAS: files/secrets/sas-app.p7b fehlt. " +
                            "Einstellungen → **Update holen** (lädt auch sas-app.p7b per SFTP) " +
                            "oder Host: deploy-sas-app-p7b.sh. " +
                            "Transport: myBMW-Tunnel (MyBMW hält BT)."
                    logSasAuth("cert_prepare_failed", mapOf("error" to "missing_sas_app_p7b"))
                    uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = msg,
                            notice = msg,
                        )
                    }
                    return@launch
                }
                if (activeLinkEncoding != LinkEncoding.TCP_ETCH) {
                    val hint =
                        "F20 SAS: myBMW-Tunnel wählen (127.0.0.1:400x). " +
                            "Direktes RFCOMM + Kit-Merge ist gesperrt — MyBMW muss den BT-Pfad halten."
                    logSasAuth(
                        "cert_field_transport_blocked",
                        mapOf(
                            "encoding" to activeLinkEncoding.name,
                            "required" to LinkEncoding.TCP_ETCH.name,
                        ),
                    )
                    uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = hint,
                            notice = hint,
                        )
                    }
                    return@launch
                }
                val strategies = security.buildVehicleCertStrategies(
                    fieldSingleContext = !security.hasExternalAppBundle(),
                ).getOrElse { error ->
                    logSasAuth(
                        "cert_prepare_failed",
                        mapOf("error" to (error.message ?: error.javaClass.simpleName).take(180)),
                    )
                    uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = error.message.orEmpty(),
                            notice = error.message ?: "Zertifikat fehlgeschlagen",
                        )
                    }
                    return@launch
                }
                logLocalCertProbes()
                val validity = security.lastGetCertificatesValidity
                if (validity["anyLeafExpired"] == "true") {
                    logSasAuth("cert_validity_warning", validity)
                    uiState.update {
                        it.copy(
                            notice = "Offline: Leaf mit NotAfter in der Vergangenheit. " +
                                "HU-Text „invalid/expired“ erklärt den Reject nicht allein über NotAfter " +
                                "(B3: gleiches APP_AUTH-Leaf, Challenge + 18/18 Verify). " +
                                "HU-Regel unbekannt. Golden-Wire: docs/archive/F20-SAS-B3-GOLDEN-WIRE.md.",
                        )
                    }
                }
                beginVehicleCertWireCampaign(current, strategies)
            } else {
                val cert = security.prepareCertificate(sweepVehicleAppNames = false).getOrElse { error ->
                    logSasAuth(
                        "cert_prepare_failed",
                        mapOf("error" to (error.message ?: error.javaClass.simpleName).take(180)),
                    )
                    uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = error.message.orEmpty(),
                            notice = error.message ?: "Zertifikat fehlgeschlagen",
                        )
                    }
                    return@launch
                }
                for (probe in security.lastCertProbes) {
                    logSasAuth("cert_probe", probe.toSemantic())
                }
                logSasAuth("cert_prepared", certDiagnostics())
                sendSingleSasCertificate(current, cert)
            }
            } catch (error: Throwable) {
                val detail = (error.message ?: error.javaClass.simpleName).take(200)
                logSasAuth("cert_prepare_failed", mapOf("error" to detail, "fatal" to "true"))
                uiState.update {
                    it.copy(
                        authPhase = AuthPhase.REJECTED,
                        authDetail = detail,
                        notice = "Anmeldung abgebrochen: $detail",
                    )
                }
            }
        }
    }

    private fun logLocalCertProbes() {
        for (probe in security.lastCertProbes) {
            logSasAuth("cert_probe", probe.toSemantic())
        }
        if (security.lastCertProbeUniformSha) {
            logSasAuth(
                "cert_probe_all_same_sha",
                mapOf(
                    "certSha256Prefix" to security.lastCertProbes.firstOrNull()?.certSha256Prefix.orEmpty(),
                    "certProbeCount" to security.lastCertProbes.size.toString(),
                ),
            )
        }
        if (security.lastGetCertificatesUniformSha) {
            logSasAuth(
                "cert_probe_uniform_getCertificates_sha",
                mapOf(
                    "certSha256Prefix" to security.lastCertProbes
                        .firstOrNull { it.strategyId == "oem_getCertificates" }
                        ?.certSha256Prefix.orEmpty(),
                ),
            )
        }
        if (security.lastLoadAppCertUniformSha) {
            logSasAuth(
                "cert_probe_uniform_loadAppCert_sha",
                mapOf(
                    "certSha256Prefix" to security.lastCertProbes
                        .firstOrNull { it.strategyId == "oem_loadAppCert" }
                        ?.certSha256Prefix.orEmpty(),
                    "note" to "loadAppCert_output_oem_candidate_not_kit_fetchBMWCerts",
                ),
            )
        }
        if (security.lastLoadAppCertProbeNote.isNotBlank()) {
            logSasAuth(
                "cert_probe_loadAppCert_missing",
                mapOf("probe" to security.lastLoadAppCertProbeNote.take(400)),
            )
        }
        security.lastMaterialCompare?.let { compare ->
            logSasAuth("cert_material_compare", compare.toSemantic())
        }
        if (security.lastGetCertificatesValidity.isNotEmpty()) {
            logSasAuth("cert_probe_validity", security.lastGetCertificatesValidity)
        }
        if (security.hasExternalAppBundle()) {
            val hasKit = security.lastCertProbes.any { it.strategyId == "kit_merge_external_app_p7b" }
            logSasAuth(
                "cert_probe_external_app",
                mapOf(
                    "sasAppPath" to security.externalAppBundlePath(),
                    "kitMergeStrategy" to hasKit.toString(),
                ),
            )
        }
    }

    private fun beginVehicleCertWireCampaign(current: ResearchLink, strategies: List<CertStrategy>) {
        val (deduped, skippedSameSha) = security.dedupeStrategiesForWire(strategies)
        if (skippedSameSha > 0) {
            logSasAuth(
                "cert_wire_deduped",
                mapOf(
                    "skippedSameSha" to skippedSameSha.toString(),
                    "wireTotalBefore" to strategies.size.toString(),
                    "wireTotalAfter" to deduped.size.toString(),
                ),
            )
        }
        val vehicleBmw = uiState.value.linkProfile == LinkProfiles.VEHICLE_BMW
        val carProberWire = activeLinkEncoding == LinkEncoding.TCP_ETCH
        val fieldKitMandatory = vehicleBmw && security.hasExternalAppBundle()
        val wirePlan = security.planWireQueuePlan(
            deduped,
            vehicleBmwWire = vehicleBmw && !carProberWire,
            carProberWire = carProberWire,
            fieldKitMandatory = fieldKitMandatory,
        )
        logSasAuth(
            "cert_wire_selection",
            mapOf(
                "requiredStrategy" to (wirePlan.requiredStrategy ?: ""),
                "selectedStrategy" to (wirePlan.selectedStrategy ?: ""),
                "selectionStatus" to wirePlan.selectionStatus,
                "wireAttempt" to wirePlan.wireAttempt.toString(),
                "fieldKitMandatory" to fieldKitMandatory.toString(),
            ),
        )
        val queue = wirePlan.strategies
        if (wirePlan.selectionStatus == "REQUIRED_MISSING" || queue.isEmpty()) {
            val msg =
                if (wirePlan.selectionStatus == "REQUIRED_MISSING") {
                    "Lokale Vorbereitung: Pflichtstrategie kit_merge_external_app_p7b fehlt " +
                        "(sas-app.p7b + getCertificates). Kein SAS-Wire — keine HU-Ablehnung."
                } else {
                    "Keine Zertifikatsstrategie für den Wire-Versuch."
                }
            logSasAuth(
                "cert_prepare_failed",
                mapOf(
                    "reason" to wirePlan.selectionStatus.ifBlank { "empty_wire_queue" },
                    "requiredStrategy" to WireQueuePlanner.REQUIRED_KIT_STRATEGY,
                ),
            )
            uiState.update {
                it.copy(
                    authPhase = AuthPhase.REJECTED,
                    authDetail = msg,
                    notice = msg,
                )
            }
            certWireActive = false
            synchronized(traffic) { wantAuth = false }
            return
        }
        if (queue.size < deduped.size) {
            logSasAuth(
                "cert_wire_one_shot",
                mapOf(
                    "wireTotalBefore" to deduped.size.toString(),
                    "wireTotalAfter" to queue.size.toString(),
                    "strategyId" to queue.firstOrNull()?.strategyId.orEmpty(),
                    "reason" to security.wireQueueOneShotReason(
                        vehicleBmwWire = vehicleBmw && !carProberWire,
                        carProberWire = carProberWire,
                        fieldKitMandatory = fieldKitMandatory,
                    ),
                    "linkProfile" to uiState.value.linkProfile,
                    "carProberWire" to carProberWire.toString(),
                    "fieldKitMandatory" to fieldKitMandatory.toString(),
                ),
            )
        }
        certWireStrategies = queue
        certWireIndex = 0
        certWireActive = true
        viewModelScope.launch(Dispatchers.IO) {
            sendCertWireProbe(current)
        }
    }

    private suspend fun sendCertWireProbe(current: ResearchLink) {
        val strategies = certWireStrategies
        if (certWireIndex >= strategies.size) {
            finishCertWireCampaignRejected("Alle ${strategies.size} Zertifikatsstrategien von der HU abgelehnt.")
            return
        }
        val strategy = strategies[certWireIndex]
        val activated = runCatching { security.activateStrategy(strategy) }
        if (activated.isFailure) {
            logSasAuth(
                "cert_wire_activate_failed",
                strategy.toSemantic(
                    mapOf("error" to activated.exceptionOrNull()?.message.orEmpty().take(160)),
                ),
            )
            certWireIndex++
            sendCertWireProbe(current)
            return
        }
        val wireMeta = strategy.toSemantic(
            mapOf(
                "wireIndex" to (certWireIndex + 1).toString(),
                "wireTotal" to strategies.size.toString(),
            ),
        )
        logSasAuth("cert_wire_probe", wireMeta)
        synchronized(traffic) {
            wantAuth = true
        }
        publishWireCert(strategy)
        val frame = SasCalls.sasCertificate(nextMessageId++, strategy.certBytes, activeLinkEncoding)
        if (!writeFrames(current, listOf(frame))) {
            finishCertWireCampaignRejected("sas_certificate konnte nicht geschrieben werden.")
            return
        }
        logSasAuth(
            "cert_sent",
            mapOf("wireCertBytes" to strategy.certByteLength.toString()) + certDiagnostics(),
        )
        uiState.update {
            it.copy(
                authDetail = "HU-Probe ${certWireIndex + 1}/${strategies.size}: " +
                    "${strategy.strategyId} (${strategy.appName})…",
            )
        }
    }

    private fun sendSingleSasCertificate(current: ResearchLink, cert: ByteArray) {
        synchronized(traffic) {
            wantAuth = true
        }
        publishWireCert(cert)
        val frame = SasCalls.sasCertificate(nextMessageId++, cert, activeLinkEncoding)
        viewModelScope.launch(Dispatchers.IO) {
            if (!writeFrames(current, listOf(frame))) {
                uiState.update {
                    it.copy(
                        authPhase = AuthPhase.REJECTED,
                        authDetail = "sas_certificate konnte nicht geschrieben werden.",
                    )
                }
                synchronized(traffic) { wantAuth = false }
                return@launch
            }
            logSasAuth(
                "cert_sent",
                mapOf("wireCertBytes" to cert.size.toString()) + certDiagnostics(),
            )
            uiState.update {
                it.copy(
                    authDetail = "Challenge von der Head Unit wird erwartet…",
                )
            }
        }
    }

    private fun wireCertHex(bytes: ByteArray): String =
        bytes.joinToString(separator = "") { b -> "%02x".format(b) }

    private fun publishWireCert(strategy: CertStrategy) {
        mergeSasMaterialFromCert(
            cert = strategy.certBytes,
            certSha256Prefix = strategy.certSha256Prefix,
            certByteLength = strategy.certByteLength,
            strategyId = strategy.strategyId,
            appNameUsed = strategy.appName,
        )
    }

    private fun publishWireCert(cert: ByteArray) {
        val active = security.activeStrategy
        mergeSasMaterialFromCert(
            cert = cert,
            certSha256Prefix = active?.certSha256Prefix
                ?: lab.idrive.console.security.sha256Prefix(cert),
            certByteLength = cert.size,
            strategyId = active?.strategyId.orEmpty(),
            appNameUsed = active?.appName.orEmpty(),
        )
    }

    private fun mergeSasMaterialFromCert(
        cert: ByteArray,
        certSha256Prefix: String,
        certByteLength: Int,
        strategyId: String,
        appNameUsed: String,
    ) {
        val reference = CertReferenceCompare.referenceBytes(getApplication<Application>().filesDir)
        val refMeta = reference?.let { CertReferenceCompare.compare(cert, it) }
        if (refMeta != null) {
            logSasAuth("cert_reference_compare", refMeta)
        }
        uiState.update {
            it.copy(
                sasMaterial = it.sasMaterial.copy(
                    certHex = wireCertHex(cert),
                    certSha256Prefix = certSha256Prefix,
                    certByteLength = certByteLength,
                    strategyId = strategyId,
                    appNameUsed = appNameUsed,
                    challengeHex = "",
                    certificateError = "",
                    signTestB3 = "",
                    signTestHu = "",
                    referenceSha256Prefix = refMeta?.get("referenceSha256Prefix").orEmpty(),
                    referenceCompare = when {
                        refMeta == null -> ""
                        refMeta["byteIdentical"] == "true" -> "BYTE_IDENTICAL"
                        else -> refMeta["materialRelationship"].orEmpty()
                    },
                ),
            )
        }
        logSasMaterialSnapshot("wire_cert_published")
        syncAuthCredentialLine()
    }

    private fun publishSasChallenge(challengeHex: String, fromHu: Boolean = false) {
        if (fromHu) {
            persistedHuChallengeHex = challengeHex
        }
        uiState.update {
            it.copy(
                sasMaterial = it.sasMaterial.copy(
                    challengeHex = challengeHex,
                    huChallengeHex = if (fromHu) challengeHex else it.sasMaterial.huChallengeHex,
                ),
            )
        }
    }

    private fun publishHuChallengeSnapshot(huChallengeHex: String) {
        if (huChallengeHex.isBlank()) return
        uiState.update {
            it.copy(sasMaterial = it.sasMaterial.copy(huChallengeHex = huChallengeHex))
        }
    }

    private fun publishSasCertError(message: String) {
        uiState.update {
            it.copy(sasMaterial = it.sasMaterial.copy(certificateError = message.take(200)))
        }
    }

    private fun finishCertWireCampaignRejected(detail: String) {
        certWireActive = false
        synchronized(traffic) { wantAuth = false }
        logSasAuth(
            "cert_wire_exhausted",
            mapOf(
                "wireTotal" to certWireStrategies.size.toString(),
                "certificateError" to detail.take(180),
            ),
        )
        uiState.update {
            it.copy(
                authPhase = AuthPhase.REJECTED,
                authDetail = detail,
                notice = "SAS abgelehnt: $detail",
            )
        }
    }

    private fun scheduleNextCertWireProbe() {
        val target = link ?: run {
            finishCertWireCampaignRejected("Verbindung verloren während Zertifikats-Sweep.")
            return
        }
        certWireIndex++
        viewModelScope.launch(Dispatchers.IO) {
            val delayMs = if (uiState.value.linkProfile == LinkProfiles.VEHICLE_BMW) 2_500L else 350L
            delay(delayMs)
            if (!certWireActive) {
                return@launch
            }
            sendCertWireProbe(target)
        }
    }

    private suspend fun sendTunnelEtchPing() {
        val current = link ?: return
        if (activeLinkEncoding != LinkEncoding.TCP_ETCH) {
            return
        }
        val frame = synchronized(traffic) {
            SasCalls.rhmiGetCapabilities(nextMessageId++, activeLinkEncoding)
        }
        current.capture.labDiag(
            linkedMapOf(
                "step" to "tunnel_etch_ping",
                "method" to "rhmi_getCapabilities",
            ),
        )
        if (writeFrames(current, listOf(frame))) {
            uiState.update {
                it.copy(
                    notice = "TCP-Tunnel offen — rhmi_getCapabilities (Etch-Ping) gesendet. " +
                        "HU-Antwort ohne Capability-Map vor Anmelden ist erwartbar (z. B. param handle invalid). " +
                        "Als Nächstes **Anmelden** (sas-app.p7b smartthings + Kit-Merge).",
                )
            }
        } else {
            uiState.update {
                it.copy(notice = "TCP-Tunnel offen, aber Etch-Ping konnte nicht geschrieben werden.")
            }
        }
    }

    fun fetchCapabilities() {
        val current = link
        if (current == null || uiState.value.phase != LinkPhase.CONNECTED) {
            uiState.update { it.copy(notice = "Capabilities erst bei offener Verbindung.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            requestCapabilitiesWithRetry("manual")
        }
    }

    private suspend fun requestCapabilitiesWithRetry(trigger: String) {
        val attempts = listOf(0L, 450L, 1_200L)
        for ((index, backoffMs) in attempts.withIndex()) {
            if (backoffMs > 0) {
                kotlinx.coroutines.delay(backoffMs)
            }
            if (uiState.value.authPhase != AuthPhase.AUTHENTICATED ||
                uiState.value.phase != LinkPhase.CONNECTED
            ) {
                return
            }
            if (requestCapabilitiesInternal(trigger, index + 1, attempts.size)) {
                return
            }
        }
        uiState.update {
            it.copy(
                notice = "rhmi_getCapabilities nach $trigger nicht gesendet (Socket-Schreiben) — " +
                    "erneut Verbinden oder Register/Capabilities manuell.",
            )
        }
    }

    private suspend fun requestCapabilitiesInternal(
        trigger: String,
        attempt: Int,
        attemptTotal: Int,
    ): Boolean {
        val current = link ?: return false
        if (uiState.value.phase != LinkPhase.CONNECTED) {
            return false
        }
        val frame = synchronized(traffic) {
            SasCalls.rhmiGetCapabilities(nextMessageId++, activeLinkEncoding)
        }
        if (!writeFrames(current, listOf(frame))) {
            link?.capture?.labDiag(
                linkedMapOf(
                    "step" to "auto_capabilities_write_failed",
                    "trigger" to trigger,
                    "attempt" to attempt.toString(),
                    "attemptTotal" to attemptTotal.toString(),
                ),
            )
            return false
        }
        uiState.update {
            it.copy(
                notice = "rhmi_getCapabilities gesendet ($trigger, Versuch $attempt/$attemptTotal).",
            )
        }
        return true
    }

    fun offerMenu() {
        val current = link
        if (current == null || uiState.value.phase != LinkPhase.CONNECTED) {
            uiState.update {
                it.copy(notice = "Menüdaten gehen erst raus, wenn der Socket offen ist. Am F20 zuerst Anmelden.")
            }
            return
        }
        if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
            uiState.update {
                it.copy(notice = "Menü erst nach erfolgreicher Anmeldung (Status AUTHENTICATED).")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val outbound = synchronized(traffic) {
                val handle = amHandle
                if (handle == null) {
                    wantMenu = true
                    Outbound(listOf(MenuCalls.amCreate(nextMessageId++, activeLinkEncoding)), waiting = true)
                } else {
                    wantMenu = false
                    Outbound(menuFrames(handle), waiting = false)
                }
            }
            if (!writeFrames(current, outbound.frames)) {
                uiState.update { it.copy(notice = "Die Menüdaten konnten nicht geschrieben werden.") }
                return@launch
            }
            uiState.update {
                it.copy(
                    notice = if (outbound.waiting) {
                        "am_create ist gesendet. Die Registrierung wartet auf den Handle in _result_am_create."
                    } else {
                        menuSentNotice()
                    },
                )
            }
        }
    }

    fun installRhmiLab() {
        val current = link
        if (current == null || uiState.value.phase != LinkPhase.CONNECTED) {
            uiState.update { it.copy(notice = "RHMI Shell erst bei offener Verbindung.") }
            return
        }
        if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
            uiState.update {
                it.copy(notice = "RHMI Shell erst nach AUTHENTICATED (Anmelden unter Verbindung).")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            labLogoPng = labLogoPng ?: loadLabLogoPng()
            synchronized(traffic) {
                wantRhmi = true
                wantLabRhmiSurface = true
                labRhmiReady = false
                rhmiHandle = null
            }
            val frame = synchronized(traffic) {
                RhmiCalls.rhmiCreate(nextMessageId++, activeLinkEncoding)
            }
            if (writeFrames(current, listOf(frame))) {
                current.capture.labDiag(
                    linkedMapOf(
                        "step" to "rhmi_lab_create",
                        "appId" to RhmiCalls.LAB_APP_ID,
                    ),
                )
                uiState.update {
                    it.copy(notice = "rhmi_create gesendet — warte auf Handle, dann DESCRIPTION + initialize.")
                }
            }
        }
    }

    fun readRegisters() {
        val current = link
        if (current == null || uiState.value.phase != LinkPhase.CONNECTED) {
            uiState.update {
                it.copy(notice = "Register gehen erst raus, wenn der Socket offen ist. Am F20 zuerst Anmelden.")
            }
            return
        }
        if (uiState.value.authPhase != AuthPhase.AUTHENTICATED) {
            uiState.update {
                it.copy(notice = "Register erst nach erfolgreicher Anmeldung (Status AUTHENTICATED).")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val outbound = synchronized(traffic) {
                val handle = cdsHandle
                if (handle == null) {
                    wantRegisters = true
                    Outbound(listOf(MenuCalls.cdsCreate(nextMessageId++, activeLinkEncoding)), waiting = true)
                } else {
                    wantRegisters = false
                    Outbound(emptyList(), waiting = false)
                }
            }
            if (outbound.waiting) {
                if (!writeFrames(current, outbound.frames)) {
                    uiState.update { it.copy(notice = "Die Registeranfrage konnte nicht geschrieben werden.") }
                } else {
                    uiState.update {
                        it.copy(notice = "cds_create ist gesendet. Die Abfrage wartet auf den Handle in _result_cds_create.")
                    }
                }
            } else {
                val handle = cdsHandle ?: return@launch
                val count = registerNames().size
                if (writeRegisterSubscriptionsBatched(current, handle)) {
                    uiState.update {
                        it.copy(notice = "CDS-Subscribe für $count Properties (Kit-Katalog) ist raus — Werte unter Tab Daten.")
                    }
                } else {
                    uiState.update { it.copy(notice = "Die Registeranfragen konnten nicht vollständig geschrieben werden.") }
                }
            }
        }
    }

    fun disconnect() {
        val active = link != null || linkJob?.isActive == true
        autoAuthJob?.cancel()
        autoAuthJob = null
        autoLiveDataJob?.cancel()
        autoLiveDataJob = null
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
                uiState.update { it.copy(notice = "Gespeichert.") }
            } catch (error: Exception) {
                uiState.update { it.copy(notice = error.message ?: "Speichern fehlgeschlagen") }
            }
        }
    }

    fun testServer() = transfer { channel ->
        channel.ensureDrop()
        "SSH steht. Ablage idrive-lab/inbox ist bereit."
    }

    fun uploadSession(sessionId: String) = transfer { channel ->
        val now = Instant.now()
        liveRecording?.takeIf { it.sessionId == sessionId }?.close(now)
        store.finalizeForUpload(sessionId, now)
        channel.putTree(LabPaths.inbox(sessionId), store.location(sessionId), store.relativeFiles(sessionId))
        refreshSessions()
        "Session $sessionId liegt in idrive-lab/inbox (Manifest complete)."
    }

    fun fetchSasAppP7b() = transfer { channel ->
        pullAndInstallSasAppP7b(channel).also { refreshSettingsSnapshot() }
    }

    fun fetchUpdate() = transfer { channel ->
        val app = getApplication<Application>()
        val sasNote = pullAndInstallSasAppP7b(channel)
        val destination = File(app.cacheDir, "updates/iDriveLab-debug.apk")
        try {
            channel.fetch(LabPaths.APK, destination)
        } catch (error: com.jcraft.jsch.SftpException) {
            if (error.missingFile()) {
                return@transfer "Auf dem Server liegt keine iDriveLab-debug.apk in idrive-lab/dist. $sasNote"
            }
            throw error
        }
        val remoteVersion = readRemoteApkVersionLabel(channel, destination)
        ApkInstall.start(app, destination)
        refreshSettingsSnapshot()
        "Server-APK: $remoteVersion — Installationsdialog gestartet. " +
            "Host-Zeile „Version“ zeigt erst **nach** Installation die neue Nummer " +
            "(vorher weiter ${BuildConfig.VERSION_NAME}). $sasNote"
    }

    private fun readRemoteApkVersionLabel(
        channel: com.jcraft.jsch.ChannelSftp,
        cachedApk: File,
    ): String {
        val fromTxt = runCatching {
            channel.get(LabPaths.APK_VERSION_TXT).use { stream ->
                String(stream.readBytes()).trim().take(40)
            }
        }.getOrNull()
        if (!fromTxt.isNullOrBlank()) {
            return fromTxt
        }
        val app = getApplication<Application>()
        val info = app.packageManager.getPackageArchiveInfo(
            cachedApk.absolutePath,
            0,
        )
        return if (info != null) {
            "${info.versionName ?: "?"} (${info.longVersionCode})"
        } else {
            "iDriveLab-debug.apk (${cachedApk.length()} B)"
        }
    }

    private fun pullAndInstallSasAppP7b(channel: com.jcraft.jsch.ChannelSftp): String {
        val app = getApplication<Application>()
        val p7bCache = File(app.cacheDir, "updates/sas-app.p7b.download")
        val pulled = channel.fetchFirstExisting(
            listOf(LabPaths.SAS_APP_P7B, LabPaths.SAS_APP_SMARTTHINGS_P7B),
            p7bCache,
        )
        if (pulled != null) {
            return security.installSasAppP7bFrom(p7bCache).fold(
                onSuccess = { bytes -> "sas-app.p7b von $pulled ($bytes B)." },
                onFailure = { err -> "sas-app.p7b Download OK, Speichern fehlgeschlagen: ${err.message}" },
            )
        }
        return security.ensureBundledSasAppIfMissing().fold(
            onSuccess = { detail -> "sas-app.p7b ($detail)." },
            onFailure = {
                "sas-app.p7b fehlt (SFTP idrive-lab/dist + APK-Asset). Host: dist befüllen und APK neu bauen."
            },
        )
    }

    fun fetchAaidriveLabUpdate() = transfer { channel ->
        val destination = File(getApplication<Application>().cacheDir, "updates/AAIdrive-labdbg-debug.apk")
        try {
            channel.fetch(LabPaths.AAIDRIVE_LAB_APK, destination)
        } catch (error: com.jcraft.jsch.SftpException) {
            if (error.missingFile()) {
                return@transfer "Auf dem Server fehlt ${LabPaths.AAIDRIVE_LAB_APK}. Am Host: AAIdrive/scripts/publish-lab-apk.sh"
            }
            throw error
        }
        ApkInstall.start(getApplication(), destination)
    }

    fun uploadStatus() = transfer { channel ->
        refreshSessions()
        channel.ensureDrop()
        val now = Instant.now()
        val remote = LabPaths.statusFile(statusStamp(now))
        channel.putText(remote, buildStatusReport(now))
        "Status liegt unter $remote."
    }

    fun fetchProbe() = transfer { channel ->
        val temporary = File(probeFile.parentFile, "probe.json.part")
        try {
            channel.fetch(LabPaths.PROBE, temporary)
        } catch (error: com.jcraft.jsch.SftpException) {
            temporary.delete()
            if (error.missingFile()) {
                return@transfer "Keine probe.json auf dem Server. Die eingebauten Zeilen bleiben."
            }
            throw error
        }
        val plan = try {
            ProbePlan.parse(temporary.readText()).also { loaded ->
                loaded.requireCompatible(BuildConfig.VERSION_NAME)
            }
        } catch (error: Exception) {
            temporary.delete()
            throw IllegalArgumentException(error.message ?: "probe.json ist ungültig")
        }
        if (!temporary.renameTo(probeFile)) {
            probeFile.writeText(temporary.readText())
            temporary.delete()
        }
        probe = plan
        uiState.update { state ->
            if (state.registers.any { it.reading.isNotEmpty() }) {
                state
            } else {
                state.copy(registers = registerRows())
            }
        }
        val title = plan.label.ifBlank { "Ablauf" }
        val lines = if (plan.lines.isEmpty()) "eingebaute Zeilen" else "${plan.lines.size} Zeilen"
        val registers = if (plan.registers.isEmpty()) "eingebaute Register" else plan.registers.joinToString(", ")
        "$title geladen: $lines, Register $registers."
    }

    fun fetchProbeF20Lab() = transfer { channel ->
        val temporary = File(probeFile.parentFile, "probe.json.part")
        try {
            channel.fetch(LabPaths.PROBE_F20_LAB, temporary)
        } catch (error: com.jcraft.jsch.SftpException) {
            temporary.delete()
            if (error.missingFile()) {
                return@transfer "Keine probe-f20-lab.json auf dem Server. Katalog: docs/examples/cds-property-catalog.json (264 Kit-Properties)."
            }
            throw error
        }
        val plan = try {
            ProbePlan.parse(temporary.readText()).also { loaded ->
                loaded.requireCompatible(BuildConfig.VERSION_NAME)
            }
        } catch (error: Exception) {
            temporary.delete()
            throw IllegalArgumentException(error.message ?: "probe-f20-lab.json ist ungültig")
        }
        if (!temporary.renameTo(probeFile)) {
            probeFile.writeText(temporary.readText())
            temporary.delete()
        }
        probe = plan
        uiState.update { state ->
            state.copy(
                registers = if (state.registers.any { it.reading.isNotEmpty() }) {
                    state.registers
                } else {
                    registerRows()
                },
            )
        }
        refreshSettingsSnapshot()
        val title = plan.label.ifBlank { "F20-Labor" }
        "$title geladen: ${plan.registers.size} CDS-Properties (Kit/AAIdrive, ohne VIN)."
    }

    private fun transfer(block: (com.jcraft.jsch.ChannelSftp) -> String) {
        if (transfer?.isActive == true) {
            uiState.update { it.copy(notice = "Es läuft schon eine Übertragung.") }
            return
        }
        transfer = viewModelScope.launch(Dispatchers.IO) {
            val config = settings.read()
            if (config.host.isBlank() || config.username.isBlank() || !config.hasPassword) {
                uiState.update { it.copy(notice = "Zuerst Host, Benutzer und Passwort speichern.") }
                return@launch
            }
            val password = runCatching { settings.password() }.getOrElse { error ->
                uiState.update { it.copy(notice = error.message ?: "Passwort nicht lesbar") }
                return@launch
            }
            try {
                val notice = sftp.use(
                    ResearchSftp.Endpoint(config.host, config.port, config.username, password),
                    block,
                )
                uiState.update { it.copy(notice = notice) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                uiState.update { it.copy(notice = sshNotice(error)) }
            } finally {
                password.fill('\u0000')
            }
        }
    }

    private fun statusStamp(now: Instant): String {
        return STATUS_STAMP.format(now.atOffset(ZoneOffset.UTC))
    }

    private fun buildStatusReport(now: Instant): String {
        val state = uiState.value
        val settings = settings.read()
        val socketActive = linkJob?.isActive == true && link != null
        val zone = ZoneId.systemDefault()
        val report = AppStatusReport(
            capturedAt = now.toString(),
            capturedAtLocal = now.atZone(zone).toString(),
            timeZoneId = zone.id,
            app = AppStatusApp(
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                manufacturer = android.os.Build.MANUFACTURER,
                model = android.os.Build.MODEL,
                sdkInt = android.os.Build.VERSION.SDK_INT,
            ),
            link = AppStatusLink(
                phase = state.phase.name,
                socketActive = socketActive,
                btAclUp = state.btAclUp,
                bclHandshake = state.phase == LinkPhase.CONNECTED,
                peerName = state.peer?.name.orEmpty(),
                peerAddress = state.peer?.address.orEmpty(),
                viaChannel = state.peer?.viaChannel ?: true,
                lastEvent = state.lastEvent,
                authPhase = state.authPhase.name,
                authDetail = state.authDetail,
                sasTrace = security.lastDiagnostics?.traceLine().orEmpty(),
                registerSummary = state.registers.map { row ->
                    AppStatusRegister(row.name, row.outcome, row.reading)
                },
            ),
            probe = AppStatusProbe(
                filePresent = probeFile.isFile,
                label = probe.label,
                minAppVersion = probe.minAppVersion.orEmpty(),
                customLines = probe.lines.isNotEmpty(),
                customRegisters = probe.registers.isNotEmpty(),
            ),
            server = AppStatusServer(
                host = settings.host,
                port = settings.port,
                username = settings.username,
                passwordSaved = settings.hasPassword,
            ),
            oemPackages = security.installedOemPackages(),
            sasSecretsSummary = security.secretsOperatorSummary(),
            notice = state.notice,
            liveTail = state.live.takeLast(40),
            sessions = state.sessions.map { summary ->
                AppStatusSession(
                    sessionId = summary.sessionId,
                    state = summary.state,
                    startedAt = summary.startedAt,
                    bluetooth = summary.bluetooth,
                    rfcomm = summary.rfcomm,
                    bcl = summary.bcl,
                    etch = summary.etch,
                    eventCount = summary.eventCount,
                    unknownCount = summary.unknownCount,
                    capabilityEntries = summary.capabilityEntries,
                )
            },
        )
        return AppStatusReports.encode(report)
    }

    private fun ensureBundledProbe() {
        if (probeFile.isFile) {
            return
        }
        runCatching {
            getApplication<Application>().assets.open("probe-f20-lab.json").use { input ->
                probeFile.parentFile?.mkdirs()
                probeFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun loadProbe() {
        ensureBundledProbe()
        probe = if (!probeFile.isFile) {
            ProbePlan.EMPTY
        } else {
            runCatching {
                ProbePlan.parse(probeFile.readText()).also { loaded ->
                    loaded.requireCompatible(BuildConfig.VERSION_NAME)
                }
            }.getOrDefault(ProbePlan.EMPTY)
        }
    }

    private fun menuLines(): List<Pair<Int, String>> {
        return when {
            probe.lines.isNotEmpty() -> probe.lines
            wantLabRhmiSurface -> LabRhmiMenu.AM_LINES
            else -> MenuCalls.LINES
        }
    }

    private fun cdsEffectiveProbe(): ProbePlan {
        if (uiState.value.linkProfile != LinkProfiles.VEHICLE_BMW) {
            return probe
        }
        if (probe.cdsUseFullCatalog) {
            return probe
        }
        val simProbeOnVehicle = probe.label.contains("iDriveSim", ignoreCase = true) ||
            (
                probe.registers.size <= KnownRegisters.READ.size &&
                    probe.registers.isNotEmpty() &&
                    KnownRegisters.READ.all { reg -> probe.registers.contains(reg.name) }
                )
        if (!simProbeOnVehicle) {
            return probe
        }
        return bundledF20ProbePlan ?: loadBundledF20ProbePlan().also { bundledF20ProbePlan = it }
    }

    private fun loadBundledF20ProbePlan(): ProbePlan {
        return runCatching {
            getApplication<Application>().assets.open("probe-f20-lab.json").use { input ->
                ProbePlan.parse(input.reader().readText())
            }
        }.getOrDefault(ProbePlan.EMPTY)
    }

    private fun logCdsProbeOverlayIfAny(trigger: String) {
        val effective = cdsEffectiveProbe()
        if (!effective.cdsUseFullCatalog && effective.registers.size <= probe.registers.size) {
            return
        }
        link?.capture?.labDiag(
            linkedMapOf(
                "step" to "cds_probe_f20_lab_overlay",
                "trigger" to trigger,
                "probeLabel" to probe.label,
                "overlayLabel" to effective.label,
                "registerCount" to effective.registers.size.toString(),
            ),
        )
        uiState.update {
            it.copy(
                notice = "F20: CDS nutzt Labor-Katalog (${effective.registers.size} Register) — " +
                    "Probe auf dem Gerät ist noch „${probe.label.ifBlank { "?" }}“. " +
                    "Optional: Einstellungen → F20-Labor-Probe holen.",
            )
        }
    }

    private fun registerNames(): List<String> {
        val effective = cdsEffectiveProbe()
        return effective.registers.ifEmpty { KnownRegisters.READ.map { it.name } }
    }

    private fun registerRows(): List<RegisterRow> {
        return registerNames().map { RegisterRow(it, CdsOutcome.UNKNOWN, "") }
    }

    private fun sshNotice(error: Exception): String {
        val message = error.message ?: error.javaClass.simpleName
        return when {
            message.contains("Auth fail", ignoreCase = true) -> "SSH hat Benutzer oder Passwort abgelehnt."
            message.contains("HostKey", ignoreCase = true) -> "Host-Schlüssel wurde abgelehnt."
            message.contains("timeout", ignoreCase = true) -> "SSH hat nicht geantwortet."
            else -> message
        }
    }

    override fun onCleared() {
        carAccessory.stop()
        stopScan()
        watchdogJob?.cancel()
        link?.close()
        linkJob?.cancel()
        finalizeDeskJournalSession("viewmodel_cleared")
        security.release()
        CaptureForegroundService.stop(getApplication())
        super.onCleared()
    }

    private fun logSasAuth(step: String, extra: Map<String, String> = emptyMap()) {
        val semantic = linkedMapOf<String, String>()
        semantic.putAll(security.lastDiagnostics?.toSemantic(step) ?: mapOf("step" to step))
        sasAttemptId?.let { semantic["attemptId"] = it }
        semantic.putAll(extra)
        if (!semantic.containsKey("step")) {
            semantic["step"] = step
        }
        runCatching { sasAuthCapture().sasAuth(semantic) }
    }

    private fun sasAuthCapture(): CapturePipeline {
        link?.capture?.let { return it }
        synchronized(sasJournalLock) {
            deskJournalCapture?.let { return it }
            deskJournalRecording?.let { existing ->
                return CapturePipeline(existing).also { deskJournalCapture = it }
            }
            val created = store.create(
                NewSession(
                    phone = PhoneInfo(
                        manufacturer = android.os.Build.MANUFACTURER,
                        model = android.os.Build.MODEL,
                        sdkInt = android.os.Build.VERSION.SDK_INT,
                    ),
                    bluetooth = BluetoothEndpoint(
                        name = "desk-sas-journal",
                        address = "00:00:00:00:00:00",
                    ),
                    appVersion = BuildConfig.VERSION_NAME,
                    startedAt = Instant.now(),
                ),
            )
            deskJournalRecording = created
            val pipeline = CapturePipeline(created)
            deskJournalCapture = pipeline
            pipeline.bluetoothConnected("desk-sas-journal", "00:00:00:00:00:00")
            pipeline.sasAuth(
                mapOf(
                    "step" to "desk_journal_opened",
                    "note" to "LOCAL SAS_AUTH without RFCOMM; upload this session to analyze desk tests.",
                ),
            )
            viewModelScope.launch(Dispatchers.IO) { refreshSessions() }
            return pipeline
        }
    }

    private fun finalizeDeskJournalSession(reason: String) {
        synchronized(sasJournalLock) {
            deskJournalCapture?.close(reason)
            deskJournalCapture = null
            deskJournalRecording?.close(Instant.now())
            deskJournalRecording = null
        }
    }

    private fun logSasMaterialSnapshot(trigger: String) {
        val material = uiState.value.sasMaterial
        val fields = linkedMapOf(
            "trigger" to trigger,
            "certHex" to material.certHex,
            "certByteLength" to material.certByteLength.takeIf { it > 0 }?.toString().orEmpty(),
            "certSha256Prefix" to material.certSha256Prefix,
            "strategyId" to material.strategyId,
            "appNameUsed" to material.appNameUsed,
            "challengeHex" to material.challengeHex,
            "huChallengeHex" to material.huChallengeHex,
            "signTestB3" to material.signTestB3,
            "signTestHu" to material.signTestHu,
            "signResponseB3Hex" to material.signResponseB3Hex,
            "signResponseHuHex" to material.signResponseHuHex,
            "referenceCompare" to material.referenceCompare,
            "referenceSha256Prefix" to material.referenceSha256Prefix,
            "certificateError" to material.certificateError,
        ).filterValues { it.isNotBlank() }
        if (fields.size <= 1) {
            return
        }
        logSasAuth("sas_material_snapshot", fields)
    }

    private fun certDiagnostics(): Map<String, String> {
        val diag = security.lastDiagnostics?.toSemantic("context") ?: return emptyMap()
        val withStrategy = if (security.activeStrategy != null) {
            diag + mapOf("strategyId" to security.activeStrategy!!.strategyId)
        } else {
            diag
        }
        return withStrategy.filterKeys { key ->
            key in setOf(
                "certSource",
                "certByteLength",
                "certSha256Prefix",
                "oemPackage",
                "appNameUsed",
                "clientPackage",
                "contextAttempts",
                "strategyId",
            )
        }
    }

    private fun maybeFinishSas(event: SessionEventRecord) {
        if (event.direction != Direction.HU_TO_PHONE) {
            return
        }
        when (event.name) {
            "_result_sas_certificate" -> {
                val waiting = synchronized(traffic) { wantAuth }
                if (!waiting) {
                    return
                }
                val strategyMeta = security.activeStrategy?.toSemantic() ?: emptyMap()
                logSasAuth(
                    "hu_certificate_result",
                    event.semantic + strategyMeta,
                )
                val challengeHex = event.semantic["challengeHex"]
                if (challengeHex == null || event.semantic["authOutcome"] != "challenge") {
                    val detail = event.semantic["certificateError"]
                        ?: "Head Unit hat das Zertifikat abgelehnt (keine 16-Byte-Challenge)."
                    logSasAuth(
                        "cert_rejected",
                        mapOf("certificateError" to detail.take(180)) + strategyMeta,
                    )
                    publishSasCertError(detail)
                    if (certWireActive) {
                        synchronized(traffic) { wantAuth = false }
                        val rateLimited = detail.contains("too many login", ignoreCase = true)
                        val invalidCert = detail.contains("invalid or expired", ignoreCase = true)
                        val vehicleBmw = uiState.value.linkProfile == LinkProfiles.VEHICLE_BMW
                        if (rateLimited || invalidCert || vehicleBmw) {
                            val reason = when {
                                rateLimited -> "HU Rate-Limit — Sweep gestoppt."
                                invalidCert -> "Zertifikat abgelehnt — kein zweiter Wire-Versuch (Cooldown)."
                                else -> "F20: ein Wire-Versuch pro Anmelden."
                            }
                            finishCertWireCampaignRejected("$reason $detail")
                        } else {
                            scheduleNextCertWireProbe()
                        }
                        return
                    }
                    synchronized(traffic) { wantAuth = false }
                    publishSasCertError(detail)
                    uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = detail,
                            notice = "SAS abgelehnt: $detail",
                        )
                    }
                    return
                }
                certWireActive = false
                val pending = challengeHex
                publishSasChallenge(pending, fromHu = true)
                logSasMaterialSnapshot("hu_challenge_received")
                val challengeBytes = hexToBytes(pending).getOrNull()
                logSasAuth(
                    "challenge_received",
                    event.semantic.filterKeys { it in setOf("challengeHex", "challengeLength", "resultKind") } +
                        strategyMeta +
                        if (challengeBytes != null) {
                            mapOf("challengeSha256Prefix" to lab.idrive.console.security.sha256Prefix(challengeBytes))
                        } else {
                            emptyMap()
                        },
                )
                val target = link ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    uiState.update {
                        it.copy(authPhase = AuthPhase.SIGNING, authDetail = "myBMW signiert die Challenge…")
                    }
                    logSasAuth("signing", mapOf("challengeHex" to pending))
                    val challenge = hexToBytes(pending).getOrElse { error ->
                        uiState.update {
                            it.copy(
                                authPhase = AuthPhase.REJECTED,
                                authDetail = error.message.orEmpty(),
                            )
                        }
                        synchronized(traffic) { wantAuth = false }
                        return@launch
                    }
                    val signature = security.signChallenge(challenge).getOrElse { error ->
                        logSasAuth(
                            "sign_failed",
                            mapOf("error" to (error.message ?: error.javaClass.simpleName).take(180)),
                        )
                        uiState.update {
                            it.copy(
                                authPhase = AuthPhase.REJECTED,
                                authDetail = error.message.orEmpty(),
                                notice = error.message ?: "Signatur fehlgeschlagen",
                            )
                        }
                        synchronized(traffic) { wantAuth = false }
                        return@launch
                    }
                    val responseHex = signature.joinToString("") { byte -> "%02x".format(byte) }
                    logSasAuth(
                        "signed",
                        certDiagnostics() +
                            mapOf(
                                "responseByteLength" to signature.size.toString(),
                                "responseSha256Prefix" to
                                    lab.idrive.console.security.sha256Prefix(signature),
                                "responseHex" to responseHex,
                            ),
                    )
                    val login = synchronized(traffic) {
                        wantAuth = false
                        SasCalls.sasLogin(nextMessageId++, signature, activeLinkEncoding)
                    }
                    if (!writeFrames(target, listOf(login))) {
                        uiState.update {
                            it.copy(
                                authPhase = AuthPhase.REJECTED,
                                authDetail = "sas_login konnte nicht geschrieben werden.",
                            )
                        }
                        logSasAuth("login_write_failed")
                        return@launch
                    }
                    synchronized(traffic) { pendingLoginResponse = true }
                    logSasAuth("login_sent", certDiagnostics())
                    uiState.update {
                        it.copy(authDetail = "Login gesendet. Antwort der Head Unit wird erwartet…")
                    }
                }
            }
            "_result_sas_login" -> {
                val awaitingLogin = synchronized(traffic) { pendingLoginResponse }
                if (!awaitingLogin) {
                    logSasAuth(
                        "hu_login_result_orphan",
                        event.semantic + mapOf("loginOutcome" to "UNASSIGNED"),
                    )
                    return
                }
                synchronized(traffic) { pendingLoginResponse = false }
                val outcome = event.semantic["authOutcome"] ?: "unknown"
                logSasAuth(
                    "hu_login_result",
                    event.semantic + mapOf("loginOutcome" to outcome),
                )
                when (outcome) {
                    "accepted" -> {
                        uiState.update {
                            it.copy(
                                authPhase = AuthPhase.AUTHENTICATED,
                                authDetail = "Head Unit hat sas_login angenommen.",
                                notice = "Anmeldung steht. Auto-Daten / Menü / Register folgen.",
                            )
                        }
                        scheduleAutoLiveDataIfEnabled("sas_accepted")
                    }
                    "rejected" -> uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = event.semantic["exceptionText"]
                                ?: "Head Unit hat sas_login abgelehnt.",
                        )
                    }
                    else -> uiState.update {
                        it.copy(
                            authPhase = AuthPhase.REJECTED,
                            authDetail = "Login-Antwort nicht eindeutig ($outcome).",
                            notice = "HU-Login ungeklärt — nicht als Erfolg gewertet.",
                        )
                    }
                }
            }
            "SecurityException" -> {
                if (event.semantic["authOutcome"] == "rejected") {
                    logSasAuth("hu_security_exception", event.semantic)
                    uiState.update { state ->
                        if (state.authPhase == AuthPhase.SIGNING ||
                            state.authPhase == AuthPhase.CERT_SENT
                        ) {
                            state.copy(
                                authPhase = AuthPhase.REJECTED,
                                authDetail = event.semantic["exceptionText"]
                                    ?: "BMWRemoting.SecurityException von der Head Unit.",
                            )
                        } else {
                            state
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handleBclSideEffects(event: SessionEventRecord) {
        if (activeLinkEncoding == LinkEncoding.TCP_ETCH) {
            return
        }
        if (event.direction == Direction.HU_TO_PHONE && event.name == "HANDSHAKE") {
            val start = synchronized(traffic) {
                if (huHandshakeSeen) {
                    false
                } else {
                    huHandshakeSeen = true
                    true
                }
            }
            if (start) {
                val target = link
                viewModelScope.launch(Dispatchers.IO) {
                    val frames = BclPhoneBootstrap.framesAfterHeadUnitHandshake()
                    if (target != null && writeFrames(target, frames, requireBootstrap = false)) {
                        synchronized(traffic) { bclBootstrapDone = true }
                        startWatchdog(target)
                        uiState.update {
                            it.copy(
                                notice = "BCL steht (Phone-HS, SELECT_PROTO, OPEN 4004/5001, Watchdog). " +
                                    "Jetzt anmelden.",
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startWatchdog(target: ResearchLink) {
        if (activeLinkEncoding == LinkEncoding.TCP_ETCH) {
            return
        }
        watchdogJob?.cancel()
        watchdogJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(BclPhoneBootstrap.WATCHDOG_INTERVAL_MS)
                if (!synchronized(traffic) { bclBootstrapDone }) {
                    continue
                }
                target.send(BclPhoneBootstrap.watchdogPingFrame())
            }
        }
    }

    private fun hexToBytes(text: String): Result<ByteArray> = runCatching {
        var clean = text.trim().replace(" ", "")
        if (clean.startsWith("0x", ignoreCase = true)) {
            clean = clean.drop(2)
        }
        require(clean.length == 32) {
            "Challenge-Hex ungültig (${clean.length} Zeichen, erwartet 32): $text"
        }
        require(clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            "Challenge-Hex enthält ungültige Zeichen: $text"
        }
        ByteArray(16) { index ->
            clean.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    private fun followUp(event: SessionEventRecord): List<ByteArray> {
        if (event.direction != Direction.HU_TO_PHONE) {
            return emptyList()
        }
        return synchronized(traffic) {
            when (event.name) {
                "_result_am_create" -> {
                    event.semantic["result"]?.toIntOrNull()?.let { amHandle = it }
                    val handle = amHandle
                    if (wantMenu && handle != null) {
                        wantMenu = false
                        menuFrames(handle)
                    } else {
                        emptyList()
                    }
                }
                "_result_cds_create" -> {
                    event.semantic["result"]?.toIntOrNull()?.let { cdsHandle = it }
                    val handle = cdsHandle
                    if (wantRegisters && handle != null) {
                        wantRegisters = false
                        pendingRegisterSubscribeHandle = handle
                    }
                    emptyList()
                }
                "_result_rhmi_create", "_result_rhmi_create_version" -> {
                    event.semantic["result"]?.toIntOrNull()?.let { rhmiHandle = it }
                    val handle = rhmiHandle
                    if ((wantRhmi || wantLabRhmiSurface) && handle != null) {
                        wantRhmi = false
                        rhmiDescriptionFrames(handle)
                    } else {
                        emptyList()
                    }
                }
                "_result_rhmi_setResource" -> {
                    val handle = rhmiHandle
                    if (handle == null || (!wantLabRhmiSurface && !wantRhmi)) {
                        emptyList()
                    } else if (!event.semantic["exceptionText"].isNullOrBlank()) {
                        if (wantLabRhmiSurface && !labRhmiUseMinimalDescription) {
                            labRhmiUseMinimalDescription = true
                            labRhmiMinimalShell = true
                            logRhmiDiag(
                                mapOf(
                                    "step" to "rhmi_description_fallback",
                                    "asset" to "lab/rhmi_minimal_description.xml",
                                    "exceptionText" to event.semantic["exceptionText"].orEmpty(),
                                ),
                            )
                            rhmiDescriptionFrames(handle)
                        } else {
                            emptyList()
                        }
                    } else {
                        rhmiInitializeFrames(handle)
                    }
                }
                "_result_rhmi_initialize" -> {
                    if (!event.semantic["exceptionText"].isNullOrBlank()) {
                        labRhmiReady = false
                        emptyList()
                    } else {
                        val handle = rhmiHandle
                        if (handle != null && wantLabRhmiSurface) {
                            labRhmiReady = true
                            if (labRhmiMinimalShell) {
                                listOf(
                                    RhmiCalls.rhmiSetDataString(
                                        nextMessageId++,
                                        handle,
                                        444,
                                        "iDriveLab (minimal RHMI)",
                                        activeLinkEncoding,
                                    ),
                                )
                            } else {
                                labRhmiContentFrames(handle)
                            }
                        } else {
                            emptyList()
                        }
                    }
                }
                else -> emptyList()
            }
        }
    }

    private fun menuFrames(handle: Int): List<ByteArray> {
        val frames = ArrayList<ByteArray>()
        frames += MenuCalls.amAddAppEventHandler(nextMessageId++, handle, encoding = activeLinkEncoding)
        frames += MenuCalls.amRegister(nextMessageId++, handle, activeLinkEncoding)
        if (!wantLabRhmiSurface) {
            for ((model, text) in menuLines()) {
                frames += MenuCalls.setLine(nextMessageId++, model, text, activeLinkEncoding)
            }
        }
        return frames
    }

    private suspend fun writeRegisterSubscriptionsBatched(target: ResearchLink, handle: Int): Boolean {
        val names = registerNames()
        val chunkSize = 48
        var ok = true
        val interBatchMs = if (names.size > 96) 150L else 80L
        names.chunked(chunkSize).forEachIndexed { index, batch ->
            if (index > 0) {
                delay(interBatchMs)
            }
            val frames = synchronized(traffic) { registerFramesForNames(handle, batch) }
            if (frames.isNotEmpty() && !writeFrames(target, frames)) {
                ok = false
            }
        }
        return ok
    }

    private fun registerFramesForNames(handle: Int, names: List<String>): List<ByteArray> {
        val effective = cdsEffectiveProbe()
        val slowMs = effective.cdsSubscribeIntervalMs ?: probe.cdsSubscribeIntervalMs ?: 1000
        val fastMs = effective.cdsSubscribeFastIntervalMs ?: probe.cdsSubscribeFastIntervalMs ?: 300
        val frames = ArrayList<ByteArray>(names.size * 2)
        for (name in names) {
            val ident = KnownRegisters.identFor(name, effective.registerIdent(name))
            if (CdsSubscribeCadence.subscribe(name)) {
                val interval = CdsSubscribeCadence.intervalLimitMs(name, slowMs, fastMs)
                frames += MenuCalls.cdsAddPropertyChangedEventHandler(
                    nextMessageId++,
                    handle,
                    name,
                    ident = ident,
                    intervalLimitMs = interval,
                    encoding = activeLinkEncoding,
                )
            }
            frames += MenuCalls.cdsGet(
                nextMessageId++,
                handle,
                name,
                ident = ident,
                encoding = activeLinkEncoding,
            )
        }
        return frames
    }

    private fun rhmiDescriptionAsset(): String {
        return when {
            wantLabRhmiSurface && !labRhmiUseMinimalDescription -> LabRhmiMenu.DESCRIPTION_ASSET
            wantLabRhmiSurface -> "lab/rhmi_minimal_description.xml"
            else -> "lab/rhmi_minimal_description.xml"
        }
    }

    private fun rhmiDescriptionFrames(handle: Int): List<ByteArray> {
        val description = getApplication<Application>().assets.open(rhmiDescriptionAsset()).use { it.readBytes() }
        return listOf(
            RhmiCalls.rhmiSetResourceDescription(
                nextMessageId++,
                handle,
                description,
                activeLinkEncoding,
            ),
        )
    }

    private fun rhmiInitializeFrames(handle: Int): List<ByteArray> {
        val frames = mutableListOf(
            RhmiCalls.rhmiInitialize(nextMessageId++, handle, activeLinkEncoding),
            RhmiCalls.rhmiAddHmiEventHandler(nextMessageId++, handle, encoding = activeLinkEncoding),
        )
        if (wantLabRhmiSurface) {
            frames += RhmiCalls.rhmiAddActionEventHandler(
                nextMessageId++,
                handle,
                encoding = activeLinkEncoding,
            )
        }
        return frames
    }

    private fun labRhmiContentFrames(handle: Int): List<ByteArray> {
        val logo = labLogoPng ?: loadLabLogoPng().also { labLogoPng = it }
        return LabRhmiMenu.initialContentFrames(
            handle,
            logo,
            uiState.value.registers,
            nextId = { synchronized(traffic) { nextMessageId++ } },
            encoding = activeLinkEncoding,
        )
    }

    private fun openHuLabSurfaceIfReady(trigger: String) {
        if (!labRhmiReady) {
            return
        }
        val handle = rhmiHandle ?: return
        val target = link ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val frames = huMenuOpenFrames(handle)
            if (frames.isNotEmpty() && writeFrames(target, frames)) {
                logRhmiDiag(
                    mapOf(
                        "step" to "hu_menu_surface_opened",
                        "trigger" to trigger,
                        "focusEventId" to LabRhmiIds.FOCUS_EVENT_ID.toString(),
                        "stateId" to LabRhmiIds.STATE_MENU.toString(),
                        "frameCount" to frames.size.toString(),
                    ),
                )
                uiState.update {
                    it.copy(notice = "HU-Lab-Oberfläche geöffnet ($trigger).")
                }
            }
        }
    }

    private fun huMenuOpenFrames(handle: Int): List<ByteArray> {
        val frames = ArrayList<ByteArray>()
        if (labRhmiMinimalShell) {
            frames += RhmiCalls.rhmiSetState(
                synchronized(traffic) { nextMessageId++ },
                handle,
                1,
                activeLinkEncoding,
            )
            return frames
        }
        frames += RhmiCalls.rhmiTriggerEvent(
            synchronized(traffic) { nextMessageId++ },
            handle,
            LabRhmiIds.FOCUS_EVENT_ID,
            LabRhmiIds.STATE_MENU,
            activeLinkEncoding,
        )
        frames += RhmiCalls.rhmiSetState(
            synchronized(traffic) { nextMessageId++ },
            handle,
            LabRhmiIds.STATE_MENU,
            activeLinkEncoding,
        )
        frames += labRhmiContentFrames(handle)
        return frames
    }

    private fun logRhmiDiag(fields: Map<String, String>) {
        link?.capture?.labDiag(fields.filterValues { it.isNotEmpty() })
    }

    private fun handleRhmiActionEvent(actionId: Int?) {
        val id = actionId ?: return
        val handle = rhmiHandle ?: return
        val target = link ?: return
        if (!labRhmiReady) {
            logRhmiDiag(
                mapOf(
                    "step" to "hu_menu_blocked",
                    "reason" to "lab_rhmi_not_ready_on_action",
                    "actionId" to id.toString(),
                ),
            )
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val frames = ArrayList<ByteArray>()
            frames += RhmiCalls.rhmiAckActionEvent(
                synchronized(traffic) { nextMessageId++ },
                handle,
                id,
                success = true,
                encoding = activeLinkEncoding,
            )
            val notice = when (id) {
                LabRhmiIds.ACTION_RA_ENTRY -> {
                    frames += huMenuOpenFrames(handle)
                    "HU → Hauptmenü (action 100)"
                }
                LabRhmiIds.ACTION_RA_LOGO -> {
                    frames += RhmiCalls.rhmiSetState(
                        synchronized(traffic) { nextMessageId++ },
                        handle,
                        LabRhmiIds.STATE_LOGO,
                        activeLinkEncoding,
                    )
                    labLogoPng?.let { png ->
                        frames += RhmiCalls.rhmiSetDataImage(
                            synchronized(traffic) { nextMessageId++ },
                            handle,
                            LabRhmiIds.MODEL_LOGO_IMAGE,
                            png,
                            activeLinkEncoding,
                        )
                    }
                    "HU → Logo (Vollbild)"
                }
                LabRhmiIds.ACTION_RA_VALUES -> {
                    frames += RhmiCalls.rhmiSetState(
                        synchronized(traffic) { nextMessageId++ },
                        handle,
                        LabRhmiIds.STATE_VALUES,
                        activeLinkEncoding,
                    )
                    frames += huLiveValueFrames(handle)
                    "HU → Live Values"
                }
                LabRhmiIds.ACTION_RA_FIXED -> {
                    frames += RhmiCalls.rhmiSetState(
                        synchronized(traffic) { nextMessageId++ },
                        handle,
                        LabRhmiIds.STATE_FIXED,
                        activeLinkEncoding,
                    )
                    "HU → Festwerte"
                }
                LabRhmiIds.ACTION_RA_CONTROL -> {
                    frames += RhmiCalls.rhmiSetState(
                        synchronized(traffic) { nextMessageId++ },
                        handle,
                        LabRhmiIds.STATE_CONTROL,
                        activeLinkEncoding,
                    )
                    "HU → Control"
                }
                LabRhmiIds.ACTION_RA_CTRL_A -> {
                    frames += RhmiCalls.rhmiSetDataString(
                        synchronized(traffic) { nextMessageId++ },
                        handle,
                        LabRhmiIds.MODEL_CTRL_REPLY,
                        "Ping empfangen — iDriveLab ${BuildConfig.VERSION_NAME}",
                        activeLinkEncoding,
                    )
                    "Control: Ping App — Rückmeldung gesendet"
                }
                LabRhmiIds.ACTION_RA_CTRL_B -> {
                    frames += RhmiCalls.rhmiSetDataString(
                        synchronized(traffic) { nextMessageId++ },
                        handle,
                        LabRhmiIds.MODEL_CTRL_REPLY,
                        "Lab OK — Antwort auf dem HU-Display.",
                        activeLinkEncoding,
                    )
                    "Control: Lab OK — Rückmeldung gesendet"
                }
                else -> "HU rhmi_onActionEvent actionId=$id"
            }
            if (writeFrames(target, frames)) {
                logRhmiDiag(
                    linkedMapOf(
                        "step" to "hu_rhmi_action_reply",
                        "actionId" to id.toString(),
                        "outboundFrames" to frames.size.toString(),
                        "summary" to notice,
                    ),
                )
                uiState.update { it.copy(notice = notice) }
            }
        }
    }

    private fun huLiveValueFrames(handle: Int): List<ByteArray> {
        val lines = LabRhmiMenu.formatValuesBlock(uiState.value.registers)
        val out = ArrayList<ByteArray>(lines.size)
        for ((model, text) in lines) {
            out += RhmiCalls.rhmiSetDataString(
                synchronized(traffic) { nextMessageId++ },
                handle,
                model,
                text,
                activeLinkEncoding,
            )
        }
        return out
    }

    private fun maybePushHuLiveValues() {
        if (!labRhmiReady) {
            return
        }
        val handle = rhmiHandle ?: return
        val target = link ?: return
        val now = System.currentTimeMillis()
        if (now - lastHuValuesPushMs < 900) {
            return
        }
        lastHuValuesPushMs = now
        viewModelScope.launch(Dispatchers.IO) {
            writeFrames(target, huLiveValueFrames(handle))
        }
    }

    private fun writeFrames(
        target: ResearchLink,
        frames: List<ByteArray>,
        requireBootstrap: Boolean = true,
    ): Boolean {
        if (activeLinkEncoding == LinkEncoding.TCP_ETCH) {
            return frames.all { target.send(it) }
        }
        if (requireBootstrap) {
            val blocked = synchronized(traffic) {
                !bclBootstrapDone && frames.any { BclPhoneBootstrap.isGatedEtchFrame(it) }
            }
            if (blocked) {
                uiState.update {
                    it.copy(notice = "Etch geht erst nach BCL-OPEN (warte auf HANDSHAKE der Head Unit).")
                }
                return false
            }
        }
        return frames.all { target.send(it) }
    }

    private fun applyReading(state: ConsoleUiState, event: SessionEventRecord): ConsoleUiState {
        if (event.direction != Direction.HU_TO_PHONE) {
            return state
        }
        val name = event.semantic["propertyName"] ?: return state
        var valueForChart: String? = null
        val registers = state.registers.map { row ->
            if (row.name != name) {
                row
            } else when (event.name) {
                "cds_onPropertyChangedEvent" -> {
                    val ident = event.semantic["ident"]
                    if (ident == "0") {
                        row.copy(outcome = CdsOutcome.PLACEHOLDER, reading = "ident 0")
                    } else {
                        val reading = event.semantic["propertyValue"].orEmpty()
                        valueForChart = reading
                        row.copy(outcome = CdsOutcome.RESPONSE, reading = reading)
                    }
                }
                "_result_cds_getPropertyAsync" -> {
                    if (row.outcome == CdsOutcome.RESPONSE || row.outcome == CdsOutcome.PLACEHOLDER) {
                        row
                    } else {
                        row.copy(outcome = CdsOutcome.NO_RESPONSE, reading = "Quittung ohne Wert")
                    }
                }
                else -> row
            }
        }
        var chartHistory = state.chartHistory
        valueForChart?.let { raw ->
            extractChartSample(raw)?.let { sample ->
                chartHistory = appendChartPoint(chartHistory, name, sample)
            }
        }
        val next = state.copy(registers = registers, chartHistory = chartHistory)
        if (valueForChart != null) {
            maybePushHuLiveValues()
        }
        return next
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
        val transport = when (settings.readPreferredLinkTransport()) {
            ResearchServerStore.TRANSPORT_TUNNEL -> LinkTransport.MYBMW_TUNNEL
            else -> LinkTransport.RFCOMM
        }
        uiState.update {
            it.copy(
                host = config.host,
                port = config.port.toString(),
                username = config.username,
                hasPassword = config.hasPassword,
                preferredLinkTransport = transport,
                tunnelHost = settings.readTunnelHost(),
                tunnelPort = settings.readTunnelPort().toString(),
                autoMyBmwTunnelConnect = settings.readAutoMyBmwTunnelConnect(),
                autoAuthOnTunnelConnect = settings.readAutoAuthOnTunnelConnect(),
                autoAuthOnRfcommConnect = settings.readAutoAuthOnRfcommConnect(),
                autoLiveDataAfterAuth = settings.readAutoLiveDataAfterAuth(),
                autoRegisterHuMenu = settings.readAutoRegisterHuMenu(),
            )
        }
        restartTunnelAutoWatcher()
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

private data class Outbound(val frames: List<ByteArray>, val waiting: Boolean)

private fun menuSentNotice(): String {
    return "Menüdaten sind raus. Name ${MenuCalls.APP_NAME}, Paket ${MenuCalls.APP_PACKAGE}, " +
        "Kategorie ${MenuCalls.CATEGORY}. Die Zeilen liegen auf den Musik-Modellen 444 bis 447. " +
        "Ob die Head Unit sie zeichnet, zeigt die Antwort in der Session."
}

fun formatLive(event: SessionEventRecord): String {
    val clock = lab.idrive.console.ui.EventTime.formatLive(event.timestamp)
    val direction = when (event.direction) {
        Direction.HU_TO_PHONE -> "HU→Phone"
        Direction.PHONE_TO_HU -> "Phone→HU"
        else -> "lokal"
    }
    val detail = formatLiveSemantic(event)
    val unknown = if (event.unknown) " UNKNOWN" else ""
    return "$clock  $direction  ${event.name}$unknown  $detail".trim()
}

private fun formatLiveSemantic(event: SessionEventRecord): String {
    val keys = when {
        event.name == "LAB_DIAG" -> listOf("step", "actionId", "amAppId", "reason", "summary")
        event.name.startsWith("rhmi_") || event.name.startsWith("am_") ->
            listOf("method", "actionId", "state", "eventId", "componentId", "amAppId", "amEventDetail", "step")
        else -> listOf("method", "propertyName", "outcome", "actionId")
    }
    val picked = LinkedHashMap<String, String>()
    for (key in keys) {
        event.semantic[key]?.let { picked[key] = it }
    }
    if (picked.isEmpty()) {
        event.semantic.entries.take(4).forEach { (k, v) -> picked[k] = v }
    }
    return picked.entries.joinToString(" ") { (key, value) -> "$key=$value" }
}

fun layerWord(value: String): String = when (value) {
    LayerState.SEEN -> "gesehen"
    LayerState.FAULT -> "Fehler"
    else -> "nicht gesehen"
}
