package lab.idrive.feature.cds.vehicle

import lab.idrive.domain.BasicCdsValues
import lab.idrive.feature.cds.CarTelemetry

/** Normalized vehicle snapshot for Fahrerprofil (CDS → model → UI). */
data class VehicleDataSnapshot(
    val drive: CarTelemetry = CarTelemetry(),
    val speedDisplayedKmh: Float? = null,
    val averageSpeedKmh: Float? = null,
    val drivingModeCode: Int? = null,
    val acceleratorPedalPercent: Float? = null,
    val engineTempC: Int? = null,
    val oilTempC: Int? = null,
    val instantConsumptionL100: Float? = null,
    val lastEventMs: Long? = null,
) {
    val hasLiveData: Boolean
        get() = drive.hasAny || speedDisplayedKmh != null || engineTempC != null || oilTempC != null

    fun retainMissing(incoming: VehicleDataSnapshot): VehicleDataSnapshot = copy(
        drive = drive.retainPrevious(incoming.drive),
        speedDisplayedKmh = incoming.speedDisplayedKmh ?: speedDisplayedKmh,
        averageSpeedKmh = incoming.averageSpeedKmh ?: averageSpeedKmh,
        drivingModeCode = incoming.drivingModeCode ?: drivingModeCode,
        acceleratorPedalPercent = incoming.acceleratorPedalPercent ?: acceleratorPedalPercent,
        engineTempC = incoming.engineTempC ?: engineTempC,
        oilTempC = incoming.oilTempC ?: oilTempC,
        instantConsumptionL100 = incoming.instantConsumptionL100 ?: instantConsumptionL100,
        lastEventMs = incoming.lastEventMs ?: lastEventMs,
    )
}

internal fun VehicleDataSnapshot.applyProperty(property: String, raw: String, telemetry: CarTelemetry): VehicleDataSnapshot {
    val base = copy(drive = telemetry, lastEventMs = System.currentTimeMillis())
    return when (property) {
        "driving.speedDisplayed" -> base.copy(speedDisplayedKmh = BasicCdsValues.speedDisplayedKmh(raw) ?: speedDisplayedKmh)
        "driving.averageSpeed" -> base.copy(averageSpeedKmh = BasicCdsValues.averageSpeedKmh(raw) ?: averageSpeedKmh)
        "driving.mode" -> base.copy(drivingModeCode = BasicCdsValues.drivingModeCode(raw) ?: drivingModeCode)
        "driving.acceleratorPedal" ->
            base.copy(acceleratorPedalPercent = BasicCdsValues.acceleratorPedalPercent(raw) ?: acceleratorPedalPercent)
        "engine.temperature" -> {
            val t = BasicCdsValues.engineTemperature(raw)
            base.copy(
                engineTempC = t?.engineC ?: engineTempC,
                oilTempC = t?.oilC ?: oilTempC,
            )
        }
        else -> base
    }
}