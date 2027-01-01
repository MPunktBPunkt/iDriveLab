package lab.idrive.protocol.stream

import lab.idrive.protocol.Evidence
import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclDecoder
import lab.idrive.protocol.bcl.BclEvent
import lab.idrive.protocol.bcl.parseHandshake
import lab.idrive.protocol.etch.EtchCorrelationReader
import lab.idrive.protocol.etch.EtchFields
import lab.idrive.protocol.etch.EtchFieldReader
import lab.idrive.protocol.etch.EtchResultField
import lab.idrive.protocol.etch.EtchResultKind
import lab.idrive.protocol.etch.EtchPiece
import lab.idrive.protocol.etch.EtchReassembler
import lab.idrive.protocol.etch.RhmiCallbackSemantics
import lab.idrive.protocol.etch.RhmiCapabilitiesDecoder
import lab.idrive.protocol.etch.SasCertificateResult
import lab.idrive.protocol.etch.SasLoginResult
import lab.idrive.protocol.etch.EtchStrings
import lab.idrive.protocol.readU32
import lab.idrive.protocol.toHex

data class StreamItem(
    val name: String,
    val raw: ByteArray?,
    val protocol: Map<String, String>,
    val semantic: Map<String, String>,
    val evidence: String,
    val unknown: Boolean,
)

/** This Etch message's own `_messageId`, including for a reply. */
val StreamItem.messageId: Long?
    get() = protocol["messageId"]?.toLongOrNull()?.takeIf { it > 0 }

/** The request identified explicitly by `_inReplyTo`; never inferred from [messageId]. */
val StreamItem.inReplyTo: Long?
    get() = protocol["inReplyTo"]?.toLongOrNull()?.takeIf { it > 0 }

/**
 * One direction of a byte stream: BCL frames, then Etch envelopes inside DATA
 * payloads whose src or dest is port 4004.
 *
 * Port 4004 routing follows the iDriveSim note that HU Etch DATA uses the pair
 * involving 4004. Evidence: SIMULATOR.
 */
