package lab.idrive.console.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import lab.idrive.console.BuildConfig
import lab.idrive.console.AuthPhase
import lab.idrive.console.RhmiExperimentSnapshot
import lab.idrive.console.SasMaterialSnapshot
import lab.idrive.console.ConsoleTab
import lab.idrive.console.ConsoleViewModel
import lab.idrive.console.lab.RhmiBundleMode
import lab.idrive.console.CarAccessorySnapshot
import lab.idrive.console.LinkPeer
import lab.idrive.console.link.LinkTransport
import lab.idrive.console.SettingsSnapshot
import lab.idrive.console.LinkPhase
import lab.idrive.console.RegisterRow
import lab.idrive.console.layerWord
import lab.idrive.domain.CapabilitiesDocument
import lab.idrive.domain.CdsOutcome
import lab.idrive.domain.SessionEventRecord
import lab.idrive.session.LayerState

private val CardShape = RoundedCornerShape(22.dp)
private val ControlShape = RoundedCornerShape(14.dp)

@Composable
fun ConsoleApp(model: ConsoleViewModel = viewModel()) {
    val state by model.ui.collectAsState()
    val context = LocalContext.current
    DisposableEffect(model) {
        model.bindLabCommandBridge()
        onDispose { model.unbindLabCommandBridge() }
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        val ok = granted.values.all { it }
        model.onBluetoothPermissionsResult(ok)
        if (ok) {
            model.refreshLabAgent()
        }
    }
    LaunchedEffect(state.tab) {
        if (state.tab == ConsoleTab.LAB) {
            val missing = missingPermissions(context)
            if (missing.isEmpty()) {
                model.onBluetoothPermissionsResult(true)
                model.refreshLabAgent()
                model.refreshLinkPreflight()
            } else {
                launcher.launch(missing)
            }
        }
    }
    val keepAwake = state.phase == LinkPhase.CONNECTING || state.phase == LinkPhase.CONNECTED
    LaunchedEffect(keepAwake) {
        val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
        if (keepAwake) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    LabTheme {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                LabNavigation(selected = state.tab, onSelect = model::selectTab)
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("iDriveLab", style = MaterialTheme.typography.titleLarge)
                        Text("F20 Forschungslabor", color = Mist, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        BuildConfig.VERSION_NAME,
                        color = Signal,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (state.notice.isNotBlank()) {
                    Notice(
                        state.notice,
                        fault = state.phase == LinkPhase.FAULT,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Box(Modifier.weight(1f).padding(top = 12.dp)) {
                    when (state.tab) {
                        ConsoleTab.LAB -> Column(Modifier.fillMaxSize()) {
                            LabStatusBeacon(
                                phase = state.phase,
                                authPhase = state.authPhase,
                                peer = state.peer,
                                lastEvent = state.lastEvent,
                                onDisconnect = model::disconnect,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                            LinkTab(
                                modifier = Modifier.weight(1f),
                                phase = state.phase,
                                peer = state.peer,
                                scanning = state.scanning,
                                devices = state.devices,
                                live = state.live,
                                linkProfile = state.linkProfile,
                                btAclUp = state.btAclUp,
                                authPhase = state.authPhase,
                                authDetail = state.authDetail,
                                authCredentialLine = state.authCredentialLine,
                                onAuth = model::startAuth,
                                onCapabilities = model::fetchCapabilities,
                                onScan = {
                                    if (missingPermissions(context).isEmpty()) {
                                        model.scan()
                                    } else {
                                        launcher.launch(missingPermissions(context))
                                    }
                                },
                                onBonded = {
                                    if (missingPermissions(context).isEmpty()) {
                                        model.refreshBonded()
                                        model.refreshLinkPreflight()
                                    } else {
                                        launcher.launch(missingPermissions(context))
                                    }
                                },
                                onLinkPreflightRefresh = model::refreshLinkPreflight,
                                bluetoothPermissionsOk = state.bluetoothPermissionsOk,
                                rfcommPreflightLine = state.rfcommPreflightLine,
                                onRequestBluetoothPermissions = {
                                    launcher.launch(missingPermissions(context))
                                },
                                labAgentLine = state.labAgentLine,
                                labAgentOk = state.labAgentOk,
                                onLabAgentRefresh = model::refreshLabAgent,
                                onLabAgentBondBmw = model::labAgentBondBmw,
                                onLabAgentRfcommProbe = model::labAgentRfcommProbe,
                                onChannel = { model.connect(it, byChannel = true) },
                                onSpp = { model.connect(it, byChannel = false) },
                                preferredTransport = state.preferredLinkTransport,
                                tunnelHost = state.tunnelHost,
                                tunnelPort = state.tunnelPort,
                                carAccessory = state.carAccessory,
                                onTransport = model::setPreferredLinkTransport,
                                onTunnelEndpoint = model::updateTunnelEndpoint,
                                onTunnelAnnouncement = model::connectMyBmwTunnelFromAnnouncement,
                                onTunnelManual = model::connectMyBmwTunnelManual,
                                onTunnelScan = model::scanAndConnectMyBmwTunnel,
                                autoMyBmwTunnelConnect = state.autoMyBmwTunnelConnect,
                                onAutoMyBmwTunnelConnect = model::setAutoMyBmwTunnelConnect,
                                autoAuthOnTunnelConnect = state.autoAuthOnTunnelConnect,
                                onAutoAuthOnTunnelConnect = model::setAutoAuthOnTunnelConnect,
                                autoAuthOnRfcommConnect = state.autoAuthOnRfcommConnect,
                                onAutoAuthOnRfcommConnect = model::setAutoAuthOnRfcommConnect,
                                autoLiveDataAfterAuth = state.autoLiveDataAfterAuth,
                                onAutoLiveDataAfterAuth = model::setAutoLiveDataAfterAuth,
                                autoRegisterHuMenu = state.autoRegisterHuMenu,
                                onAutoRegisterHuMenu = model::setAutoRegisterHuMenu,
                            )
                        }
                        ConsoleTab.RHMI -> RhmiTab(
                            phase = state.phase,
                            authPhase = state.authPhase,
                            experiment = state.rhmiExperiment,
                            onSelectBundle = model::setRhmiBundleMode,
                            onRegisterMenu = model::setRhmiExperimentRegisterMenu,
                            onBootstrap = { model.runRhmiBootstrap() },
                            onRegisterMenuEntry = model::registerRhmiMenuEntry,
                            onRefresh = model::refreshRhmiExperimentSnapshot,
                            onImportUri = model::importRhmiDescriptionUri,
                        )
                        ConsoleTab.DATA -> DataTab(
                            phase = state.phase,
                            authPhase = state.authPhase,
                            live = state.live,
                            chartPinned = state.chartPinned,
                            chartHistory = state.chartHistory,
                            sasMaterial = state.sasMaterial,
                            sasCertTestEnabled = model.sasCertTestEnabled(),
                            registers = state.registers,
                            onMenu = model::offerMenu,
                            onRegisters = model::readRegisters,
                            onRhmiShell = model::installRhmiLab,
                            onTestCertificate = model::testCertificate,
                            onToggleChartPin = model::toggleChartPin,
                            onCopyNotice = { text -> model.showNotice(text) },
                        )
                        ConsoleTab.SESSIONS -> SessionTab(
                            open = state.openSession,
                            sessions = state.sessions,
                            onOpen = model::openSession,
                            onBack = model::closeSession,
                            onSend = model::uploadSession,
                        )
                        ConsoleTab.HOST -> HostTab(
                            host = state.host,
                            port = state.port,
                            username = state.username,
                            hasPassword = state.hasPassword,
                            onSave = model::saveServer,
                            onTest = model::testServer,
                            snapshot = state.settings,
                            onRefresh = model::refreshSettingsSnapshot,
                            onUpdate = model::fetchUpdate,
                            onFetchSasApp = model::fetchSasAppP7b,
                            onAaidriveLabUpdate = model::fetchAaidriveLabUpdate,
                            onBasicLabUpdate = model::fetchBasicLabUpdate,
                            onStatus = model::uploadStatus,
                            onProbe = model::fetchProbe,
                            onProbeF20 = model::fetchProbeF20Lab,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabNavigation(selected: ConsoleTab, onSelect: (ConsoleTab) -> Unit) {
    NavigationBar(containerColor = Color(0xFF0E131A), tonalElevation = 0.dp) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Signal,
            selectedTextColor = Paper,
            unselectedIconColor = Mist,
            unselectedTextColor = Mist,
            indicatorColor = Color(0xFF1A3358),
        )
        NavigationBarItem(
            selected = selected == ConsoleTab.LAB,
            onClick = { onSelect(ConsoleTab.LAB) },
            icon = { NavMark(NavMarkKind.LAB) },
            label = { Text("Lab") },
            colors = colors,
        )
        NavigationBarItem(
            selected = selected == ConsoleTab.RHMI,
            onClick = { onSelect(ConsoleTab.RHMI) },
            icon = { NavMark(NavMarkKind.RHMI) },
            label = { Text("RHMI") },
            colors = colors,
        )
        NavigationBarItem(
            selected = selected == ConsoleTab.DATA,
            onClick = { onSelect(ConsoleTab.DATA) },
            icon = { NavMark(NavMarkKind.DATA) },
            label = { Text("Daten") },
            colors = colors,
        )
        NavigationBarItem(
            selected = selected == ConsoleTab.SESSIONS,
            onClick = { onSelect(ConsoleTab.SESSIONS) },
            icon = { NavMark(NavMarkKind.SESSIONS) },
            label = { Text("Aufnahmen") },
            colors = colors,
        )
        NavigationBarItem(
            selected = selected == ConsoleTab.HOST,
            onClick = { onSelect(ConsoleTab.HOST) },
            icon = { NavMark(NavMarkKind.HOST) },
            label = { Text("Host") },
            colors = colors,
        )
    }
}

@Composable
private fun ConnectionHero(
    phase: LinkPhase,
    peer: LinkPeer?,
    btAclUp: Boolean,
    lastEvent: String,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = phaseAccent(phase)
    val pulsing = phase == LinkPhase.CONNECTING || phase == LinkPhase.CONNECTED
    val copy = heroCopy(phase, peer, btAclUp, lastEvent)
    Box(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Panel)
            .border(1.dp, accent.copy(alpha = 0.45f), CardShape),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = accent.copy(alpha = if (phase == LinkPhase.CONNECTED) 0.18f else 0.08f),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.92f, 0f),
            )
        }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiveLamp(color = accent, pulsing = pulsing)
                Text(copy.kicker, color = accent, style = MaterialTheme.typography.labelMedium)
            }
            Text(copy.title, style = MaterialTheme.typography.headlineSmall)
            Text(copy.detail, color = Mist, style = MaterialTheme.typography.bodyMedium)
            if (copy.meta.isNotBlank()) {
                Text(copy.meta, color = Paper.copy(alpha = 0.86f), style = MaterialTheme.typography.bodyMedium)
            }
            if (phase == LinkPhase.CONNECTING || phase == LinkPhase.CONNECTED || phase == LinkPhase.DISCONNECTING) {
                OutlinedButton(
                    onClick = onDisconnect,
                    enabled = phase != LinkPhase.DISCONNECTING,
                    shape = ControlShape,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(if (phase == LinkPhase.DISCONNECTING) "Trenne…" else "Trennen")
                }
            }
        }
    }
}

private enum class NavMarkKind { LAB, RHMI, DATA, SESSIONS, HOST }

@Composable
private fun NavMark(kind: NavMarkKind) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx())
        when (kind) {
            NavMarkKind.LAB -> {
                drawCircle(tint, radius = size.minDimension * 0.36f, style = stroke)
                drawCircle(tint, radius = size.minDimension * 0.12f)
            }
            NavMarkKind.RHMI -> {
                val w = size.width * 0.7f
                val h = size.height * 0.48f
                val left = (size.width - w) / 2f
                val top = size.height * 0.2f
                drawRoundRect(
                    tint,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = stroke,
                )
                drawLine(
                    tint,
                    Offset(left + w * 0.2f, top + h * 0.55f),
                    Offset(left + w * 0.8f, top + h * 0.55f),
                    strokeWidth = 1.4.dp.toPx(),
                )
            }
            NavMarkKind.DATA -> {
                val gap = 4.dp.toPx()
                val bar = 2.dp.toPx()
                repeat(2) { index ->
                    val y = size.height * 0.24f + index * gap
                    drawRoundRect(
                        tint,
                        topLeft = Offset(size.width * 0.16f, y),
                        size = Size(size.width * 0.52f, bar),
                        cornerRadius = CornerRadius(bar, bar),
                    )
                }
                drawRoundRect(
                    tint,
                    topLeft = Offset(size.width * 0.52f, size.height * 0.48f),
                    size = Size(size.width * 0.32f, size.height * 0.32f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = stroke,
                )
            }
            NavMarkKind.SESSIONS -> {
                val gap = 5.dp.toPx()
                val bar = 2.dp.toPx()
                repeat(3) { index ->
                    val y = size.height * 0.28f + index * gap
                    drawRoundRect(
                        tint,
                        topLeft = Offset(size.width * 0.18f, y),
                        size = Size(size.width * 0.64f, bar),
                        cornerRadius = CornerRadius(bar, bar),
                    )
                }
            }
            NavMarkKind.HOST -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(size.width * 0.22f, size.height * 0.22f),
                    size = Size(size.width * 0.56f, size.height * 0.56f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = stroke,
                )
                drawCircle(tint, radius = 1.6.dp.toPx(), center = center)
            }
        }
    }
}

