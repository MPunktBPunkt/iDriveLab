package lab.idrive.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lab.idrive.runtime.ConnectionState

@Composable
fun DemoScreen(state: DemoUiState, onRetry: () -> Unit) {
    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(state.statusLabel),
                style = MaterialTheme.typography.titleLarge,
                color = if (state.connection == ConnectionState.AUTHENTICATED) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            MetricRow(
                label = stringResource(R.string.speed_label),
                value = state.telemetry.speedKmh?.toInt()?.let { stringResource(R.string.speed_kmh, it) }
                    ?: stringResource(R.string.value_unknown),
            )
            MetricRow(
                label = stringResource(R.string.rpm_label),
                value = state.telemetry.rpm?.toInt()?.let { stringResource(R.string.rpm_value, it) }
                    ?: stringResource(R.string.value_unknown),
            )
            if (state.connection == ConnectionState.ERROR) {
                Button(onClick = onRetry) {
                    Text(stringResource(R.string.retry))
                }
            }
            Text(
                text = stringResource(R.string.baukasten_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Text(text = value, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Medium)
    }
}