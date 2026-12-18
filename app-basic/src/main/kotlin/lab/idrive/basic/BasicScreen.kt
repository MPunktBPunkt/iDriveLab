package lab.idrive.basic

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import lab.idrive.domain.CdsGroup
import lab.idrive.runtime.ConnectionState
import lab.idrive.runtime.MyBmwLogin

enum class Accent(val color: Color) {
    ICE(Color(0xFF72DFFF)),
    IRIS(Color(0xFFB6A3FF)),
    AMBER(Color(0xFFFFC375))
}

/** Drawer tabs. [cds] lists the CDS groups the tab shows; only these are read from the car. */
internal enum class BasicSection(@StringRes val title: Int, @DrawableRes val icon: Int, val cds: Set<CdsGroup>) {
    CONNECTION(
        R.string.connection,
        R.drawable.ic_signal,
        setOf(CdsGroup.DRIVE, CdsGroup.MILEAGE, CdsGroup.FUEL, CdsGroup.POSITION),
    ),
    VEHICLE(
        R.string.vehicle,
        R.drawable.ic_car,
        setOf(CdsGroup.PARKING, CdsGroup.OPENINGS, CdsGroup.OCCUPANCY, CdsGroup.CLIMATE),
    ),
    SETTINGS(R.string.settings, R.drawable.ic_settings, emptySet()),
    ;

    companion object {
        /** Subscribed once per login; the HU offers no measured way to unsubscribe. */
        val cdsProperties: Set<String> get() = CdsGroup.propertiesOf(entries.flatMap { it.cds })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicScreen(
    state: Dashboard,
    retry: () -> Unit,
    toggleBackground: () -> Unit,
    resetTrip: () -> Unit,
) {
    var section by rememberSaveable { mutableStateOf(BasicSection.CONNECTION) }
    val context = LocalContext.current
    var accent by rememberSaveable { mutableStateOf(initialAccent(context)) }
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = accent.color, background = Color(0xFF0A101A))
    } else {
        lightColorScheme(primary = Color(0xFF164E76), background = Color(0xFFF2F6FC))
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = colors) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                BasicDrawer(section) { picked ->
                    section = picked
                    scope.launch { drawerState.close() }
                }
            },
        ) {
            BasicMainScaffold(
                section = section,
                state = state,
                accent = accent,
                onMenuClick = { scope.launch { drawerState.open() } },
                onAccent = { accent = it },
                retry = retry,
                toggleBackground = toggleBackground,
                resetTrip = resetTrip,
            )
        }
    }
}

@Composable
private fun BasicDrawer(section: BasicSection, select: (BasicSection) -> Unit) {
    ModalDrawerSheet {
        Text(
            stringResource(R.string.app_name),
            Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        for (entry in BasicSection.entries) {
            NavigationDrawerItem(
                label = { Text(stringResource(entry.title)) },
                selected = section == entry,
                onClick = { select(entry) },
                icon = { Icon(painterResource(entry.icon), null, Modifier.size(28.dp)) },
            )
        }
    }
}

@Composable
private fun BasicMainScaffold(
    section: BasicSection,
    state: Dashboard,
    accent: Accent,
    onMenuClick: () -> Unit,
    onAccent: (Accent) -> Unit,
    retry: () -> Unit,
    toggleBackground: () -> Unit,
    resetTrip: () -> Unit,
) {
    val scrollState = key(section) { rememberScrollState() }
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 580.dp).fillMaxWidth().imePadding()
                    .verticalScroll(scrollState).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BasicAppHeader(state, section, onMenuClick)
                when (section) {
                    BasicSection.SETTINGS -> SettingsBody(state, onAccent)
                    BasicSection.CONNECTION -> ConnectionBody(state, accent, retry, toggleBackground, resetTrip)
                    BasicSection.VEHICLE -> {
                        VehicleBody(state.vehicle, accent.color, live = state.authenticated)
                        ConnectionControls(state, retry, toggleBackground)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsBody(state: Dashboard, onAccent: (Accent) -> Unit) {
    Text(stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
    UpdatePanel { onAccent(it) }
    DiagnosticPanel(state)
    Text(stringResource(R.string.privacy), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ConnectionBody(
    state: Dashboard,
    accent: Accent,
    retry: () -> Unit,
    toggleBackground: () -> Unit,
    resetTrip: () -> Unit,
) {
    BasicCard(Modifier.fillMaxWidth()) {
        CarIllustration(if (state.authenticated) BasicLiveGreen else accent.color)
    }
    DriveGauges(
        telemetry = state.telemetry,
        tripDistanceKm = state.tripDistanceKm,
        accent = accent.color,
        live = state.authenticated,
        onResetTrip = resetTrip,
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

@Composable
private fun BasicAppHeader(state: Dashboard, section: BasicSection, onMenuClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
            Icon(
                painterResource(R.drawable.ic_menu),
                contentDescription = stringResource(R.string.menu_open),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                stringResource(section.title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ConnectionStatusChip(state)
    }
}

@Composable
private fun ConnectionStatusChip(state: Dashboard) {
    val color = when {
        state.authenticated -> if (isSystemInDarkTheme()) BasicLiveGreen else Color(0xFF005335)
        state.connection == ConnectionState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(30.dp),
        color = color.copy(alpha = 0.12f),
        contentColor = color,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(
                stringResource(state.label),
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelLarge,
            )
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
            Text(
                stringResource(R.string.background_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = toggleBackground,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSystemInDarkTheme()) BasicActionPurple else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.background) R.string.end_background else R.string.keep_connection))
            }
        }
        else -> Text(stringResource(R.string.wait_hint))
    }
}
