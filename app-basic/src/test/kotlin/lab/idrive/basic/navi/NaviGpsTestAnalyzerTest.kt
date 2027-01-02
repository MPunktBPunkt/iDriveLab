package lab.idrive.basic.navi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NaviGpsTestAnalyzerTest {
    @Test
    fun fabricated_track_with_gap_and_jump() {
        val base = 1_000_000L
        val samples = listOf(
            GpsTestSample(base, 54.0, 11.0, 90f, 50f, 48f),
            GpsTestSample(base + 1_000, 54.0001, 11.0001, 91f, 50f, 49f),
            GpsTestSample(base + 2_000, 54.0001, 11.0001, 91f, 0f, 0f),
            GpsTestSample(base + 10_000, 54.01, 11.01, 180f, 80f, 75f),
        )
        val report = NaviGpsTestAnalyzer.analyze(samples)
        assertNotNull(report)
        assertEquals(4, report!!.sampleCount)
        assertTrue(report.intervalMaxGapMs >= 8_000)
        assertTrue(report.duplicateFraction > 0.0)
        assertTrue(report.jumpP95M > 0.0)
    }
}