package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class VehicleCdsValuesTest {
    @Test
    fun `reads F20 reference payloads`() {
        assertEquals(2.0f, VehicleCdsValues.temperatureC("""{"temperatureExterior":2.0}""", "temperatureExterior"))
        assertEquals(10.0f, VehicleCdsValues.temperatureC("""{"temperatureInterior":10.0}""", "temperatureInterior"))
        assertEquals(0, VehicleCdsValues.code("""{"trunk":0}""", "trunk"))
        assertEquals(2, VehicleCdsValues.code("""{"PDCStatus":2}""", "PDCStatus"))
        assertEquals(4, VehicleCdsValues.code("""{"seatOccupiedDriver":4}""", "seatOccupiedDriver"))
        assertEquals(
            mapOf("driver" to 0, "passenger" to 0, "driverRear" to 0, "passengerRear" to 0),
            VehicleCdsValues.codes(
                """{"doors":{"driver":0,"passenger":0,"driverRear":0,"passengerRear":0}}""",
                "doors",
            ),
        )
        assertEquals(
            5,
            VehicleCdsValues.codes(
                """{"seatbelt":{"driverFront":1,"passengerFront":0,"driverRear":0,"passengerRear":0,"centerRear":0}}""",
                "seatbelt",
            )?.size,
        )
        assertEquals(
            listOf(254, 185, 143, 138, 151, 254),
            VehicleCdsValues.pdcSegments(
                """{"PDCRangeRear":{"outLeft":254,"left":185,"middleLeft":143,"middleRight":138,"right":151,"outRight":254}}""",
                "PDCRangeRear",
            ),
        )
    }

    @Test
    fun `errors and incomplete payloads are no readings`() {
        assertNull(VehicleCdsValues.code("""{"error":400}""", "trunk"))
        assertNull(VehicleCdsValues.code("""{"trunk":"x"}""", "trunk"))
        assertNull(VehicleCdsValues.code("", "trunk"))
        assertNull(VehicleCdsValues.temperatureC("830", "temperatureExterior"))
        assertNull(VehicleCdsValues.codes("""{"doors":{"driver":0,"passenger":null}}""", "doors"))
        assertNull(VehicleCdsValues.codes("""{"doors":{}}""", "doors"))
        assertNull(
            VehicleCdsValues.pdcSegments(
                """{"PDCRangeFront":{"outLeft":254,"left":254,"middleLeft":254}}""",
                "PDCRangeFront",
            ),
        )
    }
}
