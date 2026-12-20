package lab.idrive.feature.cds

import lab.idrive.domain.BasicCdsValues
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.domain.CounterRate
import lab.idrive.runtime.CdsEvent

data class CarTelemetry(
    val rpm: Float? = null,
    val speedKmh: Float? = null,
    val odometerKm: Int? = null,
    val tankLiters: Int? = null,
    val rangeKm: Int? = null,
    val consumption1L100: Float? = null,
    val consumption2L100: Float? = null,
    val gpsLatitude: Double? = null,
    val gpsLongitude: Double? = null,
    val torqueNm: Float? = null,
    val accelLongitudinalMps2: Float? = null,
    val accelLateralMps2: Float? = null,
    val gearCode: Int? = null,
    val consumptionRaw: Long? = null,
    val consumptionRatePerS: Float? = null,
) {
    val hasAny: Boolean
        get() = rpm != null || speedKmh != null || odometerKm != null || tankLiters != null ||
            rangeKm != null || consumption1L100 != null || consumption2L100 != null ||
            gpsLatitude != null || gpsLongitude != null || torqueNm != null ||
            accelLongitudinalMps2 != null || accelLateralMps2 != null ||
            gearCode != null || consumptionRaw != null

    fun retainPrevious(incoming: CarTelemetry): CarTelemetry = CarTelemetry(
        rpm = incoming.rpm ?: rpm,
        speedKmh = incoming.speedKmh ?: speedKmh,
        odometerKm = incoming.odometerKm ?: odometerKm,
        tankLiters = incoming.tankLiters ?: tankLiters,
        rangeKm = incoming.rangeKm ?: rangeKm,
        consumption1L100 = incoming.consumption1L100 ?: consumption1L100,
        consumption2L100 = incoming.consumption2L100 ?: consumption2L100,
        gpsLatitude = incoming.gpsLatitude ?: gpsLatitude,
        gpsLongitude = incoming.gpsLongitude ?: gpsLongitude,
        torqueNm = incoming.torqueNm ?: torqueNm,
        accelLongitudinalMps2 = incoming.accelLongitudinalMps2 ?: accelLongitudinalMps2,
        accelLateralMps2 = incoming.accelLateralMps2 ?: accelLateralMps2,
        gearCode = incoming.gearCode ?: gearCode,
        consumptionRaw = incoming.consumptionRaw ?: consumptionRaw,
    )
}

fun CarTelemetry.withCdsEvent(event: CdsEvent, consumptionRate: CounterRate, nowMs: Long): CarTelemetry {
    if (event.quality != Quality.VALUE) return this
    return withDrivingValue(event.property, event.raw)
        ?: withFuelValue(event.property, event.raw, consumptionRate, nowMs)
        ?: this
}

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