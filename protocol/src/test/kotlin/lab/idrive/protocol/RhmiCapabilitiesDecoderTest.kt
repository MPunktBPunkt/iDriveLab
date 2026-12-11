package lab.idrive.protocol

import lab.idrive.protocol.etch.RhmiCapabilitiesDecoder
import lab.idrive.protocol.etch.etchWrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiCapabilitiesDecoderTest {
    @Test
    fun `simulator capabilities body decodes to a string map catalogue`() {
        val body = javaClass.classLoader.getResourceAsStream("capabilities-simulator-5313.bin")!!.readBytes()
        val decoded = RhmiCapabilitiesDecoder.decodeFromBody(body)
        assertNotNull(decoded)
        val entries = decoded!!.entries
        assertEquals(176, entries.size, "iDriveSim field profile (capabilities.md / field_capabilities.json)")
        assertTrue(entries.keys.any { it.contains("hmi", ignoreCase = true) || it.contains("voice", ignoreCase = true) })
        val wrapped = RhmiCapabilitiesDecoder.decodeFromEnvelope(etchWrap(body))
        assertEquals(entries.size, wrapped?.entries?.size)
    }
}