package lab.idrive.basic.driver

import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.basic.R
import lab.idrive.basic.VEHICLE_REFRESH_ACTION

internal val FAHRERPROFIL_REFRESH_ACTION = VEHICLE_REFRESH_ACTION

/** Same model map as `basic-vehicle` DESCRIPTION (41–45). */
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