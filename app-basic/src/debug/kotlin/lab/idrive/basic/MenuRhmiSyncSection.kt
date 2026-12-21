package lab.idrive.basic

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MenuRhmiSyncSection(tab: MenuTab) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var path by remember { mutableStateOf(DEFAULT_RHMI_SFTP_PATH) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var server by remember { mutableStateOf(Server(path = DEFAULT_RHMI_SFTP_PATH)) }

    LaunchedEffect(context) {
        val stored = withContext(Dispatchers.IO) { runCatching { ServerStore(context).read() }.getOrNull() }
        if (stored != null) server = stored.copy(path = path.ifBlank { DEFAULT_RHMI_SFTP_PATH })
    }

    MenuCard(stringResource(R.string.menu_rhmi_sync_title)) {
        MenuHint(stringResource(R.string.menu_rhmi_sync_hint))
        OutlinedTextField(
            value = path,
            onValueChange = {
                path = it
                server = server.copy(path = it)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.path)) },
            enabled = !busy,
            singleLine = true,
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password)) },
            enabled = !busy,
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    val result = runCatching {
                        val prepared = server.copy(path = path.ifBlank { DEFAULT_RHMI_SFTP_PATH }).preparedForSftp()
                        val pass = password.ifEmpty {
                            withContext(Dispatchers.IO) { ServerStore(context).readPassword() }
                        } ?: error("password missing")
                        val count = syncRhmiProfilesFromSftp(context, prepared, pass)
                        tab.onRefreshProfiles()
                        count
                    }
                    busy = false
                    message = result.fold(
                        onSuccess = { context.getString(R.string.menu_rhmi_sync_ok, it) },
                        onFailure = { formatSftpFailure(it) },
                    )
                }
            },
            enabled = !busy && tab.state.phase != lab.idrive.feature.rhmi.MenuPhase.REGISTERING,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.menu_rhmi_sync_button))
        }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatSftpFailure(failure: Throwable): String =
    failure.message?.takeIf { it.isNotBlank() } ?: failure.javaClass.simpleName