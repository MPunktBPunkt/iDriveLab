package lab.idrive.basic.navi

import kotlin.math.cos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NaviGpsTestSessionTest {
    /** Perfect 1 Hz GPS going east at 50 km/h while telemetry fires ten times per second. */
    @Test
    fun telemetry_events_between_fixes_do_not_distort_the_report() {
        val session = NaviGpsTestSession()
        session.start(0L)
        for (t in 0L..120_000L step 100) {
            val fixAt = t / 1_000 * 1_000
            val metres = 50 / 3.6 * fixAt / 1_000
            val lon = 11.0 + metres / 111_195.0 / cos(Math.toRadians(54.0))
            session.add(GpsTestSample(fixAt, 54.0, lon, 90f, 50f, 50f))
        }
        val report = session.stop(120_000L)!!
        assertEquals(121, report.sampleCount)
        assertEquals(1_000L, report.intervalMedianMs)
        assertEquals(0.0, report.duplicateFraction)
        assertTrue(report.headingDeltaMedianDeg!! < 1.0)
        assertTrue(report.jumpP95M < 0.5)
    }
}