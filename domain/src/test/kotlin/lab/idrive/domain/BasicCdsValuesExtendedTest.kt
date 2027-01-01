package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BasicCdsValuesExtendedTest {
    @Test
    fun engineTemperatureAndMode() {
        val t = BasicCdsValues.engineTemperature("""{"temperature":{"engine":43,"oil":26}}""")
        assertEquals(43, t?.engineC)
        assertEquals(26, t?.oilC)
        assertEquals(3, BasicCdsValues.drivingModeCode("""{"mode":3}"""))
        assertEquals(68f, BasicCdsValues.averageSpeedKmh("""{"averageSpeed":{"averageSpeed1":68.0}}"""))
    }

    @Test
    fun acceleratorPedal_reads_nested_position() {
        val raw = """{"acceleratorPedal":{"position":32,"ecoPosition":0}}"""
        assertEquals(32f, BasicCdsValues.acceleratorPedalPercent(raw))
    }
}