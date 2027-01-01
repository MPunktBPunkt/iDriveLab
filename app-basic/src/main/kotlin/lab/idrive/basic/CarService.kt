package lab.idrive.basic

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lab.idrive.domain.CdsGroup
import lab.idrive.domain.CounterRate
import lab.idrive.basic.driver.FahrerprofilHuOverlay
import lab.idrive.basic.driver.DriverHuController
import lab.idrive.basic.driver.DriverProfileTripStore
import lab.idrive.basic.driver.fahrerprofilId5LivePayload
import lab.idrive.basic.driver.fahrerprofilRows
import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.VehicleState
import lab.idrive.feature.cds.vehicle.TripHistory
import lab.idrive.feature.cds.vehicle.TripRecord
import lab.idrive.feature.cds.vehicle.TripRecorder
import lab.idrive.feature.cds.vehicle.VehicleDataProvider
import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.feature.cds.withCdsEvent
import lab.idrive.feature.rhmi.AmMenuClient
import lab.idrive.feature.rhmi.FahrerprofilToolbarHandler
import lab.idrive.feature.rhmi.RhmiLiveId5Payload
import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiLiveModels
import lab.idrive.feature.rhmi.RhmiMultimediaShell
import lab.idrive.feature.rhmi.RhmiReferencePolicy
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugPort
import lab.idrive.feature.rhmi.e22.RhmiMirrorObservedSession
import lab.idrive.feature.rhmi.id5.Id5FullscreenImageSend
import lab.idrive.feature.rhmi.id5.Id5RaImageSlot
import lab.idrive.feature.rhmi.e22.RhmiObservationRouting
import lab.idrive.feature.rhmi.e22.RhmiObservedSession
import lab.idrive.feature.rhmi.pidrive.PidriveCapabilityLabExecutor
import lab.idrive.feature.rhmi.pidrive.PidriveResearchJournal
import lab.idrive.feature.rhmi.telemetry.DriverGForceRenderer
import lab.idrive.feature.rhmi.withEvent
import lab.idrive.feature.rhmi.withProfile
import lab.idrive.runtime.CdsEvent
import lab.idrive.runtime.CdsPolicy
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.ConnectionOptions
import lab.idrive.runtime.ConnectionState
import lab.idrive.runtime.EtchSession
import lab.idrive.runtime.IdriveConnection

class CarService : Service() {
    private val scope = MainScope()
    private val attempts = MutableStateFlow(0)
    private val app get() = application as BasicApplication
    private val menuLaunch get() = app.menuLaunch
    private var connectedSession: EtchSession? = null
    private var activeAttempt = 0
    private var finishedAttempt: Int? = null
    private val ticket = MutableStateFlow<Any?>(null)
    val fieldTicket = ticket.asStateFlow()
    private val connection by lazy {
        IdriveConnection(
            applicationContext,
            BasicSection.cdsProperties,
            CdsPolicy.F20.copy(fastProperties = CdsGroup.PARKING.properties.toSet()),
            ConnectionOptions(simulatorOnly = app.processLaunch == MenuLaunch.SIMULATOR),
        )
    }
    private val continuing = MutableStateFlow(false)
    private val tripMeter = BasicTripMeter()
    private val consumptionRate = CounterRate()
    private val vehicleDataProvider = VehicleDataProvider(consumptionRate)
    private val driverTripRecorder = TripRecorder()
    private val driverTripStore by lazy { DriverProfileTripStore(applicationContext) }
    private val driverTripHistory by lazy { MutableStateFlow(driverTripStore.load()) }
    private val driverSnapshotFlow = MutableStateFlow(VehicleDataSnapshot())
    private val driverHuChartRenderer = DriverGForceRenderer()
    private var lastConsumptionLogMs: Long? = null
    private val tripDistance = MutableStateFlow(0f)
    private val telemetryDisplay = MutableStateFlow(CarTelemetry())
    private val vehicleDisplay = MutableStateFlow(VehicleState())
    private val menuDisplay = MutableStateFlow(HuMenuState())
    private val mirrorDisplay = MutableStateFlow(HuMenuState())
    private var menuJob: Job? = null
    private var mirrorJob: Job? = null
    private var fieldRecorder: FieldJournal.Recorder? = null
    private var menuDebugPort: RhmiDebugPort? = null
    private var mirrorDebugPort: RhmiDebugPort? = null
    val background = continuing.asStateFlow()
    val menu: StateFlow<HuMenuState> = menuDisplay.asStateFlow()
    val mirrorMenu: StateFlow<HuMenuState> = mirrorDisplay.asStateFlow()
    val state get() = connection.state
    val telemetry: StateFlow<CarTelemetry> = telemetryDisplay.asStateFlow()
    val vehicle: StateFlow<VehicleState> = vehicleDisplay.asStateFlow()
    val tripDistanceKm: StateFlow<Float> = tripDistance.asStateFlow()
    val driverVehicleSnapshot: StateFlow<VehicleDataSnapshot> = driverSnapshotFlow.asStateFlow()
    private val driverTripActiveFlow = MutableStateFlow<TripRecord?>(null)
    private val driverUiTick = MutableStateFlow(0L)
    val driverTripActive: StateFlow<lab.idrive.feature.cds.vehicle.TripRecord?> = driverTripActiveFlow.asStateFlow()
    val driverObservations get() = vehicleDataProvider.propertyObservations

