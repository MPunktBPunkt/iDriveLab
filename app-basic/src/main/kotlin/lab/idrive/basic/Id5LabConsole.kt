package lab.idrive.basic

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiMenuProfile

@Composable
internal fun Id5LabConsole(
    profile: RhmiMenuProfile,
    menu: HuMenuState,
    onExecute: suspend (RhmiDebugOp) -> lab.idrive.feature.rhmi.RhmiDebugOpResult,
    onExportEvidence: (String, Map<String, String>, List<String>, lab.idrive.feature.rhmi.RhmiDebugOpResult?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ready = menu.phase == MenuPhase.REGISTERED && menu.rhmiPhase == RhmiExperimentPhase.READY
    val handle = menu.rhmiHandle ?: 21

    var track by remember { mutableStateOf("hello world") }
    var artist by remember { mutableStateOf("iDrive Basic") }
    var album by remember { mutableStateOf("F20 RHMI Lab") }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var lastPublish by remember { mutableStateOf<lab.idrive.feature.rhmi.RhmiDebugOpResult?>(null) }
    var runId by remember { mutableStateOf(Id5LabEvidence.newRunId()) }

    val playlist = remember {
        mutableStateListOf("iDrive Basic", "hello world", "F20 RHMI Lab", "Test Track 01")
    }

    val monitor by Id5LabMonitor.lines.collectAsStateWithLifecycle()
    val lastAction by Id5LabMonitor.lastAction.collectAsStateWithLifecycle()
    var toolbarFilter by remember { mutableStateOf(false) }
    var ackFilter by remember { mutableStateOf(false) }
    var imageModelId by remember { mutableStateOf(456) }
    var slideshowSec by remember { mutableStateOf("1.0") }
    var slideshowJob by remember { mutableStateOf<Job?>(null) }
    var frame by remember { mutableStateOf(1) }
    var markHuVisible by remember { mutableStateOf(false) }
    val imageJournal by Id5LabImageJournal.entries.collectAsStateWithLifecycle()

    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        coverUri = uri
    }

    BasicCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.id5_lab_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.id5_lab_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Run $runId", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)

            OutlinedTextField(track, { track = it }, label = { Text(stringResource(R.string.id5_lab_track)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(artist, { artist = it }, label = { Text(stringResource(R.string.id5_lab_artist)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(album, { album = it }, label = { Text(stringResource(R.string.id5_lab_album)) }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickCover.launch("image/*") }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.id5_lab_select_cover))
                }
                Text(
                    if (coverUri != null) stringResource(R.string.id5_lab_cover_selected) else "—",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        val jpeg = coverUri?.let { Id5LabImage.loadJpeg(context, it) }
                            ?: return@launch Toast.makeText(context, R.string.id5_lab_cover_missing, Toast.LENGTH_SHORT).show()
                        val result = onExecute(
                            RhmiDebugOp.ShellApply(
                                title = track,
                                artist = artist,
                                album = album,
                                imageJpeg = jpeg,
                            ),
                        )
                        lastPublish = result
                        val msg = if (result.ok) R.string.id5_lab_publish_ok else R.string.id5_lab_publish_fail
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.id5_lab_publish)) }

            lastPublish?.detail?.get("published")?.let { published ->
                Text(
                    stringResource(R.string.id5_lab_last_publish, published),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Text(stringResource(R.string.id5_lab_playlist_heading), style = MaterialTheme.typography.labelLarge)
            playlist.forEachIndexed { index, row ->
                OutlinedTextField(
                    value = row,
                    onValueChange = { playlist[index] = it },
                    label = { Text("#${index + 1}") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { playlist.add("Zeile ${playlist.size + 1}") },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.id5_lab_playlist_add)) }
                Button(
                    onClick = {
                        scope.launch {
                            val result = onExecute(
                                RhmiDebugOp.SetPhonePlaylist(
                                    handle = handle,
                                    rowLabels = playlist.filter { it.isNotBlank() },
                                ),
                            )
                            lastPublish = result
                            Toast.makeText(
                                context,
                                if (result.ok) R.string.id5_lab_playlist_ok else R.string.id5_lab_playlist_fail,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    enabled = ready && playlist.any { it.isNotBlank() },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.id5_lab_playlist_publish)) }
            }

            Text(stringResource(R.string.id5_lab_image_heading), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(455, 456).forEach { id ->
                    FilterChip(
                        selected = imageModelId == id,
                        onClick = { imageModelId = id },
                        label = { Text("$id") },
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = markHuVisible, onCheckedChange = { markHuVisible = it })
                Text(
                    stringResource(R.string.id5_lab_image_hu_visible),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                stringResource(R.string.id5_lab_image_journal_count, imageJournal.size),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            val fid = frame++
                            val hu = if (markHuVisible) true else null
                            val result = Id5LabImageJournal.sendTestFrame(
                                onExecute = onExecute,
                                handle = handle,
                                frameId = fid,
                                modelId = imageModelId,
                                huVisible = hu,
                            )
                            Toast.makeText(
                                context,
                                if (result.ok) R.string.id5_lab_publish_ok else R.string.id5_lab_publish_fail,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    enabled = ready,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.id5_lab_image_send_test)) }
                OutlinedButton(onClick = { Id5LabImageJournal.clear() }) {
                    Text(stringResource(R.string.id5_lab_image_clear_journal))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    slideshowSec,
                    { if (it.length <= 4) slideshowSec = it },
                    label = { Text(stringResource(R.string.id5_lab_image_interval)) },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        slideshowJob?.cancel()
                        val intervalMs = ((slideshowSec.toDoubleOrNull() ?: 1.0) * 1000).toLong().coerceAtLeast(250)
                        slideshowJob = scope.launch {
                            var n = frame
                            while (isActive) {
                                val hu = if (markHuVisible) true else null
                                Id5LabImageJournal.sendTestFrame(
                                    onExecute = onExecute,
                                    handle = handle,
                                    frameId = n,
                                    modelId = imageModelId,
                                    huVisible = hu,
                                )
                                frame = ++n
                                delay(intervalMs)
                            }
                        }
                    },
                    enabled = ready && slideshowJob == null,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.id5_lab_image_start)) }
                OutlinedButton(
                    onClick = {
                        slideshowJob?.cancel()
                        slideshowJob = null
                    },
                    enabled = slideshowJob != null,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.id5_lab_image_stop)) }
            }

            Text(stringResource(R.string.id5_lab_monitor_heading), style = MaterialTheme.typography.labelLarge)
            lastAction?.let {
                Text(
                    stringResource(R.string.id5_lab_last_action, it.actionId),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                onExecute(
                                    RhmiDebugOp.AckActionEvent(
                                        handle = handle,
                                        actionId = it.actionId,
                                        confirmId = 1,
                                        provenance = "ID5_LAB",
                                    ),
                                )
                            }
                        },
                        enabled = ready,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.id5_lab_ack_confirm)) }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                onExecute(
                                    RhmiDebugOp.AckActionEvent(
                                        handle = handle,
                                        actionId = it.actionId,
                                        confirmId = null,
                                        provenance = "ID5_LAB",
                                    ),
                                )
                            }
                        },
                        enabled = ready,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.id5_lab_ack_plain)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = toolbarFilter,
                    onClick = {
                        toolbarFilter = !toolbarFilter
                        Id5LabMonitor.setToolbarFilter(toolbarFilter)
                    },
                    label = { Text("198–243") },
                )
                FilterChip(
                    selected = ackFilter,
                    onClick = {
                        ackFilter = !ackFilter
                        Id5LabMonitor.setAckFilter(ackFilter)
                    },
                    label = { Text("ACK") },
                )
                OutlinedButton(onClick = { Id5LabMonitor.clear() }) { Text(stringResource(R.string.id5_lab_clear)) }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (line in monitor.asReversed()) {
                    Text(
                        Id5LabMonitor.formatLine(line),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                if (monitor.isEmpty()) {
                    Text(stringResource(R.string.id5_lab_monitor_empty), style = MaterialTheme.typography.bodySmall)
                }
            }

            Button(
                onClick = {
                    onExportEvidence(
                        runId,
                        mapOf("track" to track, "artist" to artist, "album" to album, "cover" to (coverUri?.toString() ?: "")),
                        playlist.toList(),
                        lastPublish,
                    )
                    runId = Id5LabEvidence.newRunId()
                    Toast.makeText(context, R.string.id5_lab_evidence_saved, Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.id5_lab_export_evidence)) }
        }
    }
}