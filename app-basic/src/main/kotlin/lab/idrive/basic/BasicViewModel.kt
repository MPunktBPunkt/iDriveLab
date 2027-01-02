package lab.idrive.basic

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.VehicleState
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.e22.ObservedRhmiSnapshot
import lab.idrive.feature.rhmi.e22.RhmiMirrorObservedSession
import lab.idrive.feature.rhmi.id5.Id5FullscreenImageSend
import lab.idrive.feature.rhmi.id5.Id5RaImageSlot
import lab.idrive.basic.navi.CarPositionSource
import lab.idrive.basic.navi.GpsTestReport
import lab.idrive.basic.navi.GpsTestSample
import lab.idrive.basic.navi.NaviDestination
import lab.idrive.basic.navi.NaviGpsExportStats
import lab.idrive.basic.navi.NaviGpsTestExport
import lab.idrive.basic.navi.NaviGpsTestSession
import lab.idrive.basic.navi.NaviRoutePlan
import lab.idrive.basic.navi.NaviSavedDestinations
import lab.idrive.basic.navi.PositionSource
import lab.idrive.basic.navi.SimulatedPositionSource
import lab.idrive.basic.navi.ValhallaRouteClient
import lab.idrive.domain.CarPosition
import org.maplibre.android.geometry.LatLng
import lab.idrive.feature.cds.vehicle.TripRecord
import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.feature.cds.vehicle.VehiclePropertyObservation
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.ConnectionState

data class Dashboard(
    val connection: ConnectionState = ConnectionState.WAITING_MYBMW,
    val background: Boolean = false,
    val telemetry: CarTelemetry = CarTelemetry(),
    val tripDistanceKm: Float = 0f,
    val vehicle: VehicleState = VehicleState(),
) {
    val authenticated get() = connection == ConnectionState.AUTHENTICATED

    val label: Int
        get() = when (connection) {
            ConnectionState.WAITING_MYBMW -> R.string.wait_mybmw
            ConnectionState.WAITING_CAR -> R.string.wait_car
            ConnectionState.CONNECTING -> R.string.connecting
            ConnectionState.CONNECTED -> R.string.connected
            ConnectionState.AUTHENTICATED -> R.string.authenticated
            ConnectionState.ERROR -> R.string.failed
        }
}

