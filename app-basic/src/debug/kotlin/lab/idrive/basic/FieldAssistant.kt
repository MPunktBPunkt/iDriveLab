package lab.idrive.basic

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.idrive.domain.BasicFieldRun
import lab.idrive.domain.DomainJson

@Composable
internal fun FieldAssistant(
    journal: FieldJournal,
    launch: MenuLaunch,
) {
    val history by journal.state.collectAsStateWithLifecycle()
    val runs = history.runs
    if (history.storageError) Text(stringResource(R.string.field_storage_error), color = MaterialTheme.colorScheme.error)
    if (runs.isEmpty() && launch == MenuLaunch.NORMAL) return
    BasicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.field_title), style = MaterialTheme.typography.titleMedium)
            if (launch != MenuLaunch.NORMAL) {
                val phone = (LocalContext.current.applicationContext as BasicApplication).phoneField
                val count = runs.filter { it.launch == launch.name && (it.launchSource == "PHONE") == phone }
                    .distinctBy { it.profile }.size
                Text(
                    stringResource(
                        R.string.field_progress,
                        count,
                        BasicRhmiCatalog.FIELD_RUN_PROFILE_IDS.size,
                    ),
                )
            }
            if (runs.isNotEmpty()) {
                FieldRunPicker(runs, journal)
                FieldExport(runs, journal)
            }
        }
    }
}

@Composable
private fun FieldRunPicker(
    runs: List<BasicFieldRun>,
    journal: FieldJournal,
) {
    val latest = runs.last()
    var selected by remember(latest.number) { mutableLongStateOf(latest.number) }
    var expanded by remember { mutableStateOf(false) }
    val run = runs.last { it.number == selected }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("#${run.number} · ${run.launch} · ${run.profile} ▾")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (entry in runs.asReversed()) {
                DropdownMenuItem(
                    text = { Text("#${entry.number} · ${entry.launch} · ${entry.profile}") },
                    onClick = {
                        selected = entry.number
                        expanded = false
                    },
                )
            }
        }
    }
    Text("AM: ${run.amPhase} · RHMI: ${run.rhmiPhase} · ${run.category}", style = MaterialTheme.typography.bodySmall)
    run.launchSource?.let { source ->
        val title = if (source == "PHONE") stringResource(R.string.field_phone) else source
        Text(stringResource(R.string.field_run_origin, title), style = MaterialTheme.typography.bodySmall)
    }
    val bootstrap = run.steps.filterNot { it.sendOnly }
    val writes = run.steps.filter { it.sendOnly }.takeLast(3)
    for (step in bootstrap + writes) {
        val resource = step.resource?.let { "$it · " }.orEmpty()
        Text(
            "$resource${step.operation.removePrefix("rhmi_")} · ${step.outcome} · ${step.elapsedMs} ms",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    val blocked = bootstrap.firstOrNull { it.outcome !in setOf("OK", "CACHED", "MISS") }
    val reason = listOfNotNull(blocked?.resource, blocked?.operation, blocked?.outcome, run.failure?.fieldReason())
        .distinct().joinToString(" · ")
    if (reason.isNotBlank()) {
        Text(stringResource(R.string.field_first_stop, reason), color = MaterialTheme.colorScheme.error)
    }
    InteractionEvidence(run)
    run.endReason?.let { Text(stringResource(R.string.field_end_reason, it), style = MaterialTheme.typography.bodySmall) }
    run.analysis?.let { analysis ->
      if (analysis.pendingReplies.isNotEmpty()) {
        Text(
          stringResource(R.string.field_pending_replies, analysis.pendingReplies.joinToString()),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
      if (analysis.missingReplies.isNotEmpty()) {
        Text(stringResource(R.string.field_missing_replies, analysis.missingReplies.joinToString()))
      }
      if (analysis.unconfirmedWrites.isNotEmpty()) {
        Text(stringResource(R.string.field_unconfirmed_writes, analysis.unconfirmedWrites.values.sum()))
      }
      if (run.droppedEvents > 0) {
        Text(stringResource(R.string.field_dropped_events, run.droppedEvents), color = MaterialTheme.colorScheme.error)
      }
    }
    Text(stringResource(R.string.field_observations), style = MaterialTheme.typography.labelLarge)
    for (key in HuObservation.FIELD_ASSISTANT) {
        val answer = run.observations[key.name]
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(key.label), Modifier.weight(1f))
            for (choice in listOf(true, false)) {
                FilterChip(
                    selected = choice == answer,
                    onClick = { journal.observe(run.number, key, choice.takeUnless { it == answer }) },
                    label = { Text(stringResource(if (choice) R.string.field_yes else R.string.field_no)) },
                )
            }
        }
    }
    var comment by remember(run.number) { mutableStateOf(run.comment) }
    OutlinedTextField(
        value = comment,
        onValueChange = { text ->
            if (text.length <= FIELD_COMMENT_LIMIT) {
                comment = text
                journal.comment(run.number, text)
            }
        },
        label = { Text(stringResource(R.string.field_comment, run.number)) },
        placeholder = { Text(stringResource(R.string.field_comment_example)) },
        supportingText = { Text("${comment.length}/$FIELD_COMMENT_LIMIT") },
        minLines = 2,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth(),
    )
    SendFieldRun(journal, run)
}

@Composable
private fun InteractionEvidence(run: BasicFieldRun) {
    if (run.rhmiPhase == "OFF") return
    val interaction = run.analysis?.interaction
    val open = stringResource(R.string.field_not_proven)
    val yes = stringResource(R.string.field_yes)
    val error = stringResource(R.string.field_response_error)
    fun reply(value: String?): String = when (value) {
        null -> open
        "OK" -> yes
        else -> "$error · $value"
    }
    val entries = buildList {
        add(R.string.field_focus_sent to if (interaction?.focusSent == true) yes else open)
        add(R.string.field_focus_reply to reply(interaction?.focusReply))
        if (run.profile == BasicRhmiCatalog.PROFILE_VEHICLE) {
            add(R.string.field_action_received to if (interaction?.actionId == VEHICLE_REFRESH_ACTION) yes else open)
        }
        if (run.profile == BasicRhmiCatalog.PROFILE_VEHICLE ||
            run.profile == BasicRhmiCatalog.E22_FIELD_PROFILE_ID
        ) {
            add(R.string.field_ack_sent to if (interaction?.ackSent == true) yes else open)
            add(R.string.field_ack_reply to reply(interaction?.ackReply))
        }
    }
    for ((label, value) in entries) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FieldExport(
    runs: List<BasicFieldRun>,
    journal: FieldJournal,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val report = journal.report().copy(exportedAtMs = System.currentTimeMillis())
                        val json = DomainJson.pretty.encodeToString(report)
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(json) }
                    }.isSuccess
                }
                Toast.makeText(context, if (ok) R.string.field_saved else R.string.field_export_error, Toast.LENGTH_LONG).show()
            }
        }
    }
    OutlinedButton(
        onClick = { export.launch("basic-field-runs-${runs.last().number}.json") },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.field_export, runs.size))
    }
}
