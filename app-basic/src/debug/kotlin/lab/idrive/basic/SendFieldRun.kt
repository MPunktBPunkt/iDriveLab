package lab.idrive.basic

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.idrive.domain.BasicFieldReport
import lab.idrive.domain.BasicFieldRun
import lab.idrive.domain.DomainJson
import java.util.UUID

private const val RUN_INBOX = "idrive-lab/inbox/basic-menu"

/** Only a single, explicitly selected run. Never attach general device, SAS or connection diagnostics. */
internal suspend fun FieldJournal.sendRun(
    number: Long,
    upload: suspend (path: String, json: String) -> Unit,
): BasicFieldRun {
    sealForExport(number)
    val run = report(number).runs.single()
    val now = System.currentTimeMillis()
    val payload = BasicFieldReport(listOf(run), exportedAtMs = now)
    upload("$RUN_INBOX/run-$now-$number-${UUID.randomUUID()}.json", DomainJson.pretty.encodeToString(payload))
    return run
}

private class MissingTarget : Exception()

private suspend fun uploadRun(
    context: Context,
    path: String,
    json: String,
) {
    val store = ServerStore(context)
    val server = store.read()
    val password = store.readPassword()
    if (!server.valid || password.isEmpty()) throw MissingTarget()
    withSftp(server.preparedForSftp(), password) { channel ->
        ensureRemoteDir(channel, RUN_INBOX)
        val partial = "$path.part"
        try {
            json.byteInputStream().use { channel.put(it, partial) }
            channel.rename(partial, path)
        } catch (failure: Exception) {
            runCatching { channel.rm(partial) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }
}

@Composable
internal fun SendFieldRun(
    journal: FieldJournal,
    run: BasicFieldRun,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf<Long?>(null) }
    var message by remember(run.number, run.comment, run.observations) { mutableStateOf<String?>(null) }
    Text(stringResource(R.string.field_send_hint), style = MaterialTheme.typography.bodySmall)
    Button(
        enabled = sending == null,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val number = run.number
            sending = number
            message = null
            scope.launch {
                val result = try {
                    withContext(Dispatchers.IO) {
                        journal.sendRun(number) { path, json -> uploadRun(context, path, json) }
                    }
                    R.string.field_sent
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: MissingTarget) {
                    R.string.field_missing_target
                } catch (_: Exception) {
                    R.string.field_send_failed
                } finally {
                    sending = null
                }
                message = context.getString(result, number)
            }
        },
    ) {
        Text(stringResource(if (sending != null) R.string.field_sending else R.string.field_send, sending ?: run.number))
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