class BasicViewModel : ViewModel(), ServiceConnection {
    private val snapshot = MutableStateFlow(Dashboard())
    val dashboard = snapshot.asStateFlow()
    private val expertRead = MutableStateFlow(ExpertCdsReadState())
    val expertReadState = expertRead.asStateFlow()
    private val expertMode = MutableStateFlow(false)
    private val menuProfiles = MutableStateFlow<List<RhmiMenuProfile>>(emptyList())
    val menuProfilesState = menuProfiles.asStateFlow()
    private val menuProfileId = MutableStateFlow(BasicRhmiCatalog.E22_FIELD_PROFILE_ID)
    val menuProfileIdState = menuProfileId.asStateFlow()
    val expertModeState = expertMode.asStateFlow()
    private val menu = MutableStateFlow(HuMenuState())
    val menuState = menu.asStateFlow()
    private val mirrorMenu = MutableStateFlow(HuMenuState())
    val mirrorMenuState = mirrorMenu.asStateFlow()
    val mirrorObservedState = RhmiMirrorObservedSession.snapshot
    private val ticket = MutableStateFlow<Any?>(null)
    val fieldTicket = ticket.asStateFlow()
    private val driverSnapshot = MutableStateFlow(VehicleDataSnapshot())
    val driverSnapshotState = driverSnapshot.asStateFlow()
    private val driverActiveTrip = MutableStateFlow<TripRecord?>(null)
    val driverActiveTripState = driverActiveTrip.asStateFlow()
    private val driverHistory = MutableStateFlow<List<TripRecord>>(emptyList())
    val driverHistoryState = driverHistory.asStateFlow()
    private val driverObservations = MutableStateFlow<Map<String, VehiclePropertyObservation>>(emptyMap())
    val driverObservationsState = driverObservations.asStateFlow()
    private var subscription: Job? = null
    private var expertWatchJob: Job? = null
    private var boundContext: Context? = null
    private var service: CarService? = null
    private val navPosition = MutableStateFlow<CarPosition?>(null)
    val navPositionState = navPosition.asStateFlow()
    private val navDestination = MutableStateFlow<NaviDestination?>(null)
    val navDestinationState = navDestination.asStateFlow()
    private val navPath = MutableStateFlow<List<LatLng>>(emptyList())
    val navPathState = navPath.asStateFlow()
    private val navRoute = MutableStateFlow<NaviRoutePlan?>(null)
    val navRouteState = navRoute.asStateFlow()
    private val navRouteLoading = MutableStateFlow(false)
    val navRouteLoadingState = navRouteLoading.asStateFlow()
    private val navRouteError = MutableStateFlow<String?>(null)
    val navRouteErrorState = navRouteError.asStateFlow()
    private val navSaved = MutableStateFlow<List<NaviSavedDestinations.Entry>>(emptyList())
    val navSavedState = navSaved.asStateFlow()
    private val navSimulation = MutableStateFlow(false)
    val navSimulationState = navSimulation.asStateFlow()
    private val navDarkMap = MutableStateFlow(false)
    val navDarkMapState = navDarkMap.asStateFlow()
    private val gpsTestReport = MutableStateFlow<GpsTestReport?>(null)
    val gpsTestReportState = gpsTestReport.asStateFlow()
    private val gpsTestRunning = MutableStateFlow(false)
    val gpsTestRunningState = gpsTestRunning.asStateFlow()
    private val gpsTestSession = NaviGpsTestSession()
    private var positionSource: PositionSource? = null
    private var positionCollectJob: Job? = null
    private var pendingGeoTarget: NaviDestination? = null
    private var pendingGeoAddressOnly: String? = null
    private val navPendingGeoPrompt = MutableStateFlow<NaviDestination?>(null)
    val navPendingGeoPromptState = navPendingGeoPrompt.asStateFlow()
    private val navGeoUserMessage = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val navGeoUserMessageFlow = navGeoUserMessage.asSharedFlow()

    fun setNaviDestination(destination: NaviDestination?) {
        navDestination.value = destination
        navRoute.value = null
        navRouteError.value = null
    }

    fun applyNaviGeoTarget(lat: Double, lon: Double, label: String?) {
        val dest = NaviDestination(
            latitude = lat,
            longitude = lon,
            name = label?.takeIf { it.isNotBlank() } ?: "iDrive Basic Ziel",
        )
        if (isNaviDestinationLocked()) {
            pendingGeoTarget = dest
            navGeoUserMessage.tryEmit(R.string.navi_geo_deferred)
        } else {
            setNaviDestination(dest)
        }
    }

    fun tryDeferNaviGeoAddress(text: String): Boolean {
        if (!isNaviDestinationLocked()) return false
        pendingGeoAddressOnly = text
        navGeoUserMessage.tryEmit(R.string.navi_geo_deferred)
        return true
    }

    fun confirmPendingNaviGeo() {
        navPendingGeoPrompt.value?.let { setNaviDestination(it) }
        navPendingGeoPrompt.value = null
    }

    fun dismissPendingNaviGeo() {
        navPendingGeoPrompt.value = null
    }

    private fun isNaviDestinationLocked(): Boolean {
        val dash = snapshot.value
        val speed = dash.telemetry.speedKmh ?: return dash.authenticated
        return dash.authenticated && speed > 0.5f
    }

    private fun maybePromptDeferredGeo(telemetry: CarTelemetry, authenticated: Boolean) {
        val speed = telemetry.speedKmh
        val locked = authenticated && (speed == null || speed > 0.5f)
        if (locked) return
        if (pendingGeoTarget != null) {
            navPendingGeoPrompt.value = pendingGeoTarget
            pendingGeoTarget = null
        }
        if (pendingGeoAddressOnly != null) {
            navGeoUserMessage.tryEmit(R.string.navi_geo_address_only)
            pendingGeoAddressOnly = null
        }
    }

