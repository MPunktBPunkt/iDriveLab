package lab.idrive.feature.cds.vehicle

import kotlinx.serialization.Serializable

@Serializable
data class TripSample(
    val timestampMs: Long,
    val odometerKm: Int? = null,
    val speedKmh: Float? = null,
    val rpm: Float? = null,
    val gearCode: Int? = null,
    val consumptionL100: Float? = null,
    val oilTempC: Int? = null,
    val engineTempC: Int? = null,
    val acceleratorPercent: Float? = null,
    val accelLongitudinal: Float? = null,
    val torqueNm: Float? = null,
    val drivingModeCode: Int? = null,
)

@Serializable
data class TripRecord(
    val id: String,
    val startedMs: Long,
    val endedMs: Long? = null,
    val startOdometerKm: Int? = null,
    val endOdometerKm: Int? = null,
    val startAverageConsumptionL100: Float? = null,
    val startAverageSpeedKmh: Float? = null,
    val samples: List<TripSample> = emptyList(),
    val manual: Boolean = true,
)

@Serializable
data class TripHistory(
    val trips: List<TripRecord> = emptyList(),
)

data class TripStatistics(
    val durationMs: Long,
    val distanceKm: Float?,
    val averageSpeedKmh: Float?,
    val maxSpeedKmh: Float?,
    val averageConsumptionL100: Float?,
    val minOilTempC: Int?,
    val maxOilTempC: Int?,
    val minExteriorC: Float?,
    val maxExteriorC: Float?,
    val maxRpm: Float?,
    val computed: Boolean,
) {
    companion object {
        fun compute(trip: TripRecord, exteriorSamples: List<Float> = emptyList()): TripStatistics {
            val end = trip.endedMs ?: System.currentTimeMillis()
            val duration = (end - trip.startedMs).coerceAtLeast(0)
            val speeds = trip.samples.mapNotNull { it.speedKmh?.takeIf { v -> v > 0f } }
            val distance = tripDistanceKm(trip)
            val avgSpeed = when {
                distance != null && distance > 0f && duration > 0 ->
                    distance / (duration / 3_600_000f)
                speeds.isNotEmpty() -> speeds.average().toFloat()
                else -> null
            }
            val consumptions = trip.samples.mapNotNull { it.consumptionL100?.takeIf { v -> v > 0f } }
            val lastConsumption = consumptions.lastOrNull()
            val oil = trip.samples.mapNotNull { it.oilTempC }
            val rpms = trip.samples.mapNotNull { it.rpm }
            return TripStatistics(
                durationMs = duration,
                distanceKm = distance,
                averageSpeedKmh = avgSpeed,
                maxSpeedKmh = speeds.maxOrNull(),
                averageConsumptionL100 = lastConsumption,
                minOilTempC = oil.minOrNull(),
                maxOilTempC = oil.maxOrNull(),
                minExteriorC = exteriorSamples.minOrNull(),
                maxExteriorC = exteriorSamples.maxOrNull(),
                maxRpm = rpms.maxOrNull(),
                computed = true,
            )
        }

        fun tripDistanceKm(trip: TripRecord): Float? {
            val start = trip.startOdometerKm
            val end = trip.endOdometerKm ?: trip.samples.lastOrNull()?.odometerKm
            if (start != null && end != null && end >= start) return (end - start).toFloat()
            return integrateSpeed(trip.samples)
        }

        private fun integrateSpeed(samples: List<TripSample>): Float? {
            if (samples.size < 2) return null
            var km = 0f
            for (i in 1 until samples.size) {
                val prev = samples[i - 1]
                val cur = samples[i]
                val speed = prev.speedKmh ?: continue
                if (speed <= 0f) continue
                val dt = (cur.timestampMs - prev.timestampMs).coerceIn(0L, 60_000L)
                km += speed * (dt / 3_600_000f)
            }
            return km.takeIf { it > 0f }
        }
    }
}