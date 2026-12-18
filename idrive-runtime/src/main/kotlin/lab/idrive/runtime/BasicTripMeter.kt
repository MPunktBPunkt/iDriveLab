package lab.idrive.runtime

/**
 * Integrates [speedKmh] samples between CDS updates into a trip distance in kilometers.
 */
class BasicTripMeter(
    private val maxGapMs: Long = 60_000,
) {
    var distanceKm: Float = 0f
        private set

    private var lastTickMs: Long? = null

    fun reset(nowMs: Long = System.currentTimeMillis()) {
        distanceKm = 0f
        lastTickMs = nowMs
    }

    fun onSpeedSample(speedKmh: Float?, nowMs: Long = System.currentTimeMillis()) {
        val previous = lastTickMs
        lastTickMs = nowMs
        if (previous == null || speedKmh == null || speedKmh <= 0f) return
        val elapsedMs = (nowMs - previous).coerceIn(0L, maxGapMs)
        if (elapsedMs == 0L) return
        distanceKm += speedKmh * (elapsedMs / 3_600_000f)
    }
}