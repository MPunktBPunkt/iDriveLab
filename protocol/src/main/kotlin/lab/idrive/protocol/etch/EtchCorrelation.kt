package lab.idrive.protocol.etch

import lab.idrive.protocol.readU32

internal data class EtchCorrelation(val messageId: Long?, val inReplyTo: Long?)

/**
 * Walk one complete Etch body. Unlike the best-effort [EtchFieldReader] scan, this
 * must never interpret bytes inside an opaque value or nested field as a reply ID.
 * Unsupported shapes and ambiguous or incomplete structures yield no correlation.
 */
internal class EtchCorrelationReader(private val body: ByteArray) {
    private var offset = 0
    private var messageId: Long? = null
    private var inReplyTo: Long? = null

    fun read(): EtchCorrelation? {
        if (!consume(EtchConstants.VERSION) || !struct(0) || offset != body.size) return null
        return EtchCorrelation(messageId, inReplyTo)
    }

    private fun struct(depth: Int): Boolean {
        hash() ?: return false // Type hash
        val fields = count() ?: return false
        var seenMessageId = false
        var seenInReplyTo = false
        repeat(fields) {
            val field = hash() ?: return false
            if (depth == 0) {
                when (field) {
                    EtchFields.messageId -> {
                        if (seenMessageId) return false
                        seenMessageId = true
                        messageId = positiveId()
                    }
                    EtchFields.inReplyTo -> {
                        if (seenInReplyTo) return false
                        seenInReplyTo = true
                        inReplyTo = positiveId()
                    }
                }
            }
            if (!skipValue(depth)) return false
        }
        return consume(EtchConstants.TC_NONE)
    }

    private fun positiveId(): Long? = EtchInts.decode(body, offset)?.value?.takeIf { it > 0 }

    private fun skipValue(depth: Int): Boolean {
        if (depth >= MAX_DEPTH || offset >= body.size) return false
        when (body[offset]) {
            TC_NULL, EtchConstants.TC_BOOL_FALSE, EtchConstants.TC_BOOL_TRUE,
            EtchConstants.TC_EMPTY_STRING -> offset++
            EtchConstants.TC_BYTES, EtchConstants.TC_STRING -> {
                offset++
                val length = count() ?: return false
                offset += length
            }
            EtchConstants.TC_CUSTOM, EtchConstants.TC_STRUCT -> {
                offset++
                return struct(depth + 1)
            }
            EtchConstants.TC_ARRAY -> {
                offset++
                // The one-dimensional tagged arrays used by EtchNested and EtchStringMap.
                if (!consume(EtchConstants.TC_ANY) || count() != 1) return false
                val elements = count() ?: return false
                repeat(elements) { if (!skipValue(depth + 1)) return false }
                return consume(EtchConstants.TC_NONE)
            }
            else -> offset += EtchInts.decode(body, offset)?.size ?: return false
        }
        return true
    }

    private fun hash(): UInt? {
        if (!consume(EtchConstants.TC_INT) || body.size - offset < 4) return null
        val hash = readU32(body, offset).toUInt()
        offset += 4
        return hash
    }

    private fun count(): Int? {
        val decoded = EtchInts.decode(body, offset) ?: return null
        offset += decoded.size
        if (decoded.value < 0 || decoded.value > body.size - offset) return null
        return decoded.value.toInt()
    }

    private fun consume(tag: Byte): Boolean {
        if (body.getOrNull(offset) != tag) return false
        offset++
        return true
    }

    private companion object {
        const val TC_NULL: Byte = 0x80.toByte()
        const val MAX_DEPTH = 32
    }
}
