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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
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
import lab.idrive.feature.rhmi.id5.RhmiAddressWire
import lab.idrive.feature.rhmi.id5.RhmiNavigateToCarSend
import lab.idrive.basic.navi.NaviDestination
import lab.idrive.basic.navi.NaviGpsExportStats
import lab.idrive.basic.navi.NaviPositionEngine
import lab.idrive.basic.navi.NaviSendJournal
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

    fun setNaviDestination(destination: NaviDestination?) {
        navDestination.value = destination
    }

    fun setNaviDestinationFromGeo(lat: Double, lon: Double, label: String?) {
        navDestination.value = NaviDestination(
            latitude = lat,
            longitude = lon,
            name = label?.takeIf { it.isNotBlank() } ?: "iDrive Basic Ziel",
        )
    }

    fun clearNaviPath() {
        navPath.value = emptyList()
        NaviPositionEngine.resetSessionHeading()
    }

    suspend fun sendNaviDestinationToCar(destination: NaviDestination): String =
        withContext(Dispatchers.IO) {
            val menuState = menu.value
            if (menuState.rhmiPhase != RhmiExperimentPhase.READY) {
                return@withContext "rhmi_not_ready"
            }
            val handle = menuState.rhmiHandle ?: return@withContext "rhmi_handle_missing"
            val speed = dashboard.value.telemetry.speedKmh
            if (speed == null || speed > 0.5f) return@withContext "vehicle_not_standstill"
            val address = RhmiAddressWire.formatAddress(
                latitude = destination.latitude,
                longitude = destination.longitude,
                displayName = destination.name,
            )
            val result = RhmiNavigateToCarSend.send(handle, address, ::executeLabDebug)
            NaviSendJournal.record(
                atMs = System.currentTimeMillis(),
                ok = result.ok,
                addressTextLength = result.addressTextLength,
                setDataOutcome = result.setDataOutcome,
                triggerOutcome = result.triggerOutcome,
                error = result.error,
            )
            if (result.ok) "check_hu" else (result.error ?: "send_failed")
        }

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
                launch {
                    service.telemetry.collect { telemetry ->
                        val pos = NaviPositionEngine.fromTelemetry(telemetry)
                        navPosition.value = pos
                        if (pos != null) {
                            NaviGpsExportStats.onSample(
                                quality = pos.quality,
                                heading = pos.headingDeg,
                                speedKmh = telemetry.speedKmh,
                                speedActualKmh = telemetry.speedKmh,
                                atMs = pos.observedAtMs,
                            )
                            val point = LatLng(pos.latitude, pos.longitude)
                            val prev = navPath.value.lastOrNull()
                            if (prev == null || prev.latitude != point.latitude || prev.longitude != point.longitude) {
                                val next = (navPath.value + point).takeLast(2000)
                                navPath.value = next
                            }
                        }
                    }
                }
                combine(
                    service.state,
                    service.background,
                    service.telemetry,
                    service.tripDistanceKm,
                    service.vehicle,
                ) { connection, background, telemetry, tripDistanceKm, vehicle ->
                    Dashboard(connection, background, telemetry, tripDistanceKm, vehicle)
                }.collect { snapshot.value = it }
            }
        }
    }
}
