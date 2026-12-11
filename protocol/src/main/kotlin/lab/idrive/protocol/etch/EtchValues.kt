package lab.idrive.protocol.etch

import lab.idrive.protocol.readU32
import lab.idrive.protocol.writeU32
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Subset of Apache Etch tagged values needed to round-trip a string map.
 *
 * The struct layout follows iDriveSim `EtchCodec.EncodeStringMap`, which describes
 * it as the F20 `_Etch_Map` shape. Evidence: SIMULATOR. If a captured map does not
 * match, [EtchStringMap.decode] returns null and the raw envelope stays intact.
 *
 * Integer encoding follows the phone comment in that codec: values from -64 through
 * 127 are a single byte, because type codes occupy 0x80..0xBF. The iDriveSim encoder
 * instead writes TC_BYTE for lengths 32..127. This decoder accepts both.
 */
object EtchInts {
    fun encode(value: Long): ByteArray {
        if (value in -64..127) {
            return byteArrayOf(value.toByte())
        }
        if (value in Byte.MIN_VALUE.toLong()..Byte.MAX_VALUE.toLong()) {
            return byteArrayOf(EtchConstants.TC_BYTE, value.toByte())
        }
        if (value in Short.MIN_VALUE.toLong()..Short.MAX_VALUE.toLong()) {
            return byteArrayOf(
                EtchConstants.TC_SHORT,
                (value ushr 8).toByte(),
                value.toByte(),
            )
        }
        if (value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            val intValue = value.toInt()
            return byteArrayOf(
                EtchConstants.TC_INT,
                (intValue ushr 24).toByte(),
                (intValue ushr 16).toByte(),
                (intValue ushr 8).toByte(),
                intValue.toByte(),
            )
        }
        val encoded = ByteArray(9)
        encoded[0] = EtchConstants.TC_LONG
        ByteBuffer.wrap(encoded, 1, 8).order(ByteOrder.BIG_ENDIAN).putLong(value)
        return encoded
    }

    /**
     * Message ids in the lab phone script are always an 8-byte long.
     * A small id must not collapse to a single byte.
     */
    fun encodeMessageId(value: Long): ByteArray {
        val encoded = ByteArray(9)
        encoded[0] = EtchConstants.TC_LONG
        ByteBuffer.wrap(encoded, 1, 8).order(ByteOrder.BIG_ENDIAN).putLong(value)
        return encoded
    }

    fun decode(data: ByteArray, offset: Int): Decoded? {
        if (offset >= data.size) {
            return null
        }
        val tag = data[offset].toInt() and 0xFF
        if (tag <= 0x7F) {
            return Decoded(tag.toLong(), 1)
        }
        if (tag >= 0xC0) {
            return Decoded(data[offset].toLong(), 1)
        }
        return when (data[offset]) {
            EtchConstants.TC_BYTE -> {
                if (offset + 1 >= data.size) {
                    null
                } else {
                    Decoded(data[offset + 1].toLong(), 2)
                }
            }
            EtchConstants.TC_SHORT -> {
                if (offset + 2 >= data.size) {
                    null
                } else {
                    val value = ((data[offset + 1].toInt() and 0xFF) shl 8) or (data[offset + 2].toInt() and 0xFF)
                    Decoded(value.toShort().toLong(), 3)
                }
            }
            EtchConstants.TC_INT -> {
                if (offset + 4 >= data.size) {
                    null
                } else {
                    Decoded(readU32(data, offset + 1).toInt().toLong(), 5)
                }
            }
            EtchConstants.TC_LONG -> {
                if (offset + 8 >= data.size) {
                    null
                } else {
                    val value = ByteBuffer.wrap(data, offset + 1, 8).order(ByteOrder.BIG_ENDIAN).long
                    Decoded(value, 9)
                }
            }
            else -> null
        }
    }

    data class Decoded(val value: Long, val size: Int)
}

object EtchStrings {
    fun encode(text: String): ByteArray {
        if (text.isEmpty()) {
            return byteArrayOf(EtchConstants.TC_EMPTY_STRING)
        }
        val utf8 = text.encodeToByteArray()
        val length = EtchInts.encode(utf8.size.toLong())
        return byteArrayOf(EtchConstants.TC_STRING) + length + utf8
    }

    /** Length coded as TC_BYTE, which is the other shape the phone comment distinguishes. */
    fun encodeWithExplicitByteLength(text: String): ByteArray {
        val utf8 = text.encodeToByteArray()
        require(utf8.size in 0..255)
        return byteArrayOf(EtchConstants.TC_STRING, EtchConstants.TC_BYTE, utf8.size.toByte()) + utf8
    }

