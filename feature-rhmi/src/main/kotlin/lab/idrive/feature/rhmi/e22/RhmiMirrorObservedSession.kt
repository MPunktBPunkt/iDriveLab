package lab.idrive.feature.rhmi.e22

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.protocol.stream.StreamItem

/** Mirror / second AM session (`id5-mirror-lab`) — same evidence model as [RhmiObservedSession]. */
object RhmiMirrorObservedSession {
    const val MIRROR_PROFILE_ID = "id5-mirror-lab"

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
        if (activeProfileId != MIRROR_PROFILE_ID) return
        store.ingestMenuEvent(event)
        publish()
    }

    fun ingestStreamItem(item: StreamItem) {
        if (activeProfileId != MIRROR_PROFILE_ID) return
        store.ingestStreamItem(item)
        publish()
    }

    fun noteDebugSetStateRequest(stateId: Int) {
        if (activeProfileId != MIRROR_PROFILE_ID) return
        store.noteDebugSetStateRequest(stateId)
        publish()
    }

    fun noteDebugSetPropertyRequest(componentId: Int, propertyId: Int, value: String) {
        if (activeProfileId != MIRROR_PROFILE_ID) return
        store.noteDebugSetPropertyRequest(componentId, propertyId, value)
        publish()
    }

    fun beginFocusVisibleWait(stateId: Int) {
        if (activeProfileId != MIRROR_PROFILE_ID) return
        store.beginFocusVisibleWait(stateId)
        publish()
    }

    fun isFocusVisibleConfirmed(stateId: Int): Boolean =
        if (activeProfileId != MIRROR_PROFILE_ID) false else store.isFocusVisibleConfirmed(stateId)

    suspend fun waitFocusVisible(stateId: Int, timeoutMs: Long): Boolean {
        if (isFocusVisibleConfirmed(stateId)) return true
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (isFocusVisibleConfirmed(stateId)) return true
            kotlinx.coroutines.delay(50)
        }
        return isFocusVisibleConfirmed(stateId)
    }

    fun recentFocusEventLines(limit: Int = 12): List<String> =
        store.snapshot().transitions
            .filter { it.eventId == 1 }
            .takeLast(limit)
            .map { t -> "${t.kind} ${t.detail.orEmpty()}".trim() }

    fun noteAckLifecycle(
        actionId: Int,
        targetModelId: Int?,
        targetStateId: Int?,
        targetDataSet: Boolean,
        ackSent: Boolean,
    ) {
        if (activeProfileId != MIRROR_PROFILE_ID) return
        store.noteAckLifecycle(actionId, targetModelId, targetStateId, targetDataSet, ackSent)
        publish()
    }

    fun inspectorLines(): List<String> = store.inspectorLines()

    fun detailMap(): Map<String, String> {
        val snap = store.snapshot()
        return buildMap {
            put("obs_session", "MIRROR")
            put("obs_connection", snap.connectionState.name)
            put("obs_hu_state", snap.observedHuState.label)
            put("obs_requested_state", snap.requestedHuState?.stateId?.toString() ?: "-")
            put("obs_visibility", snap.visibility.name)
            put("obs_interaction", snap.interaction.name)
            put("obs_transitions", snap.transitions.takeLast(8).joinToString(" | ") { it.kind })
        }
    }

    private fun publish() {
        _snapshot.value = store.snapshot()
    }

}