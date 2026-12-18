package lab.idrive.runtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BasicTripMeterTest {
    @Test
    fun integratesSpeedBetweenSamples() {
        val meter = BasicTripMeter()
        meter.reset(1_000L)
        meter.onSpeedSample(72f, 1_000L)
        meter.onSpeedSample(72f, 61_000L)
        assertEquals(1.2f, meter.distanceKm, 0.01f)
    }

    @Test
    fun integratesLongGapsWhenCapAllows() {
        val meter = BasicTripMeter(maxGapMs = 3_600_000L)
        meter.reset(1_000L)
        meter.onSpeedSample(72f, 1_000L)
        meter.onSpeedSample(72f, 3_601_000L)
        assertEquals(72f, meter.distanceKm, 0.05f)
    }

    @Test
    fun resetClearsDistance() {
        val meter = BasicTripMeter()
        meter.reset(0L)
        meter.onSpeedSample(100f, 0L)
        meter.onSpeedSample(100f, 3_600_000L)
        meter.reset(3_600_000L)
        assertEquals(0f, meter.distanceKm)
    }

    @Test
    fun ignoresStandstill() {
        val meter = BasicTripMeter()
        meter.reset(0L)
        meter.onSpeedSample(0f, 1_000L)
        meter.onSpeedSample(null, 2_000L)
        assertEquals(0f, meter.distanceKm)
    }
}