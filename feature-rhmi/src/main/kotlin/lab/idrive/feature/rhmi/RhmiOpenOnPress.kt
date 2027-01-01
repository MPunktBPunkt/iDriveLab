package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiDataTable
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
        mapOf("handle" to "$handle", "modelId" to "$modelId", "valueType" to "string"),
    )
}

internal fun EtchSession.intDataFrame(handle: Int, modelId: Int, value: Int, encoding: LinkEncoding): RhmiNamedFrame {
    val requestId = nextId()
    return RhmiNamedFrame(
        "rhmi_setData",
        RhmiCalls.rhmiSetDataInt(requestId, handle, modelId, value, encoding),
        requestId,
        mapOf("handle" to "$handle", "modelId" to "$modelId", "valueType" to "int", "intValue" to "$value"),
    )
}

internal fun EtchSession.tableFrame(
    handle: Int,
    modelId: Int,
    tablePayload: ByteArray,
    encoding: LinkEncoding,
): RhmiNamedFrame {
    val requestId = nextId()
    return RhmiNamedFrame(
        "rhmi_setData",
        RhmiCalls.rhmiSetDataValue(requestId, handle, modelId, tablePayload, encoding),
        requestId,
        mapOf("handle" to "$handle", "modelId" to "$modelId", "bytes" to tablePayload.size.toString()),
    )
}

internal fun EtchSession.audioPlaylistFrame(
    handle: Int,
    modelId: Int,
    tablePayload: ByteArray,
    encoding: LinkEncoding,
): RhmiNamedFrame = tableFrame(handle, modelId, tablePayload, encoding)

internal fun EtchSession.phoneMenuFrame(
    handle: Int,
    modelId: Int,
    rows: List<RhmiDataTable.IconMenuRow>,
    encoding: LinkEncoding,
): RhmiNamedFrame {
    val requestId = nextId()
    return RhmiNamedFrame(
        "rhmi_setData",
        RhmiDataTable.rhmiSetDataPhoneMenu(requestId, handle, modelId, rows, encoding),
        requestId,
        mapOf("handle" to "$handle", "modelId" to "$modelId", "rows" to rows.size.toString()),
    )
}

internal fun EtchSession.imageIdFrame(
    handle: Int,
    modelId: Int,
    imageId: Int,
    encoding: LinkEncoding,
): RhmiNamedFrame {
    val requestId = nextId()
    return RhmiNamedFrame(
        "rhmi_setData",
        RhmiCalls.rhmiSetDataImageId(requestId, handle, modelId, imageId, encoding),
        requestId,
        mapOf("handle" to "$handle", "modelId" to "$modelId", "imageId" to "$imageId"),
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