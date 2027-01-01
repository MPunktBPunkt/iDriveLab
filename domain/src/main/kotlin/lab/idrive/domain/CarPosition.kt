package lab.idrive.domain

/** Vehicle GNSS fix from CDS (not phone location). */
data class CarPosition(
    val latitude: Double,
    val longitude: Double,
    val headingDeg: Float?,
    val altitudeM: Float?,
    val quality: Int?,
    val observedAtMs: Long,
    /** True when fix age exceeds display threshold (5 s). */
    val stale: Boolean,
    /** Heading used for map arrow (held when speed &lt; 5 km/h). */
    val displayHeadingDeg: Float?,
)