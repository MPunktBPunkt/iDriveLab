package lab.idrive.console.lab

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RhmiExperimentTest {
    @Test
    fun digestHex_is_sha256_lower_hex() {
        val digest = RhmiExperiment.digestHex("iDriveLab".encodeToByteArray())
        assertEquals(64, digest.length)
        assertEquals(digest, digest.lowercase())
    }
}