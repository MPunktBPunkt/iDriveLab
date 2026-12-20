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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.runtime.CdsEvent

enum class ExpertReadMode { SINGLE, INTERVAL }

data class ExpertCdsReadState(
    val busy: Boolean = false,
    val watching: Boolean = false,
    val last: CdsEvent? = null,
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
    onReadOnce: (propertyName: String) -> Unit,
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

    LaunchedEffect(catalog) {
        group = catalog.groups.firstOrNull { it == "controls" } ?: catalog.groups.firstOrNull()
    }
    LaunchedEffect(group) {
        val leaves = group?.let { catalog.leaves(it) }.orEmpty()
        leaf = leaves.firstOrNull { it == "startStopStatus" } ?: leaves.firstOrNull()
    }
    LaunchedEffect(mode) {
        if (mode == ExpertReadMode.SINGLE && readState.watching) onStopWatch()
    }

    val fullName = group?.let { g -> leaf?.let { l -> catalog.resolve(g, l) } }
    val intervalMs = intervalText.toLongOrNull()?.coerceIn(200L, 60_000L)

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
    val leaves = group?.let { catalog.leaves(it) }.orEmpty()
    CatalogDropdown(
        label = stringResource(R.string.expert_register),
        value = leaf,
        options = leaves,
        expanded = leafExpanded,
        onExpanded = { leafExpanded = it },
        onPick = { picked -> leaf = picked },
        enabled = !readState.busy && !readState.watching && leaves.isNotEmpty(),
    )
    Text(
        fullName ?: "—",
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
            enabled = !readState.watching,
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
                onClick = { fullName?.let(onReadOnce) },
                enabled = authenticated && !readState.busy && fullName != null,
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
        readState.errorRes != null -> Text(stringResource(readState.errorRes))
        readState.last != null && mode == ExpertReadMode.SINGLE -> ExpertReadResult(readState.last)
    }
    if (mode == ExpertReadMode.INTERVAL && readState.samples.isNotEmpty()) {
        ExpertIntervalChart(readState.samples, Modifier.fillMaxWidth())
        readState.last?.let { ExpertReadResult(it) }
    }
}

@Composable
private fun CatalogDropdown(
    label: String,
    value: String?,
    options: List<String>,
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
                Text(value ?: "—", modifier = Modifier.weight(1f, fill = false))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { onExpanded(false) }) {
                for (option in options) {
                    DropdownMenuItem(
                        text = { Text(option) },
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