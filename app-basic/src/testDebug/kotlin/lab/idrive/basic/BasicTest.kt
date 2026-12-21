package lab.idrive.basic

import lab.idrive.runtime.ConnectionState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BasicTest {
    @Test
    fun onlyConfirmedLoginShowsSuccess() {
        for (state in ConnectionState.entries) {
            assertEquals(state == ConnectionState.AUTHENTICATED, Dashboard(state).authenticated)
        }
        assertEquals(R.string.connected, Dashboard(ConnectionState.CONNECTED).label)
        assertEquals(R.string.failed, Dashboard(ConnectionState.ERROR).label)
        assertFalse(BasicViewModel().dashboard.value.authenticated)
    }

    @Test
    fun acceptsOnlyOneBoundedThemeRecord() {
        for (accent in Accent.entries) {
            assertEquals(accent, readAccent("basic-theme-v1:${accent.name}\r\n".byteInputStream()))
        }
        for (bad in listOf("", "ICE", "basic-theme-v1:RED", "basic-theme-v1:ICE\ncommand", "x".repeat(64))) {
            assertThrows(Exception::class.java) { readAccent(bad.byteInputStream()) }
        }
    }

    @Test
    fun refusesUnpinnedOrAmbiguousTargets() {
        val server = Server(host = "example.org", user = "test")
        assertFalse(server.copy(host = "").valid)
        assertFalse(server.copy(host = "host\nalias").valid)
        assertFalse(server.copy(port = "0").valid)
        assertFalse(server.copy(path = "../basic.theme").valid)
        assertFalse(server.copy(path = "*.theme").valid)
        assertTrue(server.valid)
    }

    @Test
    fun labPresetIsValidWithoutHostKey() {
        val preset = LabServerDefaults.labPreset()
        assertTrue(preset.valid)
        assertTrue(preset.preparedForSftp().valid)
    }
}