private data class HeroCopy(val kicker: String, val title: String, val detail: String, val meta: String)

private fun heroCopy(phase: LinkPhase, peer: LinkPeer?, btAclUp: Boolean, lastEvent: String): HeroCopy {
    val transport = peer?.let {
        when (it.transport) {
            LinkTransport.MYBMW_TUNNEL -> "TCP Etch-Tunnel  ${it.address}"
            LinkTransport.RFCOMM -> when {
                !it.viaChannel -> "RFCOMM über SPP-UUID"
                it.rfcommChannel != null -> "RFCOMM Kanal ${it.rfcommChannel}"
                else -> "RFCOMM Kanal (6, sonst 10)"
            }
        }
    }.orEmpty()
    val tunnel = peer?.transport == LinkTransport.MYBMW_TUNNEL
    val who = peer?.let { "${it.name}  ·  ${it.address}" }.orEmpty()
    val systemBt = when (phase) {
        LinkPhase.CONNECTING, LinkPhase.CONNECTED, LinkPhase.DISCONNECTING -> {
            if (btAclUp) {
                "System-Bluetooth: verbunden (ACL)"
            } else {
                "System-Bluetooth: oft nur gekoppelt — bei RFCOMM normal, iDriveLab hat den Socket"
            }
        }
        else -> ""
    }
    return when (phase) {
        LinkPhase.IDLE -> HeroCopy(
            kicker = "BEREIT",
            title = "Keine Verbindung",
            detail = "RFCOMM direkt oder myBMW-Tunnel (127.0.0.1) wählen.",
            meta = "",
        )
        LinkPhase.CONNECTING -> HeroCopy(
            kicker = "VERBINDE",
            title = peer?.name ?: "Head Unit",
            detail = if (tunnel) {
                "TCP zum myBMW-Proxy — kein BCL-INIT in iDriveLab."
            } else {
                "Socket offen, LIVE erst nach BCL-HANDSHAKE von der Gegenstelle."
            },
            meta = listOf(transport, if (tunnel) "" else systemBt).filter { it.isNotBlank() }.joinToString("  ·  "),
        )
        LinkPhase.CONNECTED -> HeroCopy(
            kicker = "LIVE",
            title = if (tunnel) "Etch über myBMW-Tunnel" else "BCL mit Head Unit (HANDSHAKE)",
            detail = who.ifBlank { transport },
            meta = listOf(
                transport,
                systemBt,
                lastEvent.takeIf { it.isNotBlank() }?.let { "Letztes Ereignis  $it" },
            )
                .filter { !it.isNullOrBlank() }
                .joinToString("  ·  "),
        )
        LinkPhase.DISCONNECTING -> HeroCopy(
            kicker = "TRENNE",
            title = peer?.name ?: "Head Unit",
            detail = "Die Verbindung wird geschlossen.",
            meta = transport,
        )
        LinkPhase.ENDED -> HeroCopy(
            kicker = "GETRENNT",
            title = "Verbindung beendet",
            detail = who.ifBlank { "Die Head Unit ist nicht mehr verbunden." },
            meta = transport,
        )
        LinkPhase.FAULT -> HeroCopy(
            kicker = "FEHLER",
            title = "Nicht verbunden",
            detail = who.ifBlank {
                if (tunnel) "TCP-Tunnel ist nicht zustande gekommen." else "RFCOMM ist nicht zustande gekommen."
            },
            meta = transport,
        )
    }
}

