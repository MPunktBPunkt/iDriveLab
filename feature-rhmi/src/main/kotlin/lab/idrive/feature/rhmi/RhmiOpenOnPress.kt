package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.runtime.EtchSession

internal data class RhmiNamedFrame(val operation: String, val bytes: ByteArray)

internal fun rhmiOpenOnPressFrames(
    session: EtchSession,
    rhmiHandle: Int,
    behavior: RhmiOpenBehavior,
    encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
): List<RhmiNamedFrame> = listOf(
    RhmiNamedFrame(
        "rhmi_triggerEvent",
        RhmiCalls.rhmiTriggerEvent(
            session.nextId(),
            rhmiHandle,
            behavior.focusEventId,
            behavior.stateId,
            encoding,
        ),
    ),
    RhmiNamedFrame(
        "rhmi_setData",
        RhmiCalls.rhmiSetDataString(
            session.nextId(),
            rhmiHandle,
            behavior.labelModelId,
            behavior.labelText,
            encoding,
        ),
    ),
)