package lab.idrive.basic.navi

import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GpsTestSample(
    val atMs: Long,
    val latitude: Double,
    val longitude: Double,
    val headingDeg: Float?,
    val speedActualKmh: Float?,
    val speedExtendedKmh: Float?,
)

data class GpsTestReport(
    val sampleCount: Int,
    val durationMs: Long,
    val intervalMedianMs: Long,
    val intervalP95Ms: Long,
    val intervalMaxGapMs: Long,
    val duplicateFraction: Double,
    val jumpMedianM: Double,
    val jumpP95M: Double,
    val headingDeltaMedianDeg: Double?,
    val headingDeltaP95Deg: Double?,
    val speedRatioMedian: Double?,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("sampleCount", sampleCount)
        .put("durationMs", durationMs)
        .put("intervalMedianMs", intervalMedianMs)
        .put("intervalP95Ms", intervalP95Ms)
        .put("intervalMaxGapMs", intervalMaxGapMs)
        .put("duplicateFraction", duplicateFraction)
        .put("jumpMedianM", jumpMedianM)
        .put("jumpP95M", jumpP95M)
        .put("headingDeltaMedianDeg", headingDeltaMedianDeg)
        .put("headingDeltaP95Deg", headingDeltaP95Deg)
        .put("speedRatioMedian", speedRatioMedian)
}

object NaviGpsTestAnalyzer {
    fun analyze(samples: List<GpsTestSample>): GpsTestReport? {
        if (samples.size < 2) return null
        val sorted = samples.sortedBy { it.atMs }
        val intervals = sorted.zipWithNext { a, b -> (b.atMs - a.atMs).coerceAtLeast(0L) }
        val jumps = mutableListOf<Double>()
        val headingDeltas = mutableListOf<Double>()
        val speedRatios = mutableListOf<Double>()
        var dup = 0
        for (i in sorted.indices) {
            if (i > 0) {
                val prev = sorted[i - 1]
                val cur = sorted[i]
                if (prev.latitude == cur.latitude && prev.longitude == cur.longitude) dup++
                val dtSec = (cur.atMs - prev.atMs).coerceAtLeast(1L) / 1000.0
                val dist = haversineM(prev.latitude, prev.longitude, cur.latitude, cur.longitude)
                val speeds = listOfNotNull(prev.speedActualKmh, cur.speedActualKmh)
                if (speeds.isNotEmpty()) jumps.add(kotlin.math.abs(dist - speeds.average() / 3.6 * dtSec))
                val moveBearing = bearingDeg(prev.latitude, prev.longitude, cur.latitude, cur.longitude)
                val h = cur.headingDeg
                val spd = cur.speedActualKmh
                if (h != null && spd != null && spd > 20f && dist >= MIN_BEARING_DISTANCE_M) {
                    headingDeltas.add(angularDiffDeg(h.toDouble(), moveBearing))
                }
                val ext = cur.speedExtendedKmh
                val actual = cur.speedActualKmh
                if (ext != null && actual != null && ext > 0.5f) {
                    speedRatios.add((actual / ext).toDouble())
                }
            }
        }
        return GpsTestReport(
            sampleCount = sorted.size,
            durationMs = sorted.last().atMs - sorted.first().atMs,
            intervalMedianMs = percentileLong(intervals, 0.5),
            intervalP95Ms = percentileLong(intervals, 0.95),
            intervalMaxGapMs = intervals.maxOrNull() ?: 0L,
            duplicateFraction = dup.toDouble() / (sorted.size - 1).coerceAtLeast(1),
            jumpMedianM = percentile(jumps, 0.5),
            jumpP95M = percentile(jumps, 0.95),
            headingDeltaMedianDeg = headingDeltas.takeIf { it.isNotEmpty() }?.let { percentile(it, 0.5) },
            headingDeltaP95Deg = headingDeltas.takeIf { it.isNotEmpty() }?.let { percentile(it, 0.95) },
            speedRatioMedian = speedRatios.takeIf { it.isNotEmpty() }?.let { percentile(it, 0.5) },
        )
    }

    /** Below this distance the direction between two fixes is noise. */
    private const val MIN_BEARING_DISTANCE_M = 3.0

    private fun percentile(values: List<Double>, p: Double): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }

    private fun percentileLong(values: List<Long>, p: Double): Long {
        if (values.isEmpty()) return 0L
        val sorted = values.sorted()
        val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }

    private fun angularDiffDeg(a: Double, b: Double): Double {
        var d = kotlin.math.abs(a - b) % 360.0
        if (d > 180) d = 360 - d
        return d
    }

    private fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(Math.toRadians(lat2))
        val x = cos(Math.toRadians(lat1)) * sin(Math.toRadians(lat2)) -
            sin(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    private fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}

class NaviGpsTestSession {
    private val samples = mutableListOf<GpsTestSample>()
    private var startedAtMs: Long? = null
    var report: GpsTestReport? = null
        private set

    val running: Boolean get() = startedAtMs != null && report == null

    fun start(atMs: Long = System.currentTimeMillis()) {
        samples.clear()
        report = null
        startedAtMs = atMs
    }

    fun stop(atMs: Long = System.currentTimeMillis()): GpsTestReport? {
        startedAtMs = null
        report = NaviGpsTestAnalyzer.analyze(samples.toList())
        return report
    }

    fun add(sample: GpsTestSample): Boolean {
        val start = startedAtMs ?: return false
        if (report != null) return false
        if (sample.atMs - start > MAX_MS) {
            stop(sample.atMs)
            return false
        }
        // Telemetry also fires for speed, rpm and so on; count each GPS fix once.
        if (samples.lastOrNull()?.atMs != sample.atMs) samples += sample
        return true
    }

    companion object {
        const val MAX_MS = 30 * 60 * 1_000L
    }
}