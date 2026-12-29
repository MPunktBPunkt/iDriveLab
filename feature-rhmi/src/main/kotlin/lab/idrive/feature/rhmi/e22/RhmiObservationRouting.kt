package lab.idrive.feature.rhmi.e22

import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.protocol.stream.StreamItem

enum class RhmiObservationRouting {
    NONE,
    PRIMARY,
    MIRROR,
    ;

    fun ingestMenuEvent(event: HuMenuEvent) = when (this) {
        PRIMARY -> RhmiObservedSession.ingestMenuEvent(event)
        MIRROR -> RhmiMirrorObservedSession.ingestMenuEvent(event)
        NONE -> Unit
    }

    fun ingestStreamItem(item: StreamItem) = when (this) {
        PRIMARY -> RhmiObservedSession.ingestStreamItem(item)
        MIRROR -> RhmiMirrorObservedSession.ingestStreamItem(item)
        NONE -> Unit
    }

    fun noteDebugSetStateRequest(stateId: Int) = when (this) {
        PRIMARY -> RhmiObservedSession.noteDebugSetStateRequest(stateId)
        MIRROR -> RhmiMirrorObservedSession.noteDebugSetStateRequest(stateId)
        NONE -> Unit
    }

    fun noteDebugSetPropertyRequest(componentId: Int, propertyId: Int, value: String) = when (this) {
        PRIMARY -> RhmiObservedSession.noteDebugSetPropertyRequest(componentId, propertyId, value)
        MIRROR -> RhmiMirrorObservedSession.noteDebugSetPropertyRequest(componentId, propertyId, value)
        NONE -> Unit
    }

    fun noteAckLifecycle(
        actionId: Int,
        targetModelId: Int?,
        targetStateId: Int?,
        targetDataSet: Boolean,
        ackSent: Boolean,
    ) = when (this) {
        PRIMARY -> RhmiObservedSession.noteAckLifecycle(
            actionId,
            targetModelId,
            targetStateId,
            targetDataSet,
            ackSent,
        )
        MIRROR -> RhmiMirrorObservedSession.noteAckLifecycle(
            actionId,
            targetModelId,
            targetStateId,
            targetDataSet,
            ackSent,
        )
        NONE -> Unit
    }
}