    fun clearNaviPath() {
        navPath.value = emptyList()
        lab.idrive.basic.navi.NaviPositionEngine.resetSessionHeading()
    }

    fun pickSavedDestination(entry: NaviSavedDestinations.Entry) {
        setNaviDestination(NaviDestination(entry.latitude, entry.longitude, entry.name))
    }

    fun saveNaviDestination(context: Context, destination: NaviDestination) {
        navSaved.value = NaviSavedDestinations.add(
            context.applicationContext,
            NaviSavedDestinations.Entry(destination.name, destination.latitude, destination.longitude),
        )
    }

    fun setNaviSimulation(context: Context, enabled: Boolean) {
        BasicPrefs.setNaviSimulation(context, enabled)
        navSimulation.value = enabled
        if (enabled) {
            attachPositionSource(service, true)
        } else if (service != null) {
            attachPositionSource(service, false)
        } else {
            positionCollectJob?.cancel()
            positionSource = null
            navPosition.value = null
        }
    }

    fun setNaviDarkMap(enabled: Boolean) {
        navDarkMap.value = enabled
    }

    fun refreshNaviPrefs(context: Context) {
        val app = context.applicationContext
        navSaved.value = NaviSavedDestinations.load(app)
        navSimulation.value = BasicPrefs.naviSimulation(app)
        if (navSimulation.value) attachPositionSource(service, true)
    }

    fun startGpsTest() {
        gpsTestSession.start()
        gpsTestRunning.value = true
        gpsTestReport.value = null
        NaviGpsExportStats.reset()
    }

    fun stopGpsTest() {
        gpsTestReport.value = gpsTestSession.stop()
        gpsTestRunning.value = false
        NaviGpsTestExport.publish(gpsTestReport.value)
    }

    suspend fun computeNaviRoute(): Unit = withContext(Dispatchers.IO) {
        val ctx = boundContext ?: return@withContext
        if (!lab.idrive.basic.navi.NaviMapConsent.isGranted(ctx)) {
            navRouteError.value = "consent_required"
            return@withContext
        }
        val pos = navPosition.value ?: run {
            navRouteError.value = "no_position"
            return@withContext
        }
        val dest = navDestination.value ?: run {
            navRouteError.value = "no_destination"
            return@withContext
        }
        navRouteLoading.value = true
        navRouteError.value = null
        val ua = "iDriveBasic/${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) Android"
        val result = ValhallaRouteClient.route(
            baseUrl = BasicPrefs.valhallaBaseUrl(ctx),
            userAgent = ua,
            startLat = pos.latitude,
            startLon = pos.longitude,
            endLat = dest.latitude,
            endLon = dest.longitude,
        )
        navRouteLoading.value = false
        result.fold(
            onSuccess = { navRoute.value = it },
            onFailure = { navRouteError.value = it.message ?: "route_failed" },
        )
    }

    fun setValhallaBaseUrl(context: Context, url: String) {
        BasicPrefs.setValhallaBaseUrl(context, url)
    }

    fun valhallaBaseUrl(context: Context): String = BasicPrefs.valhallaBaseUrl(context)

    private companion object {
        const val EXPERT_MAX_SAMPLES = 180
    }

    fun setExpertMode(context: Context, enabled: Boolean) {
        expertMode.value = enabled
        BasicPrefs.setExpertMode(context, enabled)
    }

    fun readExpertPropertiesOnce(propertyNames: List<String>) {
        if (propertyNames.isEmpty()) return
        val service = service ?: run {
            expertRead.value = expertRead.value.copy(errorRes = R.string.expert_not_connected, busy = false)
            return
        }
        viewModelScope.launch {
            expertRead.value = expertRead.value.copy(
                busy = true,
                errorRes = null,
                last = null,
                batch = emptyList(),
            )
            if (propertyNames.size == 1) {
                val event = withContext(Dispatchers.IO) { service.readExpertProperty(propertyNames.single()) }
                expertRead.value = when {
                    event != null -> expertRead.value.copy(busy = false, last = event, errorRes = null)
                    snapshot.value.authenticated -> expertRead.value.copy(busy = false, errorRes = R.string.expert_read_failed)
                    else -> expertRead.value.copy(busy = false, errorRes = R.string.expert_need_auth)
                }
            } else {
                val batch = propertyNames.map { name ->
                    val event = withContext(Dispatchers.IO) { service.readExpertProperty(name) }
                    ExpertBatchEntry(name, event)
                }
                val anyOk = batch.any { it.event != null }
                expertRead.value = expertRead.value.copy(
                    busy = false,
                    batch = batch,
                    errorRes = when {
                        !snapshot.value.authenticated -> R.string.expert_need_auth
                        !anyOk -> R.string.expert_read_failed
                        else -> null
                    },
                )
            }
        }
    }

