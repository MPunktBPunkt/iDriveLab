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
) {
    val hasAny: Boolean
        get() = rpm != null || speedKmh != null || odometerKm != null || tankLiters != null ||
            rangeKm != null || consumption1L100 != null || consumption2L100 != null ||
            gpsLatitude != null || gpsLongitude != null
}