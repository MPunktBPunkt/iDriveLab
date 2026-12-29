package lab.idrive.feature.rhmi.pidrive

import lab.idrive.protocol.stream.StreamItem

enum class PidriveAckPhase {
    ACTION_RECEIVED,
    TARGET_RESOLVED,
    TARGET_DATA_SENT,
    ACK_SENT,
    ACK_ACCEPTED_UNKNOWN,
    TARGET_VISIBLE_UNKNOWN,
}

enum class PidriveJournalKind {
    COMMAND_REQUESTED,
    WIRE_TX,
    WIRE_RX,
    RHMI_EVENT,
    OBSERVATION,
    OPERATOR_RESPONSE,
    ERROR,
    RECONNECT,
}

data class PidriveJournalEntry(
    val kind: PidriveJournalKind,
    val timestampMs: Long = System.currentTimeMillis(),
    val missionId: String? = null,
    val experimentId: String? = null,
    val stepId: String? = null,
    val command: String? = null,
    val arguments: Map<String, String> = emptyMap(),
    val result: String? = null,
    val wireStatus: String? = null,
    val evidenceTier: PidriveEvidenceTier = PidriveEvidenceTier.UNKNOWN,
    val requestedState: String? = null,
    val observedState: String? = null,
    val visibility: String? = null,
    val actionId: Int? = null,
    val listIndex: Int? = null,
    val ackStatus: String? = null,
)

/** In-memory research journal — export via Feld-Assistent `LOCAL` trace lines. */
object PidriveResearchJournal {
    private const val CAP = 400
    private val entries = ArrayDeque<PidriveJournalEntry>()

    val snapshot: List<PidriveJournalEntry> get() = entries.toList()

    fun clear() {
        entries.clear()
    }

    fun record(entry: PidriveJournalEntry) {
        synchronized(entries) {
            entries.addLast(entry)
            while (entries.size > CAP) entries.removeFirst()
        }
    }

    fun commandRequested(
        missionId: String?,
        experimentId: String?,
        command: String,
        args: Map<String, String> = emptyMap(),
        requestedState: String? = null,
    ) = record(
        PidriveJournalEntry(
            kind = PidriveJournalKind.COMMAND_REQUESTED,
            missionId = missionId,
            experimentId = experimentId,
            command = command,
            arguments = args,
            requestedState = requestedState,
        ),
    )

    fun wireTx(
        missionId: String?,
        command: String,
        ok: Boolean,
        detail: Map<String, String> = emptyMap(),
    ) = record(
        PidriveJournalEntry(
            kind = PidriveJournalKind.WIRE_TX,
            missionId = missionId,
            command = command,
            wireStatus = if (ok) "WIRE_SENT" else "NOT_SENT",
            result = detail.entries.joinToString(" ") { "${it.key}=${it.value}" }.take(200),
        ),
    )

    fun rhmiEvent(item: StreamItem, missionId: String?) {
        val eventId = item.semantic["eventId"]
        record(
            PidriveJournalEntry(
                kind = PidriveJournalKind.RHMI_EVENT,
                missionId = missionId,
                command = item.name,
                arguments = item.semantic.mapValues { it.value }.filterKeys {
                    it in setOf("eventId", "state", "actionId", "visible", "hmiEventDetail", "text")
                },
                observedState = item.semantic["state"],
                visibility = item.semantic["visible"],
                actionId = item.semantic["actionId"]?.toIntOrNull(),
            ),
        )
    }

    fun operatorResponse(observation: PidriveHumanObservation, comment: String?, missionId: String?) = record(
        PidriveJournalEntry(
            kind = PidriveJournalKind.OPERATOR_RESPONSE,
            missionId = missionId,
            result = observation.name,
            arguments = if (comment.isNullOrBlank()) emptyMap() else mapOf("comment" to comment.take(500)),
            evidenceTier = PidriveEvidenceTier.UNKNOWN,
        ),
    )

    fun ackPhase(
        phase: PidriveAckPhase,
        missionId: String?,
        actionId: Int? = null,
        detail: String? = null,
    ) = record(
        PidriveJournalEntry(
            kind = PidriveJournalKind.OBSERVATION,
            missionId = missionId,
            command = phase.name,
            ackStatus = phase.name,
            actionId = actionId,
            result = detail,
        ),
    )

    fun stateTransition(
        missionId: String?,
        kind: String,
        requestedState: String?,
        observedBefore: String?,
        observedAfter: String?,
        visibility: String? = null,
        confidence: String = "APP_SENT",
    ) = record(
        PidriveJournalEntry(
            kind = PidriveJournalKind.OBSERVATION,
            missionId = missionId,
            command = kind,
            requestedState = requestedState,
            arguments = buildMap {
                put("observed_before", observedBefore ?: PidriveHuUnknown.SENTINEL)
                put("observed_after", observedAfter ?: PidriveHuUnknown.SENTINEL)
                put("confidence", confidence)
            },
            observedState = observedAfter,
            visibility = visibility,
        ),
    )

    fun reconnect(missionId: String? = null) = record(
        PidriveJournalEntry(
            kind = PidriveJournalKind.RECONNECT,
            missionId = missionId,
            observedState = PidriveHuUnknown.SENTINEL,
            visibility = PidriveHuUnknown.SENTINEL,
        ),
    )

    fun traceLines(): List<String> = snapshot.takeLast(40).map { row ->
        buildString {
            append(row.kind.name)
            row.missionId?.let { append(" mission=").append(it) }
            row.command?.let { append(" cmd=").append(it) }
            row.wireStatus?.let { append(" wire=").append(it) }
            row.result?.let { append(" ").append(it) }
        }
    }
}