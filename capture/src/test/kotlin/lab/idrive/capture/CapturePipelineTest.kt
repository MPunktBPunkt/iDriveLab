package lab.idrive.capture

import lab.idrive.domain.BluetoothEndpoint
import lab.idrive.domain.PhoneInfo
import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.etch.EtchSdbm
import lab.idrive.protocol.etch.etchWrap
import lab.idrive.protocol.etch.syntheticMessageBody
import lab.idrive.session.LayerState
import lab.idrive.session.NewSession
import lab.idrive.session.SessionStore
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.time.Instant

class CapturePipelineTest {
    @Test
    fun `fragmented handshake and a capabilities reply keep raw bytes and do not invent a catalogue`() {
        val root = Files.createTempDirectory("idrivelab-capture")
        val fixed = Instant.parse("2026-12-10T18:41:02Z")
        val store = SessionStore(root)
        val recording = store.create(
            NewSession(
                phone = PhoneInfo("test", "test", 0),
                bluetooth = BluetoothEndpoint("BMW 38304", "00:11:22:33:44:55"),
                appVersion = "0.1.0",
                startedAt = fixed,
            ),
        )
        val pipeline = CapturePipeline(recording) { fixed }
        pipeline.bluetoothConnected("BMW 38304", "00:11:22:33:44:55")
        pipeline.rfcommOpen(6)
        val init = pipeline.initMagic()
        pipeline.outbound(init)

        val handshake = BclEncoder.frame(
            BclCommand.HANDSHAKE.code,
            1,
            0,
            BclEncoder.handshakePayload(5, 14, 0x4000),
        )
        for (byte in handshake) {
            pipeline.inbound(byteArrayOf(byte))
        }

        val capabilities = etchWrap(syntheticMessageBody(EtchSdbm.bmwRemoting("rhmi_getCapabilities")))
        val frame = BclEncoder.frame(BclCommand.DATA.code, 4, BclConstants.ETCH_PORT, capabilities)
        val split = frame.size / 2
        pipeline.inbound(frame.copyOfRange(0, split))
        pipeline.inbound(frame.copyOfRange(split, frame.size))
        pipeline.close("test")

        val stored = store.read(recording.sessionId)
        assertEquals(LayerState.SEEN, stored.summary.bluetooth)
        assertEquals(LayerState.SEEN, stored.summary.rfcomm)
        assertEquals(LayerState.SEEN, stored.summary.bcl)
        assertEquals(LayerState.SEEN, stored.summary.etch)
        assertEquals(6, stored.metadata.bluetooth.channel)
        assertTrue(stored.events.any { it.name == "HANDSHAKE" && it.semantic["matchesF20Reference"] == "true" })
        assertTrue(stored.events.any { it.name == "rhmi_getCapabilities" })
        assertEquals(1, stored.events.count { it.name == "HANDSHAKE" })
        val raw = Files.readAllBytes(recording.directory.resolve("packets.bin"))
        assertArrayEquals(init + handshake + frame, raw)
        val catalogue = Files.readString(recording.directory.resolve("capabilities.json"))
        assertTrue(catalogue.contains("\"items\": []"))
        assertFalse(catalogue.contains("hmi.type"))
        assertTrue(Files.readString(recording.directory.resolve("rhmi/events.jsonl")).contains("rhmi_getCapabilities"))
    }

    @Test
    fun `capabilities result decodes into capabilities json`() {
        val root = Files.createTempDirectory("idrivelab-capture-cap")
        val recording = SessionStore(root).create(
            NewSession(
                phone = PhoneInfo("test", "test", 0),
                bluetooth = BluetoothEndpoint("BMW 38304", "00:11:22:33:44:55"),
                appVersion = "0.3.7",
                startedAt = Instant.parse("2026-12-11T12:58:12Z"),
            ),
        )
        val body = javaClass.classLoader.getResourceAsStream("capabilities-simulator-5313.bin")!!.readBytes()
        val payload = etchWrap(body)
        val frame = BclEncoder.frame(BclCommand.DATA.code, 4, BclConstants.ETCH_PORT, payload)
        val pipeline = CapturePipeline(recording) { Instant.parse("2026-12-11T12:58:25Z") }
        pipeline.inbound(frame)
        pipeline.close("test")
        val catalogue = Files.readString(recording.directory.resolve("capabilities.json"))
        assertTrue(catalogue.contains("\"evidence\": \"OBSERVED\""))
        assertTrue(catalogue.contains("\"linkProfile\": \"idrivesim\""))
        assertTrue(catalogue.contains("\"entryCount\""))
        assertFalse(catalogue.contains("\"items\": []"))
    }
}
