package lab.idrive.capture

import lab.idrive.domain.CapabilitiesDocument
import lab.idrive.domain.CapabilityEntry
import lab.idrive.domain.CdsOutcome
import lab.idrive.domain.Direction
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.Evidence
import lab.idrive.protocol.etch.RhmiCapabilitiesDecoder
import lab.idrive.session.LinkProfiles
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.StreamMode
import lab.idrive.protocol.stream.inlineHex
import lab.idrive.session.EventNames
import lab.idrive.session.RecordingSession
import lab.idrive.session.SessionEventDraft
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Turns socket bytes into session events. It does not open Bluetooth and it does not speak SSH.
 * Connect writes [initMagic]. Menu and register frames are separate writes from the caller.
 */
class CapturePipeline(
    private val recording: RecordingSession,
    streamMode: StreamMode = StreamMode.BCL_RFCOMM,
    private val clock: () -> Instant = { Instant.now() },
) {
    private val fromHeadUnit = ResearchStreamDecoder(streamMode)
    private val toHeadUnit = ResearchStreamDecoder(streamMode)
    private val gate = Any()
    private var closed = false

    var onEvent: (lab.idrive.domain.SessionEventRecord) -> Unit = {}

    fun initMagic(): ByteArray = BclEncoder.initMagic()

    fun bluetoothConnected(name: String, address: String) = synchronized(gate) {
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.BLUETOOTH_CONNECTED,
                    raw = null,
                    protocol = emptyMap(),
                    semantic = mapOf("name" to name, "address" to address),
                    evidence = "OBSERVED",
                    unknown = false,
                ),
            ),
        )
    }

    fun rfcommOpen(channel: Int?) = synchronized(gate) {
        if (channel != null) {
            recording.updateChannel(channel)
        }
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.RFCOMM_OPEN,
                    raw = null,
                    protocol = mapOf("channel" to (channel?.toString() ?: "UNKNOWN")),
                    semantic = mapOf(
                        "note" to "RFCOMM socket opened. Kanal-Failover 6→10 erfolgt beim Verbinden per Kanal.",
                    ),
                    evidence = "OBSERVED",
                    unknown = false,
                ),
            ),
        )
    }

    fun tcpTunnelOpen(host: String, port: Int, brand: String? = null) = synchronized(gate) {
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.TCP_TUNNEL_OPEN,
                    raw = null,
                    protocol = mapOf("host" to host, "port" to port.toString()),
                    semantic = buildMap {
                        put(
                            "note",
                            "TCP Etch tunnel (myBMW/Connected localhost proxy). Kein BCL-INIT in iDriveLab.",
                        )
                        if (!brand.isNullOrBlank()) {
                            put("brand", brand)
                        }
                    },
                    evidence = "OBSERVED",
                    unknown = false,
                ),
            ),
        )
    }

    fun outbound(bytes: ByteArray) = synchronized(gate) {
        record(Direction.PHONE_TO_HU, bytes, toHeadUnit.feed(bytes))
    }

    fun inbound(bytes: ByteArray) = synchronized(gate) {
        record(Direction.HU_TO_PHONE, bytes, fromHeadUnit.feed(bytes))
    }

    fun sasAuth(semantic: Map<String, String>) = synchronized(gate) {
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.SAS_AUTH,
                    raw = null,
                    protocol = emptyMap(),
                    semantic = semantic,
                    evidence = Evidence.OBSERVED,
                    unknown = false,
                ),
            ),
        )
    }

    fun labDiag(semantic: Map<String, String>) = synchronized(gate) {
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.LAB_DIAG,
                    raw = null,
                    protocol = emptyMap(),
                    semantic = semantic,
                    evidence = Evidence.OBSERVED,
                    unknown = false,
                ),
            ),
        )
    }

    fun fault(message: String) = synchronized(gate) {
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.LINK_FAULT,
                    raw = null,
                    protocol = emptyMap(),
                    semantic = mapOf("message" to message),
                    evidence = "OBSERVED",
                    unknown = true,
                ),
            ),
        )
    }

    fun close(reason: String) {
        synchronized(gate) {
        if (closed) {
            return
        }
        record(
            direction = Direction.LOCAL,
            bytes = null,
            items = listOf(
                StreamItem(
                    name = EventNames.RFCOMM_CLOSED,
                    raw = null,
                    protocol = emptyMap(),
                    semantic = mapOf("reason" to reason),
                    evidence = "OBSERVED",
                    unknown = false,
                ),
            ),
        )
        closed = true
        recording.close(clock())
        }
    }

    private fun record(direction: String, bytes: ByteArray?, items: List<StreamItem>) {
        if (closed) {
            return
        }
        val now = clock()
        val packetSeq = if (bytes != null && bytes.isNotEmpty()) {
            recording.appendRaw(direction, now, bytes)
        } else {
            null
        }
        for (item in items) {
            val semantic = captureRecordingSemantic(item)
            val saved = recording.append(
                SessionEventDraft(
                    timestamp = now,
                    direction = direction,
                    name = item.name,
                    unknown = item.unknown,
                    evidence = item.evidence,
                    protocol = item.protocol,
                    semantic = semantic,
                    rawHex = captureRecordingRawHex(item),
                    packetSeq = packetSeq,
                ),
            )
            onEvent(saved)
            maybeStoreCapabilities(item, now)
        }
    }

    private fun maybeStoreCapabilities(item: lab.idrive.protocol.stream.StreamItem, capturedAt: Instant) {
        val raw = item.raw ?: return
        if (item.name != "_result_rhmi_getCapabilities") {
            return
        }
        val decoded = RhmiCapabilitiesDecoder.decodeFromEnvelope(raw) ?: return
        val entries = decoded.entries.entries
            .map { (key, value) -> CapabilityEntry(key, value) }
            .sortedBy { it.key }
        val meta = recording.readMetadata()
        val peerNote = when (meta.linkProfile) {
            LinkProfiles.IDRIVESIM -> "Peer=iDriveSim. Catalogue received on the wire (compare with F20 sessions for sim tuning)."
            LinkProfiles.VEHICLE_BMW -> "Peer=BMW head unit (observed). Use packets.bin to refine iDriveSim."
            else -> "Peer not classified. Check metadata.json linkProfile."
        }
        recording.updateCapabilities(
            CapabilitiesDocument(
                evidence = Evidence.OBSERVED,
                linkProfile = meta.linkProfile,
                note = "$peerNote ${decoded.note}",
                capturedAt = DateTimeFormatter.ISO_INSTANT.format(capturedAt),
                entryCount = entries.size,
                items = entries,
            ),
        )
    }
}

