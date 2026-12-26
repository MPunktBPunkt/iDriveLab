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
import lab.idrive.basic.debug.RhmiDebugPanel

private fun formatSftpFailure(failure: Throwable): String {
    val parts = mutableListOf<String>()
    var current: Throwable? = failure
    while (current != null && parts.size < 3) {
        val name = current.javaClass.simpleName
        val msg = current.message?.takeIf { it.isNotBlank() }
        parts += if (msg != null) "$name: $msg" else name
        current = current.cause
    }
    return parts.joinToString(" · ")
}

private suspend fun persistPasswordIfTyped(
    context: Context,
    server: Server,
    typed: String,
    onStored: () -> Unit,
) {
    if (typed.isEmpty()) return
    withContext(Dispatchers.IO) { ServerStore(context).save(server, typed) }
    onStored()
}

@Composable
internal fun UpdatePanel(
    dashboard: Dashboard,
    menu: MenuTab,
    onAccent: (Accent) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf(Server()) }
    var password by remember { mutableStateOf("") }
    var hasStoredPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<Int?>(null) }
    var detail by remember { mutableStateOf("") }
    val sftpTarget = remember(server) { runCatching { server.preparedForSftp() }.getOrNull() }
    val credentialsReady = sftpTarget != null && (password.isNotEmpty() || hasStoredPassword)

    LaunchedEffect(context) {
        val result = withContext(Dispatchers.IO) { runCatching { ServerStore(context).read() } }
        result.onSuccess { server = it }
            .onFailure { message = R.string.storage_failed }
        hasStoredPassword = withContext(Dispatchers.IO) {
            runCatching { ServerStore(context).hasPassword() }.getOrDefault(false)
        }
        busy = false
    }

    Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.update_hint))
    Field(R.string.host, server.host, busy) { server = server.copy(host = it) }
    Field(R.string.port, server.port, busy) { server = server.copy(port = it) }
    Field(R.string.user, server.user, busy) { server = server.copy(user = it) }
    Field(R.string.path, server.path, busy) { server = server.copy(path = it) }
    OutlinedButton(
        enabled = !busy && server.trimmed().valid,
        onClick = {
            server = server.preparedForSftp()
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        ServerStore(context).save(server, password.takeIf { it.isNotEmpty() })
                    }
                }
                if (result.isSuccess) {
                    server = withContext(Dispatchers.IO) { ServerStore(context).read() }
                    if (password.isNotEmpty()) {
                        hasStoredPassword = true
                        password = ""
                    }
                }
                message = if (result.isSuccess) R.string.saved else R.string.storage_failed
                busy = false
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.save)) }
    OutlinedButton(
        enabled = !busy,
        onClick = { server = LabServerDefaults.labPreset() },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.lab_host_reset)) }
    Field(R.string.password, password, busy, secret = true) { password = it }
    if (hasStoredPassword && password.isEmpty()) {
        Text(stringResource(R.string.password_stored), style = MaterialTheme.typography.bodySmall)
    }
    Button(
        enabled = !busy && credentialsReady,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val typed = password
            busy = true
            message = null
            detail = ""
            scope.launch {
                try {
                    val store = ServerStore(context)
                    val target = withContext(Dispatchers.IO) { store.read().preparedForSftp() }
                    val secret = withContext(Dispatchers.IO) { store.resolvePassword(typed) }
                    check(secret.isNotEmpty()) { "no password" }
                    val accent = withContext(Dispatchers.IO) { download(target, secret) }
                    context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
                        .edit().putString("accent", accent.name).apply()
                    onAccent(accent)
                    persistPasswordIfTyped(context, target, typed) {
                        hasStoredPassword = true
                        password = ""
                    }
                    message = R.string.updated
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicUpdate", "SFTP update failed", failure)
                    message = R.string.update_failed
                    detail = formatSftpFailure(failure)
                } finally {
                    busy = false
                }
            }
        },
    ) { Text(stringResource(R.string.update)) }
    OutlinedButton(
        enabled = !busy && credentialsReady,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val typed = password
            busy = true
            message = null
            detail = ""
            scope.launch {
                try {
                    val store = ServerStore(context)
                    val target = withContext(Dispatchers.IO) { store.read().preparedForSftp() }
                    val secret = withContext(Dispatchers.IO) { store.resolvePassword(typed) }
                    check(secret.isNotEmpty()) { "no password" }
                    val line = withContext(Dispatchers.IO) {
                        fetchLabApkUpdate(context, target, secret)
                    }
                    persistPasswordIfTyped(context, target, typed) {
                        hasStoredPassword = true
                        password = ""
                    }
                    message = null
                    detail = line
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicUpdate", "APK SFTP update failed", failure)
                    message = R.string.update_failed
                    detail = formatSftpFailure(failure)
                } finally {
                    busy = false
                }
            }
        },
    ) { Text(stringResource(R.string.apk_fetch_update)) }
    Text(
        stringResource(R.string.apk_update_hint),
        style = MaterialTheme.typography.bodySmall,
    )
    OutlinedButton(
        enabled = !busy && credentialsReady,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val typed = password
            busy = true
            message = null
            detail = ""
            scope.launch {
                try {
                    val store = ServerStore(context)
                    val base = withContext(Dispatchers.IO) { store.read().preparedForSftp() }
                    val target = base.copy(path = DEFAULT_RHMI_SFTP_PATH)
                    val secret = withContext(Dispatchers.IO) { store.resolvePassword(typed) }
                    check(secret.isNotEmpty()) { "no password" }
                    val count = withContext(Dispatchers.IO) {
                        syncRhmiProfilesFromSftp(context, target, secret)
                    }
                    menu.onRefreshProfiles()
                    persistPasswordIfTyped(context, base, typed) {
                        hasStoredPassword = true
                        password = ""
                    }
                    message = null
                    detail = context.getString(R.string.menu_rhmi_sync_ok, count)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicUpdate", "RHMI SFTP sync failed", failure)
                    message = R.string.update_failed
                    detail = formatSftpFailure(failure)
                } finally {
                    busy = false
                }
            }
        },
    ) { Text(stringResource(R.string.menu_rhmi_sync_button)) }
    val app = context.applicationContext as BasicApplication
    RhmiDebugPanel(app.rhmiDebugChannel)
    DiagnosticLogSection(dashboard)
    Button(
        enabled = !busy && credentialsReady,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val typed = password
            busy = true
            message = null
            detail = ""
            scope.launch {
                try {
                    val store = ServerStore(context)
                    val target = withContext(Dispatchers.IO) { store.read().preparedForSftp() }
                    val secret = withContext(Dispatchers.IO) { store.resolvePassword(typed) }
                    check(secret.isNotEmpty()) { "no password" }
                    val json = withContext(Dispatchers.IO) {
                        buildBasicStatusReport(
                            context,
                            dashboard,
                            target,
                            menu.state,
                            menu.selectedProfileId,
                        )
                    }
                    val remote = withContext(Dispatchers.IO) {
                        uploadBasicStatus(target, secret, json)
                    }
                    persistPasswordIfTyped(context, target, typed) {
                        hasStoredPassword = true
                        password = ""
                    }
                    message = R.string.diag_sent
                    detail = remote
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicDiag", "SFTP diagnose failed", failure)
                    message = R.string.diag_failed
                    detail = formatSftpFailure(failure)
                } finally {
                    busy = false
                }
            }
        },
    ) { Text(stringResource(R.string.diag_send)) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(stringResource(it)) }
    if (detail.isNotEmpty()) {
        Text(detail, style = MaterialTheme.typography.bodySmall)
    }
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
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}