private fun phaseAccent(phase: LinkPhase): Color = when (phase) {
    LinkPhase.CONNECTED -> Live
    LinkPhase.CONNECTING, LinkPhase.DISCONNECTING -> Amber
    LinkPhase.FAULT -> Fault
    LinkPhase.ENDED -> Mist
    LinkPhase.IDLE -> Signal
}

@Composable
private fun LiveLamp(color: Color, pulsing: Boolean) {
    val transition = rememberInfiniteTransition(label = "lamp")
    val animated by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "lamp-alpha",
    )
    val alpha = if (pulsing) animated else 1f
    Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.22f * alpha)),
        )
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha)),
        )
    }
}

@Composable
private fun Notice(text: String, fault: Boolean, modifier: Modifier = Modifier) {
    val tone = if (fault) Fault else Signal
    Text(
        text,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tone.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = tone,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun LabAgentCard(
    ok: Boolean,
    line: String,
    enabled: Boolean,
    onRefresh: () -> Unit,
    onBondBmw: () -> Unit,
    onRfcommProbe: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(PanelRaised, CardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Lab Agent", color = Signal, style = MaterialTheme.typography.titleSmall)
        Text(
            if (line.isNotBlank()) line else "lab.mobile.agent nicht erreichbar — APK installieren, Dienst starten, Bedienungshilfe für Kopplung.",
            color = if (ok) Live else Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRefresh, enabled = enabled, shape = ControlShape) {
                Text("Status")
            }
            Button(
                onClick = onBondBmw,
                enabled = enabled && ok,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Color(0xFF062044)),
            ) { Text("BMW koppeln") }
            OutlinedButton(onClick = onRfcommProbe, enabled = enabled && ok, shape = ControlShape) {
                Text("RFCOMM ch6")
            }
        }
    }
}

