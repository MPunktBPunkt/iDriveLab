package lab.idrive.protocol.bcl

import lab.idrive.protocol.containsSubsequence
import lab.idrive.protocol.readU16
import lab.idrive.protocol.readU32
import lab.idrive.protocol.startsWith
import lab.idrive.protocol.writeU16
import lab.idrive.protocol.writeU32

/**
 * BCL wire constants documented by iDriveSim (`BT-PARAMETERS.md`, `BclConstants`).
 *
 * Evidence for the values is [lab.idrive.protocol.Evidence.SIMULATOR]: this repository
 * has not yet recorded them on a vehicle. The decoder still keeps every byte.
 */
object BclConstants {
    val INIT_MAGIC = byteArrayOf(0x12, 0x34, 0x56, 0x78)
    val KNOCK_MAGIC = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte())
    val KNOCK_TAG = byteArrayOf(0xDE.toByte(), 0xAD.toByte())
    val KNOCK_TRAILER = byteArrayOf(
        0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte(), 0xBE.toByte(), 0xEF.toByte(),
    )

    /**
     * ASCII UUID inside the 56-byte lab knock envelope.
     * Source: iDriveSim `BclConstants.KnockUuidSerial`. Not a private key.
     */
    val KNOCK_UUID = "0e9b90c4-cbe1-4742-8283-d367e9a56619".encodeToByteArray()

    val WATCHDOG_PING = byteArrayOf(0x13, 0x37, 0x13, 0x37)

    const val HEADER_SIZE = 8
    const val KNOCK_SIZE = 56

    /** F20 handshake bufferSize 0x4000. A local ceiling, not a claim about every PDU. */
    const val MAX_PAYLOAD_FIELD = 0x4000

    const val ETCH_PORT = 4004
    const val WATCHDOG_PORT = 5001

    const val MAX_PENDING = 8 * 1024 * 1024
}

enum class BclCommand(val code: Int) {
    OPEN(1),
    DATA(2),
    CLOSE(3),
    HANDSHAKE(4),
    SELECT_PROTO(5),
    DATA_ACK(6),
    ACK(7),
    KNOCK(8),
    LAUNCH(9),
    HANGUP(10),
    BROADCAST(11),
    REGISTER(12),
    ;

    companion object {
        fun from(code: Int): BclCommand? = entries.firstOrNull { it.code == code }
    }
}

data class BclFrame(
    val command: Int,
    val src: Int,
    val dest: Int,
    val payload: ByteArray,
    val raw: ByteArray,
    val knownCommand: BclCommand?,
)

sealed interface BclEvent {
    data class Init(val raw: ByteArray) : BclEvent
    data class Knock(val raw: ByteArray) : BclEvent
    data class Frame(val frame: BclFrame) : BclEvent
}

data class BclFeed(
    val events: List<BclEvent>,
    val incomplete: Boolean,
    val fault: String?,
)

/**
 * Streaming BCL decoder.
 *
 * A read is not a frame. Bytes stay in [pendingBytes] until a full INIT, knock
 * envelope, or header-plus-payload is available. A fault does not discard the buffer.
 *
 * Command numbers and the 8-byte big-endian header match the iDriveSim desk enum.
 * Unknown command numbers become frames with [BclFrame.knownCommand] null.
 */
