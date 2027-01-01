package lab.idrive.feature.rhmi

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.etch.MenuReplyOutcome
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiInstallation
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.protocol.etch.menuReplyOutcome
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.inReplyTo
import lab.idrive.runtime.CallResult
import lab.idrive.feature.rhmi.e22.E22SpotifyField
import lab.idrive.feature.rhmi.e22.RhmiObservationRouting
import lab.idrive.feature.rhmi.e22.RhmiObservedSession
import lab.idrive.feature.rhmi.hu.HuActionMap
import lab.idrive.feature.rhmi.pidrive.PidriveCapabilityLabExecutor
import lab.idrive.protocol.etch.RhmiTriggerArg
import lab.idrive.feature.rhmi.pidrive.PidriveExecutionContext
import lab.idrive.feature.rhmi.pidrive.PidriveResearchConfig
import lab.idrive.feature.rhmi.pidrive.PidriveResearchJournal
import lab.idrive.protocol.etch.RhmiPropertyId
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.EtchSession

/**
 * Registers one Application Manager entry on the HU and reports presses on it.
 * When [menuProfile] or [rhmiDescription] enables RHMI, runs the cached-resource bootstrap after AM
 * registration (Stufe 2 experiment). AAIdrive bytes cannot be reused for another `applicationId`
 * without a matching SAS whitelist entry.
 */
