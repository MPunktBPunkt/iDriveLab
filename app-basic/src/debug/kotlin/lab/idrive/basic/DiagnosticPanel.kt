package lab.idrive.basic

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.idrive.runtime.ConnectionDiagLog

@Composable
internal fun DiagnosticPanel(dashboard: Dashboard) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var detail by remember { mutableStateOf("") }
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
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        enabled = !busy,
        label = { Text(stringResource(R.string.password)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(),
    )
    Button(
        enabled = !busy && password.isNotEmpty(),
        onClick = {
            val once = password
            password = ""
            busy = true
            message = null
            detail = ""
            scope.launch {
                try {
                    val server = withContext(Dispatchers.IO) { ServerStore(context).read() }
                    check(server.valid) { "invalid server" }
                    val json = buildBasicStatusReport(context, dashboard, server)
                    val remote = withContext(Dispatchers.IO) {
                        uploadBasicStatus(server, once, json)
                    }
                    message = R.string.diag_sent
                    detail = remote
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicDiag", "SFTP diagnose failed", failure)
                    message = R.string.diag_failed
                } finally {
                    busy = false
                }
            }
        },
    ) { Text(stringResource(R.string.diag_send)) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(stringResource(it)) }
    if (detail.isNotEmpty()) {
        Text(detail, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}