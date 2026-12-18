package lab.idrive.basic

import lab.idrive.domain.BasicCdsValues
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.domain.CounterRate
import lab.idrive.runtime.CdsEvent

data class CarTelemetry(
    val rpm: Float? = null,
    val speedKmh: Float? = null,
    /** CDS `driving.odometer` — total kilometers. */
    val odometerKm: Int? = null,
    /** CDS `sensors.fuel.tanklevel` — volume in liters (not percent). */
    val tankLiters: Int? = null,
    val rangeKm: Int? = null,
    val consumption1L100: Float? = null,
    val consumption2L100: Float? = null,
    val gpsLatitude: Double? = null,
    val gpsLongitude: Double? = null,
    val torqueNm: Float? = null,
    val accelLongitudinalMps2: Float? = null,
    val accelLateralMps2: Float? = null,
    /** CDS `driving.gear` — raw HU code; F20 reverse measured as `2`, otherwise often `0`. */
    val gearCode: Int? = null,
    /** CDS `engine.consumption` — raw counter reading; unit not established. */
    val consumptionRaw: Long? = null,
    /** Rise of [consumptionRaw] per second between the last two samples. */
    val consumptionRatePerS: Float? = null,
) {
    val hasAny: Boolean
        get() = rpm != null || speedKmh != null || odometerKm != null || tankLiters != null ||
            rangeKm != null || consumption1L100 != null || consumption2L100 != null ||
            gpsLatitude != null || gpsLongitude != null || torqueNm != null ||
            accelLongitudinalMps2 != null || accelLateralMps2 != null ||
            gearCode != null || consumptionRaw != null
}

/**
 * Applies one CDS change. Only [Quality.VALUE] payloads count: error, empty and
 * sentinel (-1/255) payloads change nothing, and a field the decoder cannot read
 * keeps its last value.
 */
fun CarTelemetry.withCdsEvent(event: CdsEvent, consumptionRate: CounterRate, nowMs: Long): CarTelemetry {
    if (event.quality != Quality.VALUE) return this
    return withDrivingValue(event.property, event.raw)
        ?: withFuelValue(event.property, event.raw, consumptionRate, nowMs)
        ?: this
}

/** Null when [property] is not a driving or position value. */
private fun CarTelemetry.withDrivingValue(property: String, raw: String): CarTelemetry? = when (property) {
    "engine.RPMSpeed" -> copy(rpm = BasicCdsValues.rpm(raw) ?: rpm)
    "driving.speedActual" -> copy(speedKmh = BasicCdsValues.speedKmh(raw) ?: speedKmh)
    "driving.gear" -> copy(gearCode = BasicCdsValues.gear(raw) ?: gearCode)
    "engine.torque" -> copy(torqueNm = BasicCdsValues.torqueNm(raw) ?: torqueNm)
    "driving.acceleration" -> {
        val (lateral, longitudinal) = BasicCdsValues.accelerationComponents(raw)
        copy(
            accelLateralMps2 = lateral ?: accelLateralMps2,
            accelLongitudinalMps2 = longitudinal ?: accelLongitudinalMps2,
        )
    }
    "driving.odometer" -> copy(odometerKm = BasicCdsValues.odometerKm(raw) ?: odometerKm)
    "navigation.GPSPosition" -> {
        val position = BasicCdsValues.gpsPosition(raw)
        copy(
            gpsLatitude = position?.latitude ?: gpsLatitude,
            gpsLongitude = position?.longitude ?: gpsLongitude,
        )
    }
    else -> null
}

/** Null when [property] is not a fuel value. */
private fun CarTelemetry.withFuelValue(
    property: String,
    raw: String,
    consumptionRate: CounterRate,
    nowMs: Long,
): CarTelemetry? = when (property) {
    "sensors.fuel" -> {
        val fuel = BasicCdsValues.fuel(raw)
        copy(tankLiters = fuel?.tankLiters ?: tankLiters, rangeKm = fuel?.rangeKm ?: rangeKm)
    }
    "driving.averageConsumption" -> {
        val average = BasicCdsValues.averageConsumption(raw)
        copy(
            consumption1L100 = average?.litersPer100Km ?: consumption1L100,
            consumption2L100 = average?.alternateLitersPer100Km ?: consumption2L100,
        )
    }
    "engine.consumption" -> {
        val counter = BasicCdsValues.consumptionCounter(raw)
        if (counter == null || counter == consumptionRaw) {
            this
        } else {
            copy(consumptionRaw = counter, consumptionRatePerS = consumptionRate.onSample(counter, nowMs))
        }
    }
    else -> null
}
