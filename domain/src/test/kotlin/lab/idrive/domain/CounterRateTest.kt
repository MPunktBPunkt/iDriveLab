package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CounterRateTest {
    @Test
    fun `rate between consecutive readings`() {
        val rate = CounterRate()
        assertEquals(null, rate.onSample(39_612, 0))
        assertEquals(157f, rate.onSample(39_769, 1_000) ?: 0f, 0.01f)
    }

    @Test
    fun `decrease restarts instead of reporting`() {
        val rate = CounterRate()
        rate.onSample(500, 0)
        assertEquals(null, rate.onSample(100, 1_000))
        assertEquals(50f, rate.onSample(150, 2_000) ?: 0f, 0.01f)
    }

    @Test
    fun `long gap and duplicate timestamps report nothing`() {
        val rate = CounterRate(maxGapMs = 10_000)
        rate.onSample(100, 0)
        assertEquals(null, rate.onSample(200, 10_001))
        assertEquals(null, rate.onSample(200, 10_001))
        rate.reset()
        assertEquals(null, rate.onSample(300, 11_000))
    }
}
