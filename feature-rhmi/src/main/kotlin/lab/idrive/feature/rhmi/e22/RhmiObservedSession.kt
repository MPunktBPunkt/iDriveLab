package lab.idrive.feature.rhmi.e22

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.protocol.stream.StreamItem

/** E22 / debug session observer — not a HU simulator. */
object RhmiObservedSession {
    private val store = RhmiObservedStateStore()
    private val _snapshot = MutableStateFlow(store.snapshot())
    val snapshot: StateFlow<ObservedRhmiSnapshot> = _snapshot.asStateFlow()

    var activeProfileId: String? = null
        private set

    fun reset(profileId: String?) {
        activeProfileId = profileId
        store.reset(profileId)
        publish()
    }

    fun ingestMenuEvent(event: HuMenuEvent) {
        if (!isLabObservationProfile(activeProfileId)) return
        store.ingestMenuEvent(event)
        publish()
    }

    fun ingestStreamItem(item: StreamItem) {
        if (!isLabObservationProfile(activeProfileId)) return
        store.ingestStreamItem(item)
        publish()
    }

    fun noteDebugSetStateRequest(stateId: Int) {
        if (!isLabObservationProfile(activeProfileId)) return
        store.noteDebugSetStateRequest(stateId)
        publish()
    }

    fun noteDebugSetPropertyRequest(componentId: Int, propertyId: Int, value: String) {
        if (!isLabObservationProfile(activeProfileId)) return
        store.noteDebugSetPropertyRequest(componentId, propertyId, value)
        publish()
    }

    fun noteAckLifecycle(
        actionId: Int,
        targetModelId: Int?,
        targetStateId: Int?,
        targetDataSet: Boolean,
        ackSent: Boolean,
    ) {
        if (!isLabObservationProfile(activeProfileId)) return
        store.noteAckLifecycle(actionId, targetModelId, targetStateId, targetDataSet, ackSent)
        publish()
    }

    fun recordHumanObservation(answer: String, question: String? = null, missionId: String? = null) {
        if (!isLabObservationProfile(activeProfileId)) return
        store.recordHumanObservation(answer, question, missionId)
        publish()
    }

    fun inspectorLines(): List<String> = store.inspectorLines()

    fun detailMap(): Map<String, String> {
        val snap = store.snapshot()
        return buildMap {
            put("obs_connection", snap.connectionState.name)
            put("obs_hu_state", snap.observedHuState.label)
            put("obs_hu_confidence", snap.observedHuState.confidence.name)
            put("obs_visibility", snap.visibility.name)
            put("obs_interaction", snap.interaction.name)
            snap.requestedHuState?.let { put("obs_requested_state", it.stateId.toString()) }
            snap.lastEvent?.let { put("obs_last_event", "${it.eventId}/${it.eventType}") }
            snap.lastAction?.let { put("obs_last_action", it.actionId.toString()) }
            snap.lastAck?.let {
                put("obs_ack_sent", it.ackSent.toString())
                put("obs_ack_target_data", it.targetDataSet.toString())
            }
            snap.lastListIndex?.let { put("obs_list_index", it.toString()) }
            put("obs_inspector", inspectorLines().joinToString("\n"))
        }
    }

    private fun publish() {
        _snapshot.value = store.snapshot()
    }

    /** E22 reference + PiDrive capability lab wire observation (not HU simulation). */
    fun isLabObservationProfile(profileId: String?): Boolean =
        profileId == "id5-spotify-basic-rhmi" || profileId == "id5-pidrive-basic-rhmi"

    @Deprecated("Use isLabObservationProfile", ReplaceWith("isLabObservationProfile(profileId)"))
    fun isE22ObservationProfile(profileId: String?): Boolean = isLabObservationProfile(profileId)
}