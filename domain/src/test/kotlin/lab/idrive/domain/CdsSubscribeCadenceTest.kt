package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CdsSubscribeCadenceTest {
    @Test
    fun `fast driving and rpm`() {
        assertEquals(CdsSubscribeCadence.Mode.FAST, CdsSubscribeCadence.modeFor("driving.brakeContact"))
        assertEquals(CdsSubscribeCadence.Mode.FAST, CdsSubscribeCadence.modeFor("driving.clutchPedal"))
        assertEquals(CdsSubscribeCadence.Mode.FAST, CdsSubscribeCadence.modeFor("driving.speedActual"))
        assertEquals(CdsSubscribeCadence.Mode.FAST, CdsSubscribeCadence.modeFor("engine.RPMSpeed"))
        assertEquals(250, CdsSubscribeCadence.intervalLimitMs("engine.RPMSpeed", 1000, 250))
    }

    @Test
    fun `slow sensors and doors`() {
        assertEquals(CdsSubscribeCadence.Mode.SLOW, CdsSubscribeCadence.modeFor("sensors.temperatureExterior"))
        assertEquals(CdsSubscribeCadence.Mode.SLOW, CdsSubscribeCadence.modeFor("sensors.doors"))
        assertTrue(CdsSubscribeCadence.subscribe("sensors.doors"))
    }

    @Test
    fun `gps extended slow not once`() {
        assertEquals(CdsSubscribeCadence.Mode.SLOW, CdsSubscribeCadence.modeFor("navigation.GPSExtendedInfo"))
        assertTrue(CdsSubscribeCadence.subscribe("navigation.GPSExtendedInfo"))
    }

    @Test
    fun `once for hmi and static vehicle fields`() {
        assertEquals(CdsSubscribeCadence.Mode.ONCE, CdsSubscribeCadence.modeFor("hmi.displayControl"))
        assertEquals(CdsSubscribeCadence.Mode.ONCE, CdsSubscribeCadence.modeFor("vehicle.language"))
        assertFalse(CdsSubscribeCadence.subscribe("vehicle.language"))
    }
}