/** Visible for unit tests — session recording must never store speller/search plaintext. */
internal fun captureRecordingSemantic(item: StreamItem): Map<String, String> {
    val base = if (item.name.startsWith("cds_") || item.name.startsWith("_result_cds_")) {
        enrichCdsSemanticForRecording(item)
    } else {
        item.semantic
    }
    if (item.name != "rhmi_onActionEvent" && item.name != "rhmi_onHmiEvent") {
        return base
    }
    val out = base.toMutableMap()
    out.remove("spellerText")
    if (item.name == "rhmi_onActionEvent") {
        out.remove("text")
    }
    return out
}

internal fun captureRecordingRawHex(item: StreamItem): String? {
    if (item.name == "rhmi_onActionEvent" && item.semantic["actionId"] == "298") {
        return null
    }
    return item.inlineHex()
}

private fun enrichCdsSemanticForRecording(item: StreamItem): Map<String, String> {
    val semantic = item.semantic.toMutableMap()
    when (item.name) {
        "cds_onPropertyChangedEvent" -> {
            if (!semantic.containsKey("outcome")) {
                val ident = semantic["ident"]
                semantic["outcome"] = when {
                    ident == "0" -> CdsOutcome.PLACEHOLDER
                    !semantic["propertyValue"].isNullOrBlank() || ident != null -> CdsOutcome.RESPONSE
                    else -> CdsOutcome.UNKNOWN
                }
            }
        }
        "_result_cds_getPropertyAsync" -> {
            if (!semantic.containsKey("outcome")) {
                semantic["outcome"] = CdsOutcome.NO_RESPONSE
            }
        }
    }
    return semantic
}
