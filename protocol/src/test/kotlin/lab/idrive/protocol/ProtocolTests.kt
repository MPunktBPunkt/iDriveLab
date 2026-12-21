package lab.idrive.protocol

import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclDecoder
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.bcl.BclEvent
import lab.idrive.protocol.etch.EtchFieldReader
import lab.idrive.protocol.etch.EtchFields
import lab.idrive.protocol.etch.EtchMethods
import lab.idrive.protocol.etch.EtchReassembler
import lab.idrive.protocol.etch.EtchSdbm
import lab.idrive.protocol.etch.EtchStringMap
import lab.idrive.protocol.etch.EtchStrings
import lab.idrive.protocol.etch.KnownRegisters
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.SasCalls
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

class BclPhoneBootstrapTest {
    @Test
    fun `bootstrap sequence matches iDriveSim etch profile ordering`() {
        val frames = lab.idrive.protocol.bcl.BclPhoneBootstrap.framesAfterHeadUnitHandshake()
        assertEquals(5, frames.size)
        val commands = frames.map { frame ->
            val cmd = lab.idrive.protocol.readU16(frame, 0)
            val dest = lab.idrive.protocol.readU16(frame, 4)
            BclCommand.from(cmd) to dest
        }
        assertEquals(BclCommand.HANDSHAKE to 0, commands[0])
        assertEquals(BclCommand.SELECT_PROTO to 0, commands[1])
        assertEquals(BclCommand.OPEN to BclConstants.WATCHDOG_PORT, commands[2])
        assertEquals(BclCommand.DATA to BclConstants.WATCHDOG_PORT, commands[3])
        assertEquals(BclCommand.OPEN to BclConstants.ETCH_PORT, commands[4])
        assertTrue(lab.idrive.protocol.bcl.BclPhoneBootstrap.isGatedEtchFrame(MenuCalls.amCreate(1)))
    }
}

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

class MenuAndRegisterTest {
    @Test
    fun `call hashes match the lab phone script`() {
        assertEquals(0x6306b468u, EtchFields.messageId)
        assertEquals(0xa29699edu, EtchFields.handle)
        assertEquals(0x5a24fcc0u, EtchFields.id)
        assertEquals(0xe5879d30u, EtchFields.name)
        assertEquals(0x39e94503u, EtchFields.category)
        assertEquals(0x61d33ef7u, EtchFields.appId)
        assertEquals(0x914a33e7u, EtchFields.appName)
        assertEquals(0x896fef7fu, EtchFields.modelId)
        assertEquals(0x38849bacu, EtchFields.value)
        assertEquals(0x0e3999e5u, EtchFields.propertyName)
        assertEquals(0xabb8be4du, EtchSdbm.bmwRemoting("am_create"))
        assertEquals(0xd46993cau, EtchSdbm.bmwRemoting("_result_am_create"))
        assertEquals(0x714679adu, EtchSdbm.bmwRemoting("am_registerApp"))
        assertEquals(0x5485cd21u, EtchSdbm.bmwRemoting("rhmi_setData"))
        assertEquals(0x3376152bu, EtchSdbm.bmwRemoting("cds_create"))
        assertEquals(0x0c779eeeu, EtchSdbm.bmwRemoting("_result_cds_create"))
        assertEquals(0xbaa6a200u, EtchSdbm.bmwRemoting("cds_getPropertyAsync"))
    }

    @Test
    fun `f20 capture sas rate limit exposes hu error text`() {
        val body = hexToBytes(
            "03869c6372b803868104fdc295864bbacb4d0286a5c355be678622d75bde9318" +
                "546f6f206d616e79206c6f67696e20617474656d7074732e" +
                "8186eda8c9a602866306b468870006625f4c6cdf4981",
        )
        val decoded = lab.idrive.protocol.etch.SasCertificateResult.decode(body)
        assertEquals("rejected", decoded["authOutcome"])
        assertEquals("Too many login attempts.", decoded["certificateError"])
        assertNull(decoded["challengeHex"])
    }

    @Test
    fun `f20 capture sas certificate rejection exposes hu error text`() {
        val body = hexToBytes(
            "03869c6372b803868104fdc295864bbacb4d0286a5c355be688622d75bde9322" +
                "436572746966696361746520697320696e76616c6964206f7220657870697265642e" +
                "8186eda8c9a601866306b468870006625d25ff66f581",
        )
        val decoded = lab.idrive.protocol.etch.SasCertificateResult.decode(body)
        assertEquals("rejected", decoded["authOutcome"])
        assertEquals("Certificate is invalid or expired.", decoded["certificateError"])
        assertNull(decoded["challengeHex"])
    }

