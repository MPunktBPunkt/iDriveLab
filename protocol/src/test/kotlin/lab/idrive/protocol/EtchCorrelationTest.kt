package lab.idrive.protocol

import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.etch.EtchBytes
import lab.idrive.protocol.etch.EtchConstants
import lab.idrive.protocol.etch.EtchFields
import lab.idrive.protocol.etch.EtchInts
import lab.idrive.protocol.etch.EtchNested
import lab.idrive.protocol.etch.EtchSdbm
import lab.idrive.protocol.etch.EtchStrings
import lab.idrive.protocol.etch.EtchStruct
import lab.idrive.protocol.etch.etchWrap
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.StreamMode
import lab.idrive.protocol.stream.inReplyTo
import lab.idrive.protocol.stream.messageId
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EtchCorrelationTest {
    @Test
    fun `simulator reply has distinct IDs and a nested capabilities map`() {
        val body = javaClass.getResourceAsStream("/capabilities-simulator-5313.bin")!!.use { it.readBytes() }
        val wire = etchWrap(body)
        val item = tcp(wire)
        assertEquals("203", item.protocol["messageId"])
        assertEquals("3", item.protocol["inReplyTo"])
        assertEquals(203L, item.messageId)
        assertEquals(3L, item.inReplyTo)
        assertEquals("176", item.semantic["capabilityEntries"])
        assertArrayEquals(wire, item.raw)
    }

    @Test
    fun `only the reassembled Etch item gets IDs after a nested result`() {
        val wire = reply(
            EtchFields.result to EtchNested.encodeCustom(42u, listOf(EtchFields.value to EtchStrings.encode("error"))),
            EtchFields.inReplyTo to EtchInts.encode(2),
            EtchFields.messageId to EtchInts.encodeMessageId(Long.MAX_VALUE),
        )
        fun frame(bytes: ByteArray) = BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, 10, bytes)
        val decoder = ResearchStreamDecoder()
        val cut = wire.size - 5
        val items = decoder.feed(frame(wire.copyOf(cut))) + decoder.feed(frame(wire.copyOfRange(cut, wire.size)))
        assertEquals(listOf("DATA", "DATA", "_result_am_create"), items.map { it.name })
        items.take(2).forEach { assertNoIds(it) }
        assertEquals(2L, items.last().inReplyTo)
        assertEquals(Long.MAX_VALUE, items.last().messageId)
    }

    @Test
    fun `IDs are independent across consecutive replies and must be positive integers`() {
        val first = reply(EtchFields.messageId to EtchInts.encode(70000))
        val second = reply(EtchFields.inReplyTo to EtchInts.encode(500))
        val items = ResearchStreamDecoder(StreamMode.TCP_ETCH).feed(first + second)
        assertEquals(listOf(70000L, null), items.map { it.messageId })
        assertEquals(listOf(null, 500L), items.map { it.inReplyTo })
        for (invalid in listOf(EtchInts.encode(0), EtchInts.encode(-1), EtchStrings.encode("1"), EtchNested.encodeBool(true))) {
            assertNoIds(tcp(reply(EtchFields.messageId to invalid, EtchFields.inReplyTo to invalid)))
        }
        val copied = items.first().copy(protocol = mapOf("messageId" to "0", "inReplyTo" to "9223372036854775808"))
        assertNull(copied.messageId)
        assertNull(copied.inReplyTo)
    }

    @Test
    fun `opaque values and nested fields cannot supply or overwrite IDs`() {
        val nested = EtchNested.encodeCustom(
            42u,
            listOf(EtchFields.messageId to EtchInts.encode(88), EtchFields.inReplyTo to EtchInts.encode(99)),
        )
        val payloads = listOf(
            EtchBytes.encode(nested),
            byteArrayOf(EtchConstants.TC_STRING) + EtchInts.encode(nested.size.toLong()) + nested,
            nested,
            EtchNested.encodeIntKeyedMap(mapOf(1 to nested)),
        )
        for (payload in payloads) {
            assertNoIds(tcp(reply(EtchFields.data to payload)))
            val item = tcp(reply(EtchFields.messageId to EtchInts.encode(7), EtchFields.data to payload))
            assertEquals(7L, item.messageId)
            assertNull(item.inReplyTo)
        }
    }

    @Test
    fun `invalid structure discards even IDs found before the error`() {
        val id = EtchFields.inReplyTo to EtchInts.encode(7)
        val wire = reply(id)
        val body = wire.copyOfRange(8, wire.size)
        assertNoIds(tcp(etchWrap(body.copyOf().apply { this[0] = 0 })))
        assertNoIds(tcp(etchWrap(body.copyOf().apply { this[6] = 2 })))
        assertNoIds(tcp(etchWrap(body.copyOf(body.size - 1))))
        assertNoIds(tcp(etchWrap(body + EtchConstants.TC_NONE)))
        assertNoIds(tcp(reply(id, id)))
        var deep = EtchNested.encodeNull()
        repeat(40) { deep = EtchNested.encodeCustom(1u, listOf(EtchFields.data to deep)) }
        for (bad in listOf(
            deep,
            byteArrayOf(EtchConstants.TC_LONG, 1),
            byteArrayOf(EtchConstants.TC_ANY),
            byteArrayOf(EtchConstants.TC_BYTES) + EtchInts.encode(Long.MAX_VALUE),
            byteArrayOf(EtchConstants.TC_ARRAY, EtchConstants.TC_ANY, 1, 2, 1, EtchConstants.TC_NONE),
        )) {
            assertNoIds(tcp(reply(id, EtchFields.data to bad)))
        }
    }

    private fun reply(vararg fields: Pair<UInt, ByteArray>) =
        EtchStruct.encodeTop(EtchSdbm.bmwRemoting("_result_am_create"), fields.toList())

    private fun tcp(wire: ByteArray) = ResearchStreamDecoder(StreamMode.TCP_ETCH).feed(wire).single()

    private fun assertNoIds(item: StreamItem) {
        assertNull(item.protocol["messageId"])
        assertNull(item.protocol["inReplyTo"])
        assertNull(item.messageId)
        assertNull(item.inReplyTo)
    }
}
