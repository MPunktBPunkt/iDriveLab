package lab.idrive.basic

import lab.idrive.domain.BasicCdsValues
import lab.idrive.feature.cds.CarTelemetry
import kotlin.math.roundToInt

/** Model and action IDs in rhmi_basic_vehicle_description.xml. No GPS or raw CDS payloads. */
internal const val VEHICLE_REFRESH_ACTION = 101

internal fun CarTelemetry.vehicleRows(text: (Int) -> String): Map<Int, String> {
    fun row(label: Int, value: String?) = "${text(label)}: ${value ?: text(R.string.value_unknown)}"

    fun Float?.reading(unit: Int) = this?.takeIf { it.isFinite() }?.let { "${it.roundToInt()} ${text(unit)}" }

    val gear = gearCode?.let {
        if (BasicCdsValues.gearIsReverse(it)) text(R.string.gear_reverse_letter) else "${text(R.string.menu_gear_code)} $it"
    }
    return mapOf(
        41 to row(R.string.gauge_speed, speedKmh.reading(R.string.unit_kmh)),
        42 to row(R.string.gauge_rpm, rpm.reading(R.string.unit_rpm)),
        43 to row(R.string.gauge_gear, gear),
        44 to row(R.string.gauge_fuel, tankLiters?.let { "$it l" }),
        45 to row(R.string.menu_vehicle_range, rangeKm?.let { "$it km" }),
    )
}
