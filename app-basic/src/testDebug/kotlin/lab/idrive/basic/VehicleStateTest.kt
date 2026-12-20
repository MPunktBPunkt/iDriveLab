package lab.idrive.basic

import lab.idrive.feature.cds.VehicleState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VehicleCanvasPdcTest {
    @Test
    fun ringsGrowOnlyWithSmallerReadings() {
        assertEquals(0, ringsFor(254))
        assertEquals(1, ringsFor(200))
        assertEquals(2, ringsFor(138))
        assertEquals(3, ringsFor(10))
    }
}