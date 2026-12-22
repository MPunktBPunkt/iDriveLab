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
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiInstallation
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.runtime.CallResult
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
    private val f20ReferenceConfirmed: Boolean = false,
    private val monotonicMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private var rhmi: RhmiInstallation? = null
    private var liveJob: Job? = null

    // The first write, incoming results, watchdog and close can all run in different coroutines.
    private val bootstrapLock = Mutex()
    private var pending: RoundTrip? = null

    private inner class RoundTrip(installation: RhmiInstallation) {
        val operation = installation.operation.substringBefore('(')
        val resource = when (operation) {
            "rhmi_checkResource" -> installation.pendingCheckResourceType
            "rhmi_setResource" -> installation.lastResourceType
            else -> null
        }
        private val startedMs = monotonicMs()
        var watchdog: Job? = null

        fun measurement(outcome: String) = HuMenuEvent.RhmiMeasurement(
            clock(), operation, (monotonicMs() - startedMs).coerceAtLeast(0L), outcome, resource,
        )
    }

    private val openBehavior: RhmiOpenBehavior? =
        menuProfile?.openBehavior ?: if (rhmiDescription != null) BasicRhmiMinimal.OPEN_BEHAVIOR else null

    private fun referenceAllowed(profile: RhmiMenuProfile): Boolean {
        if (!profile.canRegister() || liveModels != null) return false
        if (session.simulatorOnly) return profile.source == RhmiMenuProfileSource.SIMULATOR
        return f20ReferenceConfirmed && profile.source == RhmiMenuProfileSource.F20_EXPERIMENT &&
            spec == AmAppSpec.BASIC && rhmiMeta == RhmiMeta.BASIC
    }

    /** Runs the registration and keeps reporting until the link closes. */
    fun register(): Flow<HuMenuEvent> = channelFlow {
        if (menuProfile?.mode == RhmiMenuMode.RHMI_REFERENCE && !referenceAllowed(menuProfile)) {
            send(HuMenuEvent.Failed(clock(), MenuStep.CREATE, "reference_unavailable"))
            return@channelFlow
        }
        menuProfile?.let { send(HuMenuEvent.ProfileSelected(clock(), it.id, it.title)) }
        val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
            session.incoming.collect { item -> forward(item) }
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
        if (item.name.startsWith("_result_rhmi_")) {
            bootstrapLock.withLock { driveRhmi(item) }
            return
        }
        if (item.name.startsWith("rhmi_")) {
            logIncoming(item)
            if (item.name == "rhmi_onActionEvent") ackAction(item)
            return
        }
        if (!item.isHuMenuTraffic()) return
        logIncoming(item)
        val exception = item.semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        if (exception != null) {
            ConnectionDiagLog.event("am", "error", mapOf("wire" to item.name, "text" to exception.take(120)))
        }
        if (item.name == "am_onAppEvent" && item.isFor(spec)) {
            ConnectionDiagLog.event("am", "app_event", mapOf("app" to spec.appId))
            send(HuMenuEvent.Pressed(clock(), item.semantic["amEventDetail"].orEmpty()))
            respondRhmiOnPress()
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.logIncoming(item: StreamItem) {
        val exception = item.semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        send(HuMenuEvent.Incoming(clock(), item.name, item.logDetail(), exception))
        if (exception != null && item.name.startsWith("am_")) {
            ConnectionDiagLog.event("am", "error", mapOf("wire" to item.name, "text" to exception.take(120)))
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.driveRhmi(item: StreamItem) {
        val trip = pending
        if (trip == null || item.name != "_result_${trip.operation}") {
            logIncoming(item)
            return
        }
        val installation = checkNotNull(rhmi)
        pending = null
        trip.watchdog?.cancel()
        val exception = item.semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        val check = if (trip.operation == "rhmi_checkResource") parseRhmiCheckOutcome(item.semantic) else null
        val outcome = when {
            check != null -> check.name
            exception != null -> "HU_EXCEPTION"
            trip.operation == "rhmi_create" && (item.semantic["result"]?.toIntOrNull() ?: 0) <= 0 -> "NO_HANDLE"
            else -> "OK"
        }
        // Stop before accept advances the resource queue and prepares the next (possibly large) frame.
        val measurement = trip.measurement(outcome)
        logIncoming(item)
        send(measurement)
        val outbound = installation.accept(item.name, item.semantic)
        if (item.name == "_result_rhmi_create") {
            installation.handle?.let { handle ->
                ConnectionDiagLog.event("rhmi", "handle", mapOf("id" to handle.toString()))
                send(HuMenuEvent.RhmiHandle(clock(), handle))
            }
        }
        if (check != null) {
            send(HuMenuEvent.RhmiResourceCheck(clock(), checkNotNull(trip.resource), check, item.logDetail()))
        }
        if (item.name == "_result_rhmi_setResource") {
            ConnectionDiagLog.event(
                "rhmi",
                "set_result",
                mapOf(
                    "outcome" to outcome,
                    "elapsedMs" to measurement.elapsedMs.toString(),
                    "exceptionText" to exception.orEmpty().take(120),
                    "resultKind" to item.semantic["resultKind"].orEmpty(),
                ),
            )
            send(HuMenuEvent.RhmiSetResult(measurement.atMs, measurement.elapsedMs, exception))
        }
        installation.failure?.let { reason ->
            ConnectionDiagLog.event("rhmi", "failed", mapOf("reason" to reason.take(120)))
            send(HuMenuEvent.RhmiFailed(clock(), reason))
        }
        if (installation.ready) {
            ConnectionDiagLog.event("rhmi", "ready", mapOf("app" to rhmiMeta.appId))
            send(HuMenuEvent.RhmiReady(clock()))
        }
        if (outbound != null) {
            sendRhmiFrame(installation, outbound)
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.sendRuntime(operation: String, frame: ByteArray): Boolean {
        val start = monotonicMs()
        val sent = session.send(frame)
        val elapsed = (monotonicMs() - start).coerceAtLeast(0L)
        send(HuMenuEvent.RhmiMeasurement(clock(), operation, elapsed, if (sent) "SENT" else "NOT_SENT"))
        return sent
    }

    private suspend fun ProducerScope<HuMenuEvent>.respondRhmiOnPress() {
        if (!openRhmiOnPress) return
        val installation = rhmi?.takeIf { it.ready } ?: return
        val handle = installation.handle ?: return
        val behavior = openBehavior ?: return
        liveJob?.cancelAndJoin()
        liveJob = null
        for (frame in rhmiOpenOnPressFrames(session, handle, behavior, encoding)) {
            if (!sendRuntime(frame.operation, frame.bytes)) {
                ConnectionDiagLog.event("rhmi", "open_failed", mapOf("step" to frame.operation, "reason" to "not_sent"))
                send(HuMenuEvent.Incoming(clock(), frame.operation, "not_sent", "not_sent"))
                return
            }
            ConnectionDiagLog.event("rhmi", "open", mapOf("step" to frame.operation))
            send(HuMenuEvent.RhmiStep(clock(), frame.operation))
        }
        startLiveModels(handle)
    }

    private fun ProducerScope<HuMenuEvent>.startLiveModels(handle: Int) {
        val models = liveModels ?: return
        liveJob = launch {
            models.publish(session, handle, encoding, sendFrame = { sendRuntime("rhmi_setData", it) }) { modelId ->
                send(HuMenuEvent.Incoming(clock(), "rhmi_setData", "modelId=$modelId", "not_sent"))
            }
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.ackAction(item: StreamItem) {
        val installation = rhmi?.takeIf { it.ready } ?: return
        val handle = installation.handle ?: return
        val target = item.semantic["handle"]
        val ident = item.semantic["ident"]
        if (target == null && ident == null) return
        if (target != null && target.toIntOrNull() != handle) return
        if (ident != null && ident != rhmiMeta.eventIdent) return
        val actionId = item.semantic["actionId"]?.toIntOrNull() ?: return
        ConnectionDiagLog.event("rhmi", "action", mapOf("handle" to "$handle", "actionId" to "$actionId"))
        val refresh = liveJob?.isActive == true && actionId == liveModels?.refreshActionId
        val success = (actionId == BasicRhmiMinimal.ENTRY_ACTION_ID && menuProfile?.mode != RhmiMenuMode.RHMI_REFERENCE) ||
            refresh
        val frame = RhmiCalls.rhmiAckActionEvent(session.nextId(), handle, actionId, success, encoding)
        if (!sendRuntime("rhmi_ackActionEvent", frame)) {
            ConnectionDiagLog.event("rhmi", "ack_failed", mapOf("actionId" to actionId.toString()))
            return
        }
        ConnectionDiagLog.event(
            "rhmi",
            "ack_sent",
            mapOf("handle" to "$handle", "actionId" to "$actionId", "success" to "$success"),
        )
        send(HuMenuEvent.RhmiStep(clock(), "rhmi_ackActionEvent"))
        if (refresh) {
            liveJob?.cancelAndJoin()
            startLiveModels(handle)
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.registerSteps(): Boolean {
        ConnectionDiagLog.event("am", "create", mapOf("app" to spec.appId))
        val created = step(MenuStep.CREATE, MenuCalls.amCreate(session.nextId(), encoding)) ?: return false
        val handle = created.semantic["result"]?.toIntOrNull()
        if (handle == null) {
            fail(MenuStep.CREATE, "no_handle")
            return false
        }
        ConnectionDiagLog.event("am", "handle", mapOf("id" to handle.toString()))
        send(HuMenuEvent.Handle(clock(), handle))
        val handlerFrame = MenuCalls.amAddAppEventHandler(session.nextId(), handle, spec.eventIdent, encoding)
        step(MenuStep.HANDLER, handlerFrame) ?: return false
        step(MenuStep.REGISTER, MenuCalls.amRegister(session.nextId(), handle, encoding, spec)) ?: return false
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
    private suspend fun ProducerScope<HuMenuEvent>.step(step: MenuStep, frame: ByteArray): StreamItem? {
        send(HuMenuEvent.Outgoing(clock(), step))
        val reply = when (val result = session.call(frame, "_result_${step.wire}", timeoutMs)) {
            CallResult.NotSent -> return fail(step, "not_sent")
            CallResult.TimedOut -> return fail(step, "timeout")
            is CallResult.Reply -> result.item
        }
        val exception = reply.semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        return if (exception != null) fail(step, exception) else reply
    }

    private suspend fun ProducerScope<HuMenuEvent>.fail(step: MenuStep, reason: String): StreamItem? {
        ConnectionDiagLog.event("am", "failed", mapOf("step" to step.wire, "reason" to reason.take(120)))
        send(HuMenuEvent.Failed(clock(), step, reason))
        return null
    }
}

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
    return if (appId != null) appId == spec.appId else semantic["ident"] == spec.eventIdent
}