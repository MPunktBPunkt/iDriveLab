package lab.idrive.basic

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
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
import lab.idrive.feature.rhmi.HuMenuState

@Composable
internal fun DiagSendButton(
    dashboard: Dashboard,
    menu: MenuTab,
    mirror: HuMenuState? = null,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var detail by remember { mutableStateOf("") }
    var credentialsReady by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(context) {
        credentialsReady = withContext(Dispatchers.IO) {
            val store = ServerStore(context)
            runCatching {
                store.read().valid && store.resolvePassword("").isNotEmpty()
            }.getOrDefault(false)
        }
    }

    Button(
        enabled = !busy && credentialsReady,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            message = null
            detail = ""
            scope.launch {
                try {
                    val store = ServerStore(context)
                    val target = withContext(Dispatchers.IO) { store.read().preparedForSftp() }
                    val secret = withContext(Dispatchers.IO) { store.resolvePassword("") }
                    check(secret.isNotEmpty()) { "no password" }
                    val json = withContext(Dispatchers.IO) {
                        buildBasicStatusReport(
                            context,
                            dashboard,
                            target,
                            menu.state,
                            menu.selectedProfileId,
                            mirror = mirror,
                        )
                    }
                    val remote = withContext(Dispatchers.IO) {
                        uploadBasicStatus(target, secret, json)
                    }
                    message = R.string.diag_sent
                    detail = remote
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("BasicDiag", "SFTP diagnose failed", failure)
                    message = R.string.diag_failed
                    detail = diagFormatSftpFailure(failure)
                } finally {
                    busy = false
                }
            }
        },
    ) { Text(stringResource(R.string.diag_send)) }
    if (!credentialsReady && !busy) {
        Text(
            stringResource(R.string.fullscreen_diag_credentials_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(stringResource(it)) }
    if (detail.isNotEmpty()) {
        Text(detail, style = MaterialTheme.typography.bodySmall)
    }
}

private fun diagFormatSftpFailure(failure: Throwable): String {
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