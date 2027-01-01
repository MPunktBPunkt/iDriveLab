package lab.idrive.feature.rhmi.id5

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiAddressWireTest {
    @Test
    fun rhmiCoord_samples() {
        fun check(deg: Double, expected: Int) {
            val actual = RhmiAddressWire.rhmiCoord(deg)
            assertTrue(kotlin.math.abs(actual - expected) <= 1, "deg=$deg expected=$expected actual=$actual")
        }
        check(0.0, 0)
        check(48.0, 286_331_153)
        check(180.0, 1_073_741_824)
        check(-10.5, -62_634_940)
    }

    @Test
    fun address_has_nine_semicolons() {
        val text = RhmiAddressWire.formatAddress(
            latitude = 48.1,
            longitude = 11.5,
            displayName = "Test;Name",
        )
        assertEquals(9, RhmiAddressWire.semicolonCount(text))
        assertTrue(text.contains("Test,Name"))
    }
}