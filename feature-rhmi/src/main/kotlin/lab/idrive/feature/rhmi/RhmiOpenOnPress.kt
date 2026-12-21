package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.runtime.EtchSession

internal fun rhmiOpenOnPressFrames(
    session: EtchSession,
    rhmiHandle: Int,
    behavior: RhmiOpenBehavior,
    encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
): List<ByteArray> {
    val frames = ArrayList<ByteArray>(2)
    frames += RhmiCalls.rhmiTriggerEvent(
        session.nextId(),
        rhmiHandle,
        behavior.focusEventId,
        behavior.stateId,
        encoding,
    )
    frames += RhmiCalls.rhmiSetDataString(
        session.nextId(),
        rhmiHandle,
        behavior.labelModelId,
        behavior.labelText,
        encoding,
    )
    return frames
}