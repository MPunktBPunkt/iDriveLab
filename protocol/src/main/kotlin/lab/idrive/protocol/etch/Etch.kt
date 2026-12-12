package lab.idrive.protocol.etch

import lab.idrive.protocol.indexOfSubsequence
import lab.idrive.protocol.readU32
import lab.idrive.protocol.writeU32

/**
 * Apache Etch sdbm hash, seed 5381.
 *
 * iDriveSim documents this as the function that resolves F20 Etch headers
 * (`EtchSdbm`, seed 5381, `h = byte + (h << 6) + (h << 16) - h`).
 * BMW remoting names are hashed as `de.bmw.idrive.BMWRemoting.<shortName>`.
 * Evidence: [lab.idrive.protocol.Evidence.SIMULATOR] until a session in this app confirms a hash.
 */
object EtchSdbm {
    private const val PREFIX = "de.bmw.idrive.BMWRemoting."

    fun hash(name: String): UInt {
        var h = 5381u
        for (byte in name.encodeToByteArray()) {
            val value = byte.toUByte().toUInt()
            h = value + (h shl 6) + (h shl 16) - h
        }
        return h
    }

    fun bmwRemoting(shortName: String): UInt = hash(PREFIX + shortName)
}

/**
 * Message names this build can label. A hit means the hash matches the name.
 * It does not mean the head unit has sent that message.
 *
 * The six hashes asserted in tests are the ones printed in iDriveSim `BT-PARAMETERS.md`.
 * `rhmi_onHmiEvent` is named in the research brief and in iDriveSim's Android-helper note.
 * Its hash is computed, not copied from a capture.
 */
object EtchMethods {
    const val BMW_PREFIX = "de.bmw.idrive.BMWRemoting."

    val NAMES: List<String> = listOf(
        "sas_certificate",
        "_result_sas_certificate",
        "sas_login",
        "_result_sas_login",
        "SecurityException",
        "ServiceException",
        "sas_permission",
        "_result_sas_permission",
        "sas_logout",
        "_result_sas_logout",
        "rhmi_getCapabilities",
        "_result_rhmi_getCapabilities",
        "rhmi_checkResource",
        "_result_rhmi_checkResource",
        "rhmi_setResource",
        "_result_rhmi_setResource",
        "rhmi_setData",
        "_result_rhmi_setData",
        "rhmi_setProperty",
        "_result_rhmi_setProperty",
        "rhmi_initialize",
        "_result_rhmi_initialize",
        "rhmi_getState",
        "_result_rhmi_getState",
        "rhmi_create",
        "_result_rhmi_create",
        "rhmi_create_version",
        "_result_rhmi_create_version",
        "rhmi_ackActionEvent",
        "_result_rhmi_ackActionEvent",
        "rhmi_triggerEvent",
        "_result_rhmi_triggerEvent",
        "rhmi_onActionEvent",
        "rhmi_onHmiEvent",
        "rhmi_addActionEventHandler",
        "_result_rhmi_addActionEventHandler",
        "rhmi_addHmiEventHandler",
        "_result_rhmi_addHmiEventHandler",
        "am_create",
        "_result_am_create",
        "am_registerApp",
        "_result_am_registerApp",
        "am_addAppEventHandler",
        "_result_am_addAppEventHandler",
        "am_showLoadingHint",
        "_result_am_showLoadingHint",
        "am_showLoadedSuccessHint",
        "_result_am_showLoadedSuccessHint",
        "am_showLoadedFailHint",
        "_result_am_showLoadedFailHint",
        "am_onAppEvent",
        "_result_am_onAppEvent",
        "cds_create",
        "_result_cds_create",
        "cds_getPropertyAsync",
        "_result_cds_getPropertyAsync",
        "cds_addPropertyChangedEventHandler",
        "_result_cds_addPropertyChangedEventHandler",
        "cds_onPropertyChangedEvent",
        "ver_getVersion",
        "_result_ver_getVersion",
        "cds_getVersion",
        "_result_cds_getVersion",
        "info_getSystemInfo",
        "_result_info_getSystemInfo",
        "av_requestConnection",
        "_result_av_requestConnection",
        "av_connectionGranted",
        "av_playerStateChanged",
        "av_requestPlayerState",
        "_result_av_requestPlayerState",
        "av_multimediaButtonEvent",
        "_result_av_multimediaButtonEvent",
    )

    private val byHash: Map<UInt, String> = NAMES.associateBy { EtchSdbm.bmwRemoting(it) }

    fun nameOf(hash: UInt): String? = byHash[hash]
}

object EtchConstants {
    val MAGIC = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte())
    const val VERSION: Byte = 0x03
    const val TC_NONE: Byte = 0x81.toByte()
    const val TC_BOOL_FALSE: Byte = 0x82.toByte()
    const val TC_BOOL_TRUE: Byte = 0x83.toByte()
    const val TC_BYTE: Byte = 0x84.toByte()
    const val TC_SHORT: Byte = 0x85.toByte()
    const val TC_INT: Byte = 0x86.toByte()
    const val TC_LONG: Byte = 0x87.toByte()
    const val TC_BYTES: Byte = 0x8B.toByte()
    const val TC_ARRAY: Byte = 0x91.toByte()
    const val TC_EMPTY_STRING: Byte = 0x92.toByte()
    const val TC_STRING: Byte = 0x93.toByte()
    const val TC_STRUCT: Byte = 0x94.toByte()
    const val TC_CUSTOM: Byte = 0x95.toByte()
    const val TC_ANY: Byte = 0x96.toByte()

    /** Local safety cap. Not a documented protocol maximum. */
    const val MAX_BODY = 8 * 1024 * 1024
}

