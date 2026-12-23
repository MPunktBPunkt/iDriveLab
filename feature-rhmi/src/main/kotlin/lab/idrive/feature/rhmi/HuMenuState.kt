package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.RhmiResourceType

enum class MenuPhase { IDLE, REGISTERING, REGISTERED, FAILED }

/** Optional RHMI minimal bootstrap paired with the AM entry (Stufe 2 experiment). */
enum class RhmiExperimentPhase { OFF, BOOTSTRAPPING, READY, FAILED }

enum class MenuStep(val wire: String) {
    CREATE("am_create"),
    HANDLER("am_addAppEventHandler"),
    REGISTER("am_registerApp"),
}

/** One AM/RHMI message in the tab log. [detail] holds decoded fields, never payload bytes. */
data class HuLogLine(
    val atMs: Long,
    val outgoing: Boolean,
    val name: String,
    val detail: String = "",
)

/** Verbatim HU error text (`exceptionText`) or a local failure such as a timeout. */
data class HuError(
    val atMs: Long,
    val name: String,
    val text: String,
)

sealed interface HuMenuEvent {
    val atMs: Long

    data class Outgoing(override val atMs: Long, val step: MenuStep) : HuMenuEvent

    data class Incoming(
        override val atMs: Long,
        val name: String,
        val detail: String,
        val exceptionText: String?,
    ) : HuMenuEvent

    data class Handle(override val atMs: Long, val handle: Int) : HuMenuEvent

    data class Registered(override val atMs: Long) : HuMenuEvent

    /** [reason] is the HU text or `timeout` / `not_sent` / `no_handle`. */
    data class Failed(override val atMs: Long, val step: MenuStep, val reason: String) : HuMenuEvent

    data class Pressed(override val atMs: Long, val detail: String, val early: Boolean = false) : HuMenuEvent

    data class Closed(override val atMs: Long) : HuMenuEvent

    data class RhmiStarted(override val atMs: Long) : HuMenuEvent

    /** One outbound RHMI step (`operation` from [lab.idrive.protocol.etch.RhmiInstallation]). */
    data class RhmiStep(override val atMs: Long, val operation: String) : HuMenuEvent

    /**
     * [atMs] is wall time at completion. [elapsedMs] is monotonic, starting before the write.
     * Bootstrap ends at the matching reply (check flag, OK, HU_EXCEPTION or NO_HANDLE),
     * TIMEOUT, NOT_SENT or CLOSED. Runtime operations measure the write alone (SENT/NOT_SENT).
     */
    data class RhmiMeasurement(
        override val atMs: Long,
        val operation: String,
        val elapsedMs: Long,
        val outcome: String,
        val resource: RhmiResourceType? = null,
    ) : HuMenuEvent {
        val isSendOnly: Boolean
            get() = operation == "rhmi_triggerEvent" || operation == "rhmi_setData" || operation == "rhmi_ackActionEvent"
    }

    data class RhmiReady(override val atMs: Long) : HuMenuEvent

    data class RhmiFailed(override val atMs: Long, val reason: String) : HuMenuEvent

    data class RhmiHandle(override val atMs: Long, val handle: Int) : HuMenuEvent

    /** After `_result_rhmi_checkResource`; [detail] includes `result=` when present. */
    data class RhmiResourceCheck(
        override val atMs: Long,
        val type: RhmiResourceType,
        val outcome: RhmiCheckOutcome,
        val detail: String,
    ) : HuMenuEvent

    data class ProfileSelected(override val atMs: Long, val profileId: String, val title: String) : HuMenuEvent

    /** Outcome of `_result_rhmi_setResource`. [elapsedMs] is send-to-reply, not a cause. */
    data class RhmiSetResult(
        override val atMs: Long,
        val elapsedMs: Long,
        val exceptionText: String?,
        val outcome: String = if (exceptionText.isNullOrBlank()) "OK" else "HU_EXCEPTION",
    ) : HuMenuEvent
}

data class HuMenuState(
    val phase: MenuPhase = MenuPhase.IDLE,
    val step: MenuStep? = null,
    val amHandle: Int? = null,
    val failure: String? = null,
    val pressCount: Int = 0,
    val lastPressAtMs: Long? = null,
    val sessionLost: Boolean = false,
    val log: List<HuLogLine> = emptyList(),
    val errors: List<HuError> = emptyList(),
    val rhmiPhase: RhmiExperimentPhase = RhmiExperimentPhase.OFF,
    val rhmiFailure: String? = null,
    val rhmiHandle: Int? = null,
    val menuProfileId: String? = null,
    val menuProfileTitle: String? = null,
    val lastRhmiResourceCheck: String? = null,
    val lastSetResourceElapsedMs: Long? = null,
    val lastSetResourceOutcome: String? = null,
    /** Complete bootstrap followed by up to [LOG_SIZE] recent runtime writes, retained on close. */
    val measurements: List<HuMenuEvent.RhmiMeasurement> = emptyList(),
    val earlyPress: Boolean = false,
) {
    fun clearedLog(): HuMenuState = copy(log = emptyList(), errors = emptyList())

    companion object {
        const val LOG_SIZE = 80
        const val ERROR_SIZE = 20
    }
}

fun HuMenuState.withEvent(event: HuMenuEvent): HuMenuState = when (event) {
    is HuMenuEvent.Outgoing -> copy(
        phase = MenuPhase.REGISTERING,
        step = event.step,
        failure = null,
        sessionLost = false,
        earlyPress = event.step != MenuStep.CREATE && earlyPress,
        measurements = if (event.step == MenuStep.CREATE) emptyList() else measurements,
        log = log.appendBounded(HuLogLine(event.atMs, outgoing = true, name = event.step.wire), HuMenuState.LOG_SIZE),
    )
    is HuMenuEvent.Incoming -> withIncoming(event)
    is HuMenuEvent.Handle -> copy(amHandle = event.handle)
    is HuMenuEvent.Registered -> copy(phase = MenuPhase.REGISTERED, step = null)
    is HuMenuEvent.Failed -> copy(
        phase = MenuPhase.FAILED,
        failure = event.reason,
        // A rejected reference registration can fail before the first Outgoing event.
        measurements = if (event.step == MenuStep.CREATE) emptyList() else measurements,
        errors = if (errors.lastOrNull()?.text == event.reason) {
            errors
        } else {
            errors.appendBounded(HuError(event.atMs, event.step.wire, event.reason), HuMenuState.ERROR_SIZE)
        },
    )
    is HuMenuEvent.Pressed -> copy(
        pressCount = pressCount + 1,
        lastPressAtMs = event.atMs,
        earlyPress = event.early || rhmiPhase == RhmiExperimentPhase.BOOTSTRAPPING,
    )
    is HuMenuEvent.Closed -> copy(
        phase = MenuPhase.IDLE,
        step = null,
        amHandle = null,
        sessionLost = phase != MenuPhase.IDLE,
        rhmiPhase = RhmiExperimentPhase.OFF,
        rhmiFailure = null,
        rhmiHandle = null,
        lastRhmiResourceCheck = null,
        lastSetResourceElapsedMs = null,
        lastSetResourceOutcome = null,
    )
    is HuMenuEvent.RhmiStarted -> copy(
        rhmiPhase = RhmiExperimentPhase.BOOTSTRAPPING,
        rhmiFailure = null,
        rhmiHandle = null,
        lastRhmiResourceCheck = null,
        lastSetResourceElapsedMs = null,
        lastSetResourceOutcome = null,
        measurements = emptyList(),
    )
    is HuMenuEvent.RhmiMeasurement -> copy(
        lastSetResourceElapsedMs = if (event.operation == "rhmi_setResource") event.elapsedMs else lastSetResourceElapsedMs,
        lastSetResourceOutcome = if (event.operation == "rhmi_setResource") event.outcome else lastSetResourceOutcome,
        measurements = if (event.isSendOnly) {
            val bootstrap = measurements.takeWhile { !it.isSendOnly }
            bootstrap + measurements.drop(bootstrap.size).appendBounded(event, HuMenuState.LOG_SIZE)
        } else {
            measurements + event
        },
    )
    is HuMenuEvent.RhmiStep -> copy(
        log = log.appendBounded(
            HuLogLine(event.atMs, outgoing = true, name = event.operation),
            HuMenuState.LOG_SIZE,
        ),
    )
    is HuMenuEvent.RhmiReady -> copy(rhmiPhase = RhmiExperimentPhase.READY, rhmiFailure = null)
    is HuMenuEvent.RhmiFailed -> copy(
        rhmiPhase = RhmiExperimentPhase.FAILED,
        rhmiFailure = event.reason,
        errors = errors.appendBounded(HuError(event.atMs, "rhmi", event.reason), HuMenuState.ERROR_SIZE),
    )
    is HuMenuEvent.ProfileSelected -> copy(
        menuProfileId = event.profileId,
        menuProfileTitle = event.title,
        earlyPress = false,
        measurements = emptyList(),
    )
    is HuMenuEvent.RhmiSetResult -> copy(
        lastSetResourceElapsedMs = event.elapsedMs,
        lastSetResourceOutcome = event.outcome,
    )
    is HuMenuEvent.RhmiHandle -> copy(rhmiHandle = event.handle)
    is HuMenuEvent.RhmiResourceCheck -> {
        val label = "${event.type.name} ${event.outcome.name.lowercase()}" +
            (event.detail.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
        copy(
            lastRhmiResourceCheck = label,
            log = log.appendBounded(
                HuLogLine(event.atMs, outgoing = false, name = "rhmi_checkResource", detail = label),
                HuMenuState.LOG_SIZE,
            ),
        )
    }
}

fun HuMenuState.withProfile(profile: RhmiMenuProfile): HuMenuState = copy(
    menuProfileId = profile.id,
    menuProfileTitle = profile.title,
)

private fun HuMenuState.withIncoming(event: HuMenuEvent.Incoming): HuMenuState {
    val line = HuLogLine(event.atMs, outgoing = false, name = event.name, detail = event.detail)
    val text = event.exceptionText
    return copy(
        log = log.appendBounded(line, HuMenuState.LOG_SIZE),
        errors = if (text.isNullOrBlank()) {
            errors
        } else {
            errors.appendBounded(HuError(event.atMs, event.name, text), HuMenuState.ERROR_SIZE)
        },
    )
}

private fun <T> List<T>.appendBounded(item: T, size: Int): List<T> = (this + item).takeLast(size)