@Composable
private fun LinkTab(
    modifier: Modifier = Modifier,
    phase: LinkPhase,
    peer: LinkPeer?,
    scanning: Boolean,
    devices: List<lab.idrive.console.bluetooth.BtDevice>,
    live: List<String>,
    linkProfile: String,
    btAclUp: Boolean,
    authPhase: AuthPhase,
    authDetail: String,
    authCredentialLine: String,
    onAuth: () -> Unit,
    onCapabilities: () -> Unit,
    onScan: () -> Unit,
    onBonded: () -> Unit,
    bluetoothPermissionsOk: Boolean,
    rfcommPreflightLine: String,
    onRequestBluetoothPermissions: () -> Unit,
    onLinkPreflightRefresh: () -> Unit,
    labAgentLine: String,
    labAgentOk: Boolean,
    onLabAgentRefresh: () -> Unit,
    onLabAgentBondBmw: () -> Unit,
    onLabAgentRfcommProbe: () -> Unit,
    onChannel: (String) -> Unit,
    onSpp: (String) -> Unit,
    preferredTransport: LinkTransport,
    tunnelHost: String,
    tunnelPort: String,
    carAccessory: CarAccessorySnapshot,
    onTransport: (LinkTransport) -> Unit,
    onTunnelEndpoint: (String, String) -> Unit,
    onTunnelAnnouncement: () -> Unit,
    onTunnelManual: () -> Unit,
    onTunnelScan: () -> Unit,
    autoMyBmwTunnelConnect: Boolean,
    onAutoMyBmwTunnelConnect: (Boolean) -> Unit,
    autoAuthOnTunnelConnect: Boolean,
    onAutoAuthOnTunnelConnect: (Boolean) -> Unit,
    autoAuthOnRfcommConnect: Boolean,
    onAutoAuthOnRfcommConnect: (Boolean) -> Unit,
    autoLiveDataAfterAuth: Boolean,
    onAutoLiveDataAfterAuth: (Boolean) -> Unit,
    autoRegisterHuMenu: Boolean,
    onAutoRegisterHuMenu: (Boolean) -> Unit,
) {
    val linked = phase == LinkPhase.CONNECTED
    val idle = phase == LinkPhase.IDLE || phase == LinkPhase.ENDED || phase == LinkPhase.FAULT
    LazyColumn(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item {
            CompactAuthRow(
                linked = linked,
                authPhase = authPhase,
                onAuth = onAuth,
                onCapabilities = onCapabilities,
            )
        }
        if (!bluetoothPermissionsOk) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF2A1E10), CardShape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Bluetooth-Berechtigung", color = Amber, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Ohne Geräte in der Nähe / Verbinden bleibt die Liste „Gekoppelt“ leer (7T-Lab-Befund).",
                        color = Mist,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        onClick = onRequestBluetoothPermissions,
                        shape = ControlShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                    ) { Text("Berechtigung erteilen") }
                }
            }
        }
        item {
            TransportPicker(
                selected = preferredTransport,
                enabled = idle,
                onSelect = onTransport,
            )
        }
        if (preferredTransport == LinkTransport.MYBMW_TUNNEL) {
            item {
                TunnelCard(
                    host = tunnelHost,
                    port = tunnelPort,
                    accessory = carAccessory,
                    busy = !idle,
                    autoConnect = autoMyBmwTunnelConnect,
                    onAutoConnect = onAutoMyBmwTunnelConnect,
                    autoAuthOnConnect = autoAuthOnTunnelConnect,
                    onAutoAuthOnConnect = onAutoAuthOnTunnelConnect,
                    autoLiveDataAfterAuth = autoLiveDataAfterAuth,
                    onAutoLiveDataAfterAuth = onAutoLiveDataAfterAuth,
                    autoRegisterHuMenu = autoRegisterHuMenu,
                    onAutoRegisterHuMenu = onAutoRegisterHuMenu,
                    onEndpoint = onTunnelEndpoint,
                    onAnnouncement = onTunnelAnnouncement,
                    onManual = onTunnelManual,
                    onScan = onTunnelScan,
                )
            }
        }
        if (preferredTransport == LinkTransport.RFCOMM) {
            if (rfcommPreflightLine.isNotBlank()) {
                item {
                    Notice(
                        rfcommPreflightLine,
                        fault = rfcommPreflightLine.contains("Konflikt", ignoreCase = true) ||
                            rfcommPreflightLine.contains("fehlgeschlagen", ignoreCase = true),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                LabAgentCard(
                    ok = labAgentOk,
                    line = labAgentLine,
                    enabled = idle,
                    onRefresh = onLabAgentRefresh,
                    onBondBmw = onLabAgentBondBmw,
                    onRfcommProbe = onLabAgentRfcommProbe,
                )
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Auto-Anmelden (Sim)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Nach RFCOMM+BCL CONNECTED — für ADB-Fernlab oft aus (wire-one-shot).",
                            color = Mist,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = autoAuthOnRfcommConnect,
                        onCheckedChange = onAutoAuthOnRfcommConnect,
                        enabled = idle,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onBonded,
                        shape = ControlShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Color(0xFF062044)),
                    ) { Text("Gekoppelt") }
                    OutlinedButton(onClick = onScan, shape = ControlShape) {
                        Text(if (scanning) "Suche läuft" else "Suchen")
                    }
                    OutlinedButton(onClick = onLinkPreflightRefresh, shape = ControlShape) {
                        Text("Preflight")
                    }
                }
            }
            if (devices.isEmpty()) {
                item {
                    Text(
                        "Noch keine Geräte. Zeige die gekoppelten Einträge oder starte eine Suche.",
                        color = Mist,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(devices, key = { it.address }) { device ->
                val active = peer?.address == device.address &&
                    peer.transport == LinkTransport.RFCOMM &&
                    (phase == LinkPhase.CONNECTING || phase == LinkPhase.CONNECTED || phase == LinkPhase.DISCONNECTING)
                DeviceCard(device, active, onChannel, onSpp)
            }
        }
    }
}

