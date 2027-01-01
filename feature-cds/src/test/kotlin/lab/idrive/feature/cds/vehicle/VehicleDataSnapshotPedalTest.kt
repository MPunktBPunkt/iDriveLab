package lab.idrive.feature.cds.vehicle

import lab.idrive.domain.CdsPropertyClassification
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class VehicleDataSnapshotPedalTest {
    private fun valueEvent(property: String, raw: String) =
        CdsEvent(property, raw, CdsPropertyClassification.classify(raw))

    @Test
    fun step2_brake_and_clutch_events_update_snapshot() {
        val provider = VehicleDataProvider()
        provider.onEvent(valueEvent("driving.brakeContact", """{"brakeContact":23}"""), 1000)
        provider.onEvent(valueEvent("driving.clutchPedal", """{"clutchPedal":{"position":1}}"""), 1001)
        val snap = provider.snapshot
        assertEquals(23, snap.brakeContactRaw)
        assertEquals(true, snap.brakePressed)
        assertEquals(1, snap.clutchPedalRaw)
        assertEquals(true, snap.clutchPressed)
        assertNotNull(snap.lastCdsEventMs)
    }
}