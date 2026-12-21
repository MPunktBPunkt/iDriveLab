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
        val server = Server(host = "example.org", user = "test", hostKey = "ssh-ed25519 " + "a".repeat(64))
        assertFalse(server.copy(hostKey = "").valid)
        assertFalse(server.copy(host = "host\nalias").valid)
        assertFalse(server.copy(port = "0").valid)
        assertFalse(server.copy(path = "../basic.theme").valid)
        assertFalse(server.copy(path = "*.theme").valid)
    }

    @Test
    fun trimsWhitespaceForHostKeyValidation() {
        val key = "ssh-ed25519 " + "a".repeat(64)
        val padded = Server(host = "example.org", user = "test", hostKey = "$key\n")
        assertFalse(padded.valid)
        assertTrue(padded.trimmed().valid)
    }

    @Test
    fun labConnectionCanSaveWithoutTypingHostKey() {
        val form = Server(
            host = LabServerDefaults.HOST,
            user = LabServerDefaults.USER,
            hostKey = "",
            path = "idrive-lab/dist/basic.theme",
        )
        assertFalse(form.trimmed().valid)
        assertTrue(form.trimmed().connectionFieldsValid)
        assertTrue(form.preparedForSftp().valid)
    }
}