    @Test
    fun `sas certificate result decodes challenge or cert error`() {
        val challenge = ByteArray(16) { (it + 1).toByte() }
        val okBody = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("_result_sas_certificate"),
            listOf(EtchFields.result to lab.idrive.protocol.etch.EtchBytes.encode(challenge)),
        )
        val ok = ResearchStreamDecoder().feed(
            BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, MenuCalls.PHONE_SRC, okBody),
        ).single { it.name == "_result_sas_certificate" }
        assertEquals("challenge", ok.semantic["authOutcome"])
        assertEquals(challenge.joinToString("") { "%02x".format(it) }, ok.semantic["challengeHex"])

        val errText = "Certificate is invalid or expired."
        val errBody = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("_result_sas_certificate"),
            listOf(EtchFields.result to EtchStrings.encode(errText)),
        )
        val err = ResearchStreamDecoder().feed(
            BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, MenuCalls.PHONE_SRC, errBody),
        ).single { it.name == "_result_sas_certificate" }
        assertEquals("rejected", err.semantic["authOutcome"])
        assertEquals(errText, err.semantic["certificateError"])
    }

    @Test
    fun `sas login void success decodes accepted`() {
        val okBody = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("_result_sas_login"),
            emptyList(),
        )
        val ok = ResearchStreamDecoder().feed(
            BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, MenuCalls.PHONE_SRC, okBody),
        ).single { it.name == "_result_sas_login" }
        assertEquals("accepted", ok.semantic["authOutcome"])
    }

    @Test
    fun `sas login security exception text decodes rejected`() {
        val errBody = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("_result_sas_login"),
            listOf(
                EtchFields.value to lab.idrive.protocol.etch.EtchStrings.encode(
                    "BMWRemoting.SecurityException: signature rejected",
                ),
            ),
        )
        val err = ResearchStreamDecoder().feed(
            BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, MenuCalls.PHONE_SRC, errBody),
        ).single { it.name == "_result_sas_login" }
        assertEquals("rejected", err.semantic["authOutcome"])
    }

    @Test
    fun `sas frames carry certificate and login bytes`() {
        val cert = byteArrayOf(0x30, 0x01)
        val sig = ByteArray(512) { 0x15 }
        val certFrame = SasCalls.sasCertificate(1, cert)
        val loginFrame = SasCalls.sasLogin(2, sig)
        assertEquals("sas_certificate", typeOf(certFrame))
        assertEquals("sas_login", typeOf(loginFrame))
        val caps = SasCalls.rhmiGetCapabilities(3)
        assertEquals("rhmi_getCapabilities", typeOf(caps))
        val focus = RhmiCalls.rhmiTriggerEvent(4, 7, 1, 100)
        assertEquals("rhmi_triggerEvent", typeOf(focus))
    }

    @Test
    fun `menu frames name the app and do not carry a login`() {
        var id = 1L
        val frames = listOf(MenuCalls.amCreate(id++)) +
            listOf(MenuCalls.amRegister(id++, 10)) +
            MenuCalls.LINES.map { (model, text) -> MenuCalls.setLine(id++, model, text) }
        val methods = frames.map { typeOf(it) }
        assertEquals(
            listOf(
                "am_create",
                "am_registerApp",
                "rhmi_setData",
                "rhmi_setData",
                "rhmi_setData",
                "rhmi_setData",
            ),
            methods,
        )
        val withHandler = listOf(MenuCalls.amCreate(id++)) +
            listOf(MenuCalls.amAddAppEventHandler(id++, 10)) +
            listOf(MenuCalls.amRegister(id++, 10)) +
            MenuCalls.LINES.map { (model, text) -> MenuCalls.setLine(id++, model, text) }
        assertEquals(
            listOf(
                "am_create",
                "am_addAppEventHandler",
                "am_registerApp",
                "rhmi_setData",
                "rhmi_setData",
                "rhmi_setData",
                "rhmi_setData",
            ),
            withHandler.map { typeOf(it) },
        )
        val register = String(frames[1], Charsets.ISO_8859_1)
        assertTrue(register.contains(MenuCalls.APP_NAME))
        assertTrue(register.contains(MenuCalls.APP_PACKAGE))
        assertTrue(register.contains(MenuCalls.CATEGORY))
        val joined = frames.joinToString("") { String(it, Charsets.ISO_8859_1) }
        assertFalse(joined.contains("sas_certificate"))
        assertFalse(joined.contains("sas_login"))
        assertEquals(BclConstants.ETCH_PORT, readDest(frames[0]))

        val created = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("_result_am_create"),
            listOf(EtchFields.result to lab.idrive.protocol.etch.EtchInts.encode(10)),
        )
        val reply = ResearchStreamDecoder().feed(
            BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, MenuCalls.PHONE_SRC, created),
        ).single { it.name == "_result_am_create" }
        assertEquals("10", reply.semantic["result"])
    }

    @Test
    fun `am register keeps the lab frame and carries a custom app spec`() {
        assertArrayEquals(
            MenuCalls.amRegister(7, 1),
            MenuCalls.amRegister(7, 1, spec = lab.idrive.protocol.etch.AmAppSpec.LAB),
        )
        val basic = lab.idrive.protocol.etch.AmAppSpec.BASIC
        val frame = String(MenuCalls.amRegister(7, 1, spec = basic), Charsets.ISO_8859_1)
        assertTrue(frame.contains(basic.appId))
        assertTrue(frame.contains(basic.name))
        assertFalse(frame.contains(MenuCalls.APP_PACKAGE))
        val handler = String(MenuCalls.amAddAppEventHandler(8, 1, ident = basic.eventIdent), Charsets.ISO_8859_1)
        assertTrue(handler.contains("lab.idrive.basic.am"))
    }

    @Test
    fun `hu error texts are exposed for am and rhmi results and service exceptions`() {
        fun decode(method: String, text: String) = ResearchStreamDecoder().feed(
            BclEncoder.frame(
                BclCommand.DATA.code,
                BclConstants.ETCH_PORT,
                MenuCalls.PHONE_SRC,
                lab.idrive.protocol.etch.EtchStruct.encodeTop(
                    EtchSdbm.bmwRemoting(method),
                    listOf(EtchFields.value to EtchStrings.encode(text)),
                ),
            ),
        ).single { it.name == method }

        assertEquals(
            "Could not register app.",
            decode("_result_am_registerApp", "Could not register app.").semantic["exceptionText"],
        )
        assertEquals(
            "RHMI application was already connected.",
            decode("_result_rhmi_create", "RHMI application was already connected.").semantic["exceptionText"],
        )
        assertEquals(
            "SetData was not successful.",
            decode("ServiceException", "SetData was not successful.").semantic["exceptionText"],
        )
        assertNull(decode("_result_am_registerApp", "iDrive Basic").semantic["exceptionText"])
        assertNull(decode("_result_cds_getPropertyAsync", "failed").semantic["exceptionText"])
    }

    @Test
    fun `register read asks by name and keeps a vin out of the view`() {
        assertFalse(KnownRegisters.READ.any { it.name == "vehicle.VIN" })
        val ask = MenuCalls.cdsGet(4, 10, "vehicle.language")
        val item = ResearchStreamDecoder().feed(ask).single { it.protocol["layer"] == "ETCH" }
        assertEquals("cds_getPropertyAsync", item.name)
        assertEquals("vehicle.language", item.semantic["propertyName"])
        assertEquals("10", item.semantic["handle"])

        val event = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_onPropertyChangedEvent"),
            listOf(
                EtchFields.ident to EtchStrings.encode("83"),
                EtchFields.propertyName to EtchStrings.encode("vehicle.language"),
                EtchFields.propertyValue to EtchStrings.encode("""{"language":1}"""),
            ),
        )
        val seen = EtchFieldReader.read(event)
        assertEquals("83", seen.ident)
        assertEquals("vehicle.language", seen.propertyName)
        assertEquals("""{"language":1}""", seen.propertyValue)

        val vin = lab.idrive.protocol.etch.EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("cds_onPropertyChangedEvent"),
            listOf(
                EtchFields.propertyName to EtchStrings.encode("vehicle.VIN"),
                EtchFields.propertyValue to EtchStrings.encode("""{"VIN":"WBAEXAMPLE0000000"}"""),
            ),
        )
        val hidden = ResearchStreamDecoder().feed(
            BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, 9, vin),
        ).single { it.name == "cds_onPropertyChangedEvent" }
        assertEquals("vehicle.VIN", hidden.semantic["propertyName"])
        assertEquals("[nicht angezeigt]", hidden.semantic["propertyValue"])
        assertFalse(hidden.semantic.values.any { it.contains("WBAEXAMPLE") })
    }

    private fun typeOf(frame: ByteArray): String? {
        val item = ResearchStreamDecoder().feed(frame).single { it.protocol["layer"] == "ETCH" }
        return item.semantic["method"]
    }

    private fun readDest(frame: ByteArray): Int {
        return ((frame[4].toInt() and 0xFF) shl 8) or (frame[5].toInt() and 0xFF)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "")
        return ByteArray(clean.length / 2) { index ->
            clean.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