class ResearchStreamDecoder(
    private val mode: StreamMode = StreamMode.BCL_RFCOMM,
) {
    private val bcl = BclDecoder()
    private val etch = EtchReassembler()
    private var reportedFault = false
    private var reportedEtchFault = false

    fun feed(chunk: ByteArray): List<StreamItem> = when (mode) {
        StreamMode.BCL_RFCOMM -> feedBcl(chunk)
        StreamMode.TCP_ETCH -> feedTcpEtch(chunk)
    }

    private fun feedTcpEtch(chunk: ByteArray): List<StreamItem> {
        val items = etchItems(etch.feed(chunk)).toMutableList()
        if (etch.fault != null && !reportedEtchFault) {
            reportedEtchFault = true
            items += StreamItem(
                name = "DECODER_FAULT",
                raw = etch.pendingBytes(),
                protocol = mapOf("layer" to "ETCH"),
                semantic = mapOf("fault" to (etch.fault ?: "ETCH fault")),
                evidence = Evidence.OBSERVED,
                unknown = true,
            )
        }
        return items
    }

    private fun feedBcl(chunk: ByteArray): List<StreamItem> {
        val feed = bcl.feed(chunk)
        val items = mutableListOf<StreamItem>()
        for (event in feed.events) {
            when (event) {
                is BclEvent.Init -> items += StreamItem(
                    name = "INIT",
                    raw = event.raw,
                    protocol = mapOf("magic" to "12 34 56 78"),
                    semantic = mapOf(
                        "note" to "INIT magic. Not the ASCII text 12345678.",
                    ),
                    evidence = Evidence.SIMULATOR,
                    unknown = false,
                )
                is BclEvent.Knock -> items += StreamItem(
                    name = "KNOCK",
                    raw = event.raw,
                    protocol = mapOf(
                        "envelope" to "56",
                        "kind" to "lab-knock",
                    ),
                    semantic = mapOf(
                        "note" to "56-byte DEADBEEF knock envelope. Not a BCL command 8 frame.",
                    ),
                    evidence = Evidence.SIMULATOR,
                    unknown = false,
                )
                is BclEvent.Frame -> {
                    items += frameItem(event)
                    val command = event.frame.knownCommand
                    val etchPort = event.frame.src == BclConstants.ETCH_PORT ||
                        event.frame.dest == BclConstants.ETCH_PORT
                    if (command == BclCommand.DATA && etchPort) {
                        items += etchItems(etch.feed(event.frame.payload))
                    }
                }
            }
        }
        if (feed.fault != null && !reportedFault) {
            reportedFault = true
            items += StreamItem(
                name = "DECODER_FAULT",
                raw = bcl.pendingBytes(),
                protocol = mapOf("layer" to "BCL"),
                semantic = mapOf("fault" to feed.fault),
                evidence = Evidence.OBSERVED,
                unknown = true,
            )
        }
        return items
    }

    private fun frameItem(event: BclEvent.Frame): StreamItem {
        val frame = event.frame
        val command = frame.knownCommand
        val protocol = linkedMapOf(
            "command" to (command?.name ?: "UNKNOWN"),
            "commandCode" to frame.command.toString(),
            "src" to frame.src.toString(),
            "dest" to frame.dest.toString(),
            "length" to frame.payload.size.toString(),
        )
        if (frame.src == BclConstants.ETCH_PORT || frame.dest == BclConstants.ETCH_PORT) {
            protocol["port"] = "etch"
        }
        if (frame.src == BclConstants.WATCHDOG_PORT || frame.dest == BclConstants.WATCHDOG_PORT) {
            protocol["port"] = "watchdog"
        }
        val semantic = linkedMapOf<String, String>()
        if (command == BclCommand.HANDSHAKE) {
            val fields = parseHandshake(frame.payload)
            if (fields == null) {
                semantic["handshake"] = "truncated"
            } else {
                semantic["version"] = fields.version.toString()
                semantic["instanceId"] = fields.instanceId.toString()
                semantic["bufferSize"] = fields.bufferSize.toString()
                semantic["matchesF20Reference"] = fields.matchesF20Reference.toString()
                if (fields.extraBytes > 0) {
                    semantic["extraBytes"] = fields.extraBytes.toString()
                }
            }
        }
        if (command == BclCommand.DATA_ACK && frame.payload.size >= 4) {
            semantic["ackedTotalLength"] = readU32(frame.payload, 0).toString()
            semantic["rule"] = "u32be length; iDriveSim says 8 + payload_len of the acked frame"
        }
        if (frame.payload.contentEquals(BclConstants.WATCHDOG_PING)) {
            semantic["watchdogPing"] = "true"
        }
        return StreamItem(
            name = command?.name ?: "UNKNOWN",
            raw = frame.raw,
            protocol = protocol,
            semantic = semantic,
            evidence = Evidence.SIMULATOR,
            unknown = command == null,
        )
    }

    private fun etchItems(pieces: List<EtchPiece>): List<StreamItem> {
        return pieces.map { piece ->
            when (piece) {
                is EtchPiece.Message -> {
                    val message = piece.message
                    val protocol = linkedMapOf(
                        "layer" to "ETCH",
                        "bodyLength" to message.body.size.toString(),
                        "knownFraming" to message.knownFraming.toString(),
                        "knownHash" to message.knownHash.toString(),
                        "knownMethod" to message.knownMethod.toString(),
                    )
                    message.typeHash?.let { protocol["typeHash"] = "0x%08x".format(it.toLong()) }
                    val correlation = EtchCorrelationReader(message.body).read()
                    correlation?.messageId?.let { protocol["messageId"] = it.toString() }
                    correlation?.inReplyTo?.let { protocol["inReplyTo"] = it.toString() }
                    val semantic = linkedMapOf<String, String>()
                    if (message.method != null) {
                        semantic["method"] = message.method
                    } else {
                        semantic["method"] = "UNKNOWN"
                    }
                    val fields = EtchFieldReader.read(message.body)
                    val parsedResult = EtchResultField.read(message.body)
                    when (parsedResult.kind) {
                        EtchResultKind.MISSING -> Unit
                        EtchResultKind.MALFORMED -> semantic["resultKind"] = "MALFORMED"
                        else -> {
                            semantic["resultKind"] = parsedResult.kind.name
                            if (parsedResult.text.isNotBlank()) {
                                semantic["result"] = parsedResult.text
                            }
                        }
                    }
                    if (!semantic.containsKey("result")) {
                        fields.result?.let { semantic["result"] = it.toString() }
                    }
                    if (message.method == "_result_sas_certificate") {
                        semantic.putAll(SasCertificateResult.decode(message.body))
                    }
                    if (message.method == "_result_sas_login") {
                        semantic.putAll(SasLoginResult.decode(message.body))
                    }
                    if (message.method == "SecurityException") {
                        semantic["authOutcome"] = "rejected"
                        EtchFieldReader.stringField(message.body, EtchFields.value)
                            ?.let { semantic["exceptionText"] = it.take(180) }
                    }
                    fields.handle?.let { semantic["handle"] = it.toString() }
                    fields.modelId?.let { semantic["modelId"] = it.toString() }
                    fields.state?.let { semantic["state"] = it.toString() }
                    fields.actionId?.let { semantic["actionId"] = it.toString() }
                    fields.eventId?.let { semantic["eventId"] = it.toString() }
                    fields.componentId?.let { semantic["componentId"] = it.toString() }
                    fields.ident?.let { semantic["ident"] = it }
                    fields.propertyName?.let { semantic["propertyName"] = it }
                    if (fields.propertyName == "vehicle.VIN") {
                        semantic["propertyValue"] = "[nicht angezeigt]"
                    } else {
                        fields.propertyValue?.let { semantic["propertyValue"] = it.take(180) }
                    }
                    fields.text?.let { semantic["text"] = it.take(180) }
                    if (message.method == "am_onAppEvent") {
                        fields.appId?.let { semantic["amAppId"] = it }
                        val tokens = EtchStrings.collectAll(message.body)
                        if (tokens.isNotEmpty()) {
                            semantic["amEventDetail"] = tokens.take(8).joinToString(" · ")
                        }
                        fields.result?.let { semantic["amEventCode"] = it.toString() }
                    }
                    if (message.method == "rhmi_onActionEvent" || message.method == "rhmi_onHmiEvent") {
                        val tokens = EtchStrings.collectAll(message.body)
                        if (tokens.isNotEmpty() && message.method == "rhmi_onHmiEvent") {
                            semantic["hmiEventDetail"] = tokens.take(6).joinToString(" · ")
                        }
                        RhmiCallbackSemantics.decodeArgsField(message.body)?.let { argMap ->
                            semantic.putAll(
                                RhmiCallbackSemantics.fromArgs(
                                    message.method,
                                    fields.eventId?.toInt(),
                                    argMap,
                                ),
                            )
                        }
                    }
                    if (message.method == "_result_rhmi_getCapabilities") {
                        RhmiCapabilitiesDecoder.decodeFromEnvelope(message.raw)?.let { decoded ->
                            semantic["capabilityEntries"] = decoded.entries.size.toString()
                        }
                    }
                    huExceptionText(message.method, message.body)?.let { semantic["exceptionText"] = it.take(180) }
                    StreamItem(
                        name = message.method ?: "ETCH",
                        raw = message.raw,
                        protocol = protocol,
                        semantic = semantic,
                        evidence = Evidence.SIMULATOR,
                        unknown = !message.knownMethod,
                    )
                }
                is EtchPiece.Unknown -> StreamItem(
                    name = "UNKNOWN",
                    raw = piece.raw,
                    protocol = mapOf(
                        "layer" to "ETCH",
                        "knownFraming" to "false",
                        "knownHash" to "false",
                        "knownMethod" to "false",
                    ),
                    semantic = mapOf("reason" to piece.reason),
                    evidence = Evidence.UNKNOWN,
                    unknown = true,
                )
                is EtchPiece.Fault -> StreamItem(
                    name = "DECODER_FAULT",
                    raw = piece.pending,
                    protocol = mapOf("layer" to "ETCH"),
                    semantic = mapOf("fault" to piece.reason),
                    evidence = Evidence.OBSERVED,
                    unknown = true,
                )
            }
        }
    }
}

private val huErrorMarkers = listOf("failed", "Could not", "invalid", "Error:", "already connected")

/** HU error text in `_result_rhmi*` / `_result_am*` replies or in a `ServiceException`. */
private fun huExceptionText(method: String?, body: ByteArray): String? {
    val isResult = method?.startsWith("_result_rhmi") == true || method?.startsWith("_result_am") == true
    if (!isResult && method != "ServiceException") return null
    val tokens = EtchStrings.collectAll(body)
    if (method == "ServiceException") return tokens.firstOrNull()
    return tokens.firstOrNull { token -> huErrorMarkers.any { token.contains(it, ignoreCase = true) } }
}

fun StreamItem.inlineHex(limit: Int = 4096): String? {
    val raw = raw ?: return null
    if (raw.size > limit && !unknown) {
        return null
    }
    if (raw.size > 64 * 1024) {
        return null
    }
    return raw.toHex()
}
