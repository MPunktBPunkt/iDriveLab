package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BasicCdsValuesTest {
    @Test
    fun parsesRpmSpeedAndFuel() {
        assertEquals(830f, BasicCdsValues.rpm("""{"RPMSpeed":830}"""))
        assertEquals(72f, BasicCdsValues.speedKmh("""{"speedActual":72}"""))
        val fuel = BasicCdsValues.fuel("""{"fuel":{"range":742,"reserve":0,"tanklevel":45}}""")
        assertEquals(45, fuel?.tankPercent)
        assertEquals(742, fuel?.rangeKm)
        val flat = BasicCdsValues.fuel("""{"range":187,"reserve":0,"tanklevel":11}""")
        assertEquals(11, flat?.tankPercent)
        assertEquals(187, flat?.rangeKm)
        val avg = BasicCdsValues.averageConsumption(
            """{"averageConsumption":{"averageConsumption1":5.9,"averageConsumption2":6.6,"unit":1}}""",
        )
        assertEquals(5.9f, avg?.litersPer100Km)
        assertEquals(6.6f, avg?.alternateLitersPer100Km)
    }
}