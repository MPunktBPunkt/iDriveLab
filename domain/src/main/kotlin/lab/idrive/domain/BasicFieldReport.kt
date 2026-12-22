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
    val category: String,
    val iconSha256: String,
    val resourceSha256: Map<String, String>,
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
