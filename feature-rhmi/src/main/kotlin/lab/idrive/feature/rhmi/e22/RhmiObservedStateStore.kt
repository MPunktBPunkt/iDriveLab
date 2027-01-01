package lab.idrive.feature.rhmi.e22

import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.protocol.stream.StreamItem

/**
 * Observed RHMI state — reconstructs HU/session evidence; does not simulate the HU state machine.
 */
class RhmiObservedStateStore(
    private val maxJournal: Int = 120,
) {
  private var profileId: String? = null
    private var connection = RhmiConnectionObservation.DISCONNECTED
    private var huState = ObservedRhmiHuState(
        stateId = null,
        label = "UNKNOWN",
        source = RhmiObservationSource.SESSION,
        confidence = RhmiObservationConfidence.UNKNOWN,
        timestampMs = 0L,
    )
    private var visibility = RhmiVisibilityObservation.UNKNOWN
    private val visibleByState = mutableMapOf<Int, Boolean>()
    private val focusedByState = mutableMapOf<Int, Boolean>()
    private val focusStack = ArrayDeque<Int>()
    private var lastBecameVisibleStateId: Int? = null
    private var focusVisiblePendingStateId: Int? = null
    private var focusVisibleConfirmedStateId: Int? = null
    private var interaction = RhmiInteractionObservation.IDLE
    private var requestedState: RhmiRequestedState? = null
    private var lastEvent: RhmiEventRecord? = null
    private var lastAction: RhmiActionRecord? = null
    private var lastAck: RhmiAckRecord? = null
    private var lastListIndex: Int? = null
    private var lastListModelId: Int? = null
    private var lastStatusbarNote: String? = null
    private var multimedia: RhmiMultimediaObservation? = null
    private var ic = RhmiInstrumentClusterObservation()
    private val transitions = ArrayDeque<RhmiStateTransition>()
    private val events = ArrayDeque<RhmiEventRecord>()

    fun reset(profile: String?, timestampMs: Long = System.currentTimeMillis()) {
        profileId = profile
        connection = RhmiConnectionObservation.DISCONNECTED
        huState = unknownHuState(timestampMs)
        visibility = RhmiVisibilityObservation.UNKNOWN
        visibleByState.clear()
        focusedByState.clear()
        focusStack.clear()
        lastBecameVisibleStateId = null
        focusVisiblePendingStateId = null
        focusVisibleConfirmedStateId = null
        interaction = RhmiInteractionObservation.IDLE
        requestedState = null
        lastEvent = null
        lastAction = null
        lastAck = null
        lastListIndex = null
        lastListModelId = null
        lastStatusbarNote = null
        multimedia = null
        ic = RhmiInstrumentClusterObservation()
        transitions.clear()
        events.clear()
    }

    fun onDisconnected(timestampMs: Long = System.currentTimeMillis()) {
        val before = huState.stateId
        connection = RhmiConnectionObservation.DISCONNECTED
        huState = unknownHuState(timestampMs)
        visibility = RhmiVisibilityObservation.UNKNOWN
        interaction = RhmiInteractionObservation.IDLE
        requestedState = null
        if (before != null) {
            journalTransition(
                timestampMs,
                RhmiObservationSource.SESSION,
                "DISCONNECT",
                before,
                null,
                null,
                RhmiObservationConfidence.WIRE_OBSERVED,
            )
        }
    }

    fun ingestMenuEvent(event: HuMenuEvent) {
        val ts = event.atMs
        when (event) {
            is HuMenuEvent.Outgoing -> if (event.step == lab.idrive.feature.rhmi.MenuStep.CREATE) {
                connection = RhmiConnectionObservation.CONNECTING
            }
            is HuMenuEvent.Registered -> connection = RhmiConnectionObservation.CONNECTED
            is HuMenuEvent.RhmiStarted -> connection = RhmiConnectionObservation.RHMI_REGISTERED
            is HuMenuEvent.RhmiReady -> {
                connection = RhmiConnectionObservation.READY
                // READY ≠ visible HU state
            }
            is HuMenuEvent.RhmiFailed -> {
                connection = RhmiConnectionObservation.ERROR
                interaction = RhmiInteractionObservation.ERROR
            }
            is HuMenuEvent.Closed -> onDisconnected(ts)
            is HuMenuEvent.RhmiStep -> when (event.operation) {
                "rhmi_ackActionEvent" -> {
                    interaction = RhmiInteractionObservation.ACK_SENT
                }
                "rhmi_setState" -> { /* request handled separately */ }
            }
            is HuMenuEvent.Incoming -> ingestWireItem(event.name, event.detail, ts, wire = false)
            else -> Unit
        }
    }

    fun ingestWireItem(
        name: String,
        detail: String,
        timestampMs: Long,
        semantic: Map<String, String> = detailFields(detail),
        wire: Boolean = true,
    ) {
        when (name) {
            "rhmi_onActionEvent" -> {
                val actionId = semantic["actionId"]?.toIntOrNull() ?: return
                val listIndex = semantic["listIndex"]?.toIntOrNull()
                    ?: semantic["param1"]?.toIntOrNull()
                val listModel = semantic["listModelId"]?.toIntOrNull()
                    ?: semantic["modelId"]?.toIntOrNull()
                lastAction = RhmiActionRecord(
                    timestampMs = timestampMs,
                    actionId = actionId,
                    observedStateId = huState.stateId,
                    listIndex = listIndex,
                    listModelId = listModel,
                )
                if (listIndex != null) {
                    lastListIndex = listIndex
                    lastListModelId = listModel
                    interaction = RhmiInteractionObservation.LIST_SELECTION
                } else {
                    interaction = RhmiInteractionObservation.ACTION_RECEIVED
                }
                journalTransition(
                    timestampMs,
                    RhmiObservationSource.RHMI_EVENT,
                    "ACTION_RECEIVED",
                    huState.stateId,
                    huState.stateId,
                    visibility,
                    RhmiObservationConfidence.WIRE_OBSERVED,
                    actionId = actionId,
                    detail = buildString {
                        append("actionId=$actionId")
                        listIndex?.let { append(" listIndex=$it") }
                    },
                )
            }
            "rhmi_onHmiEvent" -> {
                semantic["eventId"]?.toIntOrNull()?.let { eventId ->
                    ingestHmiEvent(eventId, semantic, detail, timestampMs)
                }
            }
        }
    }

    fun ingestStreamItem(item: StreamItem, timestampMs: Long = System.currentTimeMillis()) {
        if (!item.name.startsWith("rhmi_on")) return
        val detail = item.semantic.entries.joinToString("  ") { "${it.key}=${it.value}" }.take(240)
        ingestWireItem(item.name, detail, timestampMs, item.semantic)
    }

    private fun ingestHmiEvent(
        eventId: Int,
        semantic: Map<String, String>,
        detail: String,
        timestampMs: Long,
    ) {
        val desc = Id5DescriptionCatalog.eventDescription(eventId)
        val type = Id5DescriptionCatalog.classifyEventType(eventId)
        val params = semantic.filterKeys { it in setOf("eventId", "state", "text", "hmiEventDetail", "visible") }
        val record = RhmiEventRecord(
            timestampMs = timestampMs,
            eventId = eventId,
            eventType = type,
            parameters = params,
            observedHuState = huState.stateId,
            visibleState = visibility,
            source = RhmiObservationSource.RHMI_EVENT,
            confidence = RhmiObservationConfidence.WIRE_OBSERVED,
            descriptionMapping = desc,
        )
        lastEvent = record
        pushEvent(record)
        when (eventId) {
            7 -> {
                multimedia = RhmiMultimediaObservation(
                    titleModel = Id5DescriptionCatalog.MultimediaInfo.TITLE,
                    artistModel = Id5DescriptionCatalog.MultimediaInfo.ARTIST,
                    path = "IC-B/MultimediaInfo",
                    lastEventId = 7,
                    timestampMs = timestampMs,
                )
            }
            8 -> {
                lastStatusbarNote = semantic["text"] ?: semantic["hmiEventDetail"]
                multimedia = null
            }
            11 -> {
                val visible = parseVisible(semantic, detail)
                if (visible != null) {
                    val eventState = Id5DescriptionCatalog.resolveObservedStateId(
                        semantic["componentId"]?.toIntOrNull(),
                        semantic["state"]?.toIntOrNull(),
                    )
                    if (eventState != null) {
                        visibleByState[eventState] = visible
                        if (visible) {
                            lastBecameVisibleStateId = eventState
                            observeHuState(
                                eventState,
                                RhmiObservationSource.RHMI_EVENT,
                                RhmiObservationConfidence.WIRE_OBSERVED,
                                timestampMs,
                                eventId = 11,
                            )
                            visibility = RhmiVisibilityObservation.VISIBLE
                            if (focusVisiblePendingStateId == eventState) {
                                focusVisibleConfirmedStateId = eventState
                            }
                        } else {
                            recomputeObservedState(timestampMs, eventId = 11)
                        }
                    } else {
                        visibility = if (visible) {
                            RhmiVisibilityObservation.VISIBLE
                        } else {
                            RhmiVisibilityObservation.NOT_VISIBLE
                        }
                    }
                    journalTransition(
                        timestampMs,
                        RhmiObservationSource.RHMI_EVENT,
                        "VISIBLE",
                        huState.stateId,
                        huState.stateId,
                        visibility,
                        RhmiObservationConfidence.WIRE_OBSERVED,
                        eventId = 11,
                        detail = eventState?.let { "state=$it visible=$visible" },
                    )
                }
            }
            1 -> ingestFocusEvent(semantic, detail, timestampMs)
            5 -> {
                journalTransition(
                    timestampMs,
                    RhmiObservationSource.RHMI_EVENT,
                    "POPUP_EVENT",
                    huState.stateId,
                    null,
                    visibility,
                    RhmiObservationConfidence.WIRE_OBSERVED,
                    eventId = eventId,
                    detail = desc,
                )
            }
            2, 3 -> {
                journalTransition(
                    timestampMs,
                    RhmiObservationSource.RHMI_EVENT,
                    if (eventId == 2) "LINK_ACTION_NAVIGATE" else "LINK_ACTION_CALL",
                    huState.stateId,
                    huState.stateId,
                    visibility,
                    RhmiObservationConfidence.WIRE_OBSERVED,
                    eventId = eventId,
                    detail = "STRUCTURAL_ONLY",
                )
            }
            6 -> {
                // triggerEvent(6) focus — not the same as rhmi_onHmiEvent eventId 1 (F20 focus).
                journalTransition(
                    timestampMs,
                    RhmiObservationSource.RHMI_EVENT,
                    "LEGACY_FOCUS_EVENT_6",
                    huState.stateId,
                    huState.stateId,
                    visibility,
                    RhmiObservationConfidence.UNKNOWN,
                    eventId = 6,
                    detail = "ignored_for_observed_state",
                )
            }
        }
        if (eventId in Id5DescriptionCatalog.structuralLinkActionEventIds) {
            // never promote to product capability
        }
    }

    fun beginFocusVisibleWait(stateId: Int, timestampMs: Long = System.currentTimeMillis()) {
        focusVisiblePendingStateId = stateId
        focusVisibleConfirmedStateId = null
        if (huState.stateId == stateId && visibility == RhmiVisibilityObservation.VISIBLE) {
            focusVisibleConfirmedStateId = stateId
        }
        journalTransition(
            timestampMs,
            RhmiObservationSource.DEBUG_RPC,
            "FOCUS_VISIBLE_ARM",
            huState.stateId,
            huState.stateId,
            visibility,
            RhmiObservationConfidence.APP_SENT,
            targetStateId = stateId,
            detail = "pendingVisible=$stateId",
        )
    }

    fun isFocusVisibleConfirmed(stateId: Int): Boolean =
        focusVisibleConfirmedStateId == stateId

    fun noteDebugSetStateRequest(stateId: Int, timestampMs: Long = System.currentTimeMillis()) {
        requestedState = RhmiRequestedState(stateId, timestampMs, RhmiObservationSource.DEBUG_RPC)
        interaction = RhmiInteractionObservation.TARGET_STATE_PENDING
        journalTransition(
            timestampMs,
            RhmiObservationSource.DEBUG_RPC,
            "SETSTATE_REQUEST",
            huState.stateId,
            huState.stateId,
            visibility,
            RhmiObservationConfidence.APP_SENT,
            targetStateId = stateId,
            detail = "requestedState=$stateId observed unchanged",
        )
    }

    fun noteDebugSetPropertyRequest(
        componentId: Int,
        propertyId: Int,
        value: String,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        journalTransition(
            timestampMs,
            RhmiObservationSource.DEBUG_RPC,
            "SET_PROPERTY_REQUEST",
            huState.stateId,
            huState.stateId,
            visibility,
            RhmiObservationConfidence.APP_SENT,
            detail = "component=$componentId property=$propertyId value=${value.take(40)}",
        )
    }

    fun noteAckLifecycle(
        actionId: Int,
        targetModelId: Int?,
        targetStateId: Int?,
        targetDataSet: Boolean,
        ackSent: Boolean,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (targetModelId != null && targetStateId != null) {
            journalTransition(
                timestampMs,
                RhmiObservationSource.DEBUG_RPC,
                "TARGET_RESOLVED",
                huState.stateId,
                huState.stateId,
                visibility,
                RhmiObservationConfidence.APP_SENT,
                actionId = actionId,
                targetModelId = targetModelId,
                targetStateId = targetStateId,
            )
        }
        if (targetDataSet) {
            journalTransition(
                timestampMs,
                RhmiObservationSource.DEBUG_RPC,
                "TARGET_DATA_SENT",
                huState.stateId,
                huState.stateId,
                visibility,
                RhmiObservationConfidence.APP_SENT,
                actionId = actionId,
                targetModelId = targetModelId,
                targetStateId = targetStateId,
            )
            interaction = RhmiInteractionObservation.TARGET_DATA_SET
        }
        lastAck = RhmiAckRecord(
            timestampMs = timestampMs,
            actionId = actionId,
            targetModelId = targetModelId,
            targetStateId = targetStateId,
            targetDataSet = targetDataSet,
            ackSent = ackSent,
            confidence = if (ackSent) RhmiObservationConfidence.APP_SENT else RhmiObservationConfidence.UNKNOWN,
        )
        if (ackSent) {
            journalTransition(
                timestampMs,
                RhmiObservationSource.DEBUG_RPC,
                "ACK_SENT",
                huState.stateId,
                huState.stateId,
                visibility,
                RhmiObservationConfidence.APP_SENT,
                actionId = actionId,
            )
            journalTransition(
                timestampMs,
                RhmiObservationSource.DEBUG_RPC,
                "ACK_ACCEPTED_UNKNOWN",
                huState.stateId,
                huState.stateId,
                visibility,
                RhmiObservationConfidence.UNKNOWN,
                actionId = actionId,
                detail = "TARGET_VISIBLE_UNKNOWN",
            )
            interaction = RhmiInteractionObservation.ACK_SENT
        } else {
            interaction = RhmiInteractionObservation.WAITING_FOR_ACK
        }
    }

    fun noteIcPathA(timestampMs: Long = System.currentTimeMillis()) {
        ic = ic.copy(
            pathA = RhmiMultimediaObservation(
                titleModel = Id5DescriptionCatalog.InstrumentCluster.TITLE,
                artistModel = Id5DescriptionCatalog.InstrumentCluster.ARTIST,
                path = "IC-A",
                timestampMs = timestampMs,
            ),
        )
    }

    fun noteIcPathB(timestampMs: Long = System.currentTimeMillis()) {
        ic = ic.copy(
            pathB = RhmiMultimediaObservation(
                titleModel = Id5DescriptionCatalog.MultimediaInfo.TITLE,
                artistModel = Id5DescriptionCatalog.MultimediaInfo.ARTIST,
                path = "IC-B",
                lastEventId = 7,
                timestampMs = timestampMs,
            ),
        )
    }

    fun recordHumanObservation(answer: String, question: String?, missionId: String?, timestampMs: Long = System.currentTimeMillis()) {
        journalTransition(
            timestampMs,
            RhmiObservationSource.HUMAN,
            "HUMAN_OBSERVATION",
            huState.stateId,
            huState.stateId,
            visibility,
            RhmiObservationConfidence.HUMAN_OBSERVATION,
            detail = listOfNotNull(question, answer, missionId).joinToString(" | ").take(200),
        )
    }

    fun descriptionStateHintForListModel(modelId: Int): Pair<Int, Int>? {
        val state = Id5DescriptionCatalog.hmiStateForListModel(modelId) ?: return null
        return modelId to state
    }

    fun snapshot(): ObservedRhmiSnapshot = ObservedRhmiSnapshot(
        profileId = profileId,
        connectionState = connection,
        observedHuState = huState,
        descriptionOnlyStateForModel = null,
        visibility = visibility,
        focusVisiblePendingStateId = focusVisiblePendingStateId,
        focusVisibleConfirmedStateId = focusVisibleConfirmedStateId,
        interaction = interaction,
        requestedHuState = requestedState,
        lastEvent = lastEvent,
        lastAction = lastAction,
        lastAck = lastAck,
        lastListIndex = lastListIndex,
        lastListModelId = lastListModelId,
        lastStatusbarNote = lastStatusbarNote,
        multimedia = multimedia,
        instrumentCluster = ic,
        transitions = transitions.toList(),
        events = events.toList(),
    )

    fun inspectorLines(): List<String> {
        val snap = snapshot()
        val lines = mutableListOf<String>()
        lines += "Connection: ${snap.connectionState.name}"
        lines += "Observed HU State: ${snap.observedHuState.label}" +
            " (${snap.observedHuState.confidence.name}, ${snap.observedHuState.source.name})"
        snap.requestedHuState?.let {
            lines += "Requested State: ${it.stateId} (${it.source.name})"
        }
        lines += "Visibility: ${snap.visibility.name}"
        lines += "Interaction: ${snap.interaction.name}"
        snap.lastEvent?.let { lines += "Last Event: ${it.eventId} / ${it.eventType}" }
        snap.lastAction?.let { lines += "Last Action: ${it.actionId}" }
        snap.lastAck?.let {
            lines += "Last ACK: sent=${it.ackSent} setData=${it.targetDataSet} (HU accept UNKNOWN)"
        }
        if (snap.lastListIndex != null) {
            lines += "LISTINDEX: ${snap.lastListIndex} model=${snap.lastListModelId ?: "?"}"
        }
        lines += "636/637 ≠ 539/540: ${Id5DescriptionCatalog.modelsAreDistinct(636, 539)}"
        lines += "638 ≠ 461: ${Id5DescriptionCatalog.modelsAreDistinct(638, 461)}"
        lines += "535 ≠ 458: ${Id5DescriptionCatalog.modelsAreDistinct(535, 458)}"
        return lines
    }

    private fun ingestFocusEvent(
        semantic: Map<String, String>,
        detail: String,
        timestampMs: Long,
    ) {
        val focusState = Id5DescriptionCatalog.resolveObservedStateId(
            semantic["componentId"]?.toIntOrNull(),
            semantic["state"]?.toIntOrNull(),
        ) ?: return
        val focused = semantic["focused"]?.toBooleanStrictOrNull()
            ?: semantic["param4"]?.toBooleanStrictOrNull()
            ?: parseVisible(semantic, detail)
            ?: return
        focusedByState[focusState] = focused
        if (focused) {
            visibleByState[focusState] = true
            lastBecameVisibleStateId = focusState
            visibility = RhmiVisibilityObservation.VISIBLE
            if (focusVisiblePendingStateId == focusState) {
                focusVisibleConfirmedStateId = focusState
            }
            focusStack.removeAll { it == focusState }
            focusStack.addLast(focusState)
            observeHuState(
                focusState,
                RhmiObservationSource.RHMI_EVENT,
                RhmiObservationConfidence.WIRE_OBSERVED,
                timestampMs,
                eventId = 1,
            )
        } else {
            while (focusStack.isNotEmpty() && focusStack.last() == focusState) {
                focusStack.removeLast()
            }
            focusStack.removeAll { it == focusState }
            recomputeObservedState(timestampMs, eventId = 1)
        }
        journalTransition(
            timestampMs,
            RhmiObservationSource.RHMI_EVENT,
            if (focused) "FOCUS_GAINED" else "FOCUS_LOST",
            huState.stateId,
            focusStack.lastOrNull(),
            visibility,
            RhmiObservationConfidence.WIRE_OBSERVED,
            eventId = 1,
            detail = "state=$focusState focused=$focused",
        )
    }

    private fun recomputeObservedState(timestampMs: Long, eventId: Int?) {
        val candidate = focusStack.lastOrNull()
            ?: lastBecameVisibleStateId?.takeIf { visibleByState[it] == true }
            ?: visibleByState.filterValues { it }.keys.maxOrNull()
        val visible = visibleByState.filterValues { it }.keys
        visibility = when {
            visible.isEmpty() -> RhmiVisibilityObservation.NOT_VISIBLE
            candidate != null -> RhmiVisibilityObservation.VISIBLE
            else -> RhmiVisibilityObservation.NOT_VISIBLE
        }
        if (candidate != null) {
            observeHuState(
                candidate,
                RhmiObservationSource.RHMI_EVENT,
                RhmiObservationConfidence.WIRE_OBSERVED,
                timestampMs,
                eventId = eventId,
            )
        }
    }

    private fun observeHuState(
        stateId: Int,
        source: RhmiObservationSource,
        confidence: RhmiObservationConfidence,
        timestampMs: Long,
        eventId: Int? = null,
    ) {
        val before = huState.stateId
        huState = ObservedRhmiHuState(
            stateId = stateId,
            label = "STATE_$stateId",
            source = source,
            confidence = confidence,
            timestampMs = timestampMs,
        )
        if (before != stateId) {
            journalTransition(
                timestampMs,
                source,
                "HU_STATE",
                before,
                stateId,
                visibility,
                confidence,
                eventId = eventId,
            )
        }
        if (focusVisiblePendingStateId == stateId && visibility == RhmiVisibilityObservation.VISIBLE) {
            focusVisibleConfirmedStateId = stateId
        }
    }

    private fun journalTransition(
        timestampMs: Long,
        source: RhmiObservationSource,
        kind: String,
        stateBefore: Int?,
        stateAfter: Int?,
        visible: RhmiVisibilityObservation?,
        confidence: RhmiObservationConfidence,
        eventId: Int? = null,
        actionId: Int? = null,
        targetModelId: Int? = null,
        targetStateId: Int? = null,
        detail: String? = null,
    ) {
        val row = RhmiStateTransition(
            timestampMs = timestampMs,
            source = source,
            kind = kind,
            stateBefore = stateBefore,
            stateAfter = stateAfter,
            visible = visible,
            confidence = confidence,
            eventId = eventId,
            actionId = actionId,
            targetModelId = targetModelId,
            targetStateId = targetStateId,
            detail = detail,
        )
        transitions.addLast(row)
        while (transitions.size > maxJournal) transitions.removeFirst()
    }

    private fun pushEvent(record: RhmiEventRecord) {
        events.addLast(record)
        while (events.size > maxJournal) events.removeFirst()
    }

    private fun unknownHuState(timestampMs: Long) = ObservedRhmiHuState(
        stateId = null,
        label = "UNKNOWN",
        source = RhmiObservationSource.SESSION,
        confidence = RhmiObservationConfidence.UNKNOWN,
        timestampMs = timestampMs,
    )

    private fun parseVisible(semantic: Map<String, String>, detail: String): Boolean? {
        semantic["visible"]?.let {
            return it.equals("true", true) || it == "1"
        }
        if (detail.contains("23=true", true) || detail.contains("visible=true", true)) return true
        if (detail.contains("23=false", true) || detail.contains("visible=false", true)) return false
        return null
    }

    private fun detailFields(detail: String): Map<String, String> =
        detail.split(Regex("\\s{2,}"))
            .mapNotNull { token ->
                val idx = token.indexOf('=')
                if (idx <= 0) null else token.substring(0, idx) to token.substring(idx + 1)
            }
            .toMap()

    companion object {
        fun connectionFromMenu(rhmiPhase: RhmiExperimentPhase, menuPhase: MenuPhase): RhmiConnectionObservation =
            when {
                menuPhase == MenuPhase.FAILED -> RhmiConnectionObservation.ERROR
                rhmiPhase == RhmiExperimentPhase.READY -> RhmiConnectionObservation.READY
                rhmiPhase == RhmiExperimentPhase.BOOTSTRAPPING -> RhmiConnectionObservation.RHMI_REGISTERED
                menuPhase == MenuPhase.REGISTERED -> RhmiConnectionObservation.CONNECTED
                menuPhase == MenuPhase.REGISTERING -> RhmiConnectionObservation.CONNECTING
                else -> RhmiConnectionObservation.DISCONNECTED
            }
    }
}