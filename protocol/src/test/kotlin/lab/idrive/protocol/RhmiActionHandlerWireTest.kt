package lab.idrive.protocol

import lab.idrive.protocol.etch.EtchConstants
import lab.idrive.protocol.etch.EtchFieldReader
import lab.idrive.protocol.etch.EtchFields
import lab.idrive.protocol.etch.EtchInts
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiMeta
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Wire parity for `rhmi_addActionEventHandler` vs AAIdrive F20 journals
 * (args: handle, ident, actionId=-1 — e.g. aaidrive-lab-20261223-162727).
 */
class RhmiActionHandlerWireTest {
    @Test
    fun `etch int minus one is single signed byte`() {
        assertArrayEquals(byteArrayOf(-1), EtchInts.encode(-1L))
        assertEquals(-1L, EtchInts.decode(byteArrayOf(-1), 0)?.value)
    }

    @Test
    fun `action handler encodes handle ident actionId in wire order`() {
        val ident = RhmiMeta.AAIDRIVE_MUSIC.eventIdent
        val payload = RhmiCalls.rhmiAddActionEventHandler(
            messageId = 7_000_000_000_000_042L,
            rhmiHandle = 23,
            encoding = LinkEncoding.TCP_ETCH,
            ident = ident,
            actionId = RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD,
        )
        val fields = EtchFieldReader.read(payload)
        assertEquals(23L, fields.handle)
        assertEquals(ident, fields.ident)
        assertEquals(-1L, fields.actionId)

        val handleAt = fieldTagOffset(payload, EtchFields.handle)
        val identAt = fieldTagOffset(payload, EtchFields.ident)
        val actionAt = fieldTagOffset(payload, EtchFields.actionId)
        assertTrue(handleAt < identAt && identAt < actionAt)
    }

    @Test
    fun `frame is deterministic for AAIdrive music tuple`() {
        val first = RhmiCalls.rhmiAddActionEventHandler(
            messageId = 42L,
            rhmiHandle = 23,
            encoding = LinkEncoding.TCP_ETCH,
            ident = "me.hufman.androidautoidrive.music",
            actionId = -1,
        )
        val second = RhmiCalls.rhmiAddActionEventHandler(
            messageId = 42L,
            rhmiHandle = 23,
            encoding = LinkEncoding.TCP_ETCH,
            ident = "me.hufman.androidautoidrive.music",
            actionId = -1,
        )
        assertArrayEquals(first, second)
        assertEquals(-1L, EtchFieldReader.read(first).actionId)
    }

    private fun fieldTagOffset(etchPayload: ByteArray, field: UInt): Int {
        val hash = intToBytes(field)
        val needle = byteArrayOf(EtchConstants.TC_INT, *hash)
        for (i in 0..etchPayload.size - needle.size) {
            if (needle.indices.all { etchPayload[i + it] == needle[it] }) return i
        }
        error("field $field not in payload")
    }

    private fun intToBytes(value: UInt): ByteArray = byteArrayOf(
        (value shr 24).toByte(),
        (value shr 16).toByte(),
        (value shr 8).toByte(),
        value.toByte(),
    )
}