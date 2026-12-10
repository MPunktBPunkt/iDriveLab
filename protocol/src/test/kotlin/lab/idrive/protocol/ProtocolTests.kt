package lab.idrive.protocol

import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclDecoder
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.bcl.BclEvent
import lab.idrive.protocol.etch.EtchMethods
import lab.idrive.protocol.etch.EtchReassembler
import lab.idrive.protocol.etch.EtchStringMap
import lab.idrive.protocol.etch.EtchStrings
import lab.idrive.protocol.etch.etchWrap
import lab.idrive.protocol.etch.syntheticMessageBody
import lab.idrive.protocol.stream.ResearchStreamDecoder
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BclFramingTest {
    @Test
    fun `init magic is the four documented bytes and not an ascii length`() {
        assertArrayEquals(byteArrayOf(0x12, 0x34, 0x56, 0x78), BclEncoder.initMagic())
    }

    @Test
    fun `fragmented reads reassemble the same frames as one buffer`() {
        val handshake = BclEncoder.handshakePayload(version = 5, instanceId = 14, bufferSize = 0x4000)
        val bytes = BclEncoder.initMagic() +
            BclEncoder.frame(BclCommand.HANDSHAKE.code, 0, 0, handshake) +
            BclEncoder.frame(BclCommand.DATA.code, 20, BclConstants.WATCHDOG_PORT, BclConstants.WATCHDOG_PING)

        val whole = framesOf(BclDecoder().feed(bytes))
        val split = BclDecoder()
        val gathered = mutableListOf<BclEvent>()
        for (byte in bytes) {
            gathered += split.feed(byteArrayOf(byte)).events
        }
        assertEquals(whole.size, gathered.size)
        assertEquals(3, gathered.size)
        assertTrue(gathered[0] is BclEvent.Init)
        val handshakeFrame = (gathered[1] as BclEvent.Frame).frame
        assertEquals(BclCommand.HANDSHAKE, handshakeFrame.knownCommand)
        assertArrayEquals(handshake, handshakeFrame.payload)
        val ping = (gathered[2] as BclEvent.Frame).frame
        assertEquals(BclConstants.WATCHDOG_PORT, ping.dest)
        assertArrayEquals(BclConstants.WATCHDOG_PING, ping.payload)
        assertEquals(0, split.pendingBytes().size)
    }

    @Test
    fun `f20 handshake reference is parsed and not assumed for other values`() {
        val payload = BclEncoder.handshakePayload(5, 14, 0x4000)
        val parsed = lab.idrive.protocol.bcl.parseHandshake(payload)
        assertNotNull(parsed)
        assertEquals(5, parsed!!.version)
        assertEquals(14, parsed.instanceId)
        assertEquals(0x4000L, parsed.bufferSize)
        assertTrue(parsed.matchesF20Reference)

        val other = lab.idrive.protocol.bcl.parseHandshake(
            BclEncoder.handshakePayload(5, 1, 0x4000),
        )
        assertFalse(other!!.matchesF20Reference)
    }

    @Test
    fun `unknown command is kept`() {
        val raw = BclEncoder.frame(0x00AB, 1, 2, byteArrayOf(9))
        val feed = BclDecoder().feed(raw)
        val frame = (feed.events.single() as BclEvent.Frame).frame
        assertNull(frame.knownCommand)
        assertArrayEquals(raw, frame.raw)
        assertArrayEquals(byteArrayOf(9), frame.payload)
    }

    @Test
    fun `oversized length does not drop the bytes`() {
        val decoder = BclDecoder(maxPayload = 4)
        val raw = BclEncoder.frame(BclCommand.DATA.code, 0, 0, byteArrayOf(1, 2, 3, 4, 5))
        val feed = decoder.feed(raw)
        assertTrue(feed.events.isEmpty())
        assertNotNull(feed.fault)
        assertArrayEquals(raw, decoder.pendingBytes())
    }

    @Test
    fun `lab knock is consumed and does not poison the following init`() {
        val knock = labKnock()
        val bytes = knock + BclEncoder.initMagic()
        val feed = BclDecoder().feed(bytes)
        assertTrue(feed.events[0] is BclEvent.Knock)
        assertTrue(feed.events[1] is BclEvent.Init)
        val decoder = BclDecoder()
        decoder.feed(bytes.copyOfRange(0, 10))
        assertTrue(decoder.pendingBytes().contentEquals(bytes.copyOfRange(0, 10)))
        val rest = decoder.feed(bytes.copyOfRange(10, bytes.size))
        assertTrue(rest.events[0] is BclEvent.Knock)
        assertTrue(rest.events[1] is BclEvent.Init)
    }

    private fun framesOf(feed: lab.idrive.protocol.bcl.BclFeed): List<BclEvent> = feed.events

    private fun labKnock(): ByteArray {
        val envelope = ByteArray(BclConstants.KNOCK_SIZE)
        BclConstants.KNOCK_MAGIC.copyInto(envelope)
        BclConstants.KNOCK_TAG.copyInto(envelope, destinationOffset = 4)
        BclConstants.KNOCK_UUID.copyInto(envelope, destinationOffset = 12)
        BclConstants.KNOCK_TRAILER.copyInto(
            envelope,
            destinationOffset = BclConstants.KNOCK_SIZE - BclConstants.KNOCK_TRAILER.size,
        )
        return envelope
    }
}

