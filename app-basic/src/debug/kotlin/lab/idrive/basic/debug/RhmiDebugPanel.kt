package lab.idrive.basic.debug

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import android.widget.Toast
import lab.idrive.basic.R

@Composable
internal fun RhmiDebugPanel(channel: RhmiDebugChannel) {
  val context = LocalContext.current.applicationContext
    var mode by remember { mutableStateOf(channel.settings().channelMode) }
    var transport by remember { mutableStateOf(channel.settings().transport) }
    var tokenAuth by remember { mutableStateOf(channel.settings().tokenAuthEnabled) }
    val live by channel.liveStatus.collectAsState()
    val running = channel.isRunning()

    Text(stringResource(R.string.rhmi_debug_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.rhmi_debug_hint), style = MaterialTheme.typography.bodySmall)
    Text("${stringResource(R.string.rhmi_debug_mode)}: ${mode.name}")
    RowChoice(
        enabled = !running,
        labels = RhmiDebugChannelMode.entries.map { it.name },
        selected = mode.ordinal,
        onPick = { mode = RhmiDebugChannelMode.entries[it] },
    )
    Text("${stringResource(R.string.rhmi_debug_transport)}: ${transport.name}")
    RowChoice(
        enabled = !running,
        labels = RhmiDebugTransport.entries.map { it.name },
        selected = transport.ordinal,
        onPick = { transport = RhmiDebugTransport.entries[it] },
    )
    if (mode == RhmiDebugChannelMode.RAW_ETCH) {
        Text(
            stringResource(R.string.rhmi_debug_raw_warning),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    RowChoice(
        enabled = !running,
        labels = listOf(
            stringResource(R.string.rhmi_debug_token_off),
            stringResource(R.string.rhmi_debug_token_on),
        ),
        selected = if (tokenAuth) 1 else 0,
        onPick = {
            tokenAuth = it == 1
            channel.settings().tokenAuthEnabled = tokenAuth
        },
    )
    if (tokenAuth) {
        val clipboard = LocalClipboardManager.current
        val fullToken = channel.readTokenForUi()
        Text(
            stringResource(R.string.rhmi_debug_token_hint, fullToken.take(8) + "…"),
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                clipboard.setText(AnnotatedString(fullToken))
                Toast.makeText(context, R.string.rhmi_debug_token_copied, Toast.LENGTH_SHORT).show()
            },
        ) { Text(stringResource(R.string.rhmi_debug_copy_token)) }
    } else {
        Text(
            stringResource(R.string.rhmi_debug_token_disabled_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (running) {
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { channel.stop() },
        ) { Text(stringResource(R.string.rhmi_debug_stop)) }
    } else {
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = mode != RhmiDebugChannelMode.OFF,
            onClick = { channel.start(mode, transport) },
        ) { Text(stringResource(R.string.rhmi_debug_start)) }
    }
    Text(stringResource(R.string.rhmi_debug_status_heading), style = MaterialTheme.typography.labelLarge)
    StatusLine(live.hostReachable, stringResource(R.string.rhmi_debug_status_host))
    StatusLine(live.channelConnected, stringResource(R.string.rhmi_debug_status_channel))
    StatusLine(live.rhmiPhase == "READY", "${stringResource(R.string.rhmi_debug_status_rhmi)} ${live.rhmiPhase}")
    Text("RX ${live.rxCount} · TX ${live.txCount}")
    Text(
        stringResource(
            R.string.rhmi_debug_last,
            live.lastEvent ?: "—",
            live.lastActionId?.toString() ?: "—",
        ),
        style = MaterialTheme.typography.bodySmall,
    )
    if (live.debugSessionId.isNotBlank()) {
        Text(
            stringResource(R.string.rhmi_debug_session, live.debugSessionId.take(8)),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun StatusLine(ok: Boolean, label: String) {
    val mark = if (ok) "●" else "○"
    Text("$mark $label")
}

@Composable
private fun RowChoice(
    enabled: Boolean,
    labels: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
) {
    labels.forEachIndexed { index, label ->
        OutlinedButton(
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onPick(index) },
        ) {
            val prefix = if (index == selected) "▸ " else "  "
            Text("$prefix$label")
        }
    }
}