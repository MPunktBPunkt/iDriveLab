package lab.idrive.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import lab.idrive.basic.navi.GpsTestReport
import lab.idrive.basic.navi.NaviDestination
import lab.idrive.basic.navi.NaviMapConsent
import lab.idrive.basic.navi.NaviMapViewTesting
import lab.idrive.basic.navi.NaviRoutePlan
import lab.idrive.basic.navi.NaviSavedDestinations
import lab.idrive.basic.navi.RouteManeuver
import lab.idrive.domain.CarPosition
import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.VehicleState
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.e22.RhmiMirrorObservedSession
import lab.idrive.runtime.ConnectionState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w480dp-h1400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BasicScreenTabsRobolectricTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        NaviMapViewTesting.content = { modifier ->
            Box(modifier.background(Color.DarkGray))
        }
        NaviMapConsent.grant(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() {
        NaviMapViewTesting.content = null
    }

    @Test fun connection_tab_renders() = renderOne(BasicSection.CONNECTION, fullNavi = false)

    @Test fun fahrerprofil_tab_renders() = renderOne(BasicSection.FAHRERPROFIL, fullNavi = false)

    @Test fun vehicle_tab_renders() = renderOne(BasicSection.VEHICLE, fullNavi = false)

    @Test fun expert_tab_renders() = renderOne(BasicSection.EXPERT, fullNavi = false)

    @Test
    fun navi_tab_renders_inside_basic_screen_scroll_with_full_navi_state() {
        renderOne(BasicSection.NAVI, fullNavi = true, geoPrompt = true)
    }

    private fun renderOne(section: BasicSection, fullNavi: Boolean, geoPrompt: Boolean = false) {
        renderSections(listOf(section), withNaviState = fullNavi, geoPromptForNavi = geoPrompt)
    }

    private fun renderSections(
        sections: List<BasicSection>,
        withNaviState: Boolean,
        geoPromptForNavi: Boolean = false,
    ) {
        if (sections.isEmpty()) return
        val navPos = if (withNaviState) CarPosition(
            latitude = 54.12,
            longitude = 11.25,
            headingDeg = 90f,
            altitudeM = 10f,
            quality = 3,
            observedAtMs = 1_000L,
            stale = false,
            displayHeadingDeg = 90f,
        ) else null
        val navDest = if (withNaviState) NaviDestination(54.15, 11.33, "Sim-Ziel") else null
        val route = if (withNaviState) NaviRoutePlan(
            distanceKm = 12.3,
            durationSec = 900,
            line = listOf(54.12 to 11.25, 54.15 to 11.33),
            maneuvers = listOf(RouteManeuver("Geradeaus", 5.0, 300)),
        ) else null
        val report = if (withNaviState) GpsTestReport(
            sampleCount = 60,
            durationMs = 60_000,
            intervalMedianMs = 1_000,
            intervalP95Ms = 1_050,
            intervalMaxGapMs = 1_100,
            duplicateFraction = 0.0,
            jumpMedianM = 0.01,
            jumpP95M = 0.05,
            headingDeltaMedianDeg = 0.5,
            headingDeltaP95Deg = 1.0,
            speedRatioMedian = 1.0,
        ) else null
        val tab = sections.single()
        val prompt = if (geoPromptForNavi && tab == BasicSection.NAVI) navDest else null
        composeRule.setContent {
            BasicMainScaffoldHarness(
                section = tab,
                navPosition = navPos,
                navDestination = navDest,
                navRoute = route,
                gpsTestReport = report,
                navSimulation = withNaviState,
                navGeoPrompt = prompt,
            )
        }
        composeRule.waitForIdle()
    }
}

@androidx.compose.runtime.Composable
internal fun BasicMainScaffoldHarness(
    section: BasicSection,
    navPosition: CarPosition?,
    navDestination: NaviDestination?,
    navRoute: NaviRoutePlan?,
    gpsTestReport: GpsTestReport?,
    navSimulation: Boolean,
    navGeoPrompt: NaviDestination?,
) {
    val dash = Dashboard(
        connection = ConnectionState.AUTHENTICATED,
        telemetry = CarTelemetry(speedKmh = 0f),
        vehicle = VehicleState(),
    )
    val menu = MenuTab(
        state = HuMenuState(),
        profiles = emptyList(),
        selectedProfileId = "test",
        onSelectProfile = {},
        onRegister = {},
        fieldTicket = null,
        onTogglePhoneField = {},
        onNextFieldRun = {},
        speedKmh = 0f,
        onClearLog = {},
    )
    MaterialTheme(lightColorScheme()) {
        Box(Modifier.fillMaxSize()) {
        if (navGeoPrompt != null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                text = {
                    androidx.compose.material3.Text(
                        androidx.compose.ui.res.stringResource(
                            R.string.navi_geo_confirm_body,
                            navGeoPrompt.name,
                            navGeoPrompt.latitude,
                            navGeoPrompt.longitude,
                        ),
                    )
                },
            )
        }
        BasicMainScaffold(
            section = section,
            state = dash,
            menu = menu,
            accent = Accent.ICE,
            onMenuClick = {},
            onAccent = {},
            expertMode = true,
            expertRead = ExpertCdsReadState(),
            onExpertMode = {},
            onExpertReadOnce = {},
            onExpertStartWatch = { _, _ -> },
            onExpertStopWatch = {},
            onState12ProbeSend = { _, _, _ -> State12ProbeSendResult(false) },
            onFullScreenCustomSend = { _, _, _, _, _ -> State12ProbeSendResult(false) },
            navPosition = navPosition,
            navDestination = navDestination,
            navRoute = navRoute,
            navRouteLoading = false,
            navRouteError = null,
            navPath = emptyList(),
            navSavedDestinations = listOf(NaviSavedDestinations.Entry("Hafen", 54.1, 11.2)),
            navSimulation = navSimulation,
            navDarkMap = false,
            gpsTestRunning = false,
            gpsTestReport = gpsTestReport,
            navDestinationLocked = false,
            navGeoPrompt = navGeoPrompt,
            onConfirmNavGeo = {},
            onDismissNavGeo = {},
            valhallaBaseUrl = "https://valhalla.test",
            onNaviDestination = {},
            onNaviComputeRoute = {},
            onNaviClearPath = {},
            onNaviSaveDestination = {},
            onNaviPickSaved = {},
            onNaviSimulation = {},
            onNaviDarkMap = {},
            onGpsTestStart = {},
            onGpsTestStop = {},
            onValhallaBaseUrl = {},
            mirrorMenu = HuMenuState(),
            mirrorObserved = RhmiMirrorObservedSession.snapshot.value,
            onMirrorActivate = {},
            onMirrorStop = {},
            retry = {},
            toggleBackground = {},
            resetTrip = {},
            driverSnapshot = lab.idrive.feature.cds.vehicle.VehicleDataSnapshot(),
            driverExteriorC = null,
            driverActiveTrip = null,
            driverHistory = emptyList(),
            driverObservations = emptyMap(),
            onDriverTripStart = {},
            onDriverTripStop = {},
        )
        }
    }
}