    inner class LocalBinder : Binder() {
        val service get() = this@CarService
    }

    override fun onBind(intent: Intent) = LocalBinder()

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            SasProfileSync.ensureStartupProfile(applicationContext, BasicPrefs.menuProfileId(this))
            app.rhmiDebug.bindRhmiPhase { menuDisplay.value.rhmiPhase.name }
        }
        try {
            continuing.value = true
            updateForegroundNotification(state.value)
        } catch (_: SecurityException) {
            continuing.value = false
        }
        scope.launch {
            attempts.collectLatest {
                // The previous tunnel has been closed and joined. Do not rely on a final
                // callback from the old socket to unlock the profile picker.
                if (it > 0) {
                    menuJob?.cancelAndJoin()
                    mirrorJob?.cancelAndJoin()
                    menuDisplay.update { previous ->
                        if (previous.phase == MenuPhase.IDLE) previous else previous.withEvent(HuMenuEvent.Closed(System.currentTimeMillis()))
                    }
                    mirrorDisplay.update { previous ->
                        if (previous.phase == MenuPhase.IDLE) previous else previous.withEvent(HuMenuEvent.Closed(System.currentTimeMillis()))
                    }
                }
                activeAttempt = it
                connection.run()
            }
        }
        scope.launch {
            connection.session.collect { session ->
                connectedSession = session
                ticket.value = if (session == null) null else Any()
            }
        }
        scope.launch {
            state.collect { status ->
                // Include recovery states after a disconnect, but never the next session's menu traffic.
                fieldRecorder?.connection(status)
                if (continuing.value) {
                    runCatching { updateForegroundNotification(status) }
                }
                if (status == ConnectionState.AUTHENTICATED) {
                    // Authentication precedes CDS subscription. Never present offline readings as live.
                    telemetryDisplay.value = CarTelemetry()
                    vehicleDataProvider.reset()
                    driverSnapshotFlow.value = VehicleDataSnapshot()
                } else {
                    // Old values stay visible while offline; rates and trip integration need a live link.
                    tripMeter.onSpeedSample(null)
                    consumptionRate.reset()
                    telemetryDisplay.update { it.copy(consumptionRatePerS = null) }
                }
            }
        }
        scope.launch {
            while (isActive) {
                delay(250)
                val now = System.currentTimeMillis()
                if (FahrerprofilHuOverlay.refreshTick(now)) driverUiTick.value = now
            }
        }
        scope.launch {
            connection.cdsEvents.collect { event ->
                val now = System.currentTimeMillis()
                val before = telemetryDisplay.value
                vehicleDataProvider.onEvent(event, now)
                driverSnapshotFlow.value = vehicleDataProvider.snapshot
                driverTripRecorder.onSnapshot(vehicleDataProvider.snapshot, now)
                driverTripActiveFlow.value = driverTripRecorder.active
                val after = vehicleDataProvider.snapshot.drive
                telemetryDisplay.value = after
                logExperimental(event, before, after, now)
                if (event.property == "driving.speedActual") {
                    tripMeter.onSpeedSample(after.speedKmh, now)
                    tripDistance.value = tripMeter.distanceKm
                }
                val vehicleBefore = vehicleDisplay.value
                val vehicleAfter = vehicleBefore.withCdsEvent(event)
                vehicleDisplay.value = vehicleAfter
                logVehicleCodes(vehicleBefore, vehicleAfter)
            }
        }
    }

    /** Each new raw code once, as evidence for mapping it later; PDC distances are not logged. */
    private fun logVehicleCodes(before: VehicleState, after: VehicleState) {
        val changed = buildMap {
            after.doorCodes.forEach { (key, code) -> if (before.doorCodes[key] != code) put("door.$key", code) }
            if (after.trunkCode != before.trunkCode) after.trunkCode?.let { put("trunk", it) }
            after.seatCodes.forEach { (seat, code) -> if (before.seatCodes[seat] != code) put("seat.${seat.key}", code) }
            after.beltCodes.forEach { (key, code) -> if (before.beltCodes[key] != code) put("belt.$key", code) }
            if (after.pdcStatus != before.pdcStatus) after.pdcStatus?.let { put("pdcStatus", it) }
        }
        changed.forEach { (field, code) ->
            ConnectionDiagLog.event("cds", "vehicle_code", mapOf("field" to field, "code" to code.toString()))
        }
    }

    /** Field evidence for values whose meaning is open; never logs positions or identities. */
    private fun logExperimental(event: CdsEvent, before: CarTelemetry, after: CarTelemetry, nowMs: Long) {
        val gear = after.gearCode
        if (gear != null && gear != before.gearCode) {
            ConnectionDiagLog.event("cds", "gear_code", mapOf("code" to gear.toString()))
        }
        val counter = after.consumptionRaw
        val last = lastConsumptionLogMs
        if (event.property == "engine.consumption" && counter != null && counter != before.consumptionRaw &&
            (last == null || nowMs - last >= CONSUMPTION_LOG_MS)
        ) {
            lastConsumptionLogMs = nowMs
            ConnectionDiagLog.event(
                "cds",
                "consumption_sample",
                mapOf("raw" to counter.toString(), "perS" to (after.consumptionRatePerS?.toString() ?: "-")),
            )
        }
    }

    fun resetTripDistance() {
        tripMeter.reset()
        tripDistance.value = 0f
    }

    fun startDriverTrip() {
        driverTripRecorder.start(snapshot = vehicleDataProvider.snapshot)
        driverTripActiveFlow.value = driverTripRecorder.active
        FahrerprofilHuOverlay.setRecording(true)
        driverUiTick.value = System.currentTimeMillis()
    }

    fun stopDriverTrip() {
        val finished = driverTripRecorder.stop(vehicleDataProvider.snapshot) ?: return
        driverTripActiveFlow.value = null
        FahrerprofilHuOverlay.setRecording(false)
        driverUiTick.value = System.currentTimeMillis()
        driverTripHistory.value = driverTripStore.appendTrip(finished, driverTripHistory.value)
    }

    fun driverTrips(): StateFlow<TripHistory> = driverTripHistory.asStateFlow()

    suspend fun readExpertProperty(propertyName: String): CdsEvent? =
        connection.readCdsProperty(propertyName)

    /** collectLatest joins the previous connection before opening a new one. Never re-register automatically. */
    fun nextFieldRun() {
        if (!BuildConfig.DEBUG || activeAttempt != attempts.value || !menuDisplay.value.canEndFieldRun()) return
        val session = connection.session.value ?: return
        if (session !== connectedSession || session.closeInfo != null) return
        finishedAttempt = activeAttempt
        reconnect()
    }

    private fun reconnect() {
        ticket.value = null
        attempts.update { it + 1 }
    }

    internal fun togglePhoneField(): Boolean {
        val idle = menuJob?.isActive != true && menuDisplay.value.phase == MenuPhase.IDLE &&
            activeAttempt == attempts.value
        if (!canSwitchPhoneMode(app.processLaunch, BuildConfig.DEBUG, idle)) return false
        app.togglePhoneField()
        menuDisplay.value = HuMenuState()
        reconnect()
        return true
    }

    private fun canRegister(
        profile: RhmiMenuProfile,
        confirmation: FieldConfirmation?,
    ): Boolean {
        if (!profile.canRegister()) return false
        val menu = menuDisplay.value
        val confirmOk = if (profile.vehicleFieldRun) {
            confirmation?.profileId == profile.id
        } else {
            confirmation == null
        }
        return confirmOk && (menu.phase == MenuPhase.IDLE || menu.phase == MenuPhase.FAILED)
    }

    /** A field confirmation applies only to the selected profile, once per open session. */
    fun registerHuMenu(
        menuProfileId: String,
        confirmation: FieldConfirmation?,
    ) {
        val session = connection.session.value ?: return
        if (activeAttempt != attempts.value || state.value != ConnectionState.AUTHENTICATED) return
        if (menuLaunch == MenuLaunch.F20 && connectedSession !== session) return
        val profile = BasicRhmiCatalog.resolve(applicationContext, menuProfileId) ?: return
        if (profile.referencePolicy == RhmiReferencePolicy.BASIC_LAB) {
            app.ensurePhoneFieldForBasicLab()
        }
        if (SasProfileSync.applyAsset(applicationContext, profile.sasAppAsset)) {
            reconnect()
            return
        }
        if (!canRegister(profile, confirmation) || session !== connection.session.value) return
        if (menuLaunch == MenuLaunch.F20) ticket.value = null
        mirrorJob?.cancel()
        mirrorDisplay.value = HuMenuState()
        menuJob?.cancel()
        val attempt = attempts.value
        menuJob = scope.launch {
            menuDisplay.update { (if (BuildConfig.DEBUG) HuMenuState() else it).withProfile(profile) }
            if (BuildConfig.DEBUG) {
                RhmiObservedSession.reset(profile.id)
                if (profile.id == PidriveCapabilityLabExecutor.PROFILE_ID) {
                    PidriveResearchJournal.clear()
                }
            }
            val spec = profile.basicAmSpec(applicationContext)
            val models: RhmiLiveModels?
            val liveId5Payload: RhmiLiveId5Payload?
            when (profile.id) {
                BasicRhmiCatalog.PROFILE_VEHICLE -> {
                    models = RhmiLiveModels(VEHICLE_REFRESH_ACTION, telemetry.map { it.vehicleRows(::getString) })
                    liveId5Payload = null
                }
                BasicRhmiCatalog.PROFILE_FAHRERPROFIL ->
                    if (profile.cdsLiveOnId5Shell) {
                        models = null
                        liveId5Payload = RhmiLiveId5Payload(
                            VEHICLE_REFRESH_ACTION,
                            combine(driverVehicleSnapshot, driverTripActiveFlow, driverUiTick) { snap, trip, tick ->
                                FahrerprofilHuOverlay.setRecording(trip != null)
                                val nowMs = if (tick > 0L) tick else System.currentTimeMillis()
                                snap.fahrerprofilId5LivePayload(
                                    ::getString,
                                    nowMs,
                                    invertLateral = BasicPrefs.driverInvertLateral(applicationContext),
                                    invertLongitudinal = BasicPrefs.driverInvertLongitudinal(applicationContext),
                                    chartRenderer = driverHuChartRenderer,
                                )
                            },
                        )
                    } else {
                        models = RhmiLiveModels(
                            VEHICLE_REFRESH_ACTION,
                            driverVehicleSnapshot.map { snap -> snap.fahrerprofilRows(::getString) },
                        )
                        liveId5Payload = null
                    }
                else -> {
                    models = null
                    liveId5Payload = null
                }
            }
            val shellBindings = profile.shellBindings
            val shell = shellBindings?.let { bindings ->
                RhmiMultimediaShell(
                    bindings,
                    MultimediaDemoPlaylist.load(applicationContext),
                    e22SpotifyField = profile.id == BasicRhmiCatalog.E22_FIELD_PROFILE_ID,
                )
            }
            val recorder = if (BuildConfig.DEBUG) {
                app.fieldJournal.begin(menuLaunch, profile, spec, phone = app.phoneField)
            } else {
                null
            }
            fieldRecorder = recorder
            recorder?.connection(state.value)
            val referenceConfirmed = when (profile.referencePolicy) {
                RhmiReferencePolicy.BASIC_LAB -> menuLaunch == MenuLaunch.F20
                RhmiReferencePolicy.E22_FIELD -> confirmation?.profileId == profile.id
                RhmiReferencePolicy.MIRROR -> false
                RhmiReferencePolicy.DEFAULT -> when {
                    profile.vehicleFieldRun -> confirmation?.profileId == profile.id
                    menuLaunch == MenuLaunch.F20 && profile.id == BasicRhmiCatalog.PROFILE_REFERENCE -> true
                    else -> false
                }
            }
            val debugPort = app.rhmiDebug.createMenuDebugPort()
            menuDebugPort = debugPort
            app.rhmiDebug.attachMenuPort(debugPort)
            val fahrerToolbar = if (profile.id == BasicRhmiCatalog.PROFILE_FAHRERPROFIL) {
                val ctrl = DriverHuController(
                    onToggleView = { ConnectionDiagLog.event("driver", "hu_view_toggle", emptyMap()) },
                    onTripToggle = {
                        val now = System.currentTimeMillis()
                        if (driverTripRecorder.active == null) {
                            startDriverTrip()
                            FahrerprofilHuOverlay.pulseRecordingFeedback(now, true)
                        } else {
                            stopDriverTrip()
                            FahrerprofilHuOverlay.pulseRecordingFeedback(now, false)
                        }
                    },
                    onZeroG = { ConnectionDiagLog.event("driver", "hu_zero_g", emptyMap()) },
                    onClearPeak = { ConnectionDiagLog.event("driver", "hu_clear_peak", emptyMap()) },
                )
                object : FahrerprofilToolbarHandler {
                    override suspend fun onToolbarPress(actionId: Int): Boolean = ctrl.onPress(actionId)
                    override fun recordingToolbarImageId(): Int = FahrerprofilHuOverlay.recordingImageId()
                    override fun recordingToolbarTooltip(): String = FahrerprofilHuOverlay.tooltip470()
                }
            } else {
                null
            }
            val client = AmMenuClient(
                session,
                spec,
                menuProfile = profile,
                rhmiMeta = profile.rhmiMeta,
                liveModels = models,
                liveId5Payload = liveId5Payload,
                multimediaShell = shell,
                f20ReferenceConfirmed = referenceConfirmed,
                fahrerprofilToolbar = fahrerToolbar,
                onTrace = { event ->
                    recorder?.trace(event)
                    app.rhmiDebug.onFieldEvent(event)
                    if (BuildConfig.DEBUG && profile.id == BasicRhmiCatalog.PROFILE_ID5_BASIC_LAB) {
                        Id5LabMonitor.ingest(event)
                    }
                },
                debugPort = debugPort,
                rawEtchEnabled = { app.rhmiDebug.rawEtchEnabled() },
            )
            try {
                client.register().collect { event ->
                    menuDisplay.update { state -> state.withEvent(event) }
                    if (BuildConfig.DEBUG) RhmiObservedSession.ingestMenuEvent(event)
                    recorder?.record(event, menuDisplay.value)
                }
            } finally {
                val close = session.closeInfo
                val reason = when {
                    finishedAttempt == attempt -> "MENU_ENDED"
                    attempts.value != attempt -> "MANUAL_RECONNECT"
                    close != null -> close.reason
                    !isActive -> "CANCELLED"
                    else -> "MENU_ENDED"
                }
                recorder?.finish(close, reason)
                if (fieldRecorder === recorder) fieldRecorder = null
                if (menuDebugPort === debugPort) {
                    menuDebugPort = null
                    app.rhmiDebug.attachMenuPort(null)
                }
            }
        }
    }

    fun clearMenuLog() {
        menuDisplay.update { it.clearedLog() }
    }

    fun stopHuMirror() {
        mirrorJob?.cancel()
        mirrorDisplay.value = HuMenuState()
    }

    /** Vollbild-Tab: eigener Menüeintrag (`id5-mirror-lab`). Beendet eine laufende Menü-Registrierung. */
    fun registerHuMirror() {
        if (!BuildConfig.DEBUG) return
        val session = connection.session.value ?: return
        if (activeAttempt != attempts.value || state.value != ConnectionState.AUTHENTICATED) return
        if (menuLaunch == MenuLaunch.F20 && connectedSession !== session) return
        val profile =
            BasicRhmiCatalog.resolve(applicationContext, BasicRhmiCatalog.PROFILE_ID5_MIRROR_LAB) ?: return
        val mirror = mirrorDisplay.value
        if (mirror.phase == MenuPhase.REGISTERING) return
        if (mirror.phase != MenuPhase.IDLE && mirror.phase != MenuPhase.FAILED) return
        if (SasProfileSync.applyAsset(applicationContext, profile.sasAppAsset)) {
            reconnect()
            return
        }
        menuJob?.cancel()
        menuDisplay.value = HuMenuState()
        mirrorJob?.cancel()
        val attempt = attempts.value
        mirrorJob = scope.launch {
            mirrorDisplay.update { HuMenuState().withProfile(profile) }
            if (BuildConfig.DEBUG) RhmiMirrorObservedSession.reset(profile.id)
            val spec = profile.basicAmSpec(applicationContext)
            val referenceConfirmed = !session.simulatorOnly
            val debugPort = app.rhmiDebug.createMenuDebugPort()
            mirrorDebugPort = debugPort
            app.rhmiDebug.attachMenuPort(debugPort)
            val client = AmMenuClient(
                session,
                spec,
                menuProfile = profile,
                rhmiMeta = profile.rhmiMeta,
                f20ReferenceConfirmed = referenceConfirmed,
                debugPort = debugPort,
                rawEtchEnabled = { app.rhmiDebug.rawEtchEnabled() },
                observationRouting = RhmiObservationRouting.MIRROR,
            )
            try {
                client.register().collect { event ->
                    mirrorDisplay.update { state -> state.withEvent(event) }
                    if (BuildConfig.DEBUG) RhmiMirrorObservedSession.ingestMenuEvent(event)
                    val handle = mirrorDisplay.value.rhmiHandle
                    if (event is HuMenuEvent.RhmiReady) {
                        RhmiMirrorObservedSession.beginFocusVisibleWait(24)
                    }
                    if (handle != null && (event is HuMenuEvent.RhmiReady || event is HuMenuEvent.Pressed)) {
                        val tag = if (event is HuMenuEvent.RhmiReady) "MIRROR_READY" else "MIRROR_PRESS"
                        launch { publishMirrorLabCover(handle, tag) }
                    }
                }
            } finally {
                val close = session.closeInfo
                val reason = when {
                    attempts.value != attempt -> "MANUAL_RECONNECT"
                    close != null -> close.reason
                    !isActive -> "CANCELLED"
                    else -> "MIRROR_ENDED"
                }
                ConnectionDiagLog.event("rhmi", "mirror_session_end", mapOf("reason" to reason))
                if (mirrorDebugPort === debugPort) {
                    mirrorDebugPort = null
                    app.rhmiDebug.attachMenuPort(menuDebugPort)
                }
            }
        }
    }

    suspend fun executeMenuDebug(op: lab.idrive.feature.rhmi.RhmiDebugOp): lab.idrive.feature.rhmi.RhmiDebugOpResult {
        val port = menuDebugPort ?: return lab.idrive.feature.rhmi.RhmiDebugOpResult(false, "menu_inactive")
        return port.execute(op)
    }

    suspend fun executeMirrorDebug(op: lab.idrive.feature.rhmi.RhmiDebugOp): lab.idrive.feature.rhmi.RhmiDebugOpResult {
        val port = mirrorDebugPort ?: return lab.idrive.feature.rhmi.RhmiDebugOpResult(false, "mirror_inactive")
        return port.execute(op)
    }

    /** ID5 cover slot (456) — mirror has no playlist shell preload like PiDrive. */
    private suspend fun publishMirrorLabCover(handle: Int, provenance: String) {
        val jpeg = Id5LabTestPattern.jpeg(
            frame = (System.currentTimeMillis() % 1000).toInt(),
            width = 512,
            height = 288,
            modelId = Id5RaImageSlot.CoverState24.modelId,
        )
        val result = Id5FullscreenImageSend.send(
            handle = handle,
            slot = Id5RaImageSlot.CoverState24,
            jpeg = jpeg,
            openStateId = 24,
            execute = ::executeMirrorDebug,
            waitFocusVisible = { _, _ -> true },
            unsafeWithoutVisible = true,
            provenance = provenance,
        )
        ConnectionDiagLog.event(
            "rhmi",
            "mirror_cover",
            mapOf("ok" to result.ok.toString(), "bytes" to jpeg.size.toString(), "tag" to provenance),
        )
    }

    fun retry() {
        if (state.value == ConnectionState.ERROR) attempts.update { it + 1 }
    }

    /** New SAS in `files/secrets/sas-app.p7b` needs a fresh tunnel (e.g. Spotify vs Smartthings). */
    fun reconnectTunnel() {
        reconnect()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            endBackground()
        } else {
            try {
                continuing.value = true
                updateForegroundNotification(state.value)
            } catch (_: SecurityException) {
                endBackground()
            }
        }
        return START_NOT_STICKY
    }

    private fun statusNotificationText(status: ConnectionState): Int =
        when (status) {
            ConnectionState.WAITING_MYBMW -> R.string.wait_mybmw
            ConnectionState.WAITING_CAR -> R.string.wait_car
            ConnectionState.CONNECTING -> R.string.connecting
            ConnectionState.CONNECTED -> R.string.connected
            ConnectionState.AUTHENTICATED -> R.string.authenticated
            ConnectionState.ERROR -> R.string.failed
        }

    private fun updateForegroundNotification(status: ConnectionState) {
        val channel = NotificationChannel(
            CHANNEL,
            getString(R.string.connection),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stop = PendingIntent.getService(this, 1, Intent(this, CarService::class.java).setAction(STOP), flags)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), flags)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_signal)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(statusNotificationText(status)))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(0, getString(R.string.end_background), stop)
            .build()
        startForeground(1, notification)
    }

    fun endBackground() {
        continuing.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "connection"
        const val STOP = "lab.idrive.basic.STOP"
        const val CONSUMPTION_LOG_MS = 10_000L
    }
}
