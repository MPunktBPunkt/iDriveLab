package lab.idrive.basic

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import lab.idrive.runtime.ConnectionDiagLog

@Composable
internal fun DiagnosticLogSection(dashboard: Dashboard) {
    val tail = remember(dashboard.connection) {
        ConnectionDiagLog.snapshot().takeLast(12).joinToString("\n") { entry ->
            val extra = if (entry.fields.isEmpty()) {
                ""
            } else {
                " " + entry.fields.entries.joinToString(" ") { "${it.key}=${it.value}" }
            }
            "${entry.tag}/${entry.message}$extra"
        }
    }
    Text(stringResource(R.string.diag_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.diag_hint), style = MaterialTheme.typography.bodySmall)
    if (tail.isNotEmpty()) {
        Text(
            tail,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
    }
}