package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BasicCdsValuesTest {
    @Test
    fun parsesRpmSpeedAndFuel() {
        assertEquals(830f, BasicCdsValues.rpm("""{"RPMSpeed":830}"""))
        assertEquals(72f, BasicCdsValues.speedKmh("""{"speedActual":72}"""))
        assertEquals(144640, BasicCdsValues.odometerKm("""{"odometer":144640}"""))
        assertEquals(195f, BasicCdsValues.torqueNm("""{"torque":195}"""))
        val partial = BasicCdsValues.accelerationComponents(
            """{"acceleration":{"lateral":1.49,"longitudinal":65535.00}}""",
        )
        assertEquals(1.49f, partial.first)
        assertEquals(null, partial.second)
        val valid = BasicCdsValues.accelerationComponents(
            """{"acceleration":{"lateral":1.5,"longitudinal":-0.8}}""",
        )
        assertEquals(1.5f, valid.first)
        assertEquals(-0.8f, valid.second)
        assertEquals(2.95f, BasicCdsValues.tripFuelLiters(50f, 5.9f) ?: 0f, 0.01f)
        val fuel = BasicCdsValues.fuel("""{"fuel":{"range":742,"reserve":0,"tanklevel":45}}""")
        assertEquals(45, fuel?.tankLiters)
        assertEquals(742, fuel?.rangeKm)
        val flat = BasicCdsValues.fuel("""{"range":187,"reserve":0,"tanklevel":11}""")
        assertEquals(11, flat?.tankLiters)
        assertEquals(187, flat?.rangeKm)
        val avg = BasicCdsValues.averageConsumption(
            """{"averageConsumption":{"averageConsumption1":5.9,"averageConsumption2":6.6,"unit":1}}""",
        )
        assertEquals(5.9f, avg?.litersPer100Km)
        assertEquals(6.6f, avg?.alternateLitersPer100Km)
    }

    @Test
    fun step2_parses_brake_and_clutch_pedals() {
        assertEquals(23, BasicCdsValues.brakeContactRaw("""{"brakeContact":23}"""))
        assertEquals(true, BasicCdsValues.brakeContactPressed("""{"brakeContact":23}"""))
        assertEquals(false, BasicCdsValues.brakeContactPressed("""{"brakeContact":0}"""))
        assertEquals(1, BasicCdsValues.clutchPedalPosition("""{"clutchPedal":{"position":1}}"""))
        assertEquals(true, BasicCdsValues.clutchPedalPressed("""{"clutchPedal":{"position":1}}"""))
        assertEquals(false, BasicCdsValues.clutchPedalPressed("""{"clutchPedal":{"position":0}}"""))
    }

    @Test
    fun `r1e accelerator uses position only not ecoPosition`() {
        val raw = """{"acceleratorPedal":{"position":32,"ecoPosition":99}}"""
        assertEquals(32f, BasicCdsValues.acceleratorPedalPercent(raw))
        assertEquals(null, BasicCdsValues.acceleratorPedalPercent("""{"acceleratorPedal":{"ecoPosition":40}}"""))
    }

    @Test
    fun parsesGearCodeAndConsumptionCounter() {
        assertEquals(0, BasicCdsValues.gear("""{"gear":0}"""))
        assertEquals(2, BasicCdsValues.gear("""{"gear":2}"""))
        assertEquals(true, BasicCdsValues.gearIsReverse(2))
        assertEquals(false, BasicCdsValues.gearIsReverse(0))
        assertEquals(3, BasicCdsValues.gear("""{"gear":3}"""))
        assertEquals(null, BasicCdsValues.gear("""{"gear":1.5}"""))
        assertEquals(39769L, BasicCdsValues.consumptionCounter("""{"consumption":39769}"""))
        assertEquals(0.5427f, BasicCdsValues.consumptionInstantLitersPer100Km(542.7f), 0.0001f)
        assertEquals(null, BasicCdsValues.consumptionCounter("""{"consumption":"x"}"""))
        assertEquals(null, BasicCdsValues.consumptionCounter(""))
    }

    @Test
    fun errorObjectsAreNeverReadings() {
        for (raw in listOf("""{"error":400}""", """{"child":{"error":401}}""", "830", "")) {
            assertEquals(null, BasicCdsValues.rpm(raw), raw)
            assertEquals(null, BasicCdsValues.speedKmh(raw), raw)
            assertEquals(null, BasicCdsValues.gear(raw), raw)
            assertEquals(null, BasicCdsValues.consumptionCounter(raw), raw)
        }
    }

    @Test
    fun parsesGpsPositionNestedAndFlat() {
        val nested = BasicCdsValues.gpsPosition(
            """{"GPSPosition":{"latitude":47.975912,"longitude":10.189416}}""",
        )
        assertEquals(47.975912, nested?.latitude ?: 0.0, 1e-6)
        assertEquals(10.189416, nested?.longitude ?: 0.0, 1e-6)
        val flat = BasicCdsValues.gpsPosition(
            """{"latitude":47.940803,"longitude":10.30222,"altitude":657}""",
        )
        assertEquals(47.940803, flat?.latitude ?: 0.0, 1e-6)
        assertEquals(10.30222, flat?.longitude ?: 0.0, 1e-6)
    }
}