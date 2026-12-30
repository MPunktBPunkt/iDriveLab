package lab.idrive.feature.cds.vehicle

/** Distance (km) vs consumption (L/100 km) for charts — APP-CALCULATED / INFERENCE. */
data class ConsumptionPoint(
    val distanceKm: Float,
    val litersPer100Km: Float,
)

object ConsumptionSeries {
    fun fromTrip(trip: TripRecord): List<ConsumptionPoint> {
        if (trip.samples.isEmpty()) return emptyList()
        var distance = 0f
        val points = mutableListOf<ConsumptionPoint>()
        var prev = trip.samples.first()
        for (sample in trip.samples.drop(1)) {
            val speed = prev.speedKmh
            val dt = (sample.timestampMs - prev.timestampMs).coerceIn(0L, 60_000L)
            if (speed != null && speed > 0f) {
                distance += speed * (dt / 3_600_000f)
            }
            val consumption = sample.consumptionL100
            if (consumption != null && consumption > 0f && distance > 0f) {
                points += ConsumptionPoint(distance, consumption)
            }
            prev = sample
        }
        return points
    }
}