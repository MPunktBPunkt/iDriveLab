package lab.idrive.basic

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.feature.rhmi.e22.ObservedRhmiSnapshot
import lab.idrive.feature.rhmi.e22.RhmiMirrorObservedSession
import lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant
import lab.idrive.feature.rhmi.id5.Id5State12ProbeSend
import lab.idrive.feature.rhmi.id5.Id5State12ProbeStage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenTabBody(
    dashboard: Dashboard,
    mirror: HuMenuState,
    mirrorObserved: ObservedRhmiSnapshot,
    live: Boolean,
    onActivate: () -> Unit,
    onStop: () -> Unit,
    onProbeSend: suspend (Id5State12ProbeStage, Id5State12ChromeVariant, Boolean) -> State12ProbeSendResult,
    onCustomSend: suspend (ByteArray, FullScreenCustomTarget, Id5State12ProbeStage, Id5State12ChromeVariant, Boolean) -> State12ProbeSendResult,
    diagMenu: MenuTab,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var customTarget by remember { mutableStateOf(FullScreenCustomTarget.COVER_456) }
    var stageExpanded by remember { mutableStateOf(false) }
    var selectedStage by remember { mutableStateOf(Id5State12ProbeStage.STAGE_1) }
    var chromeVariant by remember { mutableStateOf(Id5State12ChromeVariant.HIDE_TOOLBAR_LIST) }
    var unsafeSend by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileUri = uri
            fileName = uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
        }
    }

    LaunchedEffect(mirror.phase, mirror.rhmiPhase) {
        if (mirror.phase == MenuPhase.REGISTERED && mirror.rhmiPhase == RhmiExperimentPhase.READY) {
            RhmiMirrorObservedSession.beginFocusVisibleWait(Id5State12ProbeSend.HMI_STATE_ID)
        }
    }

    val mirrorActive = mirror.phase != MenuPhase.IDLE
    val registering = mirror.phase == MenuPhase.REGISTERING
    val ready = mirror.phase == MenuPhase.REGISTERED && mirror.rhmiPhase == RhmiExperimentPhase.READY
    val focusStateId = Id5State12ProbeSend.HMI_STATE_ID
    val focusConfirmed = mirrorObserved.focusVisibleConfirmedStateId == focusStateId
    val maySend = ready && (focusConfirmed || unsafeSend)
    val controlsEnabled = maySend && !sending && live

    BasicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.fullscreen_tab_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.state12_probe_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!mirrorActive) {
                Button(
                    onClick = {
                        if (!live) {
                            Toast.makeText(context, R.string.menu_offline_hint, Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        onActivate()
                        status = null
                    },
                    enabled = live,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.fullscreen_activate)) }
            } else {
                MirrorStatusLines(mirror, mirrorObserved, focusStateId, focusConfirmed, unsafeSend)
                mirror.failure?.let {
                    Text(
                        stringResource(R.string.menu_failure, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedButton(
                    onClick = {
                        onStop()
                        status = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.fullscreen_stop)) }
            }

            if (mirrorActive && !ready && !registering) {
                Text(
                    stringResource(R.string.fullscreen_need_ready),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (mirrorActive && ready && !focusConfirmed && !unsafeSend) {
                Text(
                    stringResource(R.string.state12_probe_need_focus, focusStateId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            if (mirrorActive) {
                Text(stringResource(R.string.state12_probe_open_hint), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.state12_probe_stage_heading), style = MaterialTheme.typography.labelLarge)
                ExposedDropdownMenuBox(
                    expanded = stageExpanded,
                    onExpandedChange = { if (ready) stageExpanded = it },
                ) {
                    TextField(
                        value = stageLabel(selectedStage),
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(stageExpanded) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    ExposedDropdownMenu(
                        expanded = stageExpanded,
                        onDismissRequest = { stageExpanded = false },
                    ) {
                        Id5State12ProbeStage.entries.forEach { stage ->
                            DropdownMenuItem(
                                text = { Text(stageLabel(stage)) },
                                onClick = {
                                    selectedStage = stage
                                    stageExpanded = false
                                },
                            )
                        }
                    }
                }

                Text(stringResource(R.string.state12_probe_variant_heading), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = chromeVariant == Id5State12ChromeVariant.HIDE_TOOLBAR_LIST,
                        onClick = { chromeVariant = Id5State12ChromeVariant.HIDE_TOOLBAR_LIST },
                        enabled = ready,
                    )
                    Text(
                        stringResource(R.string.state12_probe_variant_hide),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = chromeVariant == Id5State12ChromeVariant.PUSH_TOOLBAR_LIST_OFFSCREEN,
                        onClick = { chromeVariant = Id5State12ChromeVariant.PUSH_TOOLBAR_LIST_OFFSCREEN },
                        enabled = ready,
                    )
                    Text(
                        stringResource(R.string.state12_probe_variant_push),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = unsafeSend, onCheckedChange = { unsafeSend = it }, enabled = ready)
                    Text(
                        stringResource(R.string.state12_probe_unsafe_send),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Text(stringResource(R.string.fullscreen_file_heading), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = customTarget == FullScreenCustomTarget.COVER_456,
                        onClick = { customTarget = FullScreenCustomTarget.COVER_456 },
                        enabled = ready,
                    )
                    Text(stringResource(R.string.fullscreen_custom_target_cover), style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = customTarget == FullScreenCustomTarget.PROBE_528,
                        onClick = { customTarget = FullScreenCustomTarget.PROBE_528 },
                        enabled = ready,
                    )
                    Text(stringResource(R.string.fullscreen_custom_target_probe), style = MaterialTheme.typography.bodySmall)
                }
                TextField(
                    value = fileName ?: stringResource(R.string.fullscreen_file_none),
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickFile.launch(arrayOf("image/*")) },
                        enabled = ready && !sending && live,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.fullscreen_pick_file)) }
                    Button(
                        onClick = {
                            val uri = fileUri ?: return@Button
                            scope.launch {
                                sending = true
                                val bytes = runCatching {
                                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                }.getOrNull()
                                if (bytes == null || bytes.isEmpty()) {
                                    Toast.makeText(context, R.string.fullscreen_file_read_fail, Toast.LENGTH_SHORT).show()
                                    sending = false
                                    return@launch
                                }
                                val result = onCustomSend(bytes, customTarget, selectedStage, chromeVariant, unsafeSend)
                                status = probeStatusLine(context, result)
                                sending = false
                            }
                        },
                        enabled = controlsEnabled && fileUri != null,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.fullscreen_send_file)) }
                }

                Button(
                    onClick = {
                        scope.launch {
                            sending = true
                            val result = onProbeSend(selectedStage, chromeVariant, unsafeSend)
                            status = probeStatusLine(context, result)
                            sending = false
                        }
                    },
                    enabled = controlsEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.state12_probe_send)) }

                Text(
                    status ?: context.getString(R.string.fullscreen_status_idle),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FullScreenDiagFooter(dashboard, diagMenu, mirror)
    }
}