@Composable
private fun DataTab(
    phase: LinkPhase,
    authPhase: AuthPhase,
    live: List<String>,
    chartPinned: Set<String>,
    chartHistory: Map<String, List<Float>>,
    sasMaterial: SasMaterialSnapshot,
    sasCertTestEnabled: Boolean,
    registers: List<RegisterRow>,
    onMenu: () -> Unit,
    onRegisters: () -> Unit,
    onRhmiShell: () -> Unit,
    onTestCertificate: () -> Unit,
    onToggleChartPin: (String) -> Unit,
    onCopyNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val linked = phase == LinkPhase.CONNECTED
    var showSas by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!linked || authPhase != AuthPhase.AUTHENTICATED) {
            Text(
                if (!linked) {
                    "Zuerst unter Lab verbinden."
                } else {
                    "SAS: ${authPhase.name} — unter Lab warten oder Anmelden."
                },
                color = Amber,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        MetricChartGrid(
            pinned = chartPinned,
            history = chartHistory,
            registers = registers,
            onTogglePin = onToggleChartPin,
        )
        MenuCard(linked, authPhase, registers, onMenu, onRegisters, onRhmiShell, showAllRegisters = false)
        if (live.isNotEmpty()) {
            Text("Protokoll (kurz)", style = MaterialTheme.typography.titleMedium)
            live.takeLast(8).forEach { line ->
                Text(
                    line,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Panel)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    fontFamily = FontFamily.Monospace,
                    color = Paper.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        TextButton(onClick = { showSas = !showSas }) {
            Text(if (showSas) "SAS-Debug ausblenden" else "SAS-Debug anzeigen")
        }
        if (showSas) {
            SasMaterialCard(
                material = sasMaterial,
                testEnabled = sasCertTestEnabled,
                onTestCertificate = onTestCertificate,
                onCopy = { label, text ->
                    copyPlainText(context, label, text)
                    onCopyNotice("$label kopiert.")
                },
            )
        }
    }
}

private fun copyPlainText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun SasMaterialCard(
    material: SasMaterialSnapshot,
    testEnabled: Boolean,
    onTestCertificate: () -> Unit,
    onCopy: (label: String, text: String) -> Unit,
) {
    val hasCert = material.certHex.isNotBlank()
    val hasChallenge = material.challengeHex.isNotBlank()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("SAS-Material (Wire)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Vor dem Auto: PKCS#7 erzeugen und signChallenge am Handy prüfen (B3-Referenz-Challenge). " +
                "Nach kurzem Sim/F20-Lauf mit HU-Challenge wird dieselbe Challenge erneut signiert. " +
                "Optional sas-reference.p7b zum PKCS#7-Vergleich.",
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
            onClick = onTestCertificate,
            enabled = testEnabled,
            shape = ControlShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("SAS testen (lokal)")
        }
        if (!testEnabled) {
            Text(
                "myBMW nicht sichtbar — signChallenge deaktiviert.",
                color = Amber,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (!hasCert && !hasChallenge && material.signTestB3.isBlank()) {
            Text(
                "Noch kein Material — hier „SAS testen“ oder einmal am Sim anmelden (Challenge speichern).",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (hasCert) {
            SasCopyBlock(
                title = "Zertifikat (sas_certificate)",
                meta = buildString {
                    append("${material.certByteLength} B")
                    if (material.certSha256Prefix.isNotBlank()) {
                        append(" · SHA-256 ${material.certSha256Prefix}…")
                    }
                    if (material.strategyId.isNotBlank()) {
                        append(" · ${material.strategyId}")
                    }
                    if (material.appNameUsed.isNotBlank()) {
                        append(" · ${material.appNameUsed}")
                    }
                },
                body = material.certHex,
                previewChars = 120,
                copyLabel = "SAS-Zertifikat",
                onCopy = onCopy,
            )
            if (material.certificateError.isNotBlank()) {
                Text(
                    "HU: ${material.certificateError}",
                    color = Amber,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (material.referenceCompare.isNotBlank()) {
                val refColor = if (material.referenceCompare == "BYTE_IDENTICAL") Signal else Amber
                Text(
                    buildString {
                        append("Referenz sas-reference.p7b: ")
                        append(material.referenceCompare)
                        if (material.referenceSha256Prefix.isNotBlank()) {
                            append(" (Ref SHA ${material.referenceSha256Prefix}…)")
                        }
                    },
                    color = refColor,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (material.huChallengeHex.isNotBlank() && material.huChallengeHex != material.challengeHex) {
            SasCopyBlock(
                title = "Challenge HU (gespeichert)",
                meta = "${material.huChallengeHex.length / 2} B",
                body = material.huChallengeHex,
                previewChars = 64,
                copyLabel = "SAS-HU-Challenge",
                onCopy = onCopy,
            )
        }
        if (hasChallenge) {
            SasCopyBlock(
                title = if (material.challengeHex == material.huChallengeHex) {
                    "Challenge (16 Byte, HU)"
                } else {
                    "Challenge (Anzeige / B3-Test)"
                },
                meta = "${material.challengeHex.length / 2} B",
                body = material.challengeHex,
                previewChars = 64,
                copyLabel = "SAS-Challenge",
                onCopy = onCopy,
            )
        }
        if (material.signTestB3.isNotBlank()) {
            val b3Color = if (material.signTestB3.startsWith("OK ")) Signal else Fault
            Text("signChallenge B3: ${material.signTestB3}", color = b3Color, style = MaterialTheme.typography.bodySmall)
        }
        if (material.signTestHu.isNotBlank()) {
            val huColor = when {
                material.signTestHu.startsWith("OK ") -> Signal
                material.signTestHu.startsWith("—") -> Mist
                else -> Fault
            }
            Text("signChallenge HU: ${material.signTestHu}", color = huColor, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SasCopyBlock(
    title: String,
    meta: String,
    body: String,
    previewChars: Int,
    copyLabel: String,
    onCopy: (label: String, text: String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                if (meta.isNotBlank()) {
                    Text(meta, color = Mist, style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = { onCopy(copyLabel, body) }) {
                Text("Kopieren")
            }
        }
        val preview = if (body.length <= previewChars) {
            body
        } else {
            body.take(previewChars) + "… (${body.length} Hex-Zeichen)"
        }
        Text(
            preview,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0A0E14))
                .padding(10.dp),
            fontFamily = FontFamily.Monospace,
            color = Paper.copy(alpha = 0.92f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun CompactAuthRow(
    linked: Boolean,
    authPhase: AuthPhase,
    onAuth: () -> Unit,
    onCapabilities: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Panel)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("SAS ${authPhase.name}", color = outcomeColor(authPhase.name), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onAuth,
                enabled = linked &&
                    authPhase != AuthPhase.SIGNING &&
                    authPhase != AuthPhase.CERT_SENT &&
                    authPhase != AuthPhase.REJECTED &&
                    authPhase != AuthPhase.AUTHENTICATED,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Color(0xFF062044)),
                modifier = Modifier.semantics { contentDescription = "Anmelden" },
            ) { Text("Anmelden") }
            OutlinedButton(
                onClick = onCapabilities,
                enabled = linked && authPhase == AuthPhase.AUTHENTICATED,
                shape = ControlShape,
            ) { Text("Caps") }
        }
    }
}

@Composable
private fun MenuCard(
    linked: Boolean,
    authPhase: AuthPhase,
    registers: List<RegisterRow>,
    onMenu: () -> Unit,
    onRegisters: () -> Unit,
    onRhmiShell: () -> Unit,
    showAllRegisters: Boolean = true,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("RHMI & CDS", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onMenu,
                enabled = linked && authPhase == AuthPhase.AUTHENTICATED,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Color(0xFF062044)),
            ) { Text("Menü senden") }
            OutlinedButton(
                onClick = onRegisters,
                enabled = linked && authPhase == AuthPhase.AUTHENTICATED,
                shape = ControlShape,
            ) {
                Text("Register lesen")
            }
        }
        OutlinedButton(
            onClick = onRhmiShell,
            enabled = linked && authPhase == AuthPhase.AUTHENTICATED,
            shape = ControlShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("RHMI Shell (minimal)")
        }
        if (showAllRegisters) {
            registers.forEach { row ->
                RegisterLine(row)
            }
        } else {
            registers.filter { it.reading.isNotBlank() || it.outcome == CdsOutcome.RESPONSE }
                .take(12)
                .forEach { row -> RegisterLine(row) }
        }
    }
}

@Composable
private fun RegisterLine(row: RegisterRow) {
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(row.name, style = MaterialTheme.typography.bodyMedium)
            Text(row.outcome, color = outcomeColor(row.outcome), style = MaterialTheme.typography.labelMedium)
        }
        if (row.reading.isNotBlank()) {
            Text(
                row.reading,
                color = Paper.copy(alpha = 0.86f),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun outcomeColor(outcome: String): Color = when (outcome) {
    "RESPONSE", "AUTHENTICATED" -> Live
    "PLACEHOLDER", "NO_RESPONSE", "CERT_SENT", "SIGNING", "IDLE" -> Amber
    "REJECTED", "INVALID" -> Fault
    else -> Mist
}

@Composable
private fun TransportPicker(
    selected: LinkTransport,
    enabled: Boolean,
    onSelect: (LinkTransport) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Transport", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val rfcomm = selected == LinkTransport.RFCOMM
            val tunnel = selected == LinkTransport.MYBMW_TUNNEL
            Button(
                onClick = { onSelect(LinkTransport.RFCOMM) },
                enabled = enabled && !rfcomm,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (rfcomm) Signal else Panel,
                    contentColor = if (rfcomm) Color(0xFF062044) else Paper,
                ),
            ) { Text("RFCOMM direkt") }
            Button(
                onClick = { onSelect(LinkTransport.MYBMW_TUNNEL) },
                enabled = enabled && !tunnel,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tunnel) Signal else Panel,
                    contentColor = if (tunnel) Color(0xFF062044) else Paper,
                ),
            ) { Text("myBMW-Tunnel") }
        }
        Text(
            if (selected == LinkTransport.MYBMW_TUNNEL) {
                "Etch über TCP zu 127.0.0.1 — myBMW hält Bluetooth; iDriveLab nutzt den localhost-Proxy (AAIdrive-Weg)."
            } else {
                "Eigener Bluetooth-Socket mit BCL-Mitschnitt (Forschungsmodus)."
            },
            color = Mist,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun TunnelCard(
    host: String,
    port: String,
    accessory: CarAccessorySnapshot,
    busy: Boolean,
    autoConnect: Boolean,
    onAutoConnect: (Boolean) -> Unit,
    autoAuthOnConnect: Boolean,
    onAutoAuthOnConnect: (Boolean) -> Unit,
    autoLiveDataAfterAuth: Boolean,
    onAutoLiveDataAfterAuth: (Boolean) -> Unit,
    autoRegisterHuMenu: Boolean,
    onAutoRegisterHuMenu: (Boolean) -> Unit,
    onEndpoint: (String, String) -> Unit,
    onAnnouncement: () -> Unit,
    onManual: () -> Unit,
    onScan: () -> Unit,
) {
    var hostDraft by remember(host) { mutableStateOf(host) }
    var portDraft by remember(port) { mutableStateOf(port) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("myBMW / Connected Tunnel", style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto verbinden", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Wie AAIdrive CarProber: Ankündigung oder Scan 4004–4008 auf 127.0.0.1.",
                    color = Mist,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = autoConnect,
                onCheckedChange = onAutoConnect,
                enabled = !busy,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-Anmelden (SAS)", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Nach offenem TCP-Tunnel — wie AAIdrive CarProber (F20 ohne UI-Tap).",
                    color = Mist,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = autoAuthOnConnect,
                onCheckedChange = onAutoAuthOnConnect,
                enabled = !busy,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-Daten (CDS)", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Nach AUTHENTICATED: Capabilities + CDS-Subscribe (zyklisch, Intervall probe.json).",
                    color = Mist,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = autoLiveDataAfterAuth,
                onCheckedChange = onAutoLiveDataAfterAuth,
                enabled = !busy,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-HU-Menü", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Nach AUTHENTICATED: iDriveLab in der Medienliste + RHMI (Logo, Values, Control).",
                    color = Mist,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = autoRegisterHuMenu,
                onCheckedChange = onAutoRegisterHuMenu,
                enabled = !busy,
            )
        }
        if (accessory.attached) {
            Text(
                "Ankündigung: ${accessory.brand}  inst ${accessory.instanceId}  @ ${accessory.host}:${accessory.port}",
                color = Live,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                "Noch keine Car-Accessory-Ankündigung. myBMW am Fahrzeug verbinden (nicht nur Konto).",
                color = Mist,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hostDraft,
                onValueChange = { hostDraft = it },
                label = { Text("Host") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                enabled = !busy,
            )
            OutlinedTextField(
                value = portDraft,
                onValueChange = { portDraft = it.filter { ch -> ch.isDigit() }.take(5) },
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.45f),
                enabled = !busy,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = {
                    onEndpoint(hostDraft, portDraft)
                },
                enabled = !busy,
            ) { Text("Speichern") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onAnnouncement,
                enabled = !busy && accessory.attached,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Color(0xFF062044)),
            ) { Text("Über Ankündigung") }
            OutlinedButton(onClick = onManual, enabled = !busy, shape = ControlShape) {
                Text("Host:Port")
            }
            OutlinedButton(onClick = onScan, enabled = !busy, shape = ControlShape) {
                Text("Scan 4004–8")
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: lab.idrive.console.bluetooth.BtDevice,
    active: Boolean,
    onChannel: (String) -> Unit,
    onSpp: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) Color(0xFF142033) else Panel)
            .border(1.dp, if (active) Signal.copy(alpha = 0.7f) else Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(device.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                if (device.bonded) "gekoppelt" else "gefunden",
                color = if (device.bonded) Live else Mist,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Text(device.address, fontFamily = FontFamily.Monospace, color = Mist, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            TextButton(onClick = { onChannel(device.address) }) { Text("Kanal 6") }
            TextButton(onClick = { onSpp(device.address) }) { Text("SPP-UUID") }
        }
    }
}

@Composable
private fun SessionTab(
    open: lab.idrive.session.StoredSession?,
    sessions: List<lab.idrive.session.SessionSummary>,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
) {
    if (open != null) {
        SessionDetail(open, onBack, onSend)
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        if (sessions.isEmpty()) {
            item { Text("Noch keine Session.", color = Mist) }
        }
        items(sessions, key = { it.sessionId }) { session ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .border(1.dp, Line, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    EventTime.formatSessionStarted(session.startedAt),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    EventTime.formatSessionStorageId(session.sessionId),
                    fontFamily = FontFamily.Monospace,
                    color = Mist,
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LayerPill("BT", session.bluetooth)
                    LayerPill("RFCOMM", session.rfcomm)
                    LayerPill("BCL", session.bcl)
                    LayerPill("Etch", session.etch)
                }
                Text(
                    buildString {
                        append("${session.state}   ·   ${session.eventCount} Ereignisse   ·   ${session.unknownCount} unbekannt")
                        session.capabilityEntries?.let { append("   ·   Capabilities $it") }
                    },
                    color = Mist,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onOpen(session.sessionId) }) { Text("Öffnen") }
                    TextButton(onClick = { onSend(session.sessionId) }) { Text("Senden") }
                }
            }
        }
    }
}

@Composable
private fun LayerPill(label: String, value: String) {
    val (bg, fg) = when (value) {
        LayerState.SEEN -> Color(0xFF123226) to Live
        LayerState.FAULT -> Color(0xFF3A1818) to Fault
        else -> PanelRaised to Mist
    }
    Text(
        "$label ${layerWord(value)}",
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = fg,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun SessionDetail(
    session: lab.idrive.session.StoredSession,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
) {
    val summary = session.summary
    val shown = session.events.takeLast(500)
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Zurück") }
            TextButton(onClick = { onSend(summary.sessionId) }) { Text("Senden") }
        }
        Text(
            EventTime.formatSessionStarted(summary.startedAt),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            EventTime.formatSessionStorageId(summary.sessionId),
            fontFamily = FontFamily.Monospace,
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        val meta = session.metadata
        Text(
            "Peer  ${meta.headUnit.model}  ·  linkProfile=${meta.linkProfile}  ·  ${meta.headUnit.evidence}",
            color = if (meta.linkProfile == "idrivesim") Mist else Live,
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 10.dp),
        ) {
            LayerPill("BT", summary.bluetooth)
            LayerPill("RFCOMM", summary.rfcomm)
            LayerPill("BCL", summary.bcl)
            LayerPill("Etch", summary.etch)
        }
        CapabilitiesBlock(session.capabilities)
        if (session.events.size > shown.size) {
            Text("Anzeige: die letzten ${shown.size} von ${session.events.size}", color = Mist, style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Line)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(shown, key = { it.seq }) { event ->
                Text(
                    eventLine(event),
                    fontFamily = FontFamily.Monospace,
                    color = Paper.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun CapabilitiesBlock(document: CapabilitiesDocument?) {
    if (document == null || document.evidence == "UNKNOWN" || document.items.isEmpty()) {
        Text("Capabilities  noch nicht dekodiert", color = Mist, style = MaterialTheme.typography.bodyMedium)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        Text(
            "RHMI-Capabilities  ${document.entryCount} Merkmale",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Quelle  ${document.linkProfile}  ·  Katalog ${document.evidence}",
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        document.capturedAt?.let {
            Text("Erfasst  ${EventTime.formatSessionStarted(it)}", color = Mist, style = MaterialTheme.typography.bodySmall)
        }
        val preview = document.items.take(12)
        preview.forEach { row ->
            Text(
                "${row.key}  =  ${row.value}",
                fontFamily = FontFamily.Monospace,
                color = Paper.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (document.items.size > preview.size) {
            Text("… ${document.items.size - preview.size} weitere in capabilities.json", color = Mist, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RhmiTab(
    phase: LinkPhase,
    authPhase: AuthPhase,
    experiment: RhmiExperimentSnapshot,
    onSelectBundle: (RhmiBundleMode) -> Unit,
    onRegisterMenu: (Boolean) -> Unit,
    onBootstrap: () -> Unit,
    onRegisterMenuEntry: () -> Unit,
    onRefresh: () -> Unit,
    onImportUri: (android.net.Uri) -> Unit,
) {
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onImportUri(uri)
        }
    }
    LaunchedEffect(Unit) { onRefresh() }
    val ready = phase == LinkPhase.CONNECTED && authPhase == AuthPhase.AUTHENTICATED
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("RHMI-Feldexperimente", style = MaterialTheme.typography.titleMedium)
        Text(
            "Desk zuerst: tools/rhmi-digest-matrix.py. Hier: Bootstrap mit gewähltem DESCRIPTION-Bündel; " +
                "LAB_DIAG protokolliert checkResource/setResource/initialize.",
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        if (!ready) {
            Text("Verbunden + AUTHENTICATED nötig.", color = Color(0xFFE8B86D), style = MaterialTheme.typography.bodyMedium)
        }
        Text("Bündel", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RhmiBundleMode.entries.forEach { mode ->
                val selected = experiment.bundleMode == mode
                OutlinedButton(
                    onClick = { onSelectBundle(mode) },
                    colors = if (selected) {
                        ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF1A3358))
                    } else {
                        ButtonDefaults.outlinedButtonColors()
                    },
                ) {
                    Text(
                        when (mode) {
                            RhmiBundleMode.AUTHORIZED -> "Authorized"
                            RhmiBundleMode.LAB_MENU -> "Lab XML"
                            RhmiBundleMode.LAB_MINIMAL -> "Minimal"
                            RhmiBundleMode.IMPORTED -> "Import"
                        },
                    )
                }
            }
        }
        Text("${experiment.bundleLabel}  ·  ${experiment.descriptionBytes} B", color = Paper)
        if (experiment.descriptionSha256.isNotBlank()) {
            Text(
                "sha256  ${experiment.descriptionSha256.take(16)}…",
                fontFamily = FontFamily.Monospace,
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Nach Bootstrap AM+Menü")
            Switch(checked = experiment.registerMenuAfterBootstrap, onCheckedChange = onRegisterMenu)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBootstrap, enabled = ready) {
                Text("Bootstrap starten")
            }
            OutlinedButton(onClick = onRegisterMenuEntry, enabled = ready) {
                Text("Menüeintrag")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) }) {
                Text("XML importieren")
            }
        }
        Text(
            "Menüeintrag: nach erfolgreichem Bootstrap nur AM (`am_registerApp`). Sonst RHMI+AM in einem Lauf. " +
                "Schalter oben = AM direkt nach Bootstrap.",
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        Text("Status: ${experiment.bootstrapState}", color = Signal)
        experiment.lastLogLines.forEach { line ->
            Text(line, fontFamily = FontFamily.Monospace, color = Paper.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HostTab(
    host: String,
    port: String,
    username: String,
    hasPassword: Boolean,
    onSave: (String, String, String, CharArray) -> Unit,
    onTest: () -> Unit,
    snapshot: SettingsSnapshot,
    onRefresh: () -> Unit,
    onUpdate: () -> Unit,
    onFetchSasApp: () -> Unit,
    onAaidriveLabUpdate: () -> Unit,
    onBasicLabUpdate: () -> Unit,
    onStatus: () -> Unit,
    onProbe: () -> Unit,
    onProbeF20: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Research-Host", style = MaterialTheme.typography.titleMedium)
        Text(
            "SSH für Inbox, Dist und Probes. Update-Workflow bleibt wie zuvor.",
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        ServerTab(
            host = host,
            port = port,
            username = username,
            hasPassword = hasPassword,
            onSave = onSave,
            onTest = onTest,
            embedded = true,
        )
        HorizontalDivider(color = Line)
        SettingsTab(
            snapshot = snapshot,
            onRefresh = onRefresh,
            onUpdate = onUpdate,
            onFetchSasApp = onFetchSasApp,
            onAaidriveLabUpdate = onAaidriveLabUpdate,
            onBasicLabUpdate = onBasicLabUpdate,
            onStatus = onStatus,
            onProbe = onProbe,
            onProbeF20 = onProbeF20,
            embedded = true,
        )
    }
}

@Composable
private fun SettingsTab(
    snapshot: SettingsSnapshot,
    onRefresh: () -> Unit,
    onUpdate: () -> Unit,
    onFetchSasApp: () -> Unit,
    onAaidriveLabUpdate: () -> Unit,
    onBasicLabUpdate: () -> Unit,
    onStatus: () -> Unit,
    onProbe: () -> Unit,
    onProbeF20: () -> Unit,
    embedded: Boolean = false,
) {
    Column(
        Modifier
            .then(if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .then(if (!embedded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(bottom = if (embedded) 0.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!embedded) {
            Text("Einstellungen", style = MaterialTheme.typography.titleMedium)
            Text(
                "Versionen und sichtbare Pakete. Session-Zeiten nutzen ${snapshot.timeZoneId.ifBlank { "Gerätezeit" }}.",
                color = Mist,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedButton(onClick = onRefresh, shape = ControlShape) { Text("Aktualisieren") }
        SettingsCard("iDriveLab") {
            Text("Version  ${snapshot.appVersion}  (${snapshot.versionCode})", style = MaterialTheme.typography.bodyLarge)
            Text("Zeitzone  ${snapshot.timeZoneId}", color = Mist, style = MaterialTheme.typography.bodyMedium)
        }
        SettingsCard("Probe (Plugin)") {
            if (snapshot.probePresent) {
                val label = snapshot.probeLabel.ifBlank { "ohne Label" }
                Text("probe.json auf dem Gerät: $label", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Keine probe.json — eingebaute Menüzeilen und Register.", color = Mist, style = MaterialTheme.typography.bodyMedium)
            }
        }
        SettingsCard("SAS-Material (Telefon)") {
            Text(
                snapshot.sasSecretsSummary.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Intern: files/secrets/ — beim Start aus APK-Asset, optional SFTP (siehe F20-SAS-APP-P7B.md).",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onFetchSasApp, modifier = Modifier.fillMaxWidth(), shape = ControlShape) {
                Text("SAS-Material holen (SFTP)")
            }
        }
        SettingsCard("myBMW / Connected (Sichtbarkeit)") {
            if (snapshot.oemPackages.isEmpty()) {
                Text("Kein OEM-Paket sichtbar. myBMW installiert?", color = Fault, style = MaterialTheme.typography.bodyMedium)
            } else {
                snapshot.oemPackages.forEach { row ->
                    Text(
                        row.packageName,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("Version  ${row.versionName}", color = Mist, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        SettingsCard(if (embedded) "Dist & Probes" else "Research-Host") {
            if (!embedded) {
                Text(
                    "SSH-Zugang speichern unter Server. Aktionen laden oder senden per SFTP.",
                    color = Mist,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onUpdate, shape = ControlShape, modifier = Modifier.weight(1f)) {
                    Text("Update holen")
                }
                OutlinedButton(onClick = onStatus, shape = ControlShape, modifier = Modifier.weight(1f)) {
                    Text("Status senden")
                }
            }
            Text(
                "Update holen — zuerst sas-app.p7b (SFTP), dann APK. Ohne SFTP: Material steckt ab 0.3.43 in der APK.",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onAaidriveLabUpdate, modifier = Modifier.fillMaxWidth(), shape = ControlShape) {
                Text("AAIdrive Lab holen")
            }
            Text(
                "AAIdrive Lab holen — idrive-lab/dist/AAIdrive-labdbg-debug.apk (parallele SAS-Debug-App).",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onBasicLabUpdate, modifier = Modifier.fillMaxWidth(), shape = ControlShape) {
                Text("iDrive Basic holen")
            }
            Text(
                "iDrive Basic holen — idrive-lab/dist/iDriveBasic-debug.apk (Produkt-Debug-APK, getrennt von iDriveLab).",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Status senden — schreibt einen JSON-Schnappschuss (Version, Link, SAS, Register) nach idrive-lab/inbox/status.",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onProbe, modifier = Modifier.fillMaxWidth(), shape = ControlShape) {
                Text("Ablauf holen")
            }
            Text(
                "Ablauf holen — lädt probe.json vom Server: Menüzeilen und CDS-Registernamen für die nächste Fahrt, ohne neue APK.",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onProbeF20, modifier = Modifier.fillMaxWidth(), shape = ControlShape) {
                Text("F20-Labor-Probe holen")
            }
            Text(
                "F20-Labor-Probe holen — lädt probe-f20-lab.json (voller Kit/AAIdrive CDS-Katalog, gestaffeltes Subscribe).",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (!embedded) {
            Text(
                "Verbindung unter Lab. Sessions senden unter Aufnahmen.",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = Signal, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

@Composable
private fun ServerTab(
    host: String,
    port: String,
    username: String,
    hasPassword: Boolean,
    onSave: (String, String, String, CharArray) -> Unit,
    onTest: () -> Unit,
    embedded: Boolean = false,
) {
    var hostText by remember(host) { mutableStateOf(host) }
    var portText by remember(port) { mutableStateOf(port) }
    var userText by remember(username) { mutableStateOf(username) }
    var passwordText by remember { mutableStateOf("") }
    Column(
        Modifier
            .then(if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .then(if (!embedded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(bottom = if (embedded) 0.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!embedded) {
            Text("Debian Research Server", style = MaterialTheme.typography.titleMedium)
            Text(
                "Sessions liegen unter idrive-lab/inbox nach Senden aus Aufnahmen.",
                color = Mist,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedTextField(hostText, { hostText = it }, label = { Text("Host / IP") }, modifier = Modifier.fillMaxWidth(), shape = ControlShape)
        OutlinedTextField(
            portText,
            { portText = it },
            label = { Text("Port") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = ControlShape,
        )
        OutlinedTextField(userText, { userText = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth(), shape = ControlShape)
        OutlinedTextField(
            passwordText,
            { passwordText = it },
            label = { Text(if (hasPassword) "Password, gesetzt" else "Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            shape = ControlShape,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val copy = passwordText.toCharArray()
                    passwordText = ""
                    onSave(hostText, portText, userText, copy)
                },
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = Signal, contentColor = Color(0xFF062044)),
            ) { Text("Speichern", fontWeight = FontWeight.Medium) }
            OutlinedButton(onClick = onTest, shape = ControlShape) { Text("Test") }
        }
    }
}

private fun eventLine(event: SessionEventRecord): String {
    val clock = EventTime.formatLive(event.timestamp)
    val hex = event.rawHex?.let { raw ->
        val grouped = raw.chunked(2).take(24).joinToString(" ")
        if (raw.length > 48) "$grouped …" else grouped
    }.orEmpty()
    val known = listOf("knownFraming", "knownHash", "knownMethod")
        .mapNotNull { key -> event.protocol[key]?.let { value -> "$key=$value" } }
        .joinToString(" ")
    return "$clock  ${event.name}  $known  $hex".trim()
}

private fun missingPermissions(context: android.content.Context): Array<String> {
    val required = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= 31) {
        required += Manifest.permission.BLUETOOTH_CONNECT
        required += Manifest.permission.BLUETOOTH_SCAN
    } else {
        required += Manifest.permission.BLUETOOTH
        required += Manifest.permission.ACCESS_FINE_LOCATION
    }
    if (Build.VERSION.SDK_INT >= 33) {
        required += Manifest.permission.POST_NOTIFICATIONS
    }
    return required.filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()
}
