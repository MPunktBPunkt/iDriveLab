package lab.idrive.domain

import kotlinx.serialization.Serializable

/** Operator-selected launch mode, not an assertion about the identity of the peer. */
@Serializable
data class BasicFieldReport(
    val runs: List<BasicFieldRun>,
    val schema: String = "idrive.basic.field-runs.v1",
    val exportedAtMs: Long? = null,
)

@Serializable
data class BasicFieldRun(
    val number: Long,
    val startedAtMs: Long,
    val version: String,
    val launch: String,
    val profile: String,
    /** Provenance: E22_FIELD, BASIC_LAB, DEFAULT — absent in older exports. */
    val referencePolicy: String? = null,
    val category: String,
    val amAppId: String? = null,
    val amEventIdent: String? = null,
    val rhmiEventIdent: String? = null,
    val iconSha256: String,
    val resourceSha256: Map<String, String>,
    /** Byte length per wire type actually registered (upload evidence, not cache). */
    val resourceBytes: Map<String, Int> = emptyMap(),
    val sasAppAsset: String? = null,
    val rhmiMetaAppId: String? = null,
    val focusEventId: Int?,
    val stateId: Int?,
    val labelModelId: Int?,
    val endedAtMs: Long? = null,
    val amPhase: String = "IDLE",
    val amHandle: Int? = null,
    val rhmiPhase: String = "OFF",
    val rhmiHandle: Int? = null,
    val failure: String? = null,
    val presses: Int = 0,
    val steps: List<BasicFieldStep> = emptyList(),
    val events: List<String> = emptyList(),
    val errors: List<BasicFieldError> = emptyList(),
    /** Absence means unobserved, not false. */
    val observations: Map<String, Boolean> = emptyMap(),
    val comment: String = "",
    val endReason: String? = null,
    val timeline: List<BasicFieldEvent> = emptyList(),
    val droppedEvents: Int = 0,
    val analysis: BasicFieldAnalysis? = null,
    /** How this mode was selected; older reports do not distinguish launch paths. */
    val launchSource: String? = null,
)

/** TX = attempted write, RX = decoder observation, LOCAL = outcome or lifecycle. Never contains a frame. */
@Serializable
data class BasicFieldEvent(
    val atMs: Long,
    val direction: String,
    val operation: String,
    val fields: Map<String, String> = emptyMap(),
    val requestId: Long? = null,
    val messageId: Long? = null,
    val inReplyTo: Long? = null,
    val correlation: String? = null,
    val elapsedMs: Long? = null,
    val sequence: Long = 0,
    val offsetMs: Long = 0,
)

@Serializable
data class BasicFieldAnalysis(
    val lastStep: String?,
    val missingReplies: List<String>,
    val pendingReplies: List<String>,
    val unconfirmedWrites: Map<String, Int>,
    val unknownMessages: Int,
    val decoderFaults: Int,
    val interaction: BasicFieldInteraction? = null,
    /**
     * RX markers for handler registration, e.g. `_result_rhmi_addActionEventHandler` → `VOID_ACCEPT_28B`
     * vs `HU_EXCEPTION_80B` (F20 #31/#33).
     */
    val handlerReplyMarkers: Map<String, String> = emptyMap(),
)

/** Latest focus and refresh within this run only. A missing HU reply is never success. */
@Serializable
data class BasicFieldInteraction(
    val focusRequestId: Long? = null,
    val focusSent: Boolean = false,
    val focusReply: String? = null,
    val actionSequence: Long? = null,
    val actionId: Int? = null,
    val handle: Int? = null,
    val ackRequestId: Long? = null,
    val ackSent: Boolean = false,
    val ackReply: String? = null,
)

@Serializable
data class BasicFieldError(
    val atMs: Long,
    val operation: String,
    val text: String,
)

@Serializable
data class BasicFieldStep(
    val atMs: Long,
    val operation: String,
    val resource: String?,
    val outcome: String,
    val elapsedMs: Long,
    val sendOnly: Boolean,
)
