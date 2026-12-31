package lab.idrive.basic.driver

import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.basic.R
import lab.idrive.basic.VEHICLE_REFRESH_ACTION

internal val FAHRERPROFIL_REFRESH_ACTION = VEHICLE_REFRESH_ACTION

/** Legacy minimal DESCRIPTION (`basic-vehicle`, models 41–45). */
internal fun VehicleDataSnapshot.fahrerprofilRows(text: (Int) -> String): Map<Int, String> {
    fun row(label: Int, value: String?) = "${text(label)}: ${DriverProfileFormats.dash(value)}"
    val f = DriverProfileFormats
    return mapOf(
        41 to row(R.string.gauge_speed, f.kmh(drive.speedKmh ?: speedDisplayedKmh)),
        42 to row(R.string.gauge_rpm, f.rpm(drive.rpm)),
        43 to row(R.string.gauge_gear, f.gear(this, text(R.string.gear_reverse_letter))),
        44 to row(R.string.gauge_fuel, f.liters(drive.tankLiters)),
        45 to row(R.string.menu_vehicle_range, f.rangeKm(drive.rangeKm)),
    )
}

/** ID5 State-24 shell (Path A MEASURED): CDS live on 447/445/446 — F20 with Spotify-SAS. */
internal fun VehicleDataSnapshot.fahrerprofilId5Rows(text: (Int) -> String): Map<Int, String> {
    val f = DriverProfileFormats
    val speed = f.dash(f.kmh(drive.speedKmh ?: speedDisplayedKmh))
    val rpm = f.dash(f.rpm(drive.rpm))
    val gear = f.dash(f.gear(this, text(R.string.gear_reverse_letter)))
    val fuel = f.dash(f.liters(drive.tankLiters))
    val range = f.dash(f.rangeKm(drive.rangeKm))
    val consumption = f.dash(f.l100(drive.consumption1L100))
    return mapOf(
        PidriveDescriptionIds.ShellNowPlaying.TRACK to "${text(R.string.gauge_speed)}: $speed",
        PidriveDescriptionIds.ShellNowPlaying.ARTIST to "${text(R.string.gauge_rpm)}: $rpm · ${text(R.string.gauge_gear)}: $gear",
        PidriveDescriptionIds.ShellNowPlaying.ALBUM to
            "${text(R.string.gauge_fuel)}: $fuel · ${text(R.string.menu_vehicle_range)}: $range · ${text(R.string.driver_avg_consumption)}: $consumption",
    )
}