    fun startExpertWatch(propertyName: String, intervalMs: Long) {
        stopExpertWatch()
        val service = service ?: run {
            expertRead.value = ExpertCdsReadState(errorRes = R.string.expert_not_connected)
            return
        }
        if (!snapshot.value.authenticated) {
            expertRead.value = ExpertCdsReadState(errorRes = R.string.expert_need_auth)
            return
        }
        val startedAt = System.currentTimeMillis()
        expertRead.value = ExpertCdsReadState(watching = true, samples = emptyList(), errorRes = null)
        expertWatchJob = viewModelScope.launch {
            try {
                while (isActive) {
                    val event = withContext(Dispatchers.IO) { service.readExpertProperty(propertyName) }
                    if (event == null) {
                        expertRead.value = expertRead.value.copy(
                            watching = false,
                            errorRes = R.string.expert_read_failed,
                        )
                        break
                    }
                    val point = ExpertChartPoint(
                        elapsedMs = System.currentTimeMillis() - startedAt,
                        numeric = ExpertCdsScalar.firstNumber(event.raw),
                    )
                    val nextSamples = (expertRead.value.samples + point).takeLast(EXPERT_MAX_SAMPLES)
                    expertRead.value = expertRead.value.copy(
                        busy = false,
                        last = event,
                        samples = nextSamples,
                        errorRes = null,
                    )
                    delay(intervalMs)
                }
            } catch (_: CancellationException) {
                expertRead.value = expertRead.value.copy(watching = false)
            }
        }
    }

    fun stopExpertWatch() {
        expertWatchJob?.cancel()
        expertWatchJob = null
        expertRead.value = expertRead.value.copy(watching = false, busy = false)
    }

    fun bind(context: Context) {
        if (boundContext != null) return
        refreshNaviPrefs(context)
        expertMode.value = BasicPrefs.expertMode(context)
        val app = context.applicationContext as BasicApplication
        menuProfileId.value =
            when {
                app.menuLaunch == MenuLaunch.NORMAL -> BasicPrefs.menuProfileId(context)
                app.menuLaunch == MenuLaunch.SIMULATOR && app.multimediaReference?.canRegister() == true ->
                    BasicRhmiCatalog.PROFILE_REFERENCE
                else -> BasicRhmiCatalog.PROFILE_AM_ONLY
            }
        refreshMenuProfiles(context)
        if (app.bindService(Intent(app, CarService::class.java), this, Context.BIND_AUTO_CREATE)) {
            boundContext = app
        } else {
            snapshot.value = Dashboard(ConnectionState.ERROR)
        }
    }

