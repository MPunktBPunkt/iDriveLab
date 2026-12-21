package lab.idrive.basic

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Base64

class PinnedSshHostTest {
    @Test
    fun parsesLabEd25519Key() {
        val (type, bytes) = parseOpenSshPublicKey(LabServerDefaults.HOST_KEY)
        assertEquals("ssh-ed25519", type)
        val expected = Base64.getDecoder().decode(
            "AAAAC3NzaC1lZDI1NTE5AAAAIHn/Sknt3oAvoWPuVUcHzOh6kbe2HtI7WYOFpL0s0/4S",
        )
        assertArrayEquals(expected, bytes)
    }

    @Test
    fun alignsWrongKeyForLabHost() {
        val wrong = Server(
            host = LabServerDefaults.HOST,
            user = LabServerDefaults.USER,
            hostKey = "ssh-ed25519 " + "a".repeat(64),
        )
        val fixed = LabServerDefaults.alignResearchHost(wrong)
        assertEquals(LabServerDefaults.HOST_KEY, fixed.hostKey)
    }
}