package lab.idrive.feature.rhmi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiJpegPlaceholdersTest {
    @Test
    fun placeholdersAreValidJpegMagic() {
        for (bytes in listOf(
            RhmiJpegPlaceholders.PIXEL_1X1,
            RhmiJpegPlaceholders.COVER_A,
            RhmiPidriveCovers.COVER_01,
        )) {
            assertTrue(bytes.size > 4, "payload too small")
            assertEquals(0xFF.toByte(), bytes[0])
            assertEquals(0xD8.toByte(), bytes[1])
            assertEquals(0xFF.toByte(), bytes[bytes.size - 2])
            assertEquals(0xD9.toByte(), bytes[bytes.size - 1])
        }
    }
}