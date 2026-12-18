package lab.idrive.runtime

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
) {
    val hasAny: Boolean
        get() = rpm != null || speedKmh != null || odometerKm != null || tankLiters != null ||
            rangeKm != null || consumption1L100 != null || consumption2L100 != null ||
            gpsLatitude != null || gpsLongitude != null || torqueNm != null ||
            accelLongitudinalMps2 != null || accelLateralMps2 != null

    /** Keeps the last known values when the link drops and the tunnel clears its snapshot. */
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
    )
}