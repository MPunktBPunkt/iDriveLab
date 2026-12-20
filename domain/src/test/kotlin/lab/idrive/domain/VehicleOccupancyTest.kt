package lab.idrive.domain

import lab.idrive.domain.VehicleOccupancy.SeatOccupantVisual
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VehicleOccupancyTest {
    @Test
    fun occupantOnlyWhenSeatNotEmpty() {
        assertEquals(SeatOccupantVisual.None, VehicleOccupancy.occupantVisual(null, null))
        assertEquals(SeatOccupantVisual.None, VehicleOccupancy.occupantVisual(0, null))
        assertEquals(SeatOccupantVisual.None, VehicleOccupancy.occupantVisual(255, 1))
        assertEquals(SeatOccupantVisual.BeltOpen, VehicleOccupancy.occupantVisual(4, null))
        assertEquals(SeatOccupantVisual.BeltOpen, VehicleOccupancy.occupantVisual(4, 0))
        assertEquals(SeatOccupantVisual.BeltFastened, VehicleOccupancy.occupantVisual(4, 1))
    }

    @Test
    fun centerRearUsesBeltCodesOnly() {
        assertEquals(SeatOccupantVisual.None, VehicleOccupancy.centerRearVisual(null))
        assertEquals(SeatOccupantVisual.BeltOpen, VehicleOccupancy.centerRearVisual(0))
        assertEquals(SeatOccupantVisual.BeltFastened, VehicleOccupancy.centerRearVisual(1))
    }
}