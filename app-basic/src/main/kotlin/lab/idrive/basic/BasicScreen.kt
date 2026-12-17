package lab.idrive.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lab.idrive.runtime.ConnectionState
import lab.idrive.runtime.MyBmwLogin

enum class Accent(val color: Color) {
    ICE(Color(0xFF72DFFF)),
    IRIS(Color(0xFFB6A3FF)),
    AMBER(Color(0xFFFFC375))
}

@Composable
fun BasicScreen(state: Dashboard, retry: () -> Unit, toggleBackground: () -> Unit) {
    var settings by rememberSaveable { mutableStateOf(false) }
    val scrollState = key(settings) { rememberScrollState() }
    val context = LocalContext.current
    var accent by rememberSaveable { mutableStateOf(initialAccent(context)) }
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = accent.color, background = Color(0xFF0A101A))
    } else {
        lightColorScheme(primary = Color(0xFF164E76), background = Color(0xFFF2F6FC))
    }
    MaterialTheme(colorScheme = colors) {
        Scaffold(bottomBar = { Tabs(settings) { settings = it } }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 580.dp).fillMaxWidth().imePadding()
                        .verticalScroll(scrollState).padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Status(state)
                    if (settings) {
                        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
                        UpdatePanel { accent = it }
                        DiagnosticPanel(state)
                        Text(stringResource(R.string.privacy), style = MaterialTheme.typography.bodySmall)
                    } else {
                        CarIllustration(if (state.authenticated) Color(0xFF52F3B7) else accent.color)
                        DriveGauges(
                            telemetry = state.telemetry,
                            accent = accent.color,
                            live = state.authenticated,
                        )
                        if (state.authenticated && !state.telemetry.hasAny) {
                            Text(
                                stringResource(R.string.telemetry_waiting),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ConnectionControls(state, retry, toggleBackground)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tabs(settings: Boolean, select: (Boolean) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = !settings,
            onClick = { select(false) },
            icon = { Icon(painterResource(R.drawable.ic_signal), null, Modifier.size(36.dp)) },
            label = { Text(stringResource(R.string.connection)) }
        )
        NavigationBarItem(
            selected = settings,
            onClick = { select(true) },
            icon = { Icon(painterResource(R.drawable.ic_settings), null) },
            label = { Text(stringResource(R.string.settings)) }
        )
    }
}

@Composable
private fun Status(state: Dashboard) {
    val color = when {
        state.authenticated -> if (isSystemInDarkTheme()) Color(0xFF64E1A7) else Color(0xFF005335)
        state.connection == ConnectionState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Surface(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(30.dp),
            color = color.copy(alpha = 0.12f),
            contentColor = color
        ) {
            Row(Modifier.padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(stringResource(state.label), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ConnectionControls(state: Dashboard, retry: () -> Unit, toggleBackground: () -> Unit) {
    val hasClient = LocalContext.current.applicationContext is MyBmwLogin
    when {
        state.connection == ConnectionState.ERROR && !hasClient -> Text(stringResource(R.string.client_missing))
        state.connection == ConnectionState.ERROR -> {
            Text(stringResource(R.string.failure_hint))
            Button(onClick = retry) { Text(stringResource(R.string.retry)) }
        }
        state.authenticated -> {
            Text(stringResource(R.string.background_hint))
            Button(onClick = toggleBackground) {
                Text(stringResource(if (state.background) R.string.end_background else R.string.keep_connection))
            }
        }
        else -> Text(stringResource(R.string.wait_hint))
    }
}