class AmMenuClient(
    private val session: EtchSession,
    private val spec: AmAppSpec = AmAppSpec.BASIC,
    private val timeoutMs: Long = 8_000,
    private val clock: () -> Long = System::currentTimeMillis,
    private val encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    private val menuProfile: RhmiMenuProfile? = null,
    private val rhmiDescription: ByteArray? = null,
    private val rhmiMeta: RhmiMeta = RhmiMeta.BASIC,
    private val openRhmiOnPress: Boolean = true,
    private val liveModels: RhmiLiveModels? = null,
    private val liveId5Payload: RhmiLiveId5Payload? = null,
    private val multimediaShell: RhmiMultimediaShell? = null,
    private val f20ReferenceConfirmed: Boolean = false,
    private val monotonicMs: () -> Long = { System.nanoTime() / 1_000_000L },
    onTrace: ((BasicFieldEvent) -> Unit)? = null,
    private val debugPort: RhmiDebugPort? = null,
    private val rawEtchEnabled: () -> Boolean = { false },
    private val observationRouting: RhmiObservationRouting = RhmiObservationRouting.PRIMARY,
    private val fahrerprofilToolbar: FahrerprofilToolbarHandler? = null,
) {
    private var fahrerprofilChromeSent = false
    private var e22LastPageFocusSendMs = 0L
    private var e22LastPageFocusState: Int? = null
    private val trace = onTrace?.let { MenuTrace(clock, it) }
    private var rhmi: RhmiInstallation? = null
    private var liveJob: Job? = null
    private val shellPublisher = multimediaShell?.let { RhmiMultimediaPublisher(it) }

    // The first write, incoming results, watchdog and close can all run in different coroutines.
    private val bootstrapLock = Mutex()
    private var pending: RoundTrip? = null

    private inner class RoundTrip(installation: RhmiInstallation) {
        val id = checkNotNull(installation.pendingId)
        val operation = installation.operation.substringBefore('(')
        val resource = when (operation) {
            "rhmi_checkResource" -> installation.pendingCheckResourceType
            "rhmi_setResource" -> installation.lastResourceType
            else -> null
        }
        private val startedMs = monotonicMs()
        var watchdog: Job? = null

        fun measurement(outcome: String): HuMenuEvent.RhmiMeasurement {
            val duration = (monotonicMs() - startedMs).coerceAtLeast(0L)
            trace?.outcome(id, operation, outcome, duration)
            return HuMenuEvent.RhmiMeasurement(clock(), operation, duration, outcome, resource)
        }
    }

    private val openBehavior: RhmiOpenBehavior? =
        menuProfile?.openBehavior ?: if (rhmiDescription != null) BasicRhmiMinimal.OPEN_BEHAVIOR else null

    private fun preservesBasicAmIdentity(): Boolean {
        val basic = AmAppSpec.BASIC
        return spec.appId == basic.appId &&
            spec.name == basic.name &&
            spec.eventIdent == basic.eventIdent &&
            spec.category == basic.category
    }

    private fun preservesAmIdentity(profile: RhmiMenuProfile): Boolean {
        if (profile.aaidriveMusicAm) {
            val music = RhmiMeta.AAIDRIVE_MUSIC
            return spec.appId == music.appId &&
                spec.name == music.name &&
                spec.eventIdent == music.eventIdent
        }
        return preservesBasicAmIdentity()
    }

    private fun referenceAllowed(profile: RhmiMenuProfile): Boolean {
        if (!profile.canRegister()) return false
        if ((liveModels != null || liveId5Payload != null) && !profile.cdsLiveOnId5Shell) return false
        if (profile.mode != RhmiMenuMode.RHMI_REFERENCE) return false
        return when (profile.referencePolicy) {
            RhmiReferencePolicy.BASIC_LAB -> {
                if (session.simulatorOnly) {
                    profile.source == RhmiMenuProfileSource.SIMULATOR && preservesAmIdentity(profile)
                } else {
                    f20ReferenceConfirmed && preservesAmIdentity(profile) && profile.rhmiMeta == rhmiMeta
                }
            }
            RhmiReferencePolicy.E22_FIELD -> {
                if (session.simulatorOnly) {
                    profile.vehicleFieldRun && profile.source == RhmiMenuProfileSource.SIMULATOR
                } else {
                    f20ReferenceConfirmed && preservesAmIdentity(profile) &&
                        profile.vehicleFieldRun && profile.rhmiMeta == rhmiMeta
                }
            }
            RhmiReferencePolicy.MIRROR -> {
                if (session.simulatorOnly) {
                    profile.source == RhmiMenuProfileSource.SIMULATOR && profile.rhmiMeta == rhmiMeta
                } else {
                    f20ReferenceConfirmed && profile.rhmiMeta == rhmiMeta
                }
            }
            RhmiReferencePolicy.DEFAULT -> {
                if (session.simulatorOnly) {
                    profile.source == RhmiMenuProfileSource.SIMULATOR || profile.vehicleFieldRun
                } else if (!f20ReferenceConfirmed || !preservesAmIdentity(profile)) {
                    false
                } else if (profile.vehicleFieldRun) {
                    profile.rhmiMeta == rhmiMeta
                } else {
                    rhmiMeta == RhmiMeta.BASIC
                }
            }
        }
    }

    /** Runs the registration and keeps reporting until the link closes. */
    fun register(): Flow<HuMenuEvent> = channelFlow {
        if (menuProfile?.mode == RhmiMenuMode.RHMI_REFERENCE && !referenceAllowed(menuProfile)) {
            send(HuMenuEvent.Failed(clock(), MenuStep.CREATE, "reference_unavailable"))
            return@channelFlow
        }
        menuProfile?.let { send(HuMenuEvent.ProfileSelected(clock(), it.id, it.title)) }
        // A buffered collector can be cancelled before it sees the last message before EOF.
        val observer = trace?.let { session.observeDecoded(it::receive) }
        try {
            registerAndMonitor(observer == null)
        } finally {
            observer?.close()
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.registerAndMonitor(traceOnCollector: Boolean) {
        debugPort?.let { port ->
            launch {
                port.run { op -> this@registerAndMonitor.executeDebug(op) }
            }
        }
        val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
            session.incoming.collect { item ->
                if (traceOnCollector) trace?.receive(item)
                forward(item)
            }
        }
        val registered = registerSteps()
        if (registered) ConnectionDiagLog.event("am", "registered", mapOf("app" to spec.appId))
        session.awaitClosed()
        bootstrapLock.withLock {
            pending?.let { trip ->
                trip.watchdog?.cancel()
                pending = null
                send(trip.measurement("CLOSED"))
            }
        }
        monitor.cancelAndJoin()
        liveJob?.cancelAndJoin()
        send(HuMenuEvent.Closed(clock()))
    }

    private suspend fun ProducerScope<HuMenuEvent>.forward(item: StreamItem) {
        if (item.name.startsWith("_result_rhmi_") || item.name == "ServiceException" || item.name == "SecurityException") {
            bootstrapLock.withLock { driveRhmi(item) }
            return
        }
        if (item.name.startsWith("rhmi_")) {
            logIncoming(item)
            observationRouting.ingestStreamItem(item)
            multimediaShell?.takeIf { it.bindings.pidriveMenu }?.pidriveState()?.let { session ->
                PidriveCapabilityLabExecutor.ingestWireItem(session, item)
            }
            when (item.name) {
                "rhmi_onActionEvent" -> ackAction(item)
                "rhmi_onHmiEvent" -> handleHmiEvent(item)
            }
            return
        }
        if (!item.isHuMenuTraffic()) return
        logIncoming(item)
        if (item.name == "am_onAppEvent" && item.isFor(spec)) {
            ConnectionDiagLog.event("am", "app_event", mapOf("app" to spec.appId))
            val early = rhmiResourceMap() != null && rhmi?.ready != true && rhmi?.failure == null
            if (early) trace?.earlyPress()
            send(HuMenuEvent.Pressed(clock(), item.semantic["amEventDetail"].orEmpty(), early))
            if (!early) respondRhmiOnPress()
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.logIncoming(item: StreamItem) {
        val exception = item.semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        send(HuMenuEvent.Incoming(clock(), item.name, item.logDetail(), exception))
        if (exception != null) {
            ConnectionDiagLog.event("am", "error", mapOf("wire" to item.name))
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.driveRhmi(item: StreamItem) {
        val trip = pending
        val isException = item.name == "ServiceException" || item.name == "SecurityException"
        if (trip == null || item.inReplyTo != trip.id || (!isException && item.name != "_result_${trip.operation}")) {
            logIncoming(item)
            return
        }
        val installation = checkNotNull(rhmi)
        pending = null
        trip.watchdog?.cancel()
        val semantic = when {
            isException && item.semantic["exceptionText"].isNullOrBlank() -> mapOf("exceptionText" to item.name)
            item.unknown -> mapOf("resultKind" to "MALFORMED")
            else -> item.semantic
        }
        val exception = semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        val check = if (trip.operation == "rhmi_checkResource") parseRhmiCheckOutcome(semantic) else null
        val outcome = check?.name ?: menuReplyOutcome(semantic, expectHandle = trip.operation == "rhmi_create").name
        // Stop before accept advances the resource queue and prepares the next (possibly large) frame.
        val measurement = trip.measurement(outcome)
        logIncoming(item)
        send(measurement)
        val outbound = installation.accept("_result_${trip.operation}", semantic)
        if (trip.operation == "rhmi_create") {
            installation.handle?.let { handle ->
                ConnectionDiagLog.event("rhmi", "handle", mapOf("id" to handle.toString()))
                shellPublisher?.reset()
                send(HuMenuEvent.RhmiHandle(clock(), handle))
            }
        }
        if (check != null) {
            send(HuMenuEvent.RhmiResourceCheck(clock(), checkNotNull(trip.resource), check, item.logDetail()))
        }
        if (trip.operation == "rhmi_setResource") {
            ConnectionDiagLog.event(
                "rhmi",
                "set_result",
                mapOf(
                    "outcome" to outcome,
                    "elapsedMs" to measurement.elapsedMs.toString(),
                ),
            )
            send(HuMenuEvent.RhmiSetResult(measurement.atMs, measurement.elapsedMs, exception, outcome))
        }
        installation.failure?.let { reason ->
            ConnectionDiagLog.event("rhmi", "failed", mapOf("reason" to outcome))
            send(HuMenuEvent.RhmiFailed(clock(), reason))
        }
        if (installation.ready) {
            ConnectionDiagLog.event("rhmi", "ready", mapOf("app" to rhmiMeta.appId))
            send(HuMenuEvent.RhmiReady(clock()))
            installation.handle?.let { handle ->
                preloadMultimediaShell(handle)
                preloadLiveModels(handle)
            }
        }
        if (outbound != null) {
            sendRhmiFrame(installation, outbound)
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendRuntime(frame: RhmiNamedFrame): Boolean =
        sendLiveSetData(frame, awaitHuReply = false).sent

    private suspend fun ProducerScope<HuMenuEvent>.sendLiveSetData(
        frame: RhmiNamedFrame,
        awaitHuReply: Boolean,
    ): RhmiLiveSetDataResult {
        trace?.transmit(frame.operation, frame.requestId, frame.fields)
        val start = monotonicMs()
        if (awaitHuReply && frame.operation == "rhmi_setData") {
            val result = session.callCorrelated(frame.bytes, "_result_rhmi_setData", 2_000L, frame.requestId)
            val replyMs = (monotonicMs() - start).coerceAtLeast(0L)
            val outcome = when (result) {
                is CallResult.Reply -> "OK"
                CallResult.NotSent -> "NOT_SENT"
                else -> if (session.closeInfo != null) "CLOSED" else "TIMEOUT"
            }
            trace?.outcome(frame.requestId, frame.operation, outcome, replyMs)
            send(HuMenuEvent.RhmiMeasurement(clock(), frame.operation, replyMs, outcome))
            if (result == CallResult.NotSent) {
                return RhmiLiveSetDataResult(sent = false, replyMs = null)
            }
            return RhmiLiveSetDataResult(
                sent = true,
                replyMs = if (result is CallResult.Reply) replyMs else null,
            )
        }
        if (!session.send(frame.bytes)) {
            trace?.outcome(frame.requestId, frame.operation, "NOT_SENT", 0)
            send(HuMenuEvent.RhmiMeasurement(clock(), frame.operation, 0, "NOT_SENT"))
            return RhmiLiveSetDataResult(sent = false, replyMs = null)
        }
        val elapsed = (monotonicMs() - start).coerceAtLeast(0L)
        trace?.outcome(frame.requestId, frame.operation, "SENT", elapsed)
        send(HuMenuEvent.RhmiMeasurement(clock(), frame.operation, elapsed, "SENT"))
        return RhmiLiveSetDataResult(sent = true, replyMs = null)
    }

    private suspend fun ProducerScope<HuMenuEvent>.respondRhmiOnPress() {
        if (!openRhmiOnPress) return
        val installation = rhmi?.takeIf { it.ready } ?: return
        val handle = installation.handle ?: return
        val behavior = openBehavior ?: return
        liveJob?.cancelAndJoin()
        liveJob = null
        for (frame in rhmiOpenOnPressFrames(session, handle, behavior, encoding)) {
            if (!sendRuntime(frame)) {
                ConnectionDiagLog.event("rhmi", "open_failed", mapOf("step" to frame.operation, "reason" to "not_sent"))
                send(HuMenuEvent.Incoming(clock(), frame.operation, "not_sent", "not_sent"))
                return
            }
            ConnectionDiagLog.event("rhmi", "open", mapOf("step" to frame.operation))
            send(HuMenuEvent.RhmiStep(clock(), frame.operation))
        }
        startLiveModels(handle)
        startMultimediaShell(handle)
    }

    private fun ProducerScope<HuMenuEvent>.startLiveModels(handle: Int) {
        val id5Payload = liveId5Payload
        if (id5Payload != null) {
            liveJob = launch {
                sendFahrerprofilToolbarChrome(handle)
                id5Payload.publish(session, handle, encoding, sendFrame = { frame, await ->
                    sendLiveSetData(frame, await)
                }) { modelId ->
                    send(HuMenuEvent.Incoming(clock(), "rhmi_setData", "modelId=$modelId", "not_sent"))
                }
            }
            return
        }
        val models = liveModels ?: return
        liveJob = launch {
            models.publish(session, handle, encoding, sendFrame = { sendRuntime(it) }) { modelId ->
                send(HuMenuEvent.Incoming(clock(), "rhmi_setData", "modelId=$modelId", "not_sent"))
            }
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.preloadMultimediaShell(handle: Int) {
        if (multimediaShell == null || shellPublisher == null) return
        if (liveJob?.isActive == true) return
        ConnectionDiagLog.event("rhmi", "shell_preload", mapOf("handle" to handle.toString()))
        startMultimediaShell(handle)
    }

    private suspend fun ProducerScope<HuMenuEvent>.preloadLiveModels(handle: Int) {
        if (liveModels == null && liveId5Payload == null) return
        if (multimediaShell != null) return
        if (liveJob?.isActive == true) return
        ConnectionDiagLog.event("rhmi", "live_preload", mapOf("handle" to handle.toString()))
        startLiveModels(handle)
    }

    private fun ProducerScope<HuMenuEvent>.ensureMultimediaShellPublishing(handle: Int) {
        if (liveJob?.isActive == true) return
        startMultimediaShell(handle)
    }

    private fun ProducerScope<HuMenuEvent>.startMultimediaShell(handle: Int) {
        val publisher = shellPublisher ?: return
        val shell = multimediaShell ?: return
        shell.publish()
        liveJob = launch {
            publisher.publish(session, handle, encoding, sendFrame = { sendRuntime(it) }) { modelId ->
                send(HuMenuEvent.Incoming(clock(), "rhmi_setData", "modelId=$modelId", "not_sent"))
            }
        }
    }

    private fun referenceAckSuccess(
        actionId: Int,
        pressListModel: Int?,
        navigationTarget: RhmiId5MenuLab.NavigationTarget?,
    ): Boolean {
        if (actionId == 329 && pressListModel != null) return false
        if (navigationTarget != null) return true
        return true
    }

    private suspend fun ProducerScope<HuMenuEvent>.runPidriveResearchPlan(
        handle: Int,
        actionId: Int,
        semantic: Map<String, String>,
    ) {
        val shell = multimediaShell ?: return
        if (!shell.bindings.pidriveMenu) return
        if (menuProfile?.id != PidriveCapabilityLabExecutor.PROFILE_ID) return
        val session = shell.pidriveState()
        val base = session.lastWirePlan ?: return
        PidriveCapabilityLabExecutor.ingestActionEvent(session, actionId, semantic)
        val plan = when (session.activeScreen) {
            RhmiPidriveLab.Screen.DIAGNOSTICS -> {
                val entry = PidriveResearchConfig.diagnosticEntries.find { it.id == session.lastActionId }
                entry?.let { PidriveCapabilityLabExecutor.enrichDiagnosticPlan(it) } ?: base
            }
            else -> base
        }
        val selection = session.lastListSelection
        val result = PidriveCapabilityLabExecutor.execute(
            session,
            plan,
            PidriveExecutionContext(
                handle = handle,
                huActionId = actionId,
                listIndex = selection?.rowIndex,
                listModelId = selection?.listModelId,
            ),
        ) { op -> executeDebug(op) }
        PidriveResearchJournal.traceLines().takeLast(5).forEach { line ->
            send(HuMenuEvent.Incoming(clock(), "LOCAL", "PIDRIVE_LAB $line", null))
        }
        if (!result.ok) {
            ConnectionDiagLog.event("rhmi", "pidrive_lab_failed", mapOf("error" to (result.error ?: "unknown")))
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.handleHmiEvent(item: StreamItem) {
        if (menuProfile?.id == HuActionMap.PROFILE_FAHRERPROFIL_BASIC_RHMI) {
            updateFahrerprofilState24Focus(item)
        }
        if (menuProfile?.id == E22SpotifyField.PROFILE_ID) {
            handleE22SpotifyPageFocus(item)
        }
        val shell = multimediaShell ?: return
        if (menuProfile?.mode != RhmiMenuMode.RHMI_REFERENCE) return
        val eventId = item.semantic["eventId"]?.toIntOrNull() ?: return
        // Search text is delivered via rhmi_ackActionEvent + searchActionId (see ackAction), not HMI events.
        if (eventId in shell.bindings.trackedActionIds()) return
        if (eventId !in shell.bindings.searchEventIds) return
        val text = item.semantic["text"]?.takeIf { it.isNotBlank() }
            ?: item.semantic["hmiEventDetail"]?.takeIf { it.isNotBlank() }
            ?: return
        shell.onSearchText(text)
        ConnectionDiagLog.event("rhmi", "shell_search", mapOf("eventId" to eventId.toString()))
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendRhmiProperty(
        handle: Int,
        componentId: Int,
        propertyId: Int,
        value: String,
    ): Boolean {
        val id = session.nextId()
        val frame = RhmiNamedFrame(
            "rhmi_setProperty",
            RhmiCalls.rhmiSetProperty(id, handle, componentId, propertyId, value, encoding),
            id,
            mapOf(
                "handle" to "$handle",
                "componentId" to "$componentId",
                "property" to RhmiPropertyId.label(propertyId),
            ),
        )
        return sendRuntime(frame)
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendFahrerprofilToolbarChrome(handle: Int) {
        if (fahrerprofilChromeSent) return
        if (menuProfile?.id != HuActionMap.PROFILE_FAHRERPROFIL_BASIC_RHMI) return
        listOf(644, 645, 646, 648, 649).forEach { componentId ->
            if (!sendRhmiProperty(handle, componentId, RhmiPropertyId.ENABLED, "false")) return
        }
        val imageId = fahrerprofilToolbar?.recordingToolbarImageId() ?: 1002
        if (!sendRuntime(session.imageIdFrame(handle, 471, imageId, encoding))) return
        fahrerprofilChromeSent = true
        ConnectionDiagLog.event("rhmi", "fahrerprofil_chrome", mapOf("image471" to imageId.toString()))
    }

    private suspend fun ProducerScope<HuMenuEvent>.handleE22SpotifyPageFocus(item: StreamItem) {
        val shell = multimediaShell?.takeIf { it.e22SpotifyField } ?: return
        val installation = rhmi?.takeIf { it.ready } ?: return
        val handle = installation.handle ?: return
        val eventId = item.semantic["eventId"]?.toIntOrNull() ?: return
        val stateId = item.semantic["componentId"]?.toIntOrNull()
            ?: item.semantic["state"]?.toIntOrNull()
        if (eventId == 1) {
            val focused = item.semantic["focused"]?.toBooleanStrictOrNull() ?: return
            if (stateId != null && stateId !in E22SpotifyField.PAGE_STATE_IDS) return
            shell.setE22SubpageFocused(focused && stateId != null)
            if (!focused || stateId == null) {
                if (!focused) e22LastPageFocusState = null
                return
            }
            val now = monotonicMs()
            if (e22LastPageFocusState == stateId && now - e22LastPageFocusSendMs < 300L) return
            e22LastPageFocusState = stateId
            e22LastPageFocusSendMs = now
            sendE22PageOpen(handle, stateId, shell)
            return
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendE22PageOpen(
        handle: Int,
        stateId: Int,
        shell: RhmiMultimediaShell,
    ) {
        val plan = E22SpotifyField.pagePlanFor(stateId) ?: return
        shell.syncId5DestinationForHmiState(stateId)
        val snap = shell.currentSnapshot()
        for ((componentId, propertyId, value) in plan.properties) {
            if (!sendRhmiProperty(handle, componentId, propertyId, value)) return
        }
        for (titleModel in plan.titleModels) {
            val text = snap.strings[titleModel] ?: continue
            if (!sendRuntime(session.dataFrame(handle, titleModel, text, encoding))) return
            send(HuMenuEvent.RhmiStep(clock(), "rhmi_setData"))
        }
        for (listModel in plan.listModelIds) {
            val rows = shell.listRowsForModel(listModel) ?: continue
            val table = E22SpotifyField.encodeTable(listModel, rows)
            if (!sendRuntime(session.audioPlaylistFrame(handle, listModel, table, encoding))) return
            send(HuMenuEvent.RhmiStep(clock(), "rhmi_setData"))
        }
        ConnectionDiagLog.event("rhmi", "e22_page_lists", mapOf("state" to stateId.toString()))
    }

    private fun updateFahrerprofilState24Focus(item: StreamItem) {
        val eventId = item.semantic["eventId"]?.toIntOrNull() ?: return
        val componentId = item.semantic["componentId"]?.toIntOrNull()
        if (eventId !in setOf(1, 6, 11)) return
        if (componentId == null || componentId != PidriveDescriptionIds.AUDIO_HMI_STATE) return
        val focused = item.semantic["focused"]?.toBooleanStrictOrNull()
        val visible = item.semantic["visible"]?.toBooleanStrictOrNull()
        val onScreen = focused == true || visible == true
        val offScreen = focused == false || visible == false
        liveId5Payload?.state24Focused = when {
            onScreen -> true
            offScreen -> false
            else -> liveId5Payload?.state24Focused
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.ackAction(item: StreamItem) {
        if (item.unknown || !item.semantic["exceptionText"].isNullOrBlank()) return
        val installation = rhmi?.takeIf { it.ready } ?: return
        val handle = installation.handle ?: return
        val target = item.semantic["handle"]
        val ident = item.semantic["ident"]
        val actionId = item.semantic["actionId"]?.toIntOrNull() ?: return
        if (ident != null && ident != rhmiMeta.eventIdent) return
        if (target != null && target.toIntOrNull() != handle) return
        val ownHandle = target == null || target.toIntOrNull() == handle
        if (!ownHandle) return
        when (menuProfile?.mode) {
            null, RhmiMenuMode.RHMI_MINIMAL -> {
                val refresh = actionId == 101 && actionId == liveModels?.refreshActionId && liveJob?.isActive == true
                if (actionId != BasicRhmiMinimal.ENTRY_ACTION_ID && !refresh) return
                if (!sendActionAck(handle, actionId)) return
                if (refresh) {
                    liveJob?.cancelAndJoin()
                    startLiveModels(handle)
                }
            }
            RhmiMenuMode.RHMI_REFERENCE -> {
                val shell = multimediaShell
                val bindings = shell?.bindings
                val actionMap = bindings?.huActionMap ?: menuProfile?.huActionMap
                val navigation = bindings?.huNavigation ?: menuProfile?.huNavigation
                val navOnly = navigation?.targetFor(actionId)
                if (actionMap == null || (!actionMap.isKnown(actionId) && navOnly == null)) {
                    trace?.actionUnknown(handle, actionId)
                    return
                }
                if (!actionMap.isKnown(actionId) && navOnly != null) {
                    val nav = RhmiId5MenuLab.NavigationTarget(navOnly.targetModelId, navOnly.stateId)
                    if (!sendCombinedActionTarget(handle, actionId, nav)) return
                    if (!sendActionAck(handle, actionId, confirmId = 1)) return
                    return
                }
                if (shell == null || bindings == null) {
                    if (menuProfile?.id == HuActionMap.PROFILE_FAHRERPROFIL_BASIC_RHMI) {
                        fahrerprofilToolbar?.onToolbarPress(actionId)
                        if (actionId == 207) {
                            val imageId = fahrerprofilToolbar?.recordingToolbarImageId() ?: 1002
                            sendRuntime(session.imageIdFrame(handle, 471, imageId, encoding))
                        }
                        if (!sendActionAck(handle, actionId, confirmId = 1)) return
                        return
                    }
                    navigation?.targetFor(actionId)?.let { t ->
                        val nav = RhmiId5MenuLab.NavigationTarget(t.targetModelId, t.stateId)
                        if (!sendCombinedActionTarget(handle, actionId, nav)) return
                    }
                    if (!sendActionAck(handle, actionId, confirmId = 1)) return
                    return
                }
                val listIndex = item.semantic["listIndex"]?.toIntOrNull()
                if (actionMap.isMark(actionId) || actionMap.isValueChange(actionId)) {
                    shell.onAction(actionId, listIndex)
                    if (!sendActionAck(handle, actionId, confirmId = 1)) return
                    shell.publish()
                    ensureMultimediaShellPublishing(handle)
                    return
                }
                val pidrive = bindings.pidriveMenu
                val pidriveSourcesPress = pidrive && actionId == 198
                val pressBinding = actionMap.binding(actionId) as? lab.idrive.feature.rhmi.hu.HuActionBinding.Press
                val pressListModel = pressBinding?.listModelId
                val needsListIndex = pressBinding?.label?.startsWith("press list") == true
                if (needsListIndex && pressListModel != null && (listIndex == null || listIndex < 0)) {
                    ConnectionDiagLog.event(
                        "rhmi",
                        "list_press_no_index",
                        mapOf("actionId" to actionId.toString()),
                    )
                    sendActionAck(handle, actionId, confirmId = 1)
                    return
                }
                val navigationTarget = when {
                    pidriveSourcesPress -> null
                    bindings.id5MenuLab -> RhmiId5MenuLab.navigationTargetFor(actionId, bindings)
                    pidrive -> RhmiPidriveLab.navigationTargetFor(actionId, bindings)
                    navigation != null -> navigation.targetFor(actionId)?.let {
                        RhmiId5MenuLab.NavigationTarget(it.targetModelId, it.stateId)
                    }
                    else -> null
                }
                navigationTarget?.let { nav ->
                    if (!sendCombinedActionTarget(handle, actionId, nav)) return
                }
                shell.onAction(actionId, listIndex)
                if (pidriveSourcesPress) {
                    presentPidriveSourcePopup(handle)
                } else if (bindings.pidriveMenu && actionId == 280) {
                    dismissPidriveSourcePopup(handle)
                }
                if (actionId == bindings.searchActionId) {
                    val searchText = item.semantic["spellerText"]?.takeIf { it.isNotBlank() }
                        ?: item.semantic["text"]?.takeIf { it.isNotBlank() }
                    searchText?.let { shell.onSearchText(it) }
                }
                val ackDeferred = pidrive &&
                    shell.pidriveState().lastWirePlan?.ackStep?.actionId == actionId
                if (pidrive) {
                    runPidriveResearchPlan(handle, actionId, item.semantic)
                }
                val ackSuccess = referenceAckSuccess(actionId, pressListModel, navigationTarget)
                if (!ackDeferred && !sendActionAck(handle, actionId, confirmId = 1, success = ackSuccess)) return
                shell.publish()
                ensureMultimediaShellPublishing(handle)
            }
            else -> return
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendTriggerEvent(
        handle: Int,
        eventId: Int,
        args: Map<Int, RhmiTriggerArg>,
    ): Boolean {
        val id = session.nextId()
        val frame = RhmiNamedFrame(
            "rhmi_triggerEvent",
            RhmiCalls.rhmiTriggerEventArgs(id, handle, eventId, args, encoding),
            id,
            mapOf("handle" to "$handle", "eventId" to "$eventId"),
        )
        if (!sendRuntime(frame)) return false
        send(HuMenuEvent.RhmiStep(clock(), "rhmi_triggerEvent"))
        return true
    }

    private suspend fun ProducerScope<HuMenuEvent>.presentPidriveSourcePopup(handle: Int) {
        val shell = multimediaShell ?: return
        val pidriveSession = shell.pidriveState()
        pidriveSession.sourcePopupOpen = true
        if (!sendRuntime(session.dataFrame(handle, PidriveDescriptionIds.PopupOverlay.TITLE, RhmiPidriveLab.SOURCE_POPUP_TITLE, encoding))) return
        send(HuMenuEvent.RhmiStep(clock(), "rhmi_setData"))
        val table = RhmiPidriveLab.encodeSourcePopupList(pidriveSession)
        if (!sendRuntime(session.audioPlaylistFrame(handle, PidriveDescriptionIds.PopupOverlay.LIST_PRIMARY, table, encoding))) return
        send(HuMenuEvent.RhmiStep(clock(), "rhmi_setData"))
        sendTriggerEvent(handle, PidriveDescriptionIds.Events.POPUP_STATE_13, mapOf(0 to RhmiTriggerArg.BoolValue(true)))
        ConnectionDiagLog.event("rhmi", "pidrive_source_popup", mapOf("open" to "true"))
    }

    private suspend fun ProducerScope<HuMenuEvent>.dismissPidriveSourcePopup(handle: Int) {
        multimediaShell?.pidriveState()?.sourcePopupOpen = false
        sendTriggerEvent(handle, PidriveDescriptionIds.Events.POPUP_STATE_13, mapOf(0 to RhmiTriggerArg.BoolValue(false)))
        ConnectionDiagLog.event("rhmi", "pidrive_source_popup", mapOf("open" to "false"))
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendCombinedActionTarget(
        handle: Int,
        actionId: Int,
        nav: RhmiId5MenuLab.NavigationTarget,
    ): Boolean {
        val id = session.nextId()
        val frame = session.intDataFrame(handle, nav.targetModelId, nav.stateId, encoding)
        if (!sendRuntime(frame)) return false
        send(HuMenuEvent.RhmiStep(clock(), "rhmi_setData"))
        observationRouting.noteAckLifecycle(
            actionId,
            nav.targetModelId,
            nav.stateId,
            targetDataSet = true,
            ackSent = false,
        )
        return true
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendActionAck(
        handle: Int,
        actionId: Int,
        confirmId: Int? = null,
        success: Boolean = true,
        provenance: String = "BASIC",
    ): Boolean {
        trace?.actionAccepted(handle, actionId)
        if (provenance != "BASIC") {
            trace?.debugProvenance(provenance, "rhmi_ackActionEvent", handle, actionId, confirmId)
        }
        ConnectionDiagLog.event("rhmi", "action", mapOf("handle" to "$handle", "actionId" to "$actionId"))
        val id = session.nextId()
        val fields = buildMap {
            put("handle", "$handle")
            put("actionId", "$actionId")
            put("success", success.toString())
            confirmId?.let { put("confirmId", it.toString()) }
            if (provenance != "BASIC") put("source", provenance)
        }
        val frame = RhmiNamedFrame(
            "rhmi_ackActionEvent",
            RhmiCalls.rhmiAckActionEvent(id, handle, actionId, success, confirmId, encoding),
            id,
            fields,
        )
        if (!sendRuntime(frame)) {
            ConnectionDiagLog.event("rhmi", "ack_failed", mapOf("actionId" to actionId.toString()))
            return false
        }
        ConnectionDiagLog.event("rhmi", "ack_sent", frame.fields)
        send(HuMenuEvent.RhmiStep(clock(), "rhmi_ackActionEvent"))
        return true
    }

    private suspend fun ProducerScope<HuMenuEvent>.registerSteps(): Boolean {
        ConnectionDiagLog.event("am", "create", mapOf("app" to spec.appId))
        val created = step(MenuStep.CREATE) { MenuCalls.amCreate(it, encoding) } ?: return false
        val handle = created.semantic.getValue("result").toInt()
        ConnectionDiagLog.event("am", "handle", mapOf("id" to handle.toString()))
        send(HuMenuEvent.Handle(clock(), handle))
        step(MenuStep.HANDLER, handle) { MenuCalls.amAddAppEventHandler(it, handle, spec.eventIdent, encoding) } ?: return false
        step(MenuStep.REGISTER, handle) { MenuCalls.amRegister(it, handle, encoding, spec) } ?: return false
        send(HuMenuEvent.Registered(clock()))
        startRhmi()
        return true
    }

    private fun rhmiResourceMap(): Map<RhmiResourceType, ByteArray>? {
        menuProfile?.takeIf { it.rhmiEnabled() }?.resources?.let { return it }
        rhmiDescription?.let { return mapOf(RhmiResourceType.DESCRIPTION to it) }
        return null
    }

    private suspend fun ProducerScope<HuMenuEvent>.startRhmi() {
        val resources = rhmiResourceMap() ?: return
        val installation = RhmiInstallation(
            resources,
            encoding,
            { session.nextId() },
            rhmiMeta,
        )
        ConnectionDiagLog.event(
            "rhmi",
            "bootstrap",
            mapOf(
                "app" to rhmiMeta.appId,
                "profile" to (menuProfile?.id ?: "legacy"),
                "types" to resources.keys.joinToString(","),
            ),
        )
        send(HuMenuEvent.RhmiStarted(clock()))
        bootstrapLock.withLock {
            rhmi = installation
            sendRhmiFrame(installation, installation.start())
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendRhmiFrame(
        installation: RhmiInstallation,
        frame: ByteArray,
    ) {
        val trip = RoundTrip(installation)
        trace?.transmit(
            trip.operation,
            trip.id,
            buildMap {
                putAll(installation.transmitTraceFields())
                trip.resource?.let { put("resource", it.name) }
            },
        )
        if (!session.send(frame)) {
            installation.abort("not_sent")
            send(trip.measurement("NOT_SENT"))
            ConnectionDiagLog.event("rhmi", "failed", mapOf("reason" to "not_sent"))
            send(HuMenuEvent.RhmiFailed(clock(), "not_sent"))
            return
        }
        pending = trip
        send(HuMenuEvent.RhmiStep(clock(), installation.operation))
        trip.watchdog = launch {
            delay(timeoutMs)
            bootstrapLock.withLock {
                if (pending !== trip) return@withLock
                pending = null
                installation.abort("timeout")
                send(trip.measurement("TIMEOUT"))
                ConnectionDiagLog.event("rhmi", "failed", mapOf("reason" to "timeout"))
                send(HuMenuEvent.RhmiFailed(clock(), "timeout"))
            }
        }
    }

    /** Sends one AM call; returns the reply, or null after reporting the failure. */
    private suspend fun ProducerScope<HuMenuEvent>.step(
        step: MenuStep,
        handle: Int? = null,
        buildFrame: (Long) -> ByteArray,
    ): StreamItem? {
        val id = session.nextId()
        val frame = buildFrame(id)
        send(HuMenuEvent.Outgoing(clock(), step))
        trace?.transmit(step.wire, id, handle?.let { mapOf("handle" to "$it") }.orEmpty())
        val start = monotonicMs()
        val result = session.callCorrelated(frame, "_result_${step.wire}", timeoutMs, id)
        val elapsed = (monotonicMs() - start).coerceAtLeast(0L)
        val reply = (result as? CallResult.Reply)?.item
        val outcome = when {
            result == CallResult.NotSent -> "NOT_SENT"
            reply == null -> if (session.closeInfo != null) "CLOSED" else "TIMEOUT"
            reply.inReplyTo != id -> "UNMATCHED"
            reply.name == "ServiceException" || reply.name == "SecurityException" -> "HU_EXCEPTION"
            reply.unknown || reply.name != "_result_${step.wire}" -> "MALFORMED"
            else -> menuReplyOutcome(reply.semantic, expectHandle = step == MenuStep.CREATE).name
        }
        trace?.outcome(id, step.wire, outcome, elapsed)
        if (outcome == MenuReplyOutcome.OK.name) return reply
        val text = reply?.semantic?.get("exceptionText")?.takeIf { outcome == "HU_EXCEPTION" && it.isNotBlank() }
        ConnectionDiagLog.event("am", "failed", mapOf("step" to step.wire, "reason" to outcome))
        return fail(step, text ?: outcome.lowercase())
    }

    private suspend fun ProducerScope<HuMenuEvent>.fail(step: MenuStep, reason: String): StreamItem? {
        send(HuMenuEvent.Failed(clock(), step, reason))
        return null
    }

    private suspend fun ProducerScope<HuMenuEvent>.executeDebug(op: RhmiDebugOp): RhmiDebugOpResult {
        val installation = rhmi
        val handle = installation?.handle
        return when (op) {
            is RhmiDebugOp.AckActionEvent -> {
                if (installation?.ready != true) return RhmiDebugOpResult(false, "rhmi_not_ready")
                if (op.handle != handle) return RhmiDebugOpResult(false, "handle_mismatch")
                val targetDataSet = op.targetModelId != null && op.targetStateId != null
                if (targetDataSet) {
                    val setFrame = session.dataFrame(
                        op.handle,
                        op.targetModelId!!,
                        op.targetStateId!!.toString(),
                        encoding,
                    )
                    sendDebugRuntime(
                        setFrame.copy(fields = setFrame.fields + ("source" to op.provenance)),
                        op.provenance,
                    )
                }
                val sent = sendActionAck(
                    op.handle,
                    op.actionId,
                    confirmId = op.confirmId,
                    provenance = op.provenance,
                )
                observationRouting.noteAckLifecycle(
                    op.actionId,
                    op.targetModelId,
                    op.targetStateId,
                    targetDataSet = targetDataSet,
                    ackSent = sent,
                )
                RhmiDebugOpResult(ok = sent, wireRequestId = null, error = if (sent) null else "not_sent")
            }
            is RhmiDebugOp.SetProperty -> {
                if (installation?.ready != true) return RhmiDebugOpResult(false, "rhmi_not_ready")
                if (op.handle != handle) return RhmiDebugOpResult(false, "handle_mismatch")
                observationRouting.noteDebugSetPropertyRequest(op.componentId, op.propertyId, op.value)
                val id = session.nextId()
                sendDebugRuntime(
                    RhmiNamedFrame(
                        "rhmi_setProperty",
                        RhmiCalls.rhmiSetProperty(
                            id,
                            op.handle,
                            op.componentId,
                            op.propertyId,
                            op.value,
                            encoding,
                        ),
                        id,
                        mapOf(
                            "handle" to "${op.handle}",
                            "componentId" to "${op.componentId}",
                            "propertyId" to "${op.propertyId}",
                            "property" to RhmiPropertyId.label(op.propertyId),
                            "source" to op.provenance,
                        ),
                    ),
                    op.provenance,
                )
            }
            is RhmiDebugOp.TriggerEvent -> {
                val id = session.nextId()
                val argMap = op.args?.takeIf { it.isNotEmpty() }
                    ?: mapOf(0 to lab.idrive.protocol.etch.RhmiTriggerArg.State(op.targetStateId))
                sendDebugRuntime(
                    RhmiNamedFrame(
                        "rhmi_triggerEvent",
                        RhmiCalls.rhmiTriggerEventArgs(id, op.handle, op.eventId, argMap, encoding),
                        id,
                        buildMap {
                            put("handle", "${op.handle}")
                            put("eventId", "${op.eventId}")
                            put("state", "${op.targetStateId}")
                            put("source", op.provenance)
                            argMap.forEach { (k, v) -> put("arg$k", v::class.simpleName.orEmpty()) }
                        },
                    ),
                    op.provenance,
                )
            }
            is RhmiDebugOp.SetState -> {
                observationRouting.noteDebugSetStateRequest(op.stateId)
                val id = session.nextId()
                sendDebugRuntime(
                    RhmiNamedFrame(
                        "rhmi_setState",
                        RhmiCalls.rhmiSetState(id, op.handle, op.stateId, encoding),
                        id,
                        mapOf("handle" to "${op.handle}", "state" to "${op.stateId}", "source" to op.provenance),
                    ),
                    op.provenance,
                )
            }
            is RhmiDebugOp.SetDataString -> {
                val frame = session.dataFrame(op.handle, op.modelId, op.text, encoding)
                sendDebugRuntime(
                    frame.copy(fields = frame.fields + ("source" to op.provenance)),
                    op.provenance,
                )
            }
            is RhmiDebugOp.SetDataImage -> {
                val frame = session.imageFrame(op.handle, op.modelId, op.imageJpeg, encoding)
                sendDebugRuntime(
                    frame.copy(
                        fields = frame.fields + mapOf(
                            "source" to op.provenance,
                            "bytes" to "${op.imageJpeg.size}",
                        ),
                    ),
                    op.provenance,
                )
            }
            is RhmiDebugOp.ShellApply -> {
                val shell = multimediaShell
                    ?: return RhmiDebugOpResult(false, "shell_inactive")
                when {
                    op.trackIndex != null -> shell.selectTrackIndex(op.trackIndex)
                    !op.title.isNullOrBlank() && !op.artist.isNullOrBlank() -> {
                        val cover = op.imageJpeg ?: shell.currentTrack().coverJpeg
                        shell.setMetadata(op.title, op.artist, cover, op.album)
                    }
                    else -> return RhmiDebugOpResult(false, "shell_apply_needs_track_or_metadata")
                }
                return publishShellSnapshot(op.provenance, handle)
            }
            is RhmiDebugOp.ShellPublish -> publishShellSnapshot(op.provenance, handle)
            is RhmiDebugOp.SetPhonePlaylist -> {
                val shell = multimediaShell
                    ?: return RhmiDebugOpResult(false, "shell_inactive")
                val modelId = op.listModelId ?: shell.bindings.playListModelId ?: 458
                val handle = installation?.handle
                    ?: return RhmiDebugOpResult(false, "handle_unavailable")
                if (op.handle != handle) return RhmiDebugOpResult(false, "handle_mismatch")
                if (op.rowLabels.isEmpty()) return RhmiDebugOpResult(false, "playlist_empty")
                val rows = op.rowLabels.map { label -> RhmiDataTable.IconMenuRow(label) }
                shell.setPhoneMenuRows(modelId, rows)
                val frame = session.phoneMenuFrame(op.handle, modelId, rows, encoding)
                val wire = sendDebugRuntime(
                    frame.copy(fields = frame.fields + ("source" to op.provenance)),
                    op.provenance,
                )
                if (!wire.ok) return wire
                return publishShellSnapshot(op.provenance, handle)
            }
            is RhmiDebugOp.ReregisterHandlers -> {
                if (handle == null || handle != op.handle) {
                    return RhmiDebugOpResult(false, "handle_unavailable")
                }
                val actId = session.nextId()
                val action = RhmiNamedFrame(
                    "rhmi_addActionEventHandler",
                    RhmiCalls.rhmiAddActionEventHandler(
                        actId,
                        op.handle,
                        encoding,
                        op.eventIdent,
                        op.actionId,
                    ),
                    actId,
                    mapOf(
                        "handle" to "${op.handle}",
                        "ident" to op.eventIdent,
                        "actionId" to "${op.actionId}",
                        "source" to op.provenance,
                    ),
                )
                val hmiId = session.nextId()
                val hmi = RhmiNamedFrame(
                    "rhmi_addHmiEventHandler",
                    RhmiCalls.rhmiAddHmiEventHandler(hmiId, op.handle, encoding, op.eventIdent),
                    hmiId,
                    mapOf("handle" to "${op.handle}", "ident" to op.eventIdent, "source" to op.provenance),
                )
                val first = sendDebugRuntime(action, op.provenance)
                if (!first.ok) return first
                sendDebugRuntime(hmi, op.provenance)
            }
            is RhmiDebugOp.Diagnose -> RhmiDebugOpResult(
                ok = true,
                detail = buildMap {
                    put("rhmiReady", installation?.ready?.toString() ?: "false")
                    put("rhmiHandle", handle?.toString() ?: "-")
                    put("rhmiFailure", installation?.failure ?: "-")
                    put("rhmiMeta", rhmiMeta.appId)
                    put("amAppId", spec.appId)
                    put("profile", menuProfile?.id ?: "legacy")
                    put("rawEtch", rawEtchEnabled().toString())
                    if (RhmiObservedSession.isLabObservationProfile(menuProfile?.id)) {
                        putAll(RhmiObservedSession.detailMap())
                    }
                    if (menuProfile?.id == PidriveCapabilityLabExecutor.PROFILE_ID) {
                        multimediaShell?.pidriveDiagnostics()?.let { diag ->
                            put("pidrive_requested", diag.observation.requestedLogicalScreen ?: "-")
                            put("pidrive_observed", diag.observation.observedLogicalScreen ?: "-")
                            put("pidrive_wire_phase", diag.observation.lastWirePhase.name)
                            put("pidrive_mission", diag.observation.lastMissionId ?: "-")
                            put("pidrive_journal", PidriveResearchJournal.traceLines().takeLast(8).joinToString("\n"))
                        }
                    }
                    multimediaShell?.bindings?.let { bindings ->
                        bindings.titleModelId?.let { put("titleModelId", it.toString()) }
                        bindings.artistModelId?.let { put("artistModelId", it.toString()) }
                        bindings.albumArtBigModelId?.let { put("albumArtBigModelId", it.toString()) }
                        bindings.albumArtSmallModelId?.let { put("albumArtSmallModelId", it.toString()) }
                        put("shellTrack", multimediaShell.currentTrack().title)
                    }
                },
            )
            is RhmiDebugOp.RawEtchSend -> {
                if (!rawEtchEnabled()) {
                    return RhmiDebugOpResult(false, "raw_mode_disabled")
                }
                val bytes = runCatching {
                    java.util.Base64.getDecoder().decode(op.frameBase64)
                }.getOrElse { return RhmiDebugOpResult(false, "invalid_base64") }
                trace?.debugProvenance(op.provenance, "RAW_ETCH", handle ?: -1, null, null)
                val sent = session.send(bytes)
                RhmiDebugOpResult(ok = sent, error = if (sent) null else "not_sent")
            }
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.publishShellSnapshot(
        provenance: String,
        handleOverride: Int? = null,
    ): RhmiDebugOpResult {
        val installation = rhmi?.takeIf { it.ready }
            ?: return RhmiDebugOpResult(false, "rhmi_not_ready")
        val handle = handleOverride?.takeIf { it > 0 } ?: installation.handle
            ?: return RhmiDebugOpResult(false, "handle_unavailable")
        val shell = multimediaShell
            ?: return RhmiDebugOpResult(false, "shell_inactive")
        val snapshot = shell.currentSnapshot()
        val written = mutableListOf<String>()
        for ((modelId, text) in snapshot.strings) {
            val frame = session.dataFrame(handle, modelId, text, encoding)
            val result = sendDebugRuntime(
                frame.copy(fields = frame.fields + ("source" to provenance)),
                provenance,
            )
            if (!result.ok) return result
            written += "s$modelId"
        }
        for ((modelId, bytes) in snapshot.images) {
            val frame = session.imageFrame(handle, modelId, bytes, encoding)
            val result = sendDebugRuntime(
                frame.copy(
                    fields = frame.fields + mapOf("source" to provenance, "bytes" to "${bytes.size}"),
                ),
                provenance,
            )
            if (!result.ok) return result
            written += "i$modelId:${bytes.size}"
        }
        if (written.isEmpty()) {
            return RhmiDebugOpResult(false, "shell_bindings_empty")
        }
        return RhmiDebugOpResult(
            ok = true,
            detail = mapOf(
                "published" to written.joinToString(","),
                "title" to shell.currentTrack().title,
                "artist" to shell.currentTrack().artist,
            ),
        )
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendDebugRuntime(
        frame: RhmiNamedFrame,
        provenance: String,
    ): RhmiDebugOpResult {
        trace?.debugProvenance(provenance, frame.operation, frame.fields["handle"]?.toIntOrNull() ?: -1, null, null)
        if (provenance in DEBUG_AWAIT_HU_PROVENANCE &&
            frame.operation in DEBUG_AWAIT_HU_OPERATIONS
        ) {
            return sendDebugRuntimeAwait(frame, provenance)
        }
        val sent = sendRuntime(frame)
        return RhmiDebugOpResult(
            ok = sent,
            wireRequestId = frame.requestId,
            error = if (sent) null else "not_sent",
        )
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendDebugRuntimeAwait(
        frame: RhmiNamedFrame,
        provenance: String,
    ): RhmiDebugOpResult {
        trace?.transmit(frame.operation, frame.requestId, frame.fields)
        val start = monotonicMs()
        val resultName = "_result_${frame.operation}"
        val result = session.callCorrelated(frame.bytes, resultName, 5_000L, frame.requestId)
        val elapsed = (monotonicMs() - start).coerceAtLeast(0L)
        val reply = (result as? lab.idrive.runtime.CallResult.Reply)?.item
        val outcome = when {
            result == lab.idrive.runtime.CallResult.NotSent -> "NOT_SENT"
            reply == null -> if (session.closeInfo != null) "CLOSED" else "TIMEOUT"
            reply.name == "ServiceException" || reply.name == "SecurityException" -> "EXCEPTION"
            !reply.semantic["exceptionText"].isNullOrBlank() -> "EXCEPTION"
            else -> "OK"
        }
        trace?.outcome(frame.requestId, frame.operation, outcome, elapsed)
        send(HuMenuEvent.RhmiMeasurement(clock(), frame.operation, elapsed, outcome))
        return RhmiDebugOpResult(
            ok = outcome == "OK",
            wireRequestId = frame.requestId,
            error = if (outcome == "OK") null else outcome.lowercase(),
            detail = mapOf("huOutcome" to outcome, "elapsedMs" to elapsed.toString()),
        )
    }
}

private val DEBUG_AWAIT_HU_PROVENANCE = setOf(
    "STATE12_PROBE",
    "FULLSCREEN_TAB",
    "FULLSCREEN_CUSTOM",
    "NAVI_TAB",
)
private val DEBUG_AWAIT_HU_OPERATIONS = setOf(
    "rhmi_setProperty",
    "rhmi_setData",
    "rhmi_triggerEvent",
)

private val logFields = listOf(
    "result", "resultKind", "handle", "ident", "amAppId", "amEventDetail", "amEventCode",
    "actionId", "eventId", "componentId", "state", "modelId", "hmiEventDetail", "exceptionText",
)

internal fun StreamItem.isHuMenuTraffic(): Boolean =
    name.startsWith("am_") || name.startsWith("_result_am_") ||
        name.startsWith("rhmi_") || name.startsWith("_result_rhmi_") ||
        name == "ServiceException" || name == "SecurityException"

internal fun StreamItem.logDetail(): String =
    logFields.mapNotNull { key -> semantic[key]?.takeIf { it.isNotBlank() }?.let { "$key=$it" } }
        .joinToString("  ")
        .take(240)

private fun StreamItem.isFor(spec: AmAppSpec): Boolean {
    val appId = semantic["amAppId"]
    val ident = semantic["ident"]
    return !unknown && semantic["exceptionText"].isNullOrBlank() && (appId != null || ident != null) &&
        (appId == null || appId == spec.appId) && (ident == null || ident == spec.eventIdent)
}