class BclDecoder(
    private val maxPayload: Int = BclConstants.MAX_PAYLOAD_FIELD,
) {
    private var pending = ByteArray(0)
    private var faultMessage: String? = null

    val fault: String? get() = faultMessage

    fun pendingBytes(): ByteArray = pending.copyOf()

    fun reset() {
        pending = ByteArray(0)
        faultMessage = null
    }

    fun feed(data: ByteArray): BclFeed {
        if (data.isNotEmpty()) {
            pending = pending + data
        }
        if (faultMessage == null && pending.size > BclConstants.MAX_PENDING) {
            faultMessage = "BCL buffer exceeded ${BclConstants.MAX_PENDING} bytes"
        }
        if (faultMessage != null) {
            return BclFeed(emptyList(), incomplete = pending.isNotEmpty(), fault = faultMessage)
        }

        val events = mutableListOf<BclEvent>()
        while (faultMessage == null) {
            if (pending.size >= BclConstants.INIT_MAGIC.size && pending.startsWith(BclConstants.INIT_MAGIC)) {
                events += BclEvent.Init(pending.copyOfRange(0, BclConstants.INIT_MAGIC.size))
                pending = pending.copyOfRange(BclConstants.INIT_MAGIC.size, pending.size)
                continue
            }

            if (pending.size >= BclConstants.KNOCK_MAGIC.size && pending.startsWith(BclConstants.KNOCK_MAGIC)) {
                if (pending.size < BclConstants.KNOCK_MAGIC.size + BclConstants.KNOCK_TAG.size) {
                    return BclFeed(events, incomplete = true, fault = null)
                }
                val tag = pending.copyOfRange(
                    BclConstants.KNOCK_MAGIC.size,
                    BclConstants.KNOCK_MAGIC.size + BclConstants.KNOCK_TAG.size,
                )
                if (!tag.contentEquals(BclConstants.KNOCK_TAG)) {
                    faultMessage = "DEADBEEF at the BCL layer is neither INIT nor the 56-byte knock tag"
                    break
                }
                if (pending.size < BclConstants.KNOCK_SIZE) {
                    return BclFeed(events, incomplete = true, fault = null)
                }
                val envelope = pending.copyOfRange(0, BclConstants.KNOCK_SIZE)
                if (!isLabKnock(envelope)) {
                    faultMessage = "DEADBEEF DEAD prefix does not match the 56-byte lab knock envelope"
                    break
                }
                events += BclEvent.Knock(envelope)
                pending = pending.copyOfRange(BclConstants.KNOCK_SIZE, pending.size)
                continue
            }

            if (pending.size < BclConstants.HEADER_SIZE) {
                return BclFeed(events, incomplete = pending.isNotEmpty(), fault = null)
            }

            val command = readU16(pending, 0)
            val src = readU16(pending, 2)
            val dest = readU16(pending, 4)
            val length = readU16(pending, 6)
            if (length > maxPayload) {
                faultMessage = "BCL payload length $length exceeds local max $maxPayload"
                break
            }
            val total = BclConstants.HEADER_SIZE + length
            if (pending.size < total) {
                return BclFeed(events, incomplete = true, fault = null)
            }
            val raw = pending.copyOfRange(0, total)
            val payload = pending.copyOfRange(BclConstants.HEADER_SIZE, total)
            pending = pending.copyOfRange(total, pending.size)
            events += BclEvent.Frame(
                BclFrame(
                    command = command,
                    src = src,
                    dest = dest,
                    payload = payload,
                    raw = raw,
                    knownCommand = BclCommand.from(command),
                ),
            )
        }
        return BclFeed(events, incomplete = pending.isNotEmpty(), fault = faultMessage)
    }

    private fun isLabKnock(envelope: ByteArray): Boolean {
        return envelope.containsSubsequence(BclConstants.KNOCK_UUID) &&
            envelope.containsSubsequence(BclConstants.KNOCK_TRAILER)
    }
}

object BclEncoder {
    fun initMagic(): ByteArray = BclConstants.INIT_MAGIC.copyOf()

    fun frame(command: Int, src: Int, dest: Int, payload: ByteArray): ByteArray {
        require(payload.size <= 0xFFFF) { "payload does not fit in a BCL length field" }
        val raw = ByteArray(BclConstants.HEADER_SIZE + payload.size)
        writeU16(raw, 0, command)
        writeU16(raw, 2, src)
        writeU16(raw, 4, dest)
        writeU16(raw, 6, payload.size)
        payload.copyInto(raw, destinationOffset = BclConstants.HEADER_SIZE)
        return raw
    }

    /** HANDSHAKE payload: version u16, instanceId u16, bufferSize u32, all big-endian. */
    fun handshakePayload(version: Int, instanceId: Int, bufferSize: Long): ByteArray {
        val payload = ByteArray(8)
        writeU16(payload, 0, version)
        writeU16(payload, 2, instanceId)
        writeU32(payload, 4, bufferSize)
        return payload
    }

    fun dataAckPayload(ackedFrameTotalLength: Long): ByteArray {
        val payload = ByteArray(4)
        writeU32(payload, 0, ackedFrameTotalLength)
        return payload
    }
}

data class HandshakeFields(
    val version: Int,
    val instanceId: Int,
    val bufferSize: Long,
    val extraBytes: Int,
    /** True only when the three numbers match the iDriveSim F20 reference (v5, iid 14, 0x4000). */
    val matchesF20Reference: Boolean,
)

fun parseHandshake(payload: ByteArray): HandshakeFields? {
    if (payload.size < 8) {
        return null
    }
    val version = readU16(payload, 0)
    val instanceId = readU16(payload, 2)
    val bufferSize = readU32(payload, 4)
    return HandshakeFields(
        version = version,
        instanceId = instanceId,
        bufferSize = bufferSize,
        extraBytes = payload.size - 8,
        matchesF20Reference = version == 5 && instanceId == 14 && bufferSize == 0x4000L,
    )
}
