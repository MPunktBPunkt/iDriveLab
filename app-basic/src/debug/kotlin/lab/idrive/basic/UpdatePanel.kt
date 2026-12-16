package lab.idrive.basic

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun UpdatePanel(onAccent: (Accent) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf(Server()) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(context) {
        val result = withContext(Dispatchers.IO) { runCatching { ServerStore(context).read() } }
        result.onSuccess { server = it }.onFailure { message = R.string.storage_failed }
        busy = false
    }
    Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.update_hint))
    Field(R.string.host, server.host, busy) { server = server.copy(host = it) }
    Field(R.string.port, server.port, busy) { server = server.copy(port = it) }
    Field(R.string.user, server.user, busy) { server = server.copy(user = it) }
    Field(R.string.host_key, server.hostKey, busy) { server = server.copy(hostKey = it) }
    Field(R.string.path, server.path, busy) { server = server.copy(path = it) }
    OutlinedButton(
        enabled = !busy && server.valid,
        onClick = {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { ServerStore(context).save(server) } }
                message = if (result.isSuccess) R.string.saved else R.string.storage_failed
                busy = false
            }
        }
    ) { Text(stringResource(R.string.save)) }
    Field(R.string.password, password, busy, secret = true) { password = it }
    Button(
        enabled = !busy && server.valid && password.isNotEmpty(),
        onClick = {
            val once = password
            password = ""
            busy = true
            message = null
            scope.launch {
                try {
                    val accent = withContext(Dispatchers.IO) { download(server, once) }
                    context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
                        .edit().putString("accent", accent.name).apply()
                    onAccent(accent)
                    message = R.string.updated
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicUpdate", "SFTP update failed", failure)
                    message = R.string.update_failed
                } finally {
                    busy = false
                }
            }
        }
    ) { Text(stringResource(R.string.update)) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(stringResource(it)) }
}

@Composable
private fun Field(label: Int, text: String, busy: Boolean, secret: Boolean = false, edit: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = edit,
        enabled = !busy,
        label = { Text(stringResource(label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None
    )
}
