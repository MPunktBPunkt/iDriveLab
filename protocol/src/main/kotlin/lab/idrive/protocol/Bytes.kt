package lab.idrive.protocol

internal fun readU16(data: ByteArray, offset: Int): Int {
    return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
}

internal fun readU32(data: ByteArray, offset: Int): Long {
    return ((data[offset].toLong() and 0xFF) shl 24) or
        ((data[offset + 1].toLong() and 0xFF) shl 16) or
        ((data[offset + 2].toLong() and 0xFF) shl 8) or
        (data[offset + 3].toLong() and 0xFF)
}

internal fun writeU16(data: ByteArray, offset: Int, value: Int) {
    data[offset] = (value ushr 8).toByte()
    data[offset + 1] = value.toByte()
}

internal fun writeU32(data: ByteArray, offset: Int, value: Long) {
    data[offset] = (value ushr 24).toByte()
    data[offset + 1] = (value ushr 16).toByte()
    data[offset + 2] = (value ushr 8).toByte()
    data[offset + 3] = value.toByte()
}

fun ByteArray.toHex(): String = joinToString(separator = "") { "%02x".format(it) }

internal fun ByteArray.startsWith(prefix: ByteArray): Boolean {
    if (size < prefix.size) {
        return false
    }
    for (i in prefix.indices) {
        if (this[i] != prefix[i]) {
            return false
        }
    }
    return true
}

internal fun ByteArray.containsSubsequence(needle: ByteArray): Boolean {
    if (needle.isEmpty() || size < needle.size) {
        return false
    }
    val last = size - needle.size
    for (start in 0..last) {
        var matches = true
        for (i in needle.indices) {
            if (this[start + i] != needle[i]) {
                matches = false
                break
            }
        }
        if (matches) {
            return true
        }
    }
    return false
}

internal fun indexOfSubsequence(data: ByteArray, needle: ByteArray, from: Int = 0): Int {
    if (needle.isEmpty() || data.size < from + needle.size) {
        return -1
    }
    val last = data.size - needle.size
    for (start in from..last) {
        var matches = true
        for (i in needle.indices) {
            if (data[start + i] != needle[i]) {
                matches = false
                break
            }
        }
        if (matches) {
            return start
        }
    }
    return -1
}
