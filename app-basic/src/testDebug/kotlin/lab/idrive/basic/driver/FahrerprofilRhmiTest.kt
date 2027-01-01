package lab.idrive.basic.driver

import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.basic.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FahrerprofilRhmiTest {
    private fun text(id: Int) = when (id) {
        R.string.gauge_speed -> "Geschw."
        R.string.gauge_rpm -> "Drehz."
        R.string.gauge_gear -> "Gang"
        R.string.gauge_fuel -> "Tank"
        R.string.menu_vehicle_range -> "Reichw."
        R.string.driver_avg_consumption -> "Ø Verbr."
        R.string.gear_reverse_letter -> "R"
        else -> "?"
    }

    @Test
    fun id5RowsTargetState24ShellModels() {
        val snap = VehicleDataSnapshot(
            drive = CarTelemetry(
                speedKmh = 80f,
                rpm = 2200f,
                gearCode = 4,
                tankLiters = 35,
                rangeKm = 400,
                consumption1L100 = 6.2f,
                consumption2L100 = 9.2f,
            ),
        )
        val rows = snap.fahrerprofilId5Rows(::text)
        assertTrue(
            setOf(
                PidriveDescriptionIds.ShellNowPlaying.TRACK,
                PidriveDescriptionIds.ShellNowPlaying.ARTIST,
                PidriveDescriptionIds.ShellNowPlaying.ALBUM,
            ).all { it in rows.keys },
        )
        val nonEmpty = rows.filterKeys {
            it !in setOf(
                PidriveDescriptionIds.ShellNowPlaying.CURRENT_TIME,
                PidriveDescriptionIds.ShellNowPlaying.ELAPSING_TIME,
            )
        }
        assertTrue(nonEmpty.values.all { it.isNotBlank() })
        assertEquals("80 km/h · 2200 rpm", rows[PidriveDescriptionIds.ShellNowPlaying.TRACK])
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS in rows.keys)
    }

    @Test
    fun id5StringsIncludeProgressBarsAndInstrumentClusterDebug() {
        val snap = VehicleDataSnapshot(
            drive = CarTelemetry(speedKmh = 50f, tankLiters = 26, consumption2L100 = 9.2f),
            brakeContactRaw = 23,
            clutchPedalRaw = 1,
        )
        val rows = snap.fahrerprofilId5Strings(::text, 0L)
        assertTrue(rows[PidriveDescriptionIds.ShellNowPlaying.ALBUM]!!.contains(Regex("9[.,]2")))
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS in rows.keys)
        assertTrue(rows[PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS]!!.contains('.'))
        assertTrue(rows[PidriveDescriptionIds.MultimediaInfoPath.TEXT2]!!.contains("Odo"))
        assertFalse(rows[PidriveDescriptionIds.MultimediaInfoPath.TEXT2]!!.contains("brk="))
        assertEquals("", rows[PidriveDescriptionIds.ShellNowPlaying.CURRENT_TIME])
        assertFalse(rows[PidriveDescriptionIds.MultimediaInfoPath.TEXT2]!!.contains("GPS"))
    }
}