package lab.idrive.protocol.etch

import lab.idrive.protocol.Evidence

/**
 * Unpacks the string map inside `_result_rhmi_getCapabilities`.
 * The map uses iDriveSim's `_Etch_Map` / `keysAndValues` shape ([EtchStringMap]).
 * Evidence stays SIMULATOR until an F20 capture confirms the same layout.
 */
object RhmiCapabilitiesDecoder {
    data class Decoded(
        val entries: Map<String, String>,
        val evidence: String = Evidence.SIMULATOR,
        val note: String = "Decoded from _result_rhmi_getCapabilities via EtchStringMap.",
    )

    fun decodeFromEnvelope(envelope: ByteArray): Decoded? {
        if (envelope.size < 8) {
            return null
        }
        val magic = EtchConstants.MAGIC
        if (!envelope.copyOfRange(0, 4).contentEquals(magic)) {
            return decodeFromBody(envelope)
        }
        val length = readBodyLength(envelope) ?: return null
        if (envelope.size < 8 + length) {
            return null
        }
        return decodeFromBody(envelope.copyOfRange(8, 8 + length))
    }

    fun decodeFromBody(body: ByteArray): Decoded? {
        val map = locateStringMap(body) ?: return null
        return Decoded(entries = map)
    }

    private fun readBodyLength(envelope: ByteArray): Int? {
        if (envelope.size < 8) {
            return null
        }
        val length = ((envelope[4].toLong() and 0xFF) shl 24) or
            ((envelope[5].toLong() and 0xFF) shl 16) or
            ((envelope[6].toLong() and 0xFF) shl 8) or
            (envelope[7].toLong() and 0xFF)
        if (length < 0 || length > EtchConstants.MAX_BODY) {
            return null
        }
        return length.toInt()
    }

    internal fun locateStringMap(body: ByteArray): Map<String, String>? {
        EtchStringMap.decode(body)?.let { return it }
        var best: Map<String, String>? = null
        var index = 0
        while (index < body.size) {
            if (body[index] == EtchConstants.TC_CUSTOM) {
                EtchStringMap.decode(body.copyOfRange(index, body.size))?.let { candidate ->
                    if (best == null || candidate.size > best.size) {
                        best = candidate
                    }
                }
            }
            index += 1
        }
        val dataField = EtchFieldReader.bytesField(body, EtchFields.data)
        if (dataField != null) {
            EtchStringMap.decode(dataField)?.let { return it }
            index = 0
            while (index < dataField.size) {
                if (dataField[index] == EtchConstants.TC_CUSTOM) {
                    EtchStringMap.decode(dataField.copyOfRange(index, dataField.size))?.let { candidate ->
                        val previous = best
                        if (previous == null || candidate.size > previous.size) {
                            best = candidate
                        }
                    }
                }
                index += 1
            }
        }
        return best
    }
}