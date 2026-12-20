package lab.idrive.basic

import lab.idrive.domain.CdsPropertyClassification
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VehicleStateTest {
    private fun event(property: String, raw: String) =
        CdsEvent(property, raw, CdsPropertyClassification.classify(raw))

    private fun VehicleState.with(property: String, raw: String) = withCdsEvent(event(property, raw))

    @Test
    fun restingDoorsAreNotHighlighted() {
        val resting = VehicleState()
            .with("sensors.doors", """{"doors":{"driver":0,"passenger":0,"driverRear":0,"passengerRear":0}}""")
            .with("sensors.trunk", """{"trunk":0}""")
        assertTrue(resting.doorsDeviating.isEmpty())
        assertFalse(resting.trunkDeviating)

        val changed = resting
            .with("sensors.doors", """{"doors":{"driver":1,"passenger":0,"driverRear":0,"passengerRear":0}}""")
            .with("sensors.trunk", """{"trunk":2}""")
        assertEquals(listOf("driver"), changed.doorsDeviating)
        assertTrue(changed.trunkDeviating)
    }

    @Test
    fun errorsAndSentinelsKeepTheLastReading() {
        val shown = VehicleState()
            .with("sensors.seatOccupiedDriver", """{"seatOccupiedDriver":4}""")
            .with("sensors.seatOccupiedDriver", """{"error":400}""")
            .with("sensors.seatOccupiedDriver", """{"seatOccupiedDriver":255}""")
            .with("sensors.seatOccupiedDriver", "")
        assertEquals(mapOf(Seat.DRIVER to 4), shown.seatCodes)
    }

    @Test
    fun temperatureHistoryIsBounded() {
        var state = VehicleState()
        repeat(VehicleState.HISTORY_SIZE + 5) { index ->
            state = state.with("sensors.temperatureExterior", """{"temperatureExterior":$index.0}""")
        }
        assertEquals(VehicleState.HISTORY_SIZE, state.exteriorHistory.size)
        assertEquals(5f, state.exteriorHistory.first())
        assertEquals((VehicleState.HISTORY_SIZE + 4).toFloat(), state.exteriorC)
    }

    @Test
    fun pdcNearestIgnoresClearSegments() {
        val rear = """{"PDCRangeRear":{"outLeft":254,"left":185,"middleLeft":143,"middleRight":138,"right":151,"outRight":254}}"""
        val front = """{"PDCRangeFront":{"outLeft":254,"left":254,"middleLeft":254,"middleRight":254,"right":254,"outRight":254}}"""
        val state = VehicleState()
            .with("sensors.PDCRangeRear", rear)
            .with("sensors.PDCRangeFront", front)
            .with("sensors.PDCStatus", """{"PDCStatus":2}""")
        assertEquals(138, state.pdcNearestRear)
        assertNull(state.pdcNearestFront)
        assertEquals(2, state.pdcStatus)
    }

    @Test
    fun ringsGrowOnlyWithSmallerReadings() {
        assertEquals(0, ringsFor(254))
        assertEquals(1, ringsFor(200))
        assertEquals(2, ringsFor(138))
        assertEquals(3, ringsFor(10))
    }

    @Test
    fun seatOccupantVisualFollowsWhichSignalsArrived() {
        assertEquals(SeatOccupantVisual.None, seatOccupantVisual(null, null))
        assertEquals(SeatOccupantVisual.BeltOpen, seatOccupantVisual(4, null))
        assertEquals(SeatOccupantVisual.BeltFastened, seatOccupantVisual(4, 0))
        assertEquals(SeatOccupantVisual.None, centerRearOccupantVisual(null))
        assertEquals(SeatOccupantVisual.BeltFastened, centerRearOccupantVisual(0))
    }

    @Test
    fun beltsKeepAllReportedKeys() {
        val state = VehicleState().with(
            "sensors.seatbelt",
            """{"seatbelt":{"driverFront":1,"passengerFront":0,"driverRear":0,"passengerRear":0,"centerRear":0}}""",
        )
        assertEquals(1, state.beltCodes[Seat.DRIVER.beltKey])
        assertEquals(0, state.beltCodes["centerRear"])
    }
}
