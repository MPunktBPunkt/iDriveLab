package lab.idrive.basic

import lab.idrive.domain.CdsGroup
import lab.idrive.domain.CdsPropertyClassification
import lab.idrive.domain.CounterRate
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CarTelemetryTest {
    private fun event(property: String, raw: String) =
        CdsEvent(property, raw, CdsPropertyClassification.classify(raw))

    @Test
    fun readsOnlyTheShownGroupsOnce() {
        val properties = BasicSection.cdsProperties
        assertEquals(CdsGroup.propertiesOf(CdsGroup.entries), properties)
        assertEquals(22, properties.size)
        assertTrue("driving.gear" in properties && "engine.consumption" in properties)
        assertTrue("sensors.PDCRangeRear" in properties && "sensors.seatbelt" in properties)
        assertEquals(BasicSection.VEHICLE, BasicSection.entries[1])
        assertTrue(BasicSection.SETTINGS.cds.isEmpty())
    }

    @Test
    fun errorsKeepTheLastReading() {
        val rate = CounterRate()
        val shown = CarTelemetry()
            .withCdsEvent(event("engine.RPMSpeed", """{"RPMSpeed":820}"""), rate, 0)
            .withCdsEvent(event("engine.RPMSpeed", """{"error":400}"""), rate, 1)
            .withCdsEvent(event("engine.RPMSpeed", ""), rate, 2)
        assertEquals(820f, shown.rpm)
    }

    @Test
    fun gearIsKeptAsRawCode() {
        val shown = CarTelemetry().withCdsEvent(event("driving.gear", """{"gear":0}"""), CounterRate(), 0)
        assertEquals(0, shown.gearCode)
    }

    @Test
    fun consumptionCounterYieldsRatePerSecond() {
        val rate = CounterRate()
        val first = CarTelemetry().withCdsEvent(event("engine.consumption", """{"consumption":39612}"""), rate, 0)
        assertEquals(39612L, first.consumptionRaw)
        assertNull(first.consumptionRatePerS)

        val second = first.withCdsEvent(event("engine.consumption", """{"consumption":39769}"""), rate, 1_100)
        assertEquals(39769L, second.consumptionRaw)
        assertEquals(142.7f, second.consumptionRatePerS!!, 0.1f)

        val repeated = second.withCdsEvent(event("engine.consumption", """{"consumption":39769}"""), rate, 2_000)
        assertEquals(second, repeated)
    }

    @Test
    fun sentinelPayloadsAreNotShown() {
        val raw = """{"acceleration":{"lateral":255,"longitudinal":0.4}}"""
        val shown = CarTelemetry().withCdsEvent(event("driving.acceleration", raw), CounterRate(), 0)
        assertNull(shown.accelLateralMps2)
        assertNull(shown.accelLongitudinalMps2)
    }
}
