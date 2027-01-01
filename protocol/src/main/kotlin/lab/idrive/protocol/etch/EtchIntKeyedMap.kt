package lab.idrive.protocol.etch

import lab.idrive.protocol.readU32

/**
 * Decodes Etch `_Etch_Map` with int keys (RHMI `args` on HU callbacks).
 * Evidence: F20 capture 005 `rhmi_onActionEvent` arg key `1` = listIndex.
 */
object EtchIntKeyedMap {
    private val mapHash: UInt = EtchSdbm.hash("_Etch_Map")
    private val keysAndValues: UInt = EtchSdbm.hash("keysAndValues")

    sealed class Value {
        data class IntVal(val v: Long) : Value()
        data class BoolVal(val v: Boolean) : Value()
        data class StrVal(val v: String) : Value()
        data object NullVal : Value()
    }

    fun decodeAt(data: ByteArray, offset: Int): Map<Int, Value>? {
        if (offset < 0 || offset >= data.size) return null
        return decodeBlob(data, offset)
    }

    private fun decodeBlob(data: ByteArray, start: Int): Map<Int, Value>? {
        var pos = start
        if (!expect(data, pos, EtchConstants.TC_CUSTOM)) return null
        pos++
        if (!expect(data, pos, EtchConstants.TC_INT)) return null
        pos += 1
        if (pos + 4 > data.size || readU32(data, pos).toUInt() != mapHash) return null
        pos += 4
        val fieldCount = EtchInts.decode(data, pos) ?: return null
        if (fieldCount.value != 1L) return null
        pos += fieldCount.size
        if (!expect(data, pos, EtchConstants.TC_INT)) return null
        pos += 1
        if (pos + 4 > data.size || readU32(data, pos).toUInt() != keysAndValues) return null
        pos += 4
        if (!expect(data, pos, EtchConstants.TC_ARRAY) || !expect(data, pos + 1, EtchConstants.TC_ANY)) return null
        pos += 2
        val dimensions = EtchInts.decode(data, pos) ?: return null
        if (dimensions.value != 1L) return null
        pos += dimensions.size
        val count = EtchInts.decode(data, pos) ?: return null
        if (count.value < 0 || count.value % 2 != 0L) return null
        pos += count.size
        val out = linkedMapOf<Int, Value>()
        var pairs = count.value / 2
        while (pairs-- > 0) {
            val keyDecoded = EtchInts.decode(data, pos) ?: return null
            pos += keyDecoded.size
            val (value, size) = readValue(data, pos) ?: return null
            pos += size
            out[keyDecoded.value.toInt()] = value
        }
        return out
    }

    private fun readValue(data: ByteArray, offset: Int): Pair<Value, Int>? {
        if (offset >= data.size) return null
        return when (data[offset]) {
            EtchConstants.TC_BOOL_TRUE -> Value.BoolVal(true) to 1
            EtchConstants.TC_BOOL_FALSE -> Value.BoolVal(false) to 1
            0x80.toByte() -> Value.NullVal to 1
            else -> {
                EtchInts.decode(data, offset)?.let { Value.IntVal(it.value) to it.size }
                    ?: EtchStrings.decode(data, offset)?.let { Value.StrVal(it.text) to it.size }
            }
        }
    }

    private fun expect(data: ByteArray, offset: Int, value: Byte): Boolean =
        offset < data.size && data[offset] == value
}