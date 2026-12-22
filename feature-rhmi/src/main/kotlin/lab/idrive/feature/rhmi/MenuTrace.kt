package lab.idrive.feature.rhmi

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.protocol.etch.EtchResultKind
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.inReplyTo
import lab.idrive.protocol.stream.messageId

/** Observe the existing menu reader. Never forward raw items, display strings, CDS or SAS fields. */
internal class MenuTrace(
    private val clock: () -> Long,
    private val emit: (BasicFieldEvent) -> Unit,
) {
    fun transmit(operation: String, id: Long, fields: Map<String, String> = emptyMap()) {
        emit(BasicFieldEvent(clock(), "TX", operation, fields, requestId = id))
    }

    fun outcome(id: Long, operation: String, outcome: String, elapsedMs: Long) {
        emit(BasicFieldEvent(clock(), "LOCAL", operation, mapOf("outcome" to outcome), requestId = id, elapsedMs = elapsedMs))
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
            for (key in NUMERIC_FIELDS) {
                item.semantic[key]?.toIntOrNull()?.let { put(key, it.toString()) }
            }
            if (operation.startsWith("_result_")) {
                val kind = item.semantic["resultKind"]
                put("resultKind", EtchResultKind.entries.firstOrNull { it.name == kind }?.name ?: "MISSING")
                val value = item.semantic["result"]
                if (kind != "STRING" && kind != "BYTES" && value != null &&
                    (value.toLongOrNull() != null || value.toBooleanStrictOrNull() != null)
                ) {
                    put("result", value)
                }
            }
            // Same bounded diagnostic field as the existing HU error list, not logDetail().
            item.semantic["exceptionText"]?.takeIf { it.isNotBlank() }?.let { put("exceptionText", it.take(160)) }
        }
        emit(BasicFieldEvent(clock(), "RX", operation, fields, messageId = item.messageId, inReplyTo = item.inReplyTo))
    }

    private companion object {
        val TYPE_HASH = Regex("0x[0-9a-fA-F]{8}")
        val NUMERIC_FIELDS = listOf("handle", "modelId", "state", "actionId", "eventId", "componentId", "amEventCode")
    }
}
