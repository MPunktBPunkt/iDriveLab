package lab.idrive.session

import lab.idrive.domain.BluetoothEndpoint
import lab.idrive.domain.Direction
import lab.idrive.domain.PhoneInfo
import lab.idrive.domain.Schemas
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.nio.file.Files
import java.time.Instant

class SessionStoreTest {
    private val phone = PhoneInfo(manufacturer = "test", model = "test", sdkInt = 0)
    private val peer = BluetoothEndpoint(name = "BMW 38304", address = "00:1A:7D:DA:71:02")

    @Test
    fun `bundle keeps raw bytes and redacts a password in text fields only`() {
        val root = Files.createTempDirectory("idrivelab-session")
        val store = SessionStore(root)
        val recording = store.create(
            NewSession(phone, peer, appVersion = "0.1.0", startedAt = Instant.parse("2026-12-10T18:41:02Z")),
        )
        val secret = "hunter2hunter2"
        recording.protect(listOf(secret))
        val packet = byteArrayOf(0x12, 0x34, secret.encodeToByteArray()[0])
        val seq = recording.appendRaw(Direction.HU_TO_PHONE, Instant.parse("2026-12-10T18:41:03Z"), packet)
        recording.append(
            SessionEventDraft(
                timestamp = Instant.parse("2026-12-10T18:41:03Z"),
                direction = Direction.HU_TO_PHONE,
                name = "HANDSHAKE",
                unknown = false,
                evidence = "SIMULATOR",
                semantic = mapOf("note" to "token $secret"),
                rawHex = packet.toHex(),
                packetSeq = seq,
            ),
        )
        recording.append(
            SessionEventDraft(
                timestamp = Instant.parse("2026-12-10T18:41:04Z"),
                direction = Direction.HU_TO_PHONE,
                name = "rhmi_onHmiEvent",
                unknown = false,
                evidence = "SIMULATOR",
                protocol = mapOf("layer" to "ETCH"),
            ),
        )
        recording.close(Instant.parse("2026-12-10T18:41:05Z"))

        val stored = store.read(recording.sessionId)
        assertEquals("complete", stored.manifest.state)
        assertEquals(Schemas.SESSION, stored.manifest.schema)
        assertEquals("iDriveSim (BMW 38304)", stored.metadata.headUnit.model)
        assertEquals("idrivesim", stored.metadata.linkProfile)
        assertEquals("[REDACTED]", stored.events.first { it.name == "HANDSHAKE" }.semantic["note"]?.substringAfter("token "))
        assertTrue(stored.events.first { it.name == "HANDSHAKE" }.rawHex!!.contains(packet.toHex()))
        assertArrayEquals(packet, Files.readAllBytes(recording.directory.resolve("packets.bin")))
        val metadata = Files.readString(recording.directory.resolve("metadata.json"))
        assertFalse(metadata.contains(secret))
        assertFalse(metadata.contains("password"))
        val capabilities = Files.readString(recording.directory.resolve("capabilities.json"))
        assertTrue(capabilities.contains("\"evidence\": \"UNKNOWN\""))
        assertTrue(capabilities.contains("\"items\": []"))
        assertFalse(capabilities.contains("vehicle.type"))
        val rhmi = Files.readString(recording.directory.resolve("rhmi/events.jsonl"))
        assertTrue(rhmi.contains("rhmi_onHmiEvent"))
        assertEquals(LayerState.SEEN, stored.summary.bcl)
        assertEquals(LayerState.SEEN, stored.summary.etch)

        val exported = Files.createTempDirectory("idrivelab-export").resolve("copy")
        store.exportTo(recording.sessionId, exported)
        val importedRoot = Files.createTempDirectory("idrivelab-import")
        val importedId = SessionStore(importedRoot).importFrom(exported)
        assertArrayEquals(
            packet,
            Files.readAllBytes(importedRoot.resolve("session-$importedId").resolve("packets.bin")),
        )
    }

    @Test
    fun `an unfinished session is partial on the next open and a torn last line is skipped`() {
        val root = Files.createTempDirectory("idrivelab-partial")
        val sessionId = SessionStore(root).create(
            NewSession(phone, peer, appVersion = "0.1.0", startedAt = Instant.parse("2026-12-10T18:41:02Z")),
        ).sessionId
        val again = SessionStore(root)
        assertEquals("partial", again.read(sessionId).manifest.state)

        val events = root.resolve("session-$sessionId").resolve("events.jsonl")
        Files.writeString(
            events,
            """{"seq":1,"timestamp":"2026-12-10T18:41:02Z","direction":"LOCAL","name":"BLUETOOTH_CONNECTED","unknown":false,"evidence":"OBSERVED","protocol":{},"semantic":{}}
{"seq":2,"timestamp":"2026-12-10T18:41:02Z","direction":"LOCAL","name":"BROKEN"
""",
        )
        val read = again.read(sessionId)
        assertEquals(1, read.events.size)
        assertEquals("BLUETOOTH_CONNECTED", read.events.single().name)
        assertEquals(LayerState.SEEN, read.summary.bluetooth)
        assertEquals(LayerState.NOT_SEEN, read.summary.rfcomm)
    }

    @Test
    fun `relative files list the bundle and refuse a symlink`() {
        val root = Files.createTempDirectory("idrivelab-files")
        val store = SessionStore(root)
        val sessionId = store.create(
            NewSession(phone, peer, appVersion = "0.2.0", startedAt = Instant.parse("2026-12-11T10:00:00Z")),
        ).sessionId
        val names = store.relativeFiles(sessionId).map { it.toString() }
        assertTrue(names.contains("manifest.json"))
        assertTrue(names.contains("packets.bin"))
        val directory = store.location(sessionId)
        Files.createSymbolicLink(directory.resolve("rhmi").resolve("alias.json"), directory.resolve("manifest.json"))
        assertThrows(IOException::class.java) { store.relativeFiles(sessionId) }
    }
}

private fun ByteArray.toHex(): String = joinToString(separator = "") { "%02x".format(it) }
