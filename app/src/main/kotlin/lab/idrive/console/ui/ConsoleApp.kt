package lab.idrive.console.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import lab.idrive.console.ConsoleTab
import lab.idrive.console.ConsoleViewModel
import lab.idrive.console.layerWord
import lab.idrive.domain.SessionEventRecord

@Composable
fun ConsoleApp(model: ConsoleViewModel = viewModel()) {
    val state by model.ui.collectAsState()
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.all { it }) {
            model.refreshBonded()
        }
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Text(
                    "iDriveLab",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                )
                TabRow(selectedTabIndex = state.tab.ordinal) {
                    Tab(selected = state.tab == ConsoleTab.LINK, onClick = { model.selectTab(ConsoleTab.LINK) }, text = { Text("Verbindung") })
                    Tab(selected = state.tab == ConsoleTab.SESSIONS, onClick = { model.selectTab(ConsoleTab.SESSIONS) }, text = { Text("Sessions") })
                    Tab(selected = state.tab == ConsoleTab.SERVER, onClick = { model.selectTab(ConsoleTab.SERVER) }, text = { Text("Server") })
                }
                if (state.notice.isNotBlank()) {
                    Text(
                        state.notice,
                        modifier = Modifier.padding(12.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
                when (state.tab) {
                    ConsoleTab.LINK -> LinkTab(
                        status = state.status,
                        scanning = state.scanning,
                        devices = state.devices,
                        live = state.live,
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
                            } else {
                                launcher.launch(missingPermissions(context))
                            }
                        },
                        onChannel = { model.connect(it, byChannel = true) },
                        onSpp = { model.connect(it, byChannel = false) },
                        onDisconnect = model::disconnect,
                    )
                    ConsoleTab.SESSIONS -> SessionTab(
                        open = state.openSession,
                        sessions = state.sessions,
                        onOpen = model::openSession,
                        onBack = model::closeSession,
                    )
                    ConsoleTab.SERVER -> ServerTab(
                        host = state.host,
                        port = state.port,
                        username = state.username,
                        hasPassword = state.hasPassword,
                        onSave = model::saveServer,
                        onTest = model::showSshUnavailable,
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkTab(
    status: String,
    scanning: Boolean,
    devices: List<lab.idrive.console.bluetooth.BtDevice>,
    live: List<String>,
    onScan: () -> Unit,
    onBonded: () -> Unit,
    onChannel: (String) -> Unit,
    onSpp: (String) -> Unit,
    onDisconnect: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Status: $status", fontFamily = FontFamily.Monospace)
        Text(
            "Nach dem Connect sendet die App nur das INIT-Magic 12 34 56 78. Kein SAS.",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBonded) { Text("Gekoppelt") }
            Button(onClick = onScan) { Text(if (scanning) "Suche…" else "Suchen") }
            Button(onClick = onDisconnect) { Text("Trennen") }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(devices, key = { it.address }) { device ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text("${device.name}  ${if (device.bonded) "gekoppelt" else "gefunden"}", fontFamily = FontFamily.Monospace)
                    Text(device.address, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onChannel(device.address) }) { Text("Kanal 6") }
                        TextButton(onClick = { onSpp(device.address) }) { Text("SPP-UUID") }
                    }
                }
                HorizontalDivider()
            }
            item {
                Text("Live", modifier = Modifier.padding(top = 8.dp))
            }
            items(live) { line ->
                Text(line, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SessionTab(
    open: lab.idrive.session.StoredSession?,
    sessions: List<lab.idrive.session.SessionSummary>,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    if (open != null) {
        SessionDetail(open, onBack)
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
        if (sessions.isEmpty()) {
            item { Text("Noch keine Session.", fontFamily = FontFamily.Monospace) }
        }
        items(sessions, key = { it.sessionId }) { session ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(session.sessionId, fontFamily = FontFamily.Monospace)
                Text(
                    "Bluetooth ${layerWord(session.bluetooth)}   RFCOMM ${layerWord(session.rfcomm)}   BCL ${layerWord(session.bcl)}   Etch ${layerWord(session.etch)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                )
                Text(
                    "${session.state}   ${session.eventCount} Ereignisse   ${session.unknownCount} unbekannt",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                )
                TextButton(onClick = { onOpen(session.sessionId) }) { Text("Öffnen") }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun SessionDetail(session: lab.idrive.session.StoredSession, onBack: () -> Unit) {
    val summary = session.summary
    val shown = session.events.takeLast(500)
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        TextButton(onClick = onBack) { Text("Zurück") }
        Text(summary.sessionId, fontFamily = FontFamily.Monospace)
        Text("Bluetooth  ${layerWord(summary.bluetooth)}", fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        Text("RFCOMM     ${layerWord(summary.rfcomm)}", fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        Text("BCL        ${layerWord(summary.bcl)}", fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        Text("Etch       ${layerWord(summary.etch)}", fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        Text(
            "Capabilities  nicht dekodiert",
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
        )
        if (session.events.size > shown.size) {
            Text("Anzeige: die letzten ${shown.size} von ${session.events.size}", fontSize = 12.sp)
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.seq }) { event ->
                Text(eventLine(event), fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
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
) {
    var hostText by remember(host) { mutableStateOf(host) }
    var portText by remember(port) { mutableStateOf(port) }
    var userText by remember(username) { mutableStateOf(username) }
    var passwordText by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Debian Research Server", style = MaterialTheme.typography.titleMedium)
        Text(
            "Die lokale Aufnahme funktioniert ohne diesen Server. Upload ist in dieser Version nicht eingebaut.",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        )
        OutlinedTextField(hostText, { hostText = it }, label = { Text("Host / IP") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            portText,
            { portText = it },
            label = { Text("Port") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(userText, { userText = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            passwordText,
            { passwordText = it },
            label = { Text(if (hasPassword) "Password (gesetzt)" else "Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val copy = passwordText.toCharArray()
                passwordText = ""
                onSave(hostText, portText, userText, copy)
            }) { Text("Speichern") }
            Button(onClick = onTest) { Text("Test") }
        }
    }
}

private fun eventLine(event: SessionEventRecord): String {
    val clock = event.timestamp.substringAfter('T').removeSuffix("Z").take(12)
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