class EtchFramingTest {
    @Test
    fun `documented method hashes match the sdbm prefix`() {
        assertEquals(0x304ba8bbu, lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("sas_certificate"))
        assertEquals(0x9c6372b8u, lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("_result_sas_certificate"))
        assertEquals(0x7e002a4du, lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("sas_login"))
        assertEquals(0xa6b0ffcau, lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("_result_sas_login"))
        assertEquals(0x06688121u, lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("rhmi_getCapabilities"))
        assertEquals(0x19481364u, lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("_result_rhmi_getCapabilities"))
    }

    @Test
    fun `etch message split across two bcl data frames is one method`() {
        val hash = lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("rhmi_getCapabilities")
        val message = etchWrap(syntheticMessageBody(hash))
        val cut = 5
        val first = BclEncoder.frame(BclCommand.DATA.code, 7, BclConstants.ETCH_PORT, message.copyOfRange(0, cut))
        val second = BclEncoder.frame(
            BclCommand.DATA.code,
            7,
            BclConstants.ETCH_PORT,
            message.copyOfRange(cut, message.size),
        )
        val decoder = ResearchStreamDecoder()
        val opened = decoder.feed(first)
        assertTrue(opened.none { it.name == "rhmi_getCapabilities" })
        val done = decoder.feed(second)
        val etch = done.single { it.name == "rhmi_getCapabilities" }
        assertEquals("true", etch.protocol["knownFraming"])
        assertEquals("true", etch.protocol["knownHash"])
        assertEquals("true", etch.protocol["knownMethod"])
        assertEquals("rhmi_getCapabilities", etch.semantic["method"])
        assertArrayEquals(message, etch.raw)
    }

    @Test
    fun `unknown etch hash is kept with framing marked known`() {
        val message = etchWrap(syntheticMessageBody(0x01020304u))
        val frame = BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, 9, message)
        val item = ResearchStreamDecoder().feed(frame).single { it.protocol["layer"] == "ETCH" }
        assertEquals("ETCH", item.name)
        assertTrue(item.unknown)
        assertEquals("true", item.protocol["knownFraming"])
        assertEquals("true", item.protocol["knownHash"])
        assertEquals("false", item.protocol["knownMethod"])
        assertEquals("UNKNOWN", item.semantic["method"])
        assertTrue(EtchMethods.nameOf(0x01020304u) == null)
    }

    @Test
    fun `one byte reads across a bcl header still yield the etch message`() {
        val hash = lab.idrive.protocol.etch.EtchSdbm.bmwRemoting("rhmi_onHmiEvent")
        val frame = BclEncoder.frame(
            BclCommand.DATA.code,
            3,
            BclConstants.ETCH_PORT,
            etchWrap(syntheticMessageBody(hash)),
        )
        val decoder = ResearchStreamDecoder()
        val items = mutableListOf<lab.idrive.protocol.stream.StreamItem>()
        for (byte in frame) {
            items += decoder.feed(byteArrayOf(byte))
        }
        assertEquals(1, items.count { it.name == "rhmi_onHmiEvent" })
    }
}

class EtchStringMapTest {
    @Test
    fun `string map roundtrips and accepts an explicit byte length`() {
        val encoded = EtchStringMap.encode(
            linkedMapOf(
                "alpha" to "beta",
                "long" to "x".repeat(200),
            ),
        )
        val decoded = EtchStringMap.decode(encoded)
        assertEquals("beta", decoded?.get("alpha"))
        assertEquals(200, decoded?.get("long")?.length)

        val explicit = EtchStrings.encodeWithExplicitByteLength("y".repeat(40))
        val text = EtchStrings.decode(explicit, 0)
        assertEquals("y".repeat(40), text?.text)
    }

    @Test
    fun `bytes that are not a string map stay undecoded`() {
        assertNull(EtchStringMap.decode(byteArrayOf(1, 2, 3, 4)))
    }
}

class EtchReassemblerResidueTest {
    @Test
    fun `non magic residue is returned instead of discarded`() {
        val pieces = EtchReassembler().feed(byteArrayOf(1, 2, 3, 4))
        val unknown = pieces.single() as lab.idrive.protocol.etch.EtchPiece.Unknown
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), unknown.raw)
    }
}
