package lab.idrive.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.runtime.CdsEvent

data class ExpertCdsReadState(
    val busy: Boolean = false,
    val last: CdsEvent? = null,
    val errorRes: Int? = null,
)

@Composable
internal fun ExpertModeCheckbox(enabled: Boolean, onChecked: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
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
    onRead: (propertyName: String) -> Unit,
) {
    val catalog = remember { CdsCatalogCache.load() }
    var group by remember { mutableStateOf<String?>(null) }
    var leaf by remember { mutableStateOf<String?>(null) }
    var groupExpanded by remember { mutableStateOf(false) }
    var leafExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(catalog) {
        group = catalog.groups.firstOrNull { it == "controls" } ?: catalog.groups.firstOrNull()
    }
    LaunchedEffect(group) {
        val leaves = group?.let { catalog.leaves(it) }.orEmpty()
        leaf = leaves.firstOrNull { it == "startStopStatus" } ?: leaves.firstOrNull()
    }

    Text(stringResource(R.string.expert_hint), style = MaterialTheme.typography.bodyMedium)
    CatalogDropdown(
        label = stringResource(R.string.expert_group),
        value = group,
        options = catalog.groups,
        expanded = groupExpanded,
        onExpanded = { groupExpanded = it },
        onPick = { picked -> group = picked },
        enabled = !readState.busy,
    )
    val leaves = group?.let { catalog.leaves(it) }.orEmpty()
    CatalogDropdown(
        label = stringResource(R.string.expert_register),
        value = leaf,
        options = leaves,
        expanded = leafExpanded,
        onExpanded = { leafExpanded = it },
        onPick = { picked -> leaf = picked },
        enabled = !readState.busy && leaves.isNotEmpty(),
    )
  val fullName = group?.let { g -> leaf?.let { l -> catalog.resolve(g, l) } }
    Text(
        fullName ?: "—",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    Button(
        onClick = { fullName?.let(onRead) },
        enabled = authenticated && !readState.busy && fullName != null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.expert_read))
    }
    if (!authenticated) {
        Text(stringResource(R.string.expert_need_auth), style = MaterialTheme.typography.bodySmall)
    }
    when {
        readState.busy -> CircularProgressIndicator()
        readState.errorRes != null -> Text(stringResource(readState.errorRes))
        readState.last != null -> ExpertReadResult(readState.last)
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
    }
}