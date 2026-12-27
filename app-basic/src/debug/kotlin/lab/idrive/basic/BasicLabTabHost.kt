package lab.idrive.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import lab.idrive.basic.debug.RhmiLabOperatorCoordinator

@Composable
internal fun BasicLabTabHost() {
    val app = LocalContext.current.applicationContext as BasicApplication
    val ui by app.rhmiDebug.labOperator.uiState.collectAsState()
    var commentDraft by rememberSaveable { mutableStateOf("") }
    var showCommentFor by remember { mutableStateOf<String?>(null) }
    var chatDraft by rememberSaveable { mutableStateOf("") }
    val facade = app.rhmiDebug.labOperator

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.lab_tab_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            stringResource(R.string.lab_vehicle_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        BasicCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabStatusRow(
                    label = stringResource(R.string.lab_debug_channel),
                    value = if (ui.debugChannelOpen) {
                        stringResource(R.string.lab_channel_open)
                    } else {
                        stringResource(R.string.lab_channel_closed)
                    },
                    emphasis = if (ui.debugChannelOpen) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                LabStatusRow(
                    label = stringResource(R.string.lab_cursor),
                    value = if (ui.cursorConnected) {
                        stringResource(R.string.lab_connected)
                    } else {
                        stringResource(R.string.lab_disconnected)
                    },
                    emphasis = if (ui.cursorConnected) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                if (ui.debugChannelOpen && !ui.cursorConnected) {
                    Text(
                        stringResource(R.string.lab_cursor_wait_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusRow(stringResource(R.string.lab_debug_mode), ui.debugMode)
                StatusRow(stringResource(R.string.lab_rhmi), ui.rhmiPhase)
                if (ui.experimentId.isNotEmpty()) {
                    StatusRow(stringResource(R.string.lab_experiment), ui.experimentId)
                }
                if (ui.stepLabel.isNotEmpty()) {
                    StatusRow(stringResource(R.string.lab_step), ui.stepLabel)
                }
                ui.lastEvent?.let { StatusRow(stringResource(R.string.lab_last_event), it) }
            }
        }

        BasicCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.lab_instruction_heading), style = MaterialTheme.typography.titleMedium)
                if (ui.instructionText.isEmpty()) {
                    Text(
                        stringResource(R.string.lab_no_instruction),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (ui.instructionTitle.isNotEmpty()) {
                        Text(ui.instructionTitle, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(ui.instructionText, style = MaterialTheme.typography.bodyLarge)
                    if (ui.expectedHint.isNotEmpty()) {
                        Text(
                            stringResource(R.string.lab_expected, ui.expectedHint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (ui.statusLine.isNotEmpty()) {
                        Text(ui.statusLine, style = MaterialTheme.typography.labelLarge)
                    }
                    OperatorResponseButtons(
                        responses = ui.activeResponses,
                        enabled = ui.cursorConnected && !ui.operatorBusy && ui.instructionId.isNotEmpty(),
                        onResponse = { r ->
                            if (r == "KOMMENTAR") {
                                commentDraft = ""
                                showCommentFor = ui.instructionId
                            } else {
                                facade.submitOperatorResponse(r, null)
                            }
                        },
                    )
                    if (ui.lastOperatorStatus.isNotEmpty()) {
                        Text(ui.lastOperatorStatus, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        BasicCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.lab_chat_heading), style = MaterialTheme.typography.titleMedium)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (ui.chatMessages.isEmpty()) {
                        Text(
                            stringResource(R.string.lab_chat_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    for (line in ui.chatMessages) {
                        val prefix = if (line.fromOperator) {
                            stringResource(R.string.lab_chat_you)
                        } else {
                            stringResource(R.string.lab_chat_cursor)
                        }
                        Text(
                            "$prefix · ${line.timestamp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = chatDraft,
                    onValueChange = {
                        if (it.length <= RhmiLabOperatorCoordinator.CHAT_MAX) chatDraft = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = ui.debugChannelOpen,
                    placeholder = { Text(stringResource(R.string.lab_chat_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (chatDraft.isNotBlank()) {
                                facade.sendChat(chatDraft)
                                chatDraft = ""
                            }
                        },
                    ),
                )
                Button(
                    onClick = {
                        facade.sendChat(chatDraft)
                        chatDraft = ""
                    },
                    enabled = ui.debugChannelOpen && chatDraft.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.lab_chat_send))
                }
            }
        }
    }

    if (showCommentFor != null) {
        AlertDialog(
            onDismissRequest = { showCommentFor = null },
            title = { Text(stringResource(R.string.lab_comment_title)) },
            text = {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = {
                        if (it.length <= RhmiLabOperatorCoordinator.COMMENT_MAX) commentDraft = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        facade.submitOperatorResponse("KOMMENTAR", commentDraft)
                        showCommentFor = null
                    },
                ) {
                    Text(stringResource(R.string.lab_comment_send))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCommentFor = null }) {
                    Text(stringResource(R.string.lab_comment_cancel))
                }
            },
        )
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    LabStatusRow(label = label, value = value, emphasis = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun LabStatusRow(label: String, value: String, emphasis: Color) {
    Text(
        text = "$label: $value",
        style = MaterialTheme.typography.bodyMedium,
        color = emphasis,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OperatorResponseButtons(
    responses: List<String>,
    enabled: Boolean,
    onResponse: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        for (label in responses) {
            if (label == "KOMMENTAR") {
                OutlinedButton(onClick = { onResponse(label) }, enabled = enabled) {
                    Text(label)
                }
            } else {
                Button(onClick = { onResponse(label) }, enabled = enabled) {
                    Text(label)
                }
            }
        }
    }
}