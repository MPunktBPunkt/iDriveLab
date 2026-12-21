package lab.idrive.feature.rhmi

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.etch.RhmiInstallation
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.runtime.CallResult
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.EtchSession

/**
 * Registers one Application Manager entry on the HU and reports presses on it.
 * When [rhmiDescription] is set, runs an RHMI bootstrap after AM registration (Stufe 2
 * experiment). AAIdrive bytes cannot be reused for another `applicationId` without a matching
 * SAS whitelist entry.
 */
class AmMenuClient(
    private val session: EtchSession,
    private val spec: AmAppSpec = AmAppSpec.BASIC,
    private val timeoutMs: Long = 8_000,
    private val clock: () -> Long = System::currentTimeMillis,
    private val encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    private val rhmiDescription: ByteArray? = null,
    private val rhmiMeta: RhmiMeta = RhmiMeta.BASIC,
    private val openRhmiOnPress: Boolean = true,
) {
    private var rhmi: RhmiInstallation? = null

    /** Runs the registration and keeps reporting until the link closes. */
    fun register(): Flow<HuMenuEvent> = channelFlow {
        val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
            session.incoming.collect { item -> forward(item) }
        }
        val registered = registerSteps()
        if (registered) ConnectionDiagLog.event("am", "registered", mapOf("app" to spec.appId))
        session.awaitClosed()
        monitor.cancel()
        send(HuMenuEvent.Closed(clock()))
    }

    private suspend fun ProducerScope<HuMenuEvent>.forward(item: StreamItem) {
        driveRhmi(item)
        if (!item.isHuMenuTraffic()) return
        val exception = item.semantic["exceptionText"]?.takeIf { it.isNotBlank() }
        send(HuMenuEvent.Incoming(clock(), item.name, item.logDetail(), exception))
        if (exception != null) {
            ConnectionDiagLog.event("am", "error", mapOf("wire" to item.name, "text" to exception.take(120)))
        }
        if (item.name == "am_onAppEvent" && item.isFor(spec)) {
            ConnectionDiagLog.event("am", "app_event", mapOf("app" to spec.appId))
            send(HuMenuEvent.Pressed(clock(), item.semantic["amEventDetail"].orEmpty()))
            respondRhmiOnPress()
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.driveRhmi(item: StreamItem) {
        val installation = rhmi ?: return
        if (!item.name.startsWith("rhmi_") && !item.name.startsWith("_result_rhmi_")) return
        val wasReady = installation.ready
        val hadFailure = installation.failure
        val outbound = installation.accept(item.name, item.semantic)
        if (outbound != null) {
            send(HuMenuEvent.RhmiStep(clock(), installation.operation))
            session.send(outbound)
        }
        installation.failure?.takeIf { it != hadFailure }?.let { reason ->
            ConnectionDiagLog.event("rhmi", "failed", mapOf("reason" to reason.take(120)))
            send(HuMenuEvent.RhmiFailed(clock(), reason))
        }
        if (!wasReady && installation.ready) {
            ConnectionDiagLog.event("rhmi", "ready", mapOf("app" to rhmiMeta.appId))
            send(HuMenuEvent.RhmiReady(clock()))
        }
    }

    private suspend fun ProducerScope<HuMenuEvent>.respondRhmiOnPress() {
        if (!openRhmiOnPress) return
        val installation = rhmi?.takeIf { it.ready } ?: return
        val handle = installation.handle ?: return
        for (frame in BasicRhmiMinimal.openOnMenuPress(session, handle, encoding)) {
            session.send(frame)
            send(HuMenuEvent.RhmiStep(clock(), "open_on_press"))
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

    private suspend fun ProducerScope<HuMenuEvent>.startRhmi() {
        val xml = rhmiDescription ?: return
        val installation = RhmiInstallation(
            mapOf(RhmiResourceType.DESCRIPTION to xml),
            encoding,
            { session.nextId() },
            rhmiMeta,
        )
        rhmi = installation
        ConnectionDiagLog.event("rhmi", "bootstrap", mapOf("app" to rhmiMeta.appId))
        send(HuMenuEvent.RhmiStarted(clock()))
        val frame = installation.start()
        send(HuMenuEvent.RhmiStep(clock(), installation.operation))
        session.send(frame)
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
    "result", "handle", "ident", "amAppId", "amEventDetail", "amEventCode",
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