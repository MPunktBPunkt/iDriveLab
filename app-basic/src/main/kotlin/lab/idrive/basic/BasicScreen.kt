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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.LaunchedEffect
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
import lab.idrive.basic.navi.GpsTestReport
import lab.idrive.basic.navi.NaviDestination
import lab.idrive.basic.navi.NaviRoutePlan
import lab.idrive.basic.navi.NaviSavedDestinations
import lab.idrive.domain.CarPosition
import lab.idrive.domain.CdsGroup
import org.maplibre.android.geometry.LatLng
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
    FAHRERPROFIL(
        R.string.driver_profile,
        R.drawable.ic_car,
        setOf(
            CdsGroup.DRIVE,
            CdsGroup.MILEAGE,
            CdsGroup.FUEL,
            CdsGroup.CLIMATE,
            CdsGroup.DRIVER_EXTENDED,
        ),
    ),
    VEHICLE(
        R.string.vehicle,
        R.drawable.ic_car,
        setOf(CdsGroup.PARKING, CdsGroup.OPENINGS, CdsGroup.OCCUPANCY, CdsGroup.CLIMATE),
    ),
    EXPERT(R.string.expert_tab, R.drawable.ic_expert, emptySet()),
    NAVI(R.string.navi_tab, R.drawable.ic_signal, setOf(CdsGroup.NAVI)),
    MENU(R.string.menu_tab, R.drawable.ic_hu_menu, emptySet()),
    FULLSCREEN(R.string.fullscreen_tab, R.drawable.ic_fullscreen, emptySet()),
    LAB(R.string.lab_tab, R.drawable.ic_lab, emptySet()),
    SETTINGS(R.string.settings, R.drawable.ic_settings, emptySet()),
    ;

    companion object {
        /** Subscribed once per login; the HU offers no measured way to unsubscribe. */
        val cdsProperties: Set<String> get() = CdsGroup.propertiesOf(entries.flatMap { it.cds })

        fun drawerEntries(expertMode: Boolean): List<BasicSection> =
            entries.filter { section ->
                when (section) {
                    EXPERT -> expertMode
                    LAB -> BuildConfig.DEBUG
                    else -> true
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicScreen(
    state: Dashboard,
    menu: MenuTab,
    expertMode: Boolean,
    expertRead: ExpertCdsReadState,
    onExpertMode: (Boolean) -> Unit,
    onExpertReadOnce: (List<String>) -> Unit,
    onExpertStartWatch: (String, Long) -> Unit,
    onExpertStopWatch: () -> Unit,
    onState12ProbeSend: suspend (lab.idrive.feature.rhmi.id5.Id5State12ProbeStage, lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant, Boolean) -> State12ProbeSendResult,
    onFullScreenCustomSend: suspend (ByteArray, FullScreenCustomTarget, lab.idrive.feature.rhmi.id5.Id5State12ProbeStage, lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant, Boolean) -> State12ProbeSendResult,
    navPosition: CarPosition?,
    navDestination: NaviDestination?,
    navRoute: NaviRoutePlan?,
    navRouteLoading: Boolean,
    navRouteError: String?,
    navPath: List<LatLng>,
    navSavedDestinations: List<NaviSavedDestinations.Entry>,
    navSimulation: Boolean,
    navDarkMap: Boolean,
    gpsTestRunning: Boolean,
    gpsTestReport: GpsTestReport?,
    navDestinationLocked: Boolean,
    navGeoPrompt: NaviDestination?,
    onConfirmNavGeo: () -> Unit,
    onDismissNavGeo: () -> Unit,
    valhallaBaseUrl: String,
    onNaviDestination: (NaviDestination?) -> Unit,
    onNaviComputeRoute: suspend () -> Unit,
    onNaviClearPath: () -> Unit,
    onNaviSaveDestination: (NaviDestination) -> Unit,
    onNaviPickSaved: (NaviSavedDestinations.Entry) -> Unit,
    onNaviSimulation: (Boolean) -> Unit,
    onNaviDarkMap: (Boolean) -> Unit,
    onGpsTestStart: () -> Unit,
    onGpsTestStop: () -> Unit,
    onValhallaBaseUrl: (String) -> Unit,
    mirrorMenu: lab.idrive.feature.rhmi.HuMenuState,
    mirrorObserved: lab.idrive.feature.rhmi.e22.ObservedRhmiSnapshot,
    onMirrorActivate: () -> Unit,
    onMirrorStop: () -> Unit,
    retry: () -> Unit,
    toggleBackground: () -> Unit,
    resetTrip: () -> Unit,
    driverSnapshot: lab.idrive.feature.cds.vehicle.VehicleDataSnapshot =
        lab.idrive.feature.cds.vehicle.VehicleDataSnapshot(),
    driverExteriorC: Float? = null,
    driverActiveTrip: lab.idrive.feature.cds.vehicle.TripRecord? = null,
    driverHistory: List<lab.idrive.feature.cds.vehicle.TripRecord> = emptyList(),
    driverObservations: Map<String, lab.idrive.feature.cds.vehicle.VehiclePropertyObservation> = emptyMap(),
    onDriverTripStart: () -> Unit = {},
    onDriverTripStop: () -> Unit = {},
) {
    var section by rememberSaveable { mutableStateOf(BasicSection.CONNECTION) }
    val context = LocalContext.current
    LaunchedEffect(expertMode) {
        if (!expertMode && section == BasicSection.EXPERT) section = BasicSection.SETTINGS
    }
    var accent by rememberSaveable { mutableStateOf(initialAccent(context)) }
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = accent.color, background = Color(0xFF0A101A))
    } else {
        lightColorScheme(primary = Color(0xFF164E76), background = Color(0xFFF2F6FC))
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = colors) {
        navGeoPrompt?.let { dest ->
            AlertDialog(
                onDismissRequest = onDismissNavGeo,
                title = { Text(stringResource(R.string.navi_geo_confirm_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.navi_geo_confirm_body,
                            dest.name,
                            dest.latitude,
                            dest.longitude,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = onConfirmNavGeo) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissNavGeo) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                BasicDrawer(section, expertMode) { picked ->
                    section = picked
                    scope.launch { drawerState.close() }
                }
            },
        ) {
            BasicMainScaffold(
                section = section,
                state = state,
                menu = menu,
                accent = accent,
                onMenuClick = { scope.launch { drawerState.open() } },
                onAccent = { accent = it },
                expertMode = expertMode,
                expertRead = expertRead,
                onExpertMode = onExpertMode,
                onExpertReadOnce = onExpertReadOnce,
                onExpertStartWatch = onExpertStartWatch,
                onExpertStopWatch = onExpertStopWatch,
                onState12ProbeSend = onState12ProbeSend,
                onFullScreenCustomSend = onFullScreenCustomSend,
                navPosition = navPosition,
                navDestination = navDestination,
                navRoute = navRoute,
                navRouteLoading = navRouteLoading,
                navRouteError = navRouteError,
                navPath = navPath,
                navSavedDestinations = navSavedDestinations,
                navSimulation = navSimulation,
                navDarkMap = navDarkMap,
                gpsTestRunning = gpsTestRunning,
                gpsTestReport = gpsTestReport,
                navDestinationLocked = navDestinationLocked,
                navGeoPrompt = navGeoPrompt,
                onConfirmNavGeo = onConfirmNavGeo,
                onDismissNavGeo = onDismissNavGeo,
                valhallaBaseUrl = valhallaBaseUrl,
                onNaviDestination = onNaviDestination,
                onNaviComputeRoute = onNaviComputeRoute,
                onNaviClearPath = onNaviClearPath,
                onNaviSaveDestination = onNaviSaveDestination,
                onNaviPickSaved = onNaviPickSaved,
                onNaviSimulation = onNaviSimulation,
                onNaviDarkMap = onNaviDarkMap,
                onGpsTestStart = onGpsTestStart,
                onGpsTestStop = onGpsTestStop,
                onValhallaBaseUrl = onValhallaBaseUrl,
                mirrorMenu = mirrorMenu,
                mirrorObserved = mirrorObserved,
                onMirrorActivate = onMirrorActivate,
                onMirrorStop = {
                    onMirrorStop()
                    section = BasicSection.MENU
                },
                retry = retry,
                toggleBackground = toggleBackground,
                resetTrip = resetTrip,
                driverSnapshot = driverSnapshot,
                driverExteriorC = driverExteriorC,
                driverActiveTrip = driverActiveTrip,
                driverHistory = driverHistory,
                driverObservations = driverObservations,
                onDriverTripStart = onDriverTripStart,
                onDriverTripStop = onDriverTripStop,
            )
        }
    }
}

@Composable
private fun BasicDrawer(section: BasicSection, expertMode: Boolean, select: (BasicSection) -> Unit) {
    ModalDrawerSheet {
        Text(
            stringResource(R.string.app_name),
            Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        for (entry in BasicSection.drawerEntries(expertMode)) {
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
internal fun BasicMainScaffold(
    section: BasicSection,
    state: Dashboard,
    menu: MenuTab,
    accent: Accent,
    onMenuClick: () -> Unit,
    onAccent: (Accent) -> Unit,
    expertMode: Boolean,
    expertRead: ExpertCdsReadState,
    onExpertMode: (Boolean) -> Unit,
    onExpertReadOnce: (List<String>) -> Unit,
    onExpertStartWatch: (String, Long) -> Unit,
    onExpertStopWatch: () -> Unit,
    onState12ProbeSend: suspend (lab.idrive.feature.rhmi.id5.Id5State12ProbeStage, lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant, Boolean) -> State12ProbeSendResult,
    onFullScreenCustomSend: suspend (ByteArray, FullScreenCustomTarget, lab.idrive.feature.rhmi.id5.Id5State12ProbeStage, lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant, Boolean) -> State12ProbeSendResult,
    navPosition: CarPosition?,
    navDestination: NaviDestination?,
    navRoute: NaviRoutePlan?,
    navRouteLoading: Boolean,
    navRouteError: String?,
    navPath: List<LatLng>,
    navSavedDestinations: List<NaviSavedDestinations.Entry>,
    navSimulation: Boolean,
    navDarkMap: Boolean,
    gpsTestRunning: Boolean,
    gpsTestReport: GpsTestReport?,
    navDestinationLocked: Boolean,
    navGeoPrompt: NaviDestination?,
    onConfirmNavGeo: () -> Unit,
    onDismissNavGeo: () -> Unit,
    valhallaBaseUrl: String,
    onNaviDestination: (NaviDestination?) -> Unit,
    onNaviComputeRoute: suspend () -> Unit,
    onNaviClearPath: () -> Unit,
    onNaviSaveDestination: (NaviDestination) -> Unit,
    onNaviPickSaved: (NaviSavedDestinations.Entry) -> Unit,
    onNaviSimulation: (Boolean) -> Unit,
    onNaviDarkMap: (Boolean) -> Unit,
    onGpsTestStart: () -> Unit,
    onGpsTestStop: () -> Unit,
    onValhallaBaseUrl: (String) -> Unit,
    mirrorMenu: lab.idrive.feature.rhmi.HuMenuState,
    mirrorObserved: lab.idrive.feature.rhmi.e22.ObservedRhmiSnapshot,
    onMirrorActivate: () -> Unit,
    onMirrorStop: () -> Unit,
    retry: () -> Unit,
    toggleBackground: () -> Unit,
    resetTrip: () -> Unit,
    driverSnapshot: lab.idrive.feature.cds.vehicle.VehicleDataSnapshot,
    driverExteriorC: Float?,
    driverActiveTrip: lab.idrive.feature.cds.vehicle.TripRecord?,
    driverHistory: List<lab.idrive.feature.cds.vehicle.TripRecord>,
    driverObservations: Map<String, lab.idrive.feature.cds.vehicle.VehiclePropertyObservation>,
    onDriverTripStart: () -> Unit,
    onDriverTripStop: () -> Unit,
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
                    BasicSection.SETTINGS -> SettingsBody(
                        state, menu, expertMode, onAccent, onExpertMode, valhallaBaseUrl, onValhallaBaseUrl,
                    )
                    BasicSection.EXPERT -> ExpertPanel(
                        authenticated = state.authenticated,
                        readState = expertRead,
                        onReadOnce = onExpertReadOnce,
                        onStartWatch = onExpertStartWatch,
                        onStopWatch = onExpertStopWatch,
                    )
                    BasicSection.CONNECTION -> ConnectionBody(state, accent, retry, toggleBackground, resetTrip)
                    BasicSection.FAHRERPROFIL -> {
                        lab.idrive.basic.driver.DriverProfileBody(
                            live = state.authenticated,
                            snapshot = driverSnapshot,
                            exteriorTempC = driverExteriorC,
                            activeTrip = driverActiveTrip,
                            history = driverHistory,
                            observations = driverObservations,
                            onStartTrip = onDriverTripStart,
                            onStopTrip = onDriverTripStop,
                        )
                        ConnectionControls(state, retry, toggleBackground)
                    }
                    BasicSection.VEHICLE -> {
                        VehicleBody(state.vehicle, accent.color, live = state.authenticated)
                        ConnectionControls(state, retry, toggleBackground)
                    }
                    BasicSection.NAVI -> {
                        lab.idrive.basic.navi.NaviTabBody(
                            dashboard = state,
                            position = navPosition,
                            destination = navDestination,
                            route = navRoute,
                            routeLoading = navRouteLoading,
                            routeError = navRouteError,
                            gpsTestRunning = gpsTestRunning,
                            gpsTestReport = gpsTestReport,
                            savedDestinations = navSavedDestinations,
                            simulationMode = navSimulation,
                            darkMap = navDarkMap,
                            path = navPath,
                            destinationLocked = navDestinationLocked,
                            onDestination = onNaviDestination,
                            onComputeRoute = onNaviComputeRoute,
                            onStartGpsTest = onGpsTestStart,
                            onStopGpsTest = onGpsTestStop,
                            onSaveDestination = onNaviSaveDestination,
                            onPickSaved = onNaviPickSaved,
                            onSimulationMode = onNaviSimulation,
                            onDarkMap = onNaviDarkMap,
                            onClearPath = onNaviClearPath,
                        )
                        ConnectionControls(state, retry, toggleBackground)
                    }
                    BasicSection.MENU -> {
                        MenuBody(menu, accent.color, live = state.authenticated)
                        ConnectionControls(state, retry, toggleBackground)
                    }
                    BasicSection.FULLSCREEN -> {
                        FullScreenTabBody(
                            dashboard = state,
                            mirror = mirrorMenu,
                            mirrorObserved = mirrorObserved,
                            live = state.authenticated,
                            onActivate = onMirrorActivate,
                            onStop = onMirrorStop,
                            onProbeSend = onState12ProbeSend,
                            onCustomSend = onFullScreenCustomSend,
                            diagMenu = menu,
                        )
                        ConnectionControls(state, retry, toggleBackground)
                    }
                    BasicSection.LAB -> BasicLabTabHost()
                }
            }
        }
    }
}

@Composable
private fun SettingsBody(
    state: Dashboard,
    menu: MenuTab,
    expertMode: Boolean,
    onAccent: (Accent) -> Unit,
    onExpertMode: (Boolean) -> Unit,
    valhallaBaseUrl: String,
    onValhallaBaseUrl: (String) -> Unit,
) {
    Text(stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
    ExpertModeCheckbox(expertMode, onExpertMode)
    var valhallaDraft by rememberSaveable(valhallaBaseUrl) { mutableStateOf(valhallaBaseUrl) }
    androidx.compose.material3.OutlinedTextField(
        value = valhallaDraft,
        onValueChange = { valhallaDraft = it },
        label = { Text(stringResource(R.string.settings_valhalla_url)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Button(onClick = { onValhallaBaseUrl(valhallaDraft) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(android.R.string.ok))
    }
    UpdatePanel(state, menu) { onAccent(it) }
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