    fun decode(data: ByteArray, offset: Int): Decoded? {
        if (offset >= data.size) {
            return null
        }
        if (data[offset] == EtchConstants.TC_EMPTY_STRING) {
            return Decoded("", 1)
        }
        if (data[offset] != EtchConstants.TC_STRING) {
            return null
        }
        val length = EtchInts.decode(data, offset + 1) ?: return null
        if (length.value < 0) {
            return null
        }
        val start = offset + 1 + length.size
        val end = start + length.value.toInt()
        if (end > data.size) {
            return null
        }
        val text = data.copyOfRange(start, end).decodeToString()
        return Decoded(text, end - offset)
    }

    data class Decoded(val text: String, val size: Int)

    /** Every decoded `TC_STRING` / empty string in a struct body (best-effort scan). */
    fun collectAll(data: ByteArray): List<String> {
        val out = ArrayList<String>()
        var offset = 0
        while (offset < data.size) {
            val decoded = decode(data, offset)
            if (decoded != null) {
                if (decoded.text.isNotEmpty()) {
                    out += decoded.text
                }
                offset += decoded.size
            } else {
                offset += 1
            }
        }
        return out
    }
}

object EtchStringMap {
    private val mapHash: UInt = EtchSdbm.hash("_Etch_Map")
    private val keysAndValues: UInt = EtchSdbm.hash("keysAndValues")

    fun encode(entries: Map<String, String>): ByteArray {
        val flat = ArrayList<ByteArray>(entries.size * 2)
        for ((key, value) in entries) {
            flat += EtchStrings.encode(key)
            flat += EtchStrings.encode(value)
        }
        return encodeCustom(flat)
    }

    fun decode(data: ByteArray): Map<String, String>? {
        var pos = 0
        if (!expect(data, pos, EtchConstants.TC_CUSTOM)) {
            return null
        }
        pos += 1
        if (!expect(data, pos, EtchConstants.TC_INT)) {
            return null
        }
        pos += 1
        if (pos + 4 > data.size || readU32(data, pos).toUInt() != mapHash) {
            return null
        }
        pos += 4
        val fieldCount = EtchInts.decode(data, pos) ?: return null
        if (fieldCount.value != 1L) {
            return null
        }
        pos += fieldCount.size
        if (!expect(data, pos, EtchConstants.TC_INT)) {
            return null
        }
        pos += 1
        if (pos + 4 > data.size || readU32(data, pos).toUInt() != keysAndValues) {
            return null
        }
        pos += 4
        if (!expect(data, pos, EtchConstants.TC_ARRAY) || !expect(data, pos + 1, EtchConstants.TC_ANY)) {
            return null
        }
        pos += 2
        val dimensions = EtchInts.decode(data, pos) ?: return null
        if (dimensions.value != 1L) {
            return null
        }
        pos += dimensions.size
        val count = EtchInts.decode(data, pos) ?: return null
        if (count.value < 0 || count.value > Int.MAX_VALUE) {
            return null
        }
        pos += count.size
        val values = ArrayList<String>(count.value.toInt())
        repeat(count.value.toInt()) {
            val decoded = EtchStrings.decode(data, pos) ?: return null
            values += decoded.text
            pos += decoded.size
        }
        if (!expect(data, pos, EtchConstants.TC_NONE) || !expect(data, pos + 1, EtchConstants.TC_NONE)) {
            return null
        }
        if (pos + 2 > data.size || values.size % 2 != 0) {
            return null
        }
        val map = linkedMapOf<String, String>()
        var index = 0
        while (index < values.size) {
            map[values[index]] = values[index + 1]
            index += 2
        }
        return map
    }

    private fun encodeCustom(flat: List<ByteArray>): ByteArray {
        val parts = ArrayList<Byte>()
        parts += EtchConstants.TC_ARRAY
        parts += EtchConstants.TC_ANY
        parts.addAll(EtchInts.encode(1).asList())
        parts.addAll(EtchInts.encode(flat.size.toLong()).asList())
        for (part in flat) {
            parts.addAll(part.asList())
        }
        parts += EtchConstants.TC_NONE

        val custom = ArrayList<Byte>()
        custom += EtchConstants.TC_CUSTOM
        custom += EtchConstants.TC_INT
        val hashBytes = ByteArray(4)
        writeU32(hashBytes, 0, mapHash.toLong())
        custom.addAll(hashBytes.asList())
        custom.addAll(EtchInts.encode(1).asList())
        custom += EtchConstants.TC_INT
        val fieldBytes = ByteArray(4)
        writeU32(fieldBytes, 0, keysAndValues.toLong())
        custom.addAll(fieldBytes.asList())
        custom.addAll(parts)
        custom += EtchConstants.TC_NONE
        return custom.toByteArray()
    }

    private fun expect(data: ByteArray, offset: Int, value: Byte): Boolean {
        return offset < data.size && data[offset] == value
    }
}
