package lab.idrive.basic.driver

import java.util.Locale
import kotlin.math.roundToInt
import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.feature.rhmi.FahrerprofilChartBytes
import lab.idrive.feature.rhmi.FahrerprofilChartRenderer
import lab.idrive.feature.rhmi.Id5LivePayload
import lab.idrive.feature.rhmi.Id5LiveScene
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.feature.rhmi.telemetry.DriverGForcePanel
import lab.idrive.feature.rhmi.telemetry.DriverGForcePanelState
import lab.idrive.feature.rhmi.telemetry.DriverGForceRenderer
import lab.idrive.basic.R
import lab.idrive.basic.VEHICLE_REFRESH_ACTION

internal val FAHRERPROFIL_REFRESH_ACTION = VEHICLE_REFRESH_ACTION

/** INFERENCE: F20 tank capacity for %-bar; CDS delivers liters only. */
internal const val FAHRERPROFIL_TANK_CAPACITY_L = 52f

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

/** ID5 State-24 shell strings (no cover JPEG — safe on JVM unit tests). */
internal fun VehicleDataSnapshot.fahrerprofilId5Rows(text: (Int) -> String): Map<Int, String> =
    fahrerprofilId5Strings(text, System.currentTimeMillis())

internal fun VehicleDataSnapshot.fahrerprofilPedalSignature(): Int =
    listOf(brakeContactRaw, clutchPedalRaw, brakePressed, clutchPressed).hashCode()

internal fun VehicleDataSnapshot.fahrerprofilMotionSignature(): Int =
    listOf(
        drive.accelLateralMps2,
        drive.accelLongitudinalMps2,
        acceleratorPedalPercent,
    ).hashCode()

/** SOURCE-CODE-FACT: binds CDS telemetry to measured shell model IDs (447/445/446/451–452/462–463/636–638). */
internal fun VehicleDataSnapshot.fahrerprofilId5Strings(
    text: (Int) -> String,
    nowMs: Long,
): Map<Int, String> {
    val f = DriverProfileFormats
    val speed = f.dash(f.kmh(drive.speedKmh ?: speedDisplayedKmh))
    val rpm = f.dash(f.rpm(drive.rpm))
    val gear = f.dash(f.gear(this, text(R.string.gear_reverse_letter)))
    val fuel = f.dash(f.liters(drive.tankLiters))
    val range = f.dash(f.rangeKm(drive.rangeKm))
    val consumptionTrip = f.dash(f.l100(drive.consumption2L100))
    val pedal = acceleratorPedalPercent?.let { "${it.roundToInt()}%" } ?: "—"
    val tankL = drive.tankLiters?.toFloat()
    val tankRatio = if (tankL != null && tankL >= 0f) {
        (tankL / FAHRERPROFIL_TANK_CAPACITY_L).coerceIn(0f, 1f)
    } else {
        null
    }
    val tempC = oilTempC ?: engineTempC
    val tempRatio = tempC?.toFloat()?.div(120f)?.coerceIn(0f, 1f)
    val strings = buildMap {
        put(PidriveDescriptionIds.ShellNowPlaying.TRACK, "$speed · $rpm")
        put(
            PidriveDescriptionIds.ShellNowPlaying.ARTIST,
            "${text(R.string.gauge_gear)} $gear · Pedal $pedal",
        )
        put(
            PidriveDescriptionIds.ShellNowPlaying.ALBUM,
            "Ø $consumptionTrip · $range · ${text(R.string.gauge_fuel)} $fuel",
        )
        tankRatio?.let {
            put(
                PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS,
                String.format(Locale.ROOT, "%.2f", it),
            )
        }
        tempRatio?.let {
            put(
                PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS,
                String.format(Locale.ROOT, "%.2f", it),
            )
        }
        put(PidriveDescriptionIds.ShellNowPlaying.CURRENT_TIME, "")
        put(PidriveDescriptionIds.ShellNowPlaying.ELAPSING_TIME, "")
        val odometer = drive.odometerKm?.let { "${it} km" } ?: "—"
        put(
            PidriveDescriptionIds.MultimediaInfoPath.TEXT1,
            "${text(R.string.gauge_speed)} $speed · ${text(R.string.gauge_gear)} $gear",
        )
        put(
            PidriveDescriptionIds.MultimediaInfoPath.TEXT2,
            "Odo $odometer",
        )
        val tankLow = drive.tankLiters
        if (tankLow != null && tankLow < 5) {
            put(PidriveDescriptionIds.StatusbarPath.TEXT, "⚠ ${text(R.string.gauge_fuel)} niedrig")
        } else {
            val engTemp = engineTempC
            if (engTemp != null && engTemp > 115) {
                put(PidriveDescriptionIds.StatusbarPath.TEXT, "⚠ Motortemperatur hoch")
            }
        }
    }
    return strings
}

internal fun VehicleDataSnapshot.fahrerprofilGForceState(
    nowMs: Long,
    invertLateral: Boolean = false,
    invertLongitudinal: Boolean = false,
): DriverGForcePanelState = DriverGForcePanelState(
    lateralMps2 = drive.accelLateralMps2,
    longitudinalMps2 = drive.accelLongitudinalMps2,
    gasPercent = acceleratorPedalPercent,
    clutchPressed = clutchPressed,
    brakePressed = brakePressed,
    motionStale = DriverGForcePanel.motionStale(lastCdsEventMs, nowMs),
    invertLateral = invertLateral,
    invertLongitudinal = invertLongitudinal,
)

internal fun VehicleDataSnapshot.fahrerprofilId5LivePayload(
    text: (Int) -> String,
    nowMs: Long,
    invertLateral: Boolean = false,
    invertLongitudinal: Boolean = false,
    chartRenderer: DriverGForceRenderer,
): Id5LivePayload {
    val strings = FahrerprofilHuOverlay.mergeShellStrings(fahrerprofilId5Strings(text, nowMs), nowMs)
    val base = fahrerprofilGForceState(nowMs, invertLateral, invertLongitudinal)
    val renderer = FahrerprofilChartRenderer { displayBrake, displayClutch, motionStale ->
        val state = base.copy(
            brakePressed = displayBrake,
            clutchPressed = displayClutch,
            motionStale = motionStale,
        )
        val jpeg = DriverGForcePanel.renderJpeg(chartRenderer, state)
        FahrerprofilChartBytes(jpeg, jpeg)
    }
    return Id5LivePayload(
        scene = Id5LiveScene(
            strings = strings,
            motionSignature = fahrerprofilMotionSignature(),
            brakePressed = brakePressed,
            clutchPressed = clutchPressed,
            lastCdsEventMs = lastCdsEventMs,
            overlayRevision = FahrerprofilHuOverlay.revision(),
            recordingToolbarImageId = FahrerprofilHuOverlay.recordingImageId(),
        ),
        renderChart = renderer,
    )
}