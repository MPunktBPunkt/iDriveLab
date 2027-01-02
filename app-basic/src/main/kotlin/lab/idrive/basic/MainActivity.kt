package lab.idrive.basic

import android.Manifest
import android.content.Intent
import lab.idrive.basic.navi.NaviGeoUri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val model by viewModels<BasicViewModel>()
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleGeoIntent(intent)
    }

    private fun handleGeoIntent(intent: Intent?) {
        if (intent?.data?.scheme != "geo") return
        when (val geo = NaviGeoUri.parse(intent.dataString)) {
            is NaviGeoUri.Result.Target ->
                model.applyNaviGeoTarget(geo.latitude, geo.longitude, geo.label)
            is NaviGeoUri.Result.AddressOnly ->
                if (!model.tryDeferNaviGeoAddress(geo.text)) {
                    Toast.makeText(this, R.string.navi_geo_address_only, Toast.LENGTH_LONG).show()
                }
            NaviGeoUri.Result.Invalid ->
                Toast.makeText(this, R.string.navi_geo_invalid, Toast.LENGTH_LONG).show()
        }
    }

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.all { granted -> granted }) keepConnected() else showPermissionHint()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleGeoIntent(intent)
        setContent {
            RhmiDebugLabHostEffect(model)
            LaunchedEffect(Unit) {
                model.navGeoUserMessageFlow.collect { resId ->
                    Toast.makeText(this@MainActivity, resId, Toast.LENGTH_LONG).show()
                }
            }
            val dashboard by model.dashboard.collectAsStateWithLifecycle()
            val navGeoPrompt by model.navPendingGeoPromptState.collectAsStateWithLifecycle()
            val expertMode by model.expertModeState.collectAsStateWithLifecycle()
            val expertRead by model.expertReadState.collectAsStateWithLifecycle()
            val menu by model.menuState.collectAsStateWithLifecycle()
            val mirrorMenu by model.mirrorMenuState.collectAsStateWithLifecycle()
            val mirrorObserved by model.mirrorObservedState.collectAsStateWithLifecycle()
            val menuProfiles by model.menuProfilesState.collectAsStateWithLifecycle()
            val menuProfileId by model.menuProfileIdState.collectAsStateWithLifecycle()
            val fieldTicket by model.fieldTicket.collectAsStateWithLifecycle()
            val driverSnapshot by model.driverSnapshotState.collectAsStateWithLifecycle()
            val driverActiveTrip by model.driverActiveTripState.collectAsStateWithLifecycle()
            val driverHistory by model.driverHistoryState.collectAsStateWithLifecycle()
            val driverObservations by model.driverObservationsState.collectAsStateWithLifecycle()
            val navPosition by model.navPositionState.collectAsStateWithLifecycle()
            val navDestination by model.navDestinationState.collectAsStateWithLifecycle()
            val navRoute by model.navRouteState.collectAsStateWithLifecycle()
            val navRouteLoading by model.navRouteLoadingState.collectAsStateWithLifecycle()
            val navRouteError by model.navRouteErrorState.collectAsStateWithLifecycle()
            val navPath by model.navPathState.collectAsStateWithLifecycle()
            val navSaved by model.navSavedState.collectAsStateWithLifecycle()
            val navSimulation by model.navSimulationState.collectAsStateWithLifecycle()
            val navDarkMap by model.navDarkMapState.collectAsStateWithLifecycle()
            val gpsTestRunning by model.gpsTestRunningState.collectAsStateWithLifecycle()
            val gpsTestReport by model.gpsTestReportState.collectAsStateWithLifecycle()
            val speedKmh = dashboard.telemetry.speedKmh
            val destLocked = dashboard.authenticated && (speedKmh == null || speedKmh > 0.5f)
            BasicScreen(
                state = dashboard,
                menu = MenuTab(
                    state = menu,
                    profiles = menuProfiles,
                    selectedProfileId = menuProfileId,
                    onSelectProfile = { model.setMenuProfileId(this@MainActivity, it) },
                    onRegister = model::registerHuMenu,
                    fieldTicket = fieldTicket,
                    onTogglePhoneField = model::togglePhoneField,
                    onNextFieldRun = model::nextFieldRun,
                    speedKmh = dashboard.telemetry.speedKmh,
                    onClearLog = model::clearMenuLog,
                    onRefreshProfiles = { model.refreshMenuProfiles(this@MainActivity) },
                    onLabExecute = model::executeLabDebug,
                    onLabExportEvidence = { runId, meta, playlist, publish ->
                        model.exportId5LabEvidence(this@MainActivity, runId, meta, playlist, publish)
                    },
                ),
                expertMode = expertMode,
                expertRead = expertRead,
                onExpertMode = { model.setExpertMode(this, it) },
                onExpertReadOnce = model::readExpertPropertiesOnce,
                onExpertStartWatch = model::startExpertWatch,
                onExpertStopWatch = model::stopExpertWatch,
                onState12ProbeSend = model::sendState12Probe,
                onFullScreenCustomSend = model::sendFullScreenCustom,
                navPosition = navPosition,
                navDestination = navDestination,
                navRoute = navRoute,
                navRouteLoading = navRouteLoading,
                navRouteError = navRouteError,
                navPath = navPath,
                navSavedDestinations = navSaved,
                navSimulation = navSimulation,
                navDarkMap = navDarkMap,
                gpsTestRunning = gpsTestRunning,
                gpsTestReport = gpsTestReport,
                navDestinationLocked = destLocked,
                navGeoPrompt = navGeoPrompt,
                onConfirmNavGeo = model::confirmPendingNaviGeo,
                onDismissNavGeo = model::dismissPendingNaviGeo,
                valhallaBaseUrl = model.valhallaBaseUrl(this@MainActivity),
                onNaviDestination = model::setNaviDestination,
                onNaviComputeRoute = model::computeNaviRoute,
                onNaviClearPath = model::clearNaviPath,
                onNaviSaveDestination = { model.saveNaviDestination(this@MainActivity, it) },
                onNaviPickSaved = model::pickSavedDestination,
                onNaviSimulation = { model.setNaviSimulation(this@MainActivity, it) },
                onNaviDarkMap = model::setNaviDarkMap,
                onGpsTestStart = model::startGpsTest,
                onGpsTestStop = model::stopGpsTest,
                onValhallaBaseUrl = { model.setValhallaBaseUrl(this@MainActivity, it) },
                mirrorMenu = mirrorMenu,
                mirrorObserved = mirrorObserved,
                onMirrorActivate = model::registerHuMirror,
                onMirrorStop = model::stopHuMirror,
                retry = model::retry,
                toggleBackground = ::toggleBackground,
                resetTrip = model::resetTripDistance,
                driverSnapshot = driverSnapshot,
                driverExteriorC = dashboard.vehicle.exteriorC,
                driverActiveTrip = driverActiveTrip,
                driverHistory = driverHistory,
                driverObservations = driverObservations,
                onDriverTripStart = model::startDriverTrip,
                onDriverTripStop = model::stopDriverTrip,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        model.bind(applicationContext)
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) model.unbind()
        super.onDestroy()
    }

    private fun toggleBackground() {
        if (model.dashboard.value.background) {
            model.endBackground()
            return
        }
        val missing = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) keepConnected() else permissions.launch(missing.toTypedArray())
    }

    private fun keepConnected() {
        try {
            startForegroundService(Intent(this, CarService::class.java))
        } catch (_: IllegalStateException) {
            showPermissionHint()
        } catch (_: SecurityException) {
            showPermissionHint()
        }
    }

    private fun showPermissionHint() {
        Toast.makeText(this, R.string.permission_hint, Toast.LENGTH_LONG).show()
    }
}