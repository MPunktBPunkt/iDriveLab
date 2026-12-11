package lab.idrive.protocol.etch

/**
 * Apache Etch `TC_BYTES` values. Used for `sas_certificate` / `sas_login` payloads.
 * Evidence for field placement: SIMULATOR (iDriveSim `EtchCodec.EncodeBytes`).
 */
object EtchBytes {
    fun encode(data: ByteArray): ByteArray {
        val length = EtchInts.encode(data.size.toLong())
        return byteArrayOf(EtchConstants.TC_BYTES) + length + data
    }

    fun decode(data: ByteArray, offset: Int): Decoded? {
        if (offset >= data.size || data[offset] != EtchConstants.TC_BYTES) {
            return null
        }
        val length = EtchInts.decode(data, offset + 1) ?: return null
        val start = offset + 1 + length.size
        val size = length.value.toInt()
        if (size < 0 || start + size > data.size) {
            return null
        }
        return Decoded(data.copyOfRange(start, start + size), start + size - offset)
    }

    data class Decoded(val bytes: ByteArray, val consumed: Int)
}