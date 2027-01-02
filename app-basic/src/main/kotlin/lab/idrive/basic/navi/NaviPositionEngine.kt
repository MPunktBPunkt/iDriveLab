package lab.idrive.basic.navi

import lab.idrive.domain.CarPosition
import lab.idrive.feature.cds.CarTelemetry
import kotlin.math.abs

object NaviPositionEngine {
    private const val STALE_MS = 5_000L
    private const val HEADING_HOLD_SPEED_KMH = 5f

    private var lastHeading: Float? = null

    fun resetSessionHeading() {
        lastHeading = null
    }

    fun withFreshStale(position: CarPosition, nowMs: Long = System.currentTimeMillis()): CarPosition {
        val stale = nowMs - position.observedAtMs > STALE_MS
        return if (position.stale == stale) position else position.copy(stale = stale)
    }

    fun fromTelemetry(telemetry: CarTelemetry, nowMs: Long = System.currentTimeMillis()): CarPosition? {
        val lat = telemetry.gpsLatitude ?: return null
        val lon = telemetry.gpsLongitude ?: return null
        if (!validCoord(lat, lon)) return null
        val observedAt = telemetry.gpsUpdatedAtMs ?: nowMs
        val stale = nowMs - observedAt > STALE_MS
        val speed = telemetry.speedKmh
        val heading = telemetry.gpsHeading
        if (heading != null && (speed == null || speed >= HEADING_HOLD_SPEED_KMH)) {
            lastHeading = heading
        }
        val displayHeading = lastHeading ?: heading
        return CarPosition(
            latitude = lat,
            longitude = lon,
            headingDeg = heading,
            altitudeM = telemetry.gpsAltitude,
            quality = telemetry.gpsQuality,
            observedAtMs = observedAt,
            stale = stale,
            displayHeadingDeg = displayHeading,
        )
    }

    private fun validCoord(lat: Double, lon: Double): Boolean =
        lat in -90.0..90.0 && lon in -180.0..180.0 && !(abs(lat) < 1e-6 && abs(lon) < 1e-6)
}