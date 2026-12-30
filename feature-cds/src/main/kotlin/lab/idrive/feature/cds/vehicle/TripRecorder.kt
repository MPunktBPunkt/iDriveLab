package lab.idrive.feature.cds.vehicle

import java.util.UUID

/**
 * Records trip samples from [VehicleDataSnapshot] CDS events (event-driven, no fixed poll loop).
 */
class TripRecorder(
    private val maxSamples: Int = 4_000,
    private val minSampleIntervalMs: Long = 1_000,
) {
    var active: TripRecord? = null
        private set

    fun start(manual: Boolean = true, snapshot: VehicleDataSnapshot, nowMs: Long = System.currentTimeMillis()): TripRecord {
        val trip = TripRecord(
            id = UUID.randomUUID().toString(),
            startedMs = nowMs,
            startOdometerKm = snapshot.drive.odometerKm,
            startAverageConsumptionL100 = snapshot.drive.consumption1L100,
            startAverageSpeedKmh = snapshot.averageSpeedKmh,
            manual = manual,
        )
        active = trip
        return trip
    }

    fun stop(snapshot: VehicleDataSnapshot, nowMs: Long = System.currentTimeMillis()): TripRecord? {
        val current = active ?: return null
        val finished = current.copy(
            endedMs = nowMs,
            endOdometerKm = snapshot.drive.odometerKm,
            samples = current.samples,
        )
        active = null
        return finished
    }

    fun onSnapshot(snapshot: VehicleDataSnapshot, nowMs: Long = System.currentTimeMillis()) {
        val current = active ?: return
        val last = current.samples.lastOrNull()?.timestampMs
        if (last != null && nowMs - last < minSampleIntervalMs) return
        val sample = TripSample(
            timestampMs = nowMs,
            odometerKm = snapshot.drive.odometerKm,
            speedKmh = snapshot.drive.speedKmh,
            rpm = snapshot.drive.rpm,
            gearCode = snapshot.drive.gearCode,
            consumptionL100 = snapshot.drive.consumption1L100 ?: snapshot.instantConsumptionL100,
            oilTempC = snapshot.oilTempC,
            engineTempC = snapshot.engineTempC,
            acceleratorPercent = snapshot.acceleratorPedalPercent,
            accelLongitudinal = snapshot.drive.accelLongitudinalMps2,
            torqueNm = snapshot.drive.torqueNm,
            drivingModeCode = snapshot.drivingModeCode,
        )
        val samples = (current.samples + sample).takeLast(maxSamples)
        active = current.copy(samples = samples)
    }

    fun cancel() {
        active = null
    }
}