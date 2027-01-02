package lab.idrive.basic.navi

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class NaviGpsExportStatsTest {
    @Test
    fun export_contains_no_coordinates_or_destination_labels() {
        NaviGpsExportStats.onSample(quality = 3, heading = 90f, speedKmh = 0f, speedActualKmh = 0f, extendedSpeedKmh = 0f, atMs = 1_000)
        NaviGpsExportStats.onSample(quality = 3, heading = 91f, speedKmh = 2f, speedActualKmh = 2f, extendedSpeedKmh = 2f, atMs = 2_000)
        val json = NaviGpsExportStats.toJson().toString()
        assertFalse(json.contains("47.9"))
        assertFalse(json.contains("latitude"))
        assertFalse(json.contains("longitude"))
        assertFalse(json.contains("iDrive Basic Ziel"))
    }
}