package lab.idrive.capture

import lab.idrive.domain.Direction
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.inlineHex
import lab.idrive.session.EventNames
import lab.idrive.session.RecordingSession
import lab.idrive.session.SessionEventDraft
import java.time.Instant

/**
 * Turns socket bytes into session events. It does not open Bluetooth and it does not speak SSH.
 * Connect writes [initMagic]. Menu and register frames are separate writes from the caller.
 */
class CapturePipeline(
    private val recording: RecordingSession,
    private val clock: () -> Instant = { Instant.now() },
) {
    private val fromHeadUnit = ResearchStreamDecoder()
    private val toHeadUnit = ResearchStreamDecoder()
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
                        "note" to "RFCOMM socket opened by this app. Channel 10 is not tried automatically.",
                    ),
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
            val saved = recording.append(
                SessionEventDraft(
                    timestamp = now,
                    direction = direction,
                    name = item.name,
                    unknown = item.unknown,
                    evidence = item.evidence,
                    protocol = item.protocol,
                    semantic = item.semantic,
                    rawHex = item.inlineHex(),
                    packetSeq = packetSeq,
                ),
            )
            onEvent(saved)
        }
    }
}
