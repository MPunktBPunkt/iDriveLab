package lab.idrive.basic.navi

import lab.idrive.feature.cds.CarTelemetry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NaviPositionEngineTest {
    @Test
    fun stale_after_five_seconds() {
        val now = 10_000L
        val pos = NaviPositionEngine.fromTelemetry(
            CarTelemetry(gpsLatitude = 52.0, gpsLongitude = 13.0, gpsUpdatedAtMs = now - 6_000),
            nowMs = now,
        )
        assertNotNull(pos)
        assertTrue(pos!!.stale)
    }

    @Test
    fun holds_heading_below_five_kmh() {
        NaviPositionEngine.resetSessionHeading()
        val moving = CarTelemetry(gpsLatitude = 52.0, gpsLongitude = 13.0, gpsHeading = 90f, speedKmh = 30f)
        NaviPositionEngine.fromTelemetry(moving, nowMs = 1_000)
        val stopped = CarTelemetry(gpsLatitude = 52.0, gpsLongitude = 13.0, gpsHeading = 10f, speedKmh = 0f)
        val pos = NaviPositionEngine.fromTelemetry(stopped, nowMs = 2_000)
        assertEquals(90f, pos?.displayHeadingDeg)
    }
}