data class EtchMessage(
    val raw: ByteArray,
    val body: ByteArray,
    val knownFraming: Boolean,
    val knownHash: Boolean,
    val knownMethod: Boolean,
    val typeHash: UInt?,
    val method: String?,
)

/**
 * Reassembles Etch envelopes out of BCL DATA payloads.
 * One payload is not assumed to be one message, and one message may span payloads.
 */
class EtchReassembler {
    private var pending = ByteArray(0)
    private var faultMessage: String? = null

    val fault: String? get() = faultMessage

    fun pendingBytes(): ByteArray = pending.copyOf()

    fun feed(payload: ByteArray): List<EtchPiece> {
        if (faultMessage != null) {
            pending = pending + payload
            return listOf(EtchPiece.Fault(faultMessage!!, pending.copyOf()))
        }
        if (payload.isNotEmpty()) {
            pending = pending + payload
        }
        val pieces = mutableListOf<EtchPiece>()
        while (faultMessage == null) {
            if (pending.isEmpty()) {
                break
            }
            if (pending.size < EtchConstants.MAGIC.size) {
                if (!isMagicPrefix(pending)) {
                    pieces += EtchPiece.Unknown(pending.copyOf(), "short payload is not an Etch magic prefix")
                    pending = ByteArray(0)
                }
                break
            }
            if (!pending.startsWithMagic()) {
                val next = indexOfSubsequence(pending, EtchConstants.MAGIC, from = 1)
                if (next < 0) {
                    pieces += EtchPiece.Unknown(pending.copyOf(), "payload does not start with DEADBEEF")
                    pending = ByteArray(0)
                    break
                }
                pieces += EtchPiece.Unknown(
                    pending.copyOfRange(0, next),
                    "bytes before the next DEADBEEF",
                )
                pending = pending.copyOfRange(next, pending.size)
                continue
            }
            if (pending.size < 8) {
                break
            }
            val bodyLength = readU32(pending, 4)
            if (bodyLength > EtchConstants.MAX_BODY) {
                faultMessage = "Etch body length $bodyLength exceeds local max ${EtchConstants.MAX_BODY}"
                pieces += EtchPiece.Fault(faultMessage!!, pending.copyOf())
                break
            }
            val total = 8 + bodyLength.toInt()
            if (pending.size < total) {
                break
            }
            val raw = pending.copyOfRange(0, total)
            val body = pending.copyOfRange(8, total)
            pending = pending.copyOfRange(total, pending.size)
            pieces += EtchPiece.Message(describe(raw, body))
        }
        return pieces
    }

    private fun describe(raw: ByteArray, body: ByteArray): EtchMessage {
        val hash = typeHash(body)
        val method = hash?.let { EtchMethods.nameOf(it) }
        return EtchMessage(
            raw = raw,
            body = body,
            knownFraming = true,
            knownHash = hash != null,
            knownMethod = method != null,
            typeHash = hash,
            method = method,
        )
    }

    private fun isMagicPrefix(data: ByteArray): Boolean {
        for (i in data.indices) {
            if (data[i] != EtchConstants.MAGIC[i]) {
                return false
            }
        }
        return true
    }

    private fun ByteArray.startsWithMagic(): Boolean {
        if (size < EtchConstants.MAGIC.size) {
            return false
        }
        for (i in EtchConstants.MAGIC.indices) {
            if (this[i] != EtchConstants.MAGIC[i]) {
                return false
            }
        }
        return true
    }
}

sealed interface EtchPiece {
    data class Message(val message: EtchMessage) : EtchPiece
    data class Unknown(val raw: ByteArray, val reason: String) : EtchPiece
    data class Fault(val reason: String, val pending: ByteArray) : EtchPiece
}

/**
 * Type hash layout used by iDriveSim's Etch codec: body begins with version 0x03,
 * TC_INT, then a 4-byte big-endian hash. Evidence: SIMULATOR.
 */
fun typeHash(body: ByteArray): UInt? {
    if (body.size < 6) {
        return null
    }
    if (body[0] != EtchConstants.VERSION || body[1] != EtchConstants.TC_INT) {
        return null
    }
    return readU32(body, 2).toUInt()
}

fun etchWrap(body: ByteArray): ByteArray {
    val raw = ByteArray(8 + body.size)
    EtchConstants.MAGIC.copyInto(raw)
    writeU32(raw, 4, body.size.toLong())
    body.copyInto(raw, destinationOffset = 8)
    return raw
}

/**
 * Minimal top-level message body so tests can build a hash without a vehicle capture.
 * Layout: version, TC_INT, type hash, tiny field-count 0, TC_NONE.
 */
fun syntheticMessageBody(typeHash: UInt): ByteArray {
    val body = ByteArray(8)
    body[0] = EtchConstants.VERSION
    body[1] = EtchConstants.TC_INT
    writeU32(body, 2, typeHash.toLong())
    body[6] = 0
    body[7] = EtchConstants.TC_NONE
    return body
}