    fun unbind() {
        boundContext?.unbindService(this)
        boundContext = null
        observe(null)
    }

    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
        if (boundContext != null) observe((binder as CarService.LocalBinder).service)
    }

    override fun onServiceDisconnected(name: ComponentName) = observe(null)

    fun retry() {
        service?.retry()
    }

    fun endBackground() {
        service?.endBackground()
    }

    fun resetTripDistance() {
        service?.resetTripDistance()
    }

    fun startDriverTrip() {
        service?.startDriverTrip()
    }

    fun stopDriverTrip() {
        service?.stopDriverTrip()
    }

    fun refreshMenuProfiles(context: Context) {
        val app = context.applicationContext
        val visible = BasicRhmiCatalog.menuTabProfiles(app)
        menuProfiles.value = visible
        val current = menuProfileId.value
        if (visible.none { it.id == current }) {
            val fallbackProfile = visible.firstOrNull { it.id == BasicRhmiCatalog.E22_FIELD_PROFILE_ID }
                ?: visible.firstOrNull()
                ?: BasicRhmiCatalog.profileAmOnly()
            menuProfileId.value = fallbackProfile.id
            BasicPrefs.setMenuProfileId(app, fallbackProfile.id)
        }
    }

    fun setMenuProfileId(context: Context, id: String) {
        menuProfileId.value = id
        val app = context.applicationContext as BasicApplication
        BasicPrefs.setMenuProfileId(app, id)
        val profile = BasicRhmiCatalog.resolve(app, id) ?: return
        if (SasProfileSync.applyAsset(app, profile.sasAppAsset)) {
            service?.reconnectTunnel()
        }
    }

    fun togglePhoneField() {
        val app = boundContext as? BasicApplication ?: return
        if (service?.togglePhoneField() != true) return
        menuProfileId.value = if (app.phoneField) {
            BasicRhmiCatalog.E22_FIELD_PROFILE_ID
        } else {
            BasicPrefs.menuProfileId(app)
        }
        refreshMenuProfiles(app)
    }

    fun registerHuMenu(confirmation: FieldConfirmation?) {
        service?.registerHuMenu(menuProfileId.value, confirmation)
    }

    fun registerHuMirror() {
        service?.registerHuMirror()
    }

    fun stopHuMirror() {
        service?.stopHuMirror()
        mirrorMenu.value = HuMenuState()
    }

    /** Blocks until RHMI registers, fails, or [timeoutMs] elapses (polls in-memory menu state). */
    suspend fun awaitMenuRhmiOutcome(timeoutMs: Long = 90_000): HuMenuState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val current = menu.value
            when (current.rhmiPhase) {
                RhmiExperimentPhase.READY,
                RhmiExperimentPhase.FAILED,
                -> return current
                else -> Unit
            }
            if (current.phase == MenuPhase.FAILED) return current
            delay(250)
        }
        return menu.value
    }

    fun nextFieldRun() {
        service?.nextFieldRun()
    }

    fun clearMenuLog() {
        service?.clearMenuLog()
    }

    suspend fun executeLabDebug(op: RhmiDebugOp): RhmiDebugOpResult =
        withContext(Dispatchers.IO) {
            service?.executeMenuDebug(op) ?: RhmiDebugOpResult(false, "service_unbound")
        }

    suspend fun executeMirrorDebug(op: RhmiDebugOp): RhmiDebugOpResult =
        withContext(Dispatchers.IO) {
            service?.executeMirrorDebug(op) ?: RhmiDebugOpResult(false, "service_unbound")
        }

    suspend fun sendState12Probe(
        stage: lab.idrive.feature.rhmi.id5.Id5State12ProbeStage,
        chromeVariant: lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant,
        unsafeWithoutFocus: Boolean,
    ): State12ProbeSendResult =
        withContext(Dispatchers.IO) {
            val mirrorState = mirrorMenu.value
            if (mirrorState.rhmiPhase != RhmiExperimentPhase.READY) {
                return@withContext State12ProbeSendResult(false, "rhmi_not_ready")
            }
            val handle = mirrorState.rhmiHandle
                ?: return@withContext State12ProbeSendResult(false, "rhmi_handle_missing")
            RhmiMirrorObservedSession.beginFocusVisibleWait(
                lab.idrive.feature.rhmi.id5.Id5State12ProbeSend.HMI_STATE_ID,
            )
            val jpeg = Id5State12ProbePattern.jpeg(stage)
            val started = android.os.SystemClock.elapsedRealtime()
            val pipeline = lab.idrive.feature.rhmi.id5.Id5State12ProbeSend.send(
                handle = handle,
                stage = stage,
                chromeVariant = chromeVariant,
                jpeg = jpeg,
                execute = ::executeMirrorDebug,
                waitStateFocus = { stateId, timeoutMs ->
                    RhmiMirrorObservedSession.waitFocusVisible(stateId, timeoutMs)
                },
                focusEventLog = { RhmiMirrorObservedSession.recentFocusEventLines() },
                unsafeWithoutFocus = unsafeWithoutFocus,
            )
            val elapsed = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(0L)
            Id5State12ProbeJournal.record(pipeline, elapsed)
            ConnectionDiagLog.event(
                "rhmi",
                "state12_probe",
                mapOf(
                    "ok" to pipeline.ok.toString(),
                    "stage" to stage.level.toString(),
                    "variant" to chromeVariant.name,
                    "bytes" to pipeline.jpegBytes.toString(),
                    "ms" to elapsed.toString(),
                ),
            )
            State12ProbeSendResult(
                ok = pipeline.ok,
                error = pipeline.error,
                failedStep = pipeline.failedStep?.name,
                focusWaitSkipped = pipeline.focusWaitSkipped,
                jpegBytes = pipeline.jpegBytes,
                sendDurationMs = elapsed,
                stageLevel = stage.level,
            )
        }

    suspend fun sendFullScreenCustom(
        payload: ByteArray,
        target: FullScreenCustomTarget,
        stage: lab.idrive.feature.rhmi.id5.Id5State12ProbeStage,
        chromeVariant: lab.idrive.feature.rhmi.id5.Id5State12ChromeVariant,
        unsafeWithoutFocus: Boolean,
    ): State12ProbeSendResult =
        withContext(Dispatchers.IO) {
            val mirrorState = mirrorMenu.value
            if (mirrorState.rhmiPhase != RhmiExperimentPhase.READY) {
                return@withContext State12ProbeSendResult(false, "rhmi_not_ready")
            }
            val handle = mirrorState.rhmiHandle
                ?: return@withContext State12ProbeSendResult(false, "rhmi_handle_missing")
            if (payload.isEmpty()) return@withContext State12ProbeSendResult(false, "empty_payload")
            val started = android.os.SystemClock.elapsedRealtime()
            val okResult: State12ProbeSendResult = when (target) {
                FullScreenCustomTarget.COVER_456 -> {
                    val jpeg = FullScreenImageScaling.fitJpeg(payload, 512, 288)
                    RhmiMirrorObservedSession.beginFocusVisibleWait(24)
                    val pipeline = Id5FullscreenImageSend.send(
                        handle = handle,
                        slot = Id5RaImageSlot.CoverState24,
                        jpeg = jpeg,
                        openStateId = 24,
                        execute = ::executeMirrorDebug,
                        waitFocusVisible = { stateId, timeoutMs ->
                            RhmiMirrorObservedSession.waitFocusVisible(stateId, timeoutMs)
                        },
                        unsafeWithoutVisible = unsafeWithoutFocus,
                        provenance = "FULLSCREEN_CUSTOM",
                    )
                    State12ProbeSendResult(
                        ok = pipeline.ok,
                        error = pipeline.error,
                        failedStep = pipeline.failedStep?.name,
                        focusWaitSkipped = pipeline.visibleWaitSkipped,
                        jpegBytes = jpeg.size,
                        sendDurationMs = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(0L),
                        stageLevel = 0,
                    )
                }
                FullScreenCustomTarget.PROBE_528 -> {
                    val jpeg = FullScreenImageScaling.fitJpeg(
                        payload,
                        stage.layoutWidth,
                        stage.layoutHeight,
                    )
                    RhmiMirrorObservedSession.beginFocusVisibleWait(
                        lab.idrive.feature.rhmi.id5.Id5State12ProbeSend.HMI_STATE_ID,
                    )
                    val pipeline = lab.idrive.feature.rhmi.id5.Id5State12ProbeSend.send(
                        handle = handle,
                        stage = stage,
                        chromeVariant = chromeVariant,
                        jpeg = jpeg,
                        execute = ::executeMirrorDebug,
                        waitStateFocus = { stateId, timeoutMs ->
                            RhmiMirrorObservedSession.waitFocusVisible(stateId, timeoutMs)
                        },
                        focusEventLog = { RhmiMirrorObservedSession.recentFocusEventLines() },
                        unsafeWithoutFocus = unsafeWithoutFocus,
                        provenance = "FULLSCREEN_CUSTOM",
                    )
                    val elapsed = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(0L)
                    Id5State12ProbeJournal.record(pipeline, elapsed)
                    State12ProbeSendResult(
                        ok = pipeline.ok,
                        error = pipeline.error,
                        failedStep = pipeline.failedStep?.name,
                        focusWaitSkipped = pipeline.focusWaitSkipped,
                        jpegBytes = pipeline.jpegBytes,
                        sendDurationMs = elapsed,
                        stageLevel = stage.level,
                    )
                }
            }
            okResult
        }

    suspend fun sendFullScreenImage(request: FullScreenImageRequest): FullScreenSendResult =
        withContext(Dispatchers.IO) {
            val mirrorState = mirrorMenu.value
            if (mirrorState.rhmiPhase != RhmiExperimentPhase.READY) {
                return@withContext FullScreenSendResult(false, "rhmi_not_ready")
            }
            val handle = mirrorState.rhmiHandle
                ?: return@withContext FullScreenSendResult(false, "rhmi_handle_missing")
            if (request.payload.isEmpty()) {
                return@withContext FullScreenSendResult(false, "empty_payload")
            }
            val openStateId = 24 // ID5 focus.json default for id5-mirror-lab
            val frameId = (System.nanoTime() % 100_000).toInt()
            val started = android.os.SystemClock.elapsedRealtime()
            RhmiMirrorObservedSession.beginFocusVisibleWait(request.target.hmiStateId)
            val pipeline = Id5FullscreenImageSend.send(
                handle = handle,
                slot = request.target,
                jpeg = request.payload,
                openStateId = openStateId,
                execute = ::executeMirrorDebug,
                waitFocusVisible = { stateId, timeoutMs ->
                    RhmiMirrorObservedSession.waitFocusVisible(stateId, timeoutMs)
                },
                unsafeWithoutVisible = request.unsafeWithoutVisible,
            )
            val elapsed = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(0L)
            val debugResult = RhmiDebugOpResult(
                ok = pipeline.ok,
                error = pipeline.error,
                wireRequestId = pipeline.wireRequestId,
            )
            val quality = if (request.source == FullScreenImageSource.TEST_PATTERN) {
                Id5LabImageJournal.DEFAULT_QUALITY
            } else {
                0
            }
            val dims = request.profile?.let { it.width to it.height }
                ?: (request.target.layoutWidth.coerceAtLeast(0) to request.target.layoutHeight.coerceAtLeast(0))
            Id5LabImageJournal.record(
                frameId = frameId,
                modelId = request.target.modelId,
                width = dims.first,
                height = dims.second,
                jpegQuality = quality,
                jpegBytes = request.payload.size,
                sendDurationMs = elapsed,
                result = debugResult,
            )
            FullScreenSendResult(
                ok = pipeline.ok,
                error = pipeline.error,
                wireRequestId = pipeline.wireRequestId,
                jpegBytes = request.payload.size,
                sendDurationMs = elapsed,
                failedStep = pipeline.failedStep?.name,
                visibleWaitSkipped = pipeline.visibleWaitSkipped,
            )
        }

    fun mirrorFocusVisibleConfirmedFor(target: Id5RaImageSlot): Boolean =
        RhmiMirrorObservedSession.isFocusVisibleConfirmed(target.hmiStateId)

    fun mirrorObserved(): ObservedRhmiSnapshot = RhmiMirrorObservedSession.snapshot.value

    fun exportId5LabEvidence(
        context: Context,
        runId: String,
        metadata: Map<String, String>,
        playlist: List<String>,
        publish: RhmiDebugOpResult?,
    ) {
        val app = context.applicationContext
        val profile = BasicRhmiCatalog.resolve(app, menuProfileId.value) ?: return
        if (profile.id != BasicRhmiCatalog.PROFILE_ID5_BASIC_LAB) return
        Id5LabEvidence.writeExport(
            context = app,
            runId = runId,
            profile = profile,
            menu = menu.value,
            publish = publish,
            playlistLabels = playlist,
            metadata = metadata,
        )
    }

    private fun observe(service: CarService?) {
        this.service = service
        subscription?.cancel()
        positionCollectJob?.cancel()
        positionCollectJob = null
        positionSource = null
        snapshot.value = Dashboard()
        menu.value = HuMenuState()
        mirrorMenu.value = HuMenuState()
        ticket.value = null
        if (service != null) {
            // A foreground service can outlive the activity and its profile selection.
            val current = service.menu.value
            if ((service.application as BasicApplication).menuLaunch != MenuLaunch.NORMAL && !current.sessionLost) {
                current.menuProfileId?.let { menuProfileId.value = it }
            }
            subscription = viewModelScope.launch {
                launch { service.menu.collect { menu.value = it } }
                launch { service.mirrorMenu.collect { mirrorMenu.value = it } }
                launch { service.fieldTicket.collect { ticket.value = it } }
                launch {
                    service.driverVehicleSnapshot.collect {
                        driverSnapshot.value = it
                        driverObservations.value = service.driverObservations
                    }
                }
                launch { service.driverTripActive.collect { driverActiveTrip.value = it } }
                launch { service.driverTrips().collect { driverHistory.value = it.trips } }
                attachPositionSource(service, navSimulation.value)
                combine(
                    service.state,
                    service.background,
                    service.telemetry,
                    service.tripDistanceKm,
                    service.vehicle,
                ) { connection, background, telemetry, tripDistanceKm, vehicle ->
                    maybePromptDeferredGeo(telemetry, connection == ConnectionState.AUTHENTICATED)
                    Dashboard(connection, background, telemetry, tripDistanceKm, vehicle)
                }.collect { snapshot.value = it }
            }
        } else if (navSimulation.value) {
            attachPositionSource(null, true)
        }
    }

    private fun attachPositionSource(service: CarService?, simulation: Boolean) {
        positionCollectJob?.cancel()
        positionSource = if (simulation) {
            SimulatedPositionSource(viewModelScope)
        } else {
            val live = requireNotNull(service) { "Car required for live GNSS" }
            CarPositionSource(viewModelScope, live.telemetry)
        }
        var lastTelemetry = CarTelemetry()
        positionCollectJob = viewModelScope.launch {
            launch {
                while (isActive) {
                    delay(1_000)
                    navPosition.value?.let { p ->
                        val fresh = lab.idrive.basic.navi.NaviPositionEngine.withFreshStale(p)
                        if (fresh != p) navPosition.value = fresh
                    }
                }
            }
            positionSource?.telemetry?.let { flow ->
                launch { flow.collect { lastTelemetry = it } }
            }
            positionSource?.position?.collect { pos ->
                navPosition.value = pos
                if (pos != null) recordGpsPathAndTest(pos, lastTelemetry)
            }
        }
    }

    private fun recordGpsPathAndTest(pos: CarPosition, telemetry: CarTelemetry) {
        NaviGpsExportStats.onSample(
            quality = pos.quality,
            heading = pos.headingDeg,
            speedKmh = telemetry.speedKmh,
            speedActualKmh = telemetry.speedKmh,
            extendedSpeedKmh = telemetry.gpsExtendedSpeedKmh,
            atMs = pos.observedAtMs,
        )
        if (gpsTestSession.running) {
            gpsTestSession.add(
                GpsTestSample(
                    atMs = pos.observedAtMs,
                    latitude = pos.latitude,
                    longitude = pos.longitude,
                    headingDeg = pos.headingDeg,
                    speedActualKmh = telemetry.speedKmh,
                    speedExtendedKmh = telemetry.gpsExtendedSpeedKmh,
                ),
            )
            if (!gpsTestSession.running) {
                gpsTestRunning.value = false
                gpsTestReport.value = gpsTestSession.report
                NaviGpsTestExport.publish(gpsTestSession.report)
            }
        }
        val point = LatLng(pos.latitude, pos.longitude)
        val prev = navPath.value.lastOrNull()
        if (prev == null || prev.latitude != point.latitude || prev.longitude != point.longitude) {
            navPath.value = (navPath.value + point).takeLast(2000)
        }
    }
}
