package lab.idrive.basic.navi

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lab.idrive.domain.CarPosition
import lab.idrive.feature.cds.CarTelemetry
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Invented coastal track (Baltic / DE north coast), not a residential fix.
 * ~1 Hz advance for iDriveSim desk tests.
 */
class SimulatedPositionSource(
    private val scope: CoroutineScope,
) : PositionSource {
    private val waypoints = listOf(
        54.10 to 11.20,
        54.11 to 11.22,
        54.12 to 11.25,
        54.13 to 11.28,
        54.14 to 11.30,
        54.15 to 11.33,
        54.16 to 11.36,
        54.17 to 11.38,
        54.18 to 11.40,
        54.19 to 11.42,
    )

    private val _position = MutableStateFlow<CarPosition?>(null)
    override val position: StateFlow<CarPosition?> = _position.asStateFlow()
    private val _telemetry = MutableSharedFlow<CarTelemetry>(replay = 1)
    override val telemetry: Flow<CarTelemetry> = _telemetry.asSharedFlow()

    private var index = 0
    private var legT = 0.0
    private var simClockMs = 0L

    init {
        scope.launch {
            emitAt(waypoints[0])
            while (isActive) {
                delay(1_000)
                advance()
            }
        }
    }

    private fun advance() {
        val from = waypoints[index]
        val to = waypoints[(index + 1).coerceAtMost(waypoints.lastIndex)]
        if (index >= waypoints.lastIndex) {
            emitAt(from)
            return
        }
        // Move as far as the reported speed says, otherwise the GPS test shows huge deviations.
        val legNorthM = (to.first - from.first) * METRES_PER_DEGREE
        val legEastM = (to.second - from.second) * METRES_PER_DEGREE * cos(Math.toRadians(from.first))
        legT += SPEED_KMH / 3.6 / hypot(legNorthM, legEastM)
        val heading = bearingDeg(from.first, from.second, to.first, to.second)
        val reached = legT.coerceAtMost(1.0)
        val lat = from.first + (to.first - from.first) * reached
        val lon = from.second + (to.second - from.second) * reached
        if (legT >= 1.0) {
            legT = 0.0
            index++
        }
        emitAt(lat to lon, heading, speedKmh = SPEED_KMH)
    }

    private fun emitAt(point: Pair<Double, Double>, heading: Float? = null, speedKmh: Float = 0f) {
        if (simClockMs == 0L) simClockMs = System.currentTimeMillis() else simClockMs += 1_000
        val atMs = simClockMs
        _position.value = CarPosition(
            latitude = point.first,
            longitude = point.second,
            headingDeg = heading,
            altitudeM = 12f,
            quality = 3,
            observedAtMs = atMs,
            stale = false,
            displayHeadingDeg = heading,
        )
        _telemetry.tryEmit(
            CarTelemetry(
                speedKmh = speedKmh,
                gpsLatitude = point.first,
                gpsLongitude = point.second,
                gpsHeading = heading,
                gpsAltitude = 12f,
                gpsQuality = 3,
                gpsExtendedSpeedKmh = speedKmh,
                gpsUpdatedAtMs = atMs,
            ),
        )
    }

    private fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(Math.toRadians(lat2))
        val x = cos(Math.toRadians(lat1)) * sin(Math.toRadians(lat2)) -
            sin(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * cos(dLon)
        return ((Math.toDegrees(atan2(y, x)) + 360) % 360).toFloat()
    }

    private companion object {
        const val SPEED_KMH = 50f
        const val METRES_PER_DEGREE = 111_195.0
    }
}