@Composable
private fun MirrorStatusLines(
    mirror: HuMenuState,
    observed: ObservedRhmiSnapshot,
    focusStateId: Int,
    focusConfirmed: Boolean,
    unsafeSend: Boolean,
) {
    val phase = when (mirror.phase) {
        MenuPhase.IDLE -> stringResource(R.string.menu_phase_idle)
        MenuPhase.REGISTERING -> stringResource(R.string.menu_phase_registering)
        MenuPhase.REGISTERED -> stringResource(R.string.menu_phase_registered)
        MenuPhase.FAILED -> stringResource(R.string.menu_phase_failed)
    }
    val rhmi = when (mirror.rhmiPhase) {
        RhmiExperimentPhase.OFF -> "RHMI · —"
        RhmiExperimentPhase.BOOTSTRAPPING -> stringResource(R.string.menu_rhmi_bootstrap)
        RhmiExperimentPhase.READY -> stringResource(R.string.menu_rhmi_ready)
        RhmiExperimentPhase.FAILED -> stringResource(R.string.menu_rhmi_failed, mirror.rhmiFailure.orEmpty())
    }
    val focus = when {
        focusConfirmed -> stringResource(R.string.state12_probe_focus_confirmed, focusStateId)
        unsafeSend -> stringResource(R.string.state12_probe_focus_unsafe)
        else -> stringResource(
            R.string.state12_probe_focus_pending,
            focusStateId,
            observed.observedHuState.stateId?.toString() ?: "?",
        )
    }
    Text(stringResource(R.string.fullscreen_status_am, phase), style = MaterialTheme.typography.bodySmall)
    Text(stringResource(R.string.fullscreen_status_rhmi, rhmi), style = MaterialTheme.typography.bodySmall)
    Text(focus, style = MaterialTheme.typography.bodySmall)
}

private fun stageLabel(stage: Id5State12ProbeStage): String =
    "S${stage.level} · ${stage.layoutWidth}×${stage.layoutHeight} @ ${stage.positionX},${stage.positionY}"

private fun probeStatusLine(context: android.content.Context, result: State12ProbeSendResult): String =
    if (result.ok) {
        val extra = buildString {
            if (result.focusWaitSkipped) append(" unsafe-focus")
        }
        context.getString(
            R.string.state12_probe_status_sent,
            result.stageLevel,
            result.jpegBytes,
            result.sendDurationMs,
        ) + extra
    } else {
        val step = result.failedStep?.let { " [$it]" }.orEmpty()
        context.getString(R.string.fullscreen_status_failed, (result.error ?: "?") + step)
    }