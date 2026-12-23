package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.runtime.EtchSession

internal data class RhmiNamedFrame(
    val operation: String,
    val bytes: ByteArray,
    val requestId: Long,
    val fields: Map<String, String>,
)

internal fun EtchSession.dataFrame(handle: Int, modelId: Int, text: String, encoding: LinkEncoding): RhmiNamedFrame {
    val requestId = nextId()
    return RhmiNamedFrame(
        "rhmi_setData",
        RhmiCalls.rhmiSetDataString(requestId, handle, modelId, text, encoding),
        requestId,
        mapOf("handle" to "$handle", "modelId" to "$modelId"),
    )
}

internal fun EtchSession.imageFrame(
    handle: Int,
    modelId: Int,
    imageBytes: ByteArray,
    encoding: LinkEncoding,
): RhmiNamedFrame {
    val requestId = nextId()
    return RhmiNamedFrame(
        "rhmi_setData",
        RhmiCalls.rhmiSetDataImage(requestId, handle, modelId, imageBytes, encoding),
        requestId,
        mapOf("handle" to "$handle", "modelId" to "$modelId", "bytes" to imageBytes.size.toString()),
    )
}

internal fun rhmiOpenOnPressFrames(
    session: EtchSession,
    rhmiHandle: Int,
    behavior: RhmiOpenBehavior,
    encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
): List<RhmiNamedFrame> = buildList {
    val requestId = session.nextId()
    add(
        RhmiNamedFrame(
            "rhmi_triggerEvent",
            RhmiCalls.rhmiTriggerEvent(requestId, rhmiHandle, behavior.focusEventId, behavior.stateId, encoding),
            requestId,
            mapOf("handle" to "$rhmiHandle", "eventId" to "${behavior.focusEventId}", "state" to "${behavior.stateId}"),
        ),
    )
    val modelId = behavior.labelModelId ?: return@buildList
    add(session.dataFrame(rhmiHandle, modelId, behavior.labelText, encoding))
}