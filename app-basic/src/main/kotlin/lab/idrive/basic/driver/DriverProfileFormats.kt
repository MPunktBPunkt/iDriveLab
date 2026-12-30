package lab.idrive.basic.driver

import lab.idrive.domain.BasicCdsValues
import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import kotlin.math.roundToInt

internal object DriverProfileFormats {
    fun dash(value: String?) = value?.takeIf { it.isNotBlank() } ?: "—"

    fun kmh(v: Float?) = v?.takeIf { it.isFinite() }?.let { "${it.roundToInt()} km/h" }

    fun rpm(v: Float?) = v?.takeIf { it.isFinite() }?.let { "${it.roundToInt()} rpm" }

    fun liters(v: Int?) = v?.let { "$it l" }

    fun rangeKm(v: Int?) = v?.let { "$it km" }

    fun l100(v: Float?) = v?.takeIf { it.isFinite() && it > 0f }?.let { "%.1f l/100 km".format(it) }

    fun tempC(v: Int?) = v?.let { "$it °C" }

    fun gear(snapshot: VehicleDataSnapshot, reverseLabel: String): String? {
        val code = snapshot.drive.gearCode ?: return null
        return if (BasicCdsValues.gearIsReverse(code)) reverseLabel else code.toString()
    }

    fun modeCode(code: Int?) = code?.let { "Code $it" }

    fun percent(v: Float?) = v?.takeIf { it.isFinite() }?.let { "${it.roundToInt()} %" }
}