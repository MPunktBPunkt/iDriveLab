package lab.idrive.feature.cds

import lab.idrive.domain.CdsPropertyClassification
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CdsDashboardTest {
    private val reducer = CdsDashboardReducer()

    @Test
    fun driveAndVehicleUpdateIndependently() {
        val rpm = CdsEvent(
            "engine.RPMSpeed",
            """{"RPMSpeed":2200}""",
            CdsPropertyClassification.classify("""{"RPMSpeed":2200}"""),
        )
        val trunk = CdsEvent(
            "sensors.trunk",
            """{"trunk":0}""",
            CdsPropertyClassification.classify("""{"trunk":0}"""),
        )
        var state = CdsDashboard()
        state = reducer.reduce(state, rpm, 0)
        assertEquals(2200f, state.drive.rpm)
        assertEquals(null, state.vehicle.trunkCode)
        state = reducer.reduce(state, trunk, 1)
        assertEquals(2200f, state.drive.rpm)
        assertEquals(0, state.vehicle.trunkCode)
    }
}