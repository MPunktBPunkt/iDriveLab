package lab.idrive.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.runtime.CdsEvent

enum class ExpertReadMode { SINGLE, INTERVAL }

/** Sentinel for the register picker; not a CDS leaf name. */
internal const val EXPERT_REGISTER_ALL = "\u0000alle"

data class ExpertBatchEntry(
    val propertyName: String,
    val event: CdsEvent?,
)

data class ExpertCdsReadState(
    val busy: Boolean = false,
    val watching: Boolean = false,
    val last: CdsEvent? = null,
    val batch: List<ExpertBatchEntry> = emptyList(),
    val errorRes: Int? = null,
    val samples: List<ExpertChartPoint> = emptyList(),
)

@Composable
internal fun ExpertModeCheckbox(enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        androidx.compose.material3.Checkbox(checked = enabled, onCheckedChange = onChecked)
        Text(stringResource(R.string.expert_mode), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun ExpertPanel(
    authenticated: Boolean,
    readState: ExpertCdsReadState,
    onReadOnce: (propertyNames: List<String>) -> Unit,
    onStartWatch: (propertyName: String, intervalMs: Long) -> Unit,
    onStopWatch: () -> Unit,
) {
    val catalog = remember { CdsCatalogCache.load() }
    var group by remember { mutableStateOf<String?>(null) }
    var leaf by remember { mutableStateOf<String?>(null) }
    var groupExpanded by remember { mutableStateOf(false) }
    var leafExpanded by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(ExpertReadMode.SINGLE) }
    var intervalText by rememberSaveable { mutableStateOf("1000") }
    val allRegisterLabel = stringResource(R.string.expert_register_all)

    LaunchedEffect(catalog) {
        group = catalog.groups.firstOrNull { it == "controls" } ?: catalog.groups.firstOrNull()
    }
    LaunchedEffect(group) {
        leaf = EXPERT_REGISTER_ALL
    }
    LaunchedEffect(mode) {
        if (mode == ExpertReadMode.SINGLE && readState.watching) onStopWatch()
    }
    LaunchedEffect(leaf, readState.watching) {
        if (leaf == EXPERT_REGISTER_ALL) {
            if (mode == ExpertReadMode.INTERVAL) mode = ExpertReadMode.SINGLE
            if (readState.watching) onStopWatch()
        }
    }

    val leaves = group?.let { catalog.leaves(it) }.orEmpty()
    val allRegisters = leaf == EXPERT_REGISTER_ALL
    val registerOptions = remember(leaves) { listOf(EXPERT_REGISTER_ALL) + leaves }
    val fullName = if (allRegisters) {
        null
    } else {
        group?.let { g -> leaf?.let { l -> catalog.resolve(g, l) } }
    }
    val namesToRead = remember(group, leaf, leaves) {
        val g = group ?: return@remember emptyList()
        when {
            allRegisters -> leaves.mapNotNull { catalog.resolve(g, it) }
            else -> fullName?.let { listOf(it) }.orEmpty()
        }
    }
    val resolvedPath = when (val g = group) {
        null -> "—"
        else -> when {
            allRegisters -> stringResource(R.string.expert_all_in_group, g, leaves.size)
            else -> fullName ?: "—"
        }
    }
    val intervalMs = intervalText.toLongOrNull()?.coerceIn(200L, 60_000L)
    val copyPayload = remember(mode, readState, resolvedPath, intervalMs) {
        ExpertClipboardText.build(mode, resolvedPath, intervalMs, readState)
    }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Text(stringResource(R.string.expert_hint), style = MaterialTheme.typography.bodyMedium)
    CatalogDropdown(
        label = stringResource(R.string.expert_group),
        value = group,
        options = catalog.groups,
        expanded = groupExpanded,
        onExpanded = { groupExpanded = it },
        onPick = { picked -> group = picked },
        enabled = !readState.busy && !readState.watching,
    )
    CatalogDropdown(
        label = stringResource(R.string.expert_register),
        value = leaf,
        options = registerOptions,
        optionLabel = { if (it == EXPERT_REGISTER_ALL) allRegisterLabel else it },
        expanded = leafExpanded,
        onExpanded = { leafExpanded = it },
        onPick = { picked -> leaf = picked },
        enabled = !readState.busy && !readState.watching && registerOptions.isNotEmpty(),
    )
    Text(
        resolvedPath,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = mode == ExpertReadMode.SINGLE,
            onClick = { mode = ExpertReadMode.SINGLE },
            label = { Text(stringResource(R.string.expert_mode_single)) },
            enabled = !readState.watching,
        )
        FilterChip(
            selected = mode == ExpertReadMode.INTERVAL,
            onClick = { mode = ExpertReadMode.INTERVAL },
            label = { Text(stringResource(R.string.expert_mode_interval)) },
            enabled = !readState.watching && !allRegisters,
        )
    }

    if (mode == ExpertReadMode.INTERVAL) {
        OutlinedTextField(
            value = intervalText,
            onValueChange = { intervalText = it.filter { c -> c.isDigit() } },
            label = { Text(stringResource(R.string.expert_interval_ms)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            enabled = !readState.watching,
        )
    }

    when (mode) {
        ExpertReadMode.SINGLE -> {
            Button(
                onClick = { onReadOnce(namesToRead) },
                enabled = authenticated && !readState.busy && namesToRead.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.expert_read))
            }
        }
        ExpertReadMode.INTERVAL -> {
            if (readState.watching) {
                OutlinedButton(onClick = onStopWatch, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.expert_stop_watch))
                }
            } else {
                Button(
                    onClick = {
                        val name = fullName ?: return@Button
                        val ms = intervalMs ?: return@Button
                        onStartWatch(name, ms)
                    },
                    enabled = authenticated && fullName != null && intervalMs != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.expert_start_watch))
                }
            }
        }
    }

    if (!authenticated) {
        Text(stringResource(R.string.expert_need_auth), style = MaterialTheme.typography.bodySmall)
    }
    when {
        readState.busy && !readState.watching -> CircularProgressIndicator()
        readState.errorRes != null && readState.batch.isEmpty() && readState.last == null ->
            Text(stringResource(readState.errorRes))
        readState.batch.isNotEmpty() -> {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (entry in readState.batch) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.propertyName, style = MaterialTheme.typography.titleSmall)
                        entry.event?.let { ExpertReadResult(it) }
                            ?: Text(
                                stringResource(R.string.expert_read_failed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                    }
                }
            }
        }
        readState.last != null && mode == ExpertReadMode.SINGLE -> ExpertReadResult(readState.last)
    }
    if (mode == ExpertReadMode.INTERVAL && readState.samples.isNotEmpty()) {
        ExpertIntervalChart(readState.samples, Modifier.fillMaxWidth())
        readState.last?.let { ExpertReadResult(it) }
    }
    if (copyPayload != null) {
        OutlinedButton(
            onClick = {
                clipboard.setText(AnnotatedString(copyPayload))
                Toast.makeText(context, R.string.expert_copied, Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.expert_copy))
        }
    }
}

@Composable
private fun CatalogDropdown(
    label: String,
    value: String?,
    options: List<String>,
    optionLabel: (String) -> String = { it },
    expanded: Boolean,
    onExpanded: (Boolean) -> Unit,
    onPick: (String) -> Unit,
    enabled: Boolean,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(
                onClick = { onExpanded(true) },
                enabled = enabled && options.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    value?.let(optionLabel) ?: "—",
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { onExpanded(false) }) {
                for (option in options) {
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        onClick = {
                            onPick(option)
                            onExpanded(false)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpertReadResult(event: CdsEvent) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.expert_quality, event.quality.name),
            style = MaterialTheme.typography.labelLarge,
        )
        val display = when {
            event.raw.isBlank() -> stringResource(R.string.expert_empty)
            event.quality == Quality.ERROR -> event.raw
            else -> event.raw
        }
        Text(display, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        ExpertCdsScalar.firstNumber(event.raw)?.let { n ->
            Text(
                stringResource(R.string.expert_scalar, formatNum(n)),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun formatNum(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.4f".format(value)