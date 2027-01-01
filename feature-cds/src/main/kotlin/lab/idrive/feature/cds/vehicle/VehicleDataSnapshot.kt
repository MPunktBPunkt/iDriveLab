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
    val brakeContactRaw: Int? = null,
    val clutchPedalRaw: Int? = null,
    val brakePressed: Boolean? = null,
    val clutchPressed: Boolean? = null,
    val engineTempC: Int? = null,
    val oilTempC: Int? = null,
    val instantConsumptionL100: Float? = null,
    val lastEventMs: Long? = null,
    /** Last CDS property event (any tab); used for stale g-force display after 5 s silence. */
    val lastCdsEventMs: Long? = null,
) {
    val hasLiveData: Boolean
        get() = drive.hasAny || speedDisplayedKmh != null || engineTempC != null || oilTempC != null

    fun retainMissing(incoming: VehicleDataSnapshot): VehicleDataSnapshot = copy(
        drive = drive.retainPrevious(incoming.drive),
        speedDisplayedKmh = incoming.speedDisplayedKmh ?: speedDisplayedKmh,
        averageSpeedKmh = incoming.averageSpeedKmh ?: averageSpeedKmh,
        drivingModeCode = incoming.drivingModeCode ?: drivingModeCode,
        acceleratorPedalPercent = incoming.acceleratorPedalPercent ?: acceleratorPedalPercent,
        brakeContactRaw = incoming.brakeContactRaw ?: brakeContactRaw,
        clutchPedalRaw = incoming.clutchPedalRaw ?: clutchPedalRaw,
        brakePressed = incoming.brakePressed ?: brakePressed,
        clutchPressed = incoming.clutchPressed ?: clutchPressed,
        engineTempC = incoming.engineTempC ?: engineTempC,
        oilTempC = incoming.oilTempC ?: oilTempC,
        instantConsumptionL100 = incoming.instantConsumptionL100 ?: instantConsumptionL100,
        lastEventMs = incoming.lastEventMs ?: lastEventMs,
        lastCdsEventMs = incoming.lastCdsEventMs ?: lastCdsEventMs,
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
        "driving.brakeContact" -> {
            val rawVal = BasicCdsValues.brakeContactRaw(raw)
            base.copy(
                brakeContactRaw = rawVal ?: brakeContactRaw,
                brakePressed = BasicCdsValues.brakeContactPressed(raw) ?: brakePressed,
            )
        }
        "driving.clutchPedal" -> {
            val rawVal = BasicCdsValues.clutchPedalPosition(raw)
            base.copy(
                clutchPedalRaw = rawVal ?: clutchPedalRaw,
                clutchPressed = BasicCdsValues.clutchPedalPressed(raw) ?: clutchPressed,
            )
        }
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