package lab.idrive.feature.rhmi.pidrive

/**
 * Separates operator intent from HU-observed state.
 * Reconnect or missing events ⇒ observed fields stay [UNKNOWN_SENTINEL].
 */
object PidriveHuUnknown {
    const val SENTINEL = "UNKNOWN"
}

enum class PidriveWirePhase {
    IDLE,
    REQUESTED,
    WIRE_SENT,
    RESPONSE,
    OBSERVED,
}

data class PidriveHuObservation(
    val requestedLogicalScreen: String? = null,
    val observedLogicalScreen: String? = PidriveHuUnknown.SENTINEL,
    /** Expected visible HU state after navigation (e.g. audio 24, custom actions 18). */
    val requestedVisibleHmiStateId: Int? = null,
    /** DESCRIPTION owner state of the list/model being written (e.g. list 570 → state 18). */
    val requestedOwningHmiStateId: Int? = null,
    /** Alias for [requestedVisibleHmiStateId] in older journals. */
    val requestedHmiStateId: Int? = null,
    val observedHmiStateId: Int? = null,
    val visible: String? = PidriveHuUnknown.SENTINEL,
    val lastWirePhase: PidriveWirePhase = PidriveWirePhase.IDLE,
    val lastResearchOpId: String? = null,
    val lastMissionId: String? = null,
    val humanNote: String? = null,
) {
    fun markRequested(
        opId: String,
        missionId: String?,
        screen: String?,
        visibleStateId: Int?,
        owningStateId: Int? = null,
    ) = copy(
        requestedLogicalScreen = screen,
        requestedVisibleHmiStateId = visibleStateId,
        requestedOwningHmiStateId = owningStateId,
        requestedHmiStateId = visibleStateId,
        lastResearchOpId = opId,
        lastMissionId = missionId,
        lastWirePhase = PidriveWirePhase.REQUESTED,
        observedLogicalScreen = PidriveHuUnknown.SENTINEL,
        visible = PidriveHuUnknown.SENTINEL,
    )

    fun markWireSent() = copy(lastWirePhase = PidriveWirePhase.WIRE_SENT)

    fun markResponse() = copy(lastWirePhase = PidriveWirePhase.RESPONSE)

    fun withObserved(screen: String?, stateId: Int?, visible: Boolean?) = copy(
        observedLogicalScreen = screen ?: PidriveHuUnknown.SENTINEL,
        observedHmiStateId = stateId,
        visible = visible?.toString() ?: PidriveHuUnknown.SENTINEL,
        lastWirePhase = PidriveWirePhase.OBSERVED,
    )

    fun resetObserved() = copy(
        observedLogicalScreen = PidriveHuUnknown.SENTINEL,
        observedHmiStateId = null,
        visible = PidriveHuUnknown.SENTINEL,
        lastWirePhase = PidriveWirePhase.IDLE,
    )
}