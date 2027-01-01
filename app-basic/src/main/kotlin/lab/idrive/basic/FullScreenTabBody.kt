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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.feature.rhmi.e22.ObservedRhmiSnapshot
import lab.idrive.feature.rhmi.e22.RhmiMirrorObservedSession
import lab.idrive.feature.rhmi.id5.Id5RaImageSlot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenTabBody(
    dashboard: Dashboard,
    mirror: HuMenuState,
    mirrorObserved: ObservedRhmiSnapshot,
    live: Boolean,
    onActivate: () -> Unit,
    onStop: () -> Unit,
    onSend: suspend (FullScreenImageRequest) -> FullScreenSendResult,
    diagMenu: MenuTab,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var profileExpanded by remember { mutableStateOf(false) }
    var targetExpanded by remember { mutableStateOf(false) }
    var selectedProfile by remember { mutableStateOf(FullScreenTestProfileId.STANDARD_512_288) }
    var selectedTarget by remember { mutableStateOf<Id5RaImageSlot>(Id5RaImageSlot.CoverState24) }
    var unsafeSend by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTarget.hmiStateId) {
        RhmiMirrorObservedSession.beginFocusVisibleWait(selectedTarget.hmiStateId)
    }

    val mirrorActive = mirror.phase != MenuPhase.IDLE
    val registering = mirror.phase == MenuPhase.REGISTERING
    val ready = mirror.phase == MenuPhase.REGISTERED && mirror.rhmiPhase == RhmiExperimentPhase.READY
    val focusConfirmed = mirrorObserved.focusVisibleConfirmedStateId == selectedTarget.hmiStateId
    val maySend = ready && (focusConfirmed || unsafeSend)
    val controlsEnabled = maySend && !sending && live

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileUri = uri
            fileName = uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
        }
    }

    BasicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.fullscreen_tab_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.fullscreen_mirror_hint),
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
                MirrorStatusLines(mirror, mirrorObserved, selectedTarget, focusConfirmed, unsafeSend)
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
                    stringResource(
                        R.string.fullscreen_need_visible,
                        selectedTarget.hmiStateId,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            if (mirrorActive) {
                Text(stringResource(R.string.fullscreen_target_heading), style = MaterialTheme.typography.labelLarge)
                ExposedDropdownMenuBox(
                    expanded = targetExpanded,
                    onExpandedChange = { if (ready) targetExpanded = it },
                ) {
                    TextField(
                        value = targetLabel(selectedTarget),
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(targetExpanded) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    ExposedDropdownMenu(
                        expanded = targetExpanded,
                        onDismissRequest = { targetExpanded = false },
                    ) {
                        Id5RaImageSlot.fullscreenChoices.forEach { slot ->
                            DropdownMenuItem(
                                text = { Text(targetLabel(slot), maxLines = 2) },
                                onClick = {
                                    selectedTarget = slot
                                    targetExpanded = false
                                },
                            )
                        }
                    }
                }
                if (selectedTarget != Id5RaImageSlot.CoverState24) {
                    Text(
                        stringResource(R.string.fullscreen_target_unverified_f20, selectedTarget.modelId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = unsafeSend, onCheckedChange = { unsafeSend = it }, enabled = ready)
                    Text(
                        stringResource(R.string.fullscreen_unsafe_send),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Text(stringResource(R.string.fullscreen_file_heading), style = MaterialTheme.typography.labelLarge)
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
                        enabled = controlsEnabled,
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
                                val result = onSend(
                                    FullScreenImageRequest(
                                        source = FullScreenImageSource.FILE,
                                        payload = bytes,
                                        target = selectedTarget,
                                        unsafeWithoutVisible = unsafeSend,
                                        originalFileName = fileName,
                                    ),
                                )
                                status = fullscreenStatusLine(context, result)
                                sending = false
                            }
                        },
                        enabled = controlsEnabled && fileUri != null,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.fullscreen_send_file)) }
                }

                Text(stringResource(R.string.fullscreen_profile_heading), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ExposedDropdownMenuBox(
                        expanded = profileExpanded,
                        onExpandedChange = { if (controlsEnabled) profileExpanded = it },
                        modifier = Modifier.weight(1f),
                    ) {
                        TextField(
                            value = profileLabel(selectedProfile),
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(profileExpanded) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        ExposedDropdownMenu(
                            expanded = profileExpanded,
                            onDismissRequest = { profileExpanded = false },
                        ) {
                            FullScreenTestProfileId.entries.forEach { profile ->
                                DropdownMenuItem(
                                    text = {
                                        Text(profileLabel(profile), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    onClick = {
                                        selectedProfile = profile
                                        profileExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                sending = true
                                val bytes = Id5LabTestPattern.jpeg(
                                    frame = (System.currentTimeMillis() % 10_000).toInt(),
                                    width = selectedProfile.width,
                                    height = selectedProfile.height,
                                    modelId = selectedTarget.modelId,
                                )
                                val result = onSend(
                                    FullScreenImageRequest(
                                        source = FullScreenImageSource.TEST_PATTERN,
                                        payload = bytes,
                                        target = selectedTarget,
                                        profile = selectedProfile,
                                        unsafeWithoutVisible = unsafeSend,
                                    ),
                                )
                                status = fullscreenStatusLine(context, result)
                                sending = false
                            }
                        },
                        enabled = controlsEnabled,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.fullscreen_send_profile)) }
                }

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
    target: Id5RaImageSlot,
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
        focusConfirmed -> stringResource(R.string.fullscreen_focus_confirmed, target.hmiStateId)
        unsafeSend -> stringResource(R.string.fullscreen_focus_unsafe)
        else -> stringResource(
            R.string.fullscreen_focus_pending,
            target.hmiStateId,
            observed.observedHuState.stateId?.toString() ?: "?",
        )
    }
    Text(stringResource(R.string.fullscreen_status_am, phase), style = MaterialTheme.typography.bodySmall)
    Text(stringResource(R.string.fullscreen_status_rhmi, rhmi), style = MaterialTheme.typography.bodySmall)
    Text(focus, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun targetLabel(slot: Id5RaImageSlot): String = when (slot) {
    Id5RaImageSlot.CoverState24 -> stringResource(R.string.fullscreen_target_cover_456)
    Id5RaImageSlot.Image441State10 -> stringResource(R.string.fullscreen_target_image_441)
    Id5RaImageSlot.Image453State10 -> stringResource(R.string.fullscreen_target_image_453)
    Id5RaImageSlot.Image528State12 -> stringResource(R.string.fullscreen_target_image_528)
    Id5RaImageSlot.Image615State23 -> stringResource(R.string.fullscreen_target_image_615)
}

@Composable
private fun profileLabel(profile: FullScreenTestProfileId): String = when (profile) {
    FullScreenTestProfileId.STANDARD_512_288 -> stringResource(R.string.fullscreen_profile_standard)
    FullScreenTestProfileId.DISPLAY_800_480 -> stringResource(R.string.fullscreen_profile_display)
    FullScreenTestProfileId.SMALL_256_144 -> stringResource(R.string.fullscreen_profile_small)
    FullScreenTestProfileId.MINIMAL_128_72 -> stringResource(R.string.fullscreen_profile_minimal)
}

private fun fullscreenStatusLine(context: android.content.Context, result: FullScreenSendResult): String =
    if (result.ok) {
        val extra = buildString {
            if (result.visibleWaitSkipped) append(" unsafe-visible")
            result.failedStep?.let { append(" step=$it") }
        }
        context.getString(
            R.string.fullscreen_status_sent,
            result.jpegBytes,
            result.sendDurationMs,
            result.wireRequestId ?: -1L,
        ) + extra
    } else {
        val step = result.failedStep?.let { " [$it]" }.orEmpty()
        context.getString(R.string.fullscreen_status_failed, (result.error ?: "?") + step)
    }