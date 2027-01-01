package lab.idrive.feature.rhmi

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.protocol.etch.EtchResultKind
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.inReplyTo
import lab.idrive.protocol.stream.messageId

/** Observe the existing menu reader. Never forward raw items, display strings, CDS or SAS fields. */
internal class MenuTrace(
    private val clock: () -> Long,
    private val emit: (BasicFieldEvent) -> Unit,
) {
    fun transmit(operation: String, id: Long, fields: Map<String, String> = emptyMap()) {
        val safeFields = buildMap {
            putIdentifiers(fields)
            if (operation.endsWith("EventHandler")) {
                fields["ident"]?.takeIf { it.isNotBlank() }?.let { put("ident", it) }
            }
            fields["success"]?.toBooleanStrictOrNull()?.let { put("success", it.toString()) }
            fields["confirmId"]?.toIntOrNull()?.let { put("confirmId", it.toString()) }
            fields["valueType"]?.takeIf { it.isNotBlank() }?.let { put("valueType", it) }
            fields["intValue"]?.takeIf { it.isNotBlank() }?.let { put("intValue", it) }
            RhmiResourceType.entries.firstOrNull { it.name == fields["resource"] }?.let { put("resource", it.name) }
        }
        emit(BasicFieldEvent(clock(), "TX", operation, safeFields, requestId = id))
    }

    fun outcome(id: Long, operation: String, outcome: String, elapsedMs: Long) {
        emit(BasicFieldEvent(clock(), "LOCAL", operation, mapOf("outcome" to outcome), requestId = id, elapsedMs = elapsedMs))
    }

    fun actionAccepted(handle: Int, actionId: Int) {
        val fields = mapOf("handle" to handle.toString(), "actionId" to actionId.toString())
        emit(BasicFieldEvent(clock(), "LOCAL", "ACTION_ACCEPTED", fields))
    }

    fun actionUnknown(handle: Int, actionId: Int) {
        val fields = mapOf("handle" to handle.toString(), "actionId" to actionId.toString())
        emit(BasicFieldEvent(clock(), "LOCAL", "ACTION_UNKNOWN", fields))
    }

    fun earlyPress() {
        emit(BasicFieldEvent(clock(), "LOCAL", "EARLY_PRESS", emptyMap()))
    }

    fun debugProvenance(source: String, operation: String, handle: Int, actionId: Int?, confirmId: Int?) {
        val fields = buildMap {
            put("source", source)
            put("handle", handle.toString())
            actionId?.let { put("actionId", it.toString()) }
            confirmId?.let { put("confirmId", it.toString()) }
        }
        emit(BasicFieldEvent(clock(), "LOCAL", "DEBUG_WIRE", fields + ("cmd" to operation)))
    }

    fun receive(item: StreamItem) {
        val operation = when {
            item.name == "DECODER_FAULT" -> "DECODER_FAULT"
            item.unknown -> "UNKNOWN"
            item.isHuMenuTraffic() -> item.name
            else -> return
        }
        val fields = buildMap {
            item.protocol["typeHash"]?.takeIf(TYPE_HASH::matches)?.let { put("typeHash", it) }
            item.protocol["bodyLength"]?.toIntOrNull()?.let { put("bodyLength", it.toString()) }
            if (operation == "UNKNOWN" || operation == "DECODER_FAULT") return@buildMap
            putIdentifiers(item.semantic)
            if (operation == "rhmi_onHmiEvent") {
                item.semantic["focused"]?.toBooleanStrictOrNull()?.let {
                    put("focused", if (it) "Ja" else "Nein")
                }
                item.semantic["visible"]?.toBooleanStrictOrNull()?.let {
                    put("visible", if (it) "Ja" else "Nein")
                }
            }
            if (operation.startsWith("_result_")) {
                val value = item.semantic["result"]
                val kind = when (val declared = item.semantic["resultKind"]) {
                    null -> when {
                        value == null -> "MISSING"
                        value.toLongOrNull() != null -> "INT"
                        value.toBooleanStrictOrNull() != null -> "BOOL"
                        else -> "MALFORMED"
                    }
                    "MISSING" -> if (value == null) "MISSING" else "MALFORMED"
                    else -> EtchResultKind.entries.firstOrNull { it.name == declared }?.name ?: "MALFORMED"
                }
                put("resultKind", kind)
                if (kind == "INT") value?.toLongOrNull()?.let { put("result", it.toString()) }
                if (kind == "BOOL") value?.toBooleanStrictOrNull()?.let { put("result", it.toString()) }
            }
            if (!item.semantic["exceptionText"].isNullOrBlank()) put("exceptionText", "HU_EXCEPTION")
        }
        emit(BasicFieldEvent(clock(), "RX", operation, fields, messageId = item.messageId, inReplyTo = item.inReplyTo))
    }

    private fun MutableMap<String, String>.putIdentifiers(fields: Map<String, String>) {
        for (key in NUMERIC_FIELDS) {
            fields[key]?.toIntOrNull()?.let { put(key, it.toString()) }
        }
    }

    private companion object {
        val TYPE_HASH = Regex("0x[0-9a-fA-F]{8}")
        val NUMERIC_FIELDS = listOf(
            "handle", "modelId", "state", "actionId", "eventId", "componentId", "amEventCode",
            "confirmId", "listIndex", "requestFrom", "requestCount", "propertyId", "fromRow",
            "totalRows", "columnCount", "intValue", "arg99", "spellerTextLen",
        )
    }
}
