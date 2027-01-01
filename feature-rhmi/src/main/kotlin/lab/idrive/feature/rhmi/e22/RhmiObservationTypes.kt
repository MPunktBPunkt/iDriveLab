package lab.idrive.feature.rhmi.e22

/** Evidence tier for correlated observation — not the same as capability MEASURED on F20. */
enum class RhmiObservationConfidence {
    WIRE_OBSERVED,
    APP_SENT,
    DESCRIPTION_FACT,
    HUMAN_OBSERVATION,
    INFERENCE,
    UNKNOWN,
}

enum class RhmiObservationSource {
    RHMI_EVENT,
    RHMI_ACTION,
    RHMI_WIRE_TX,
    RHMI_WIRE_RX,
    SESSION,
    DEBUG_RPC,
    DESCRIPTION,
    HUMAN,
    RESEARCH_COMMAND,
}

enum class RhmiConnectionObservation {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RHMI_REGISTERED,
    READY,
    ERROR,
}

enum class RhmiHuStateObservation {
    UNKNOWN,
}

enum class RhmiVisibilityObservation {
    UNKNOWN,
    VISIBLE,
    NOT_VISIBLE,
}

enum class RhmiInteractionObservation {
    IDLE,
    ACTION_RECEIVED,
    LIST_SELECTION,
    FOCUS_REQUESTED,
    TARGET_STATE_PENDING,
    TARGET_DATA_SET,
    WAITING_FOR_ACK,
    ACK_SENT,
    ACK_OBSERVED,
    ERROR,
}

data class ObservedRhmiHuState(
    val stateId: Int?,
    val label: String,
    val source: RhmiObservationSource,
    val confidence: RhmiObservationConfidence,
    val timestampMs: Long,
)

data class RhmiStateTransition(
    val timestampMs: Long,
    val source: RhmiObservationSource,
    val kind: String,
    val stateBefore: Int?,
    val stateAfter: Int?,
    val visible: RhmiVisibilityObservation?,
    val confidence: RhmiObservationConfidence,
    val eventId: Int? = null,
    val actionId: Int? = null,
    val targetModelId: Int? = null,
    val targetStateId: Int? = null,
    val detail: String? = null,
)

data class RhmiEventRecord(
    val timestampMs: Long,
    val eventId: Int,
    val eventType: String,
    val parameters: Map<String, String>,
    val observedHuState: Int?,
    val visibleState: RhmiVisibilityObservation,
    val source: RhmiObservationSource,
    val confidence: RhmiObservationConfidence,
    val descriptionMapping: String? = null,
)

data class RhmiActionRecord(
    val timestampMs: Long,
    val actionId: Int,
    val observedStateId: Int?,
    val listIndex: Int? = null,
    val listModelId: Int? = null,
    val descriptionTargetState: Int? = null,
    val descriptionTargetModel: Int? = null,
    val confidence: RhmiObservationConfidence = RhmiObservationConfidence.WIRE_OBSERVED,
)

data class RhmiAckRecord(
    val timestampMs: Long,
    val actionId: Int,
    val targetModelId: Int?,
    val targetStateId: Int?,
    val targetDataSet: Boolean,
    val ackSent: Boolean,
    val confidence: RhmiObservationConfidence,
)

data class RhmiMultimediaObservation(
    val titleModel: Int? = null,
    val artistModel: Int? = null,
    val path: String? = null,
    val lastEventId: Int? = null,
    val timestampMs: Long? = null,
)

data class RhmiInstrumentClusterObservation(
    val pathA: RhmiMultimediaObservation? = null,
    val pathB: RhmiMultimediaObservation? = null,
    val playlistEntIc535: String? = null,
    val detailsEntIc534: String? = null,
)

data class RhmiRequestedState(
    val stateId: Int,
    val timestampMs: Long,
    val source: RhmiObservationSource,
)

data class ObservedRhmiSnapshot(
    val profileId: String?,
    val connectionState: RhmiConnectionObservation,
    val observedHuState: ObservedRhmiHuState,
    val descriptionOnlyStateForModel: Pair<Int, Int>?,
    val visibility: RhmiVisibilityObservation,
    /** Event 11 / VISIBLE confirmed for [focusVisibleConfirmedStateId] after [beginFocusVisibleWait]. */
    val focusVisiblePendingStateId: Int? = null,
    val focusVisibleConfirmedStateId: Int? = null,
    val interaction: RhmiInteractionObservation,
    val requestedHuState: RhmiRequestedState?,
    val lastEvent: RhmiEventRecord?,
    val lastAction: RhmiActionRecord?,
    val lastAck: RhmiAckRecord?,
    val lastListIndex: Int?,
    val lastListModelId: Int?,
    val statusbarTextModel: Int? = Id5DescriptionCatalog.STATUSBAR_TEXT_MODEL,
    val lastStatusbarNote: String? = null,
    val multimedia: RhmiMultimediaObservation? = null,
    val instrumentCluster: RhmiInstrumentClusterObservation = RhmiInstrumentClusterObservation(),
    val transitions: List<RhmiStateTransition>,
    val events: List<RhmiEventRecord>,
)