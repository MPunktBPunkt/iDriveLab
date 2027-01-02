package lab.idrive.basic.navi

import org.json.JSONObject

/** Privacy-safe GNSS subscription stats (no coordinates). */
object NaviGpsExportStats {
    private var sampleCount = 0
    private var lastAtMs: Long? = null
    private var totalIntervalMs = 0L
    private var lastQuality: Int? = null
    private var sawHeading = false
    private var lastSpeedKmh: Float? = null
    private var lastSpeedActualKmh: Float? = null
    private var lastExtendedSpeedKmh: Float? = null

    fun reset() {
        sampleCount = 0
        lastAtMs = null
        totalIntervalMs = 0L
        lastQuality = null
        sawHeading = false
        lastSpeedKmh = null
        lastSpeedActualKmh = null
        lastExtendedSpeedKmh = null
    }

    fun onSample(
        quality: Int?,
        heading: Float?,
        speedKmh: Float?,
        speedActualKmh: Float?,
        extendedSpeedKmh: Float?,
        atMs: Long,
    ) {
        if (lastAtMs == atMs) return
        lastAtMs?.let { prev ->
            val delta = (atMs - prev).coerceAtLeast(0L)
            totalIntervalMs += delta
        }
        sampleCount++
        lastAtMs = atMs
        if (quality != null) lastQuality = quality
        if (heading != null) sawHeading = true
        if (speedKmh != null) lastSpeedKmh = speedKmh
        if (speedActualKmh != null) lastSpeedActualKmh = speedActualKmh
        if (extendedSpeedKmh != null) lastExtendedSpeedKmh = extendedSpeedKmh
    }

    fun toJson(): JSONObject = JSONObject()
        .put("sampleCount", sampleCount)
        .put("avgIntervalMs", if (sampleCount > 1) totalIntervalMs / (sampleCount - 1) else 0)
        .put("quality", lastQuality)
        .put("headingPresent", sawHeading)
        .put("speedKmh", lastSpeedKmh)
        .put("speedActualKmh", lastSpeedActualKmh)
        .put("speedExtendedKmh", lastExtendedSpeedKmh)
}