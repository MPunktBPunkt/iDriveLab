package lab.idrive.domain

/**
 * Rate per second between consecutive readings of a monotonically increasing counter.
 * The unit is whatever the counter counts; a decrease or a gap longer than [maxGapMs]
 * restarts the measurement instead of reporting a value.
 */
class CounterRate(private val maxGapMs: Long = 10_000) {
    private var lastValue: Long? = null
    private var lastMs: Long = 0

    fun reset() {
        lastValue = null
    }

    /** Returns the rate since the previous reading, or null when no valid pair exists yet. */
    fun onSample(value: Long, nowMs: Long): Float? {
        val previous = lastValue
        val elapsedMs = nowMs - lastMs
        lastValue = value
        lastMs = nowMs
        if (previous == null || value < previous || elapsedMs <= 0 || elapsedMs > maxGapMs) return null
        return (value - previous) * 1_000f / elapsedMs
    }
}
