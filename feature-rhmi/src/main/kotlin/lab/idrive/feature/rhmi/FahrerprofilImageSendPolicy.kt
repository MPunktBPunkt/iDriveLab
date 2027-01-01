package lab.idrive.feature.rhmi

/** Rate limits Fahrerprofil JPEG uploads (model 456). JVM-testable. */
class FahrerprofilImageSendPolicy(
    private val minIntervalMs: Long = 250L,
    private val slowIntervalMs: Long = 1000L,
    private val slowAckThresholdMs: Long = 400L,
) {
    enum class Reason { START, PEDAL, MOTION }

    data class Decision(val send: Boolean, val reason: Reason? = null)

    private var lastSentSignature: Int? = null
    private var lastSentAtMs: Long = Long.MIN_VALUE
    private val ackSamples = ArrayDeque<Long>(8)
    private val recentSendTimes = ArrayDeque<Long>(8)

    fun onImageAck(elapsedMs: Long) {
        ackSamples.addLast(elapsedMs)
        if (ackSamples.size > 8) ackSamples.removeFirst()
    }

    fun averageAckMs(): Long? = if (ackSamples.isEmpty()) null else ackSamples.average().toLong()

    private fun effectiveMinInterval(nowMs: Long): Long {
        val avg = averageAckMs()
        return if (avg != null && avg > slowAckThresholdMs) slowIntervalMs else minIntervalMs
    }

    fun shouldSend(
        nowMs: Long,
        jpegSignature: Int,
        pedalChanged: Boolean,
        motionChanged: Boolean,
        forceStart: Boolean = false,
    ): Decision {
        if (forceStart && lastSentSignature == null) {
            return commit(nowMs, jpegSignature, Reason.START)
        }
        if (jpegSignature == lastSentSignature) {
            return Decision(false)
        }
        if (pedalChanged) {
            if (!withinBurstCap(nowMs)) return Decision(false)
            if (lastSentAtMs == Long.MIN_VALUE || nowMs - lastSentAtMs >= minIntervalMs) {
                return commit(nowMs, jpegSignature, Reason.PEDAL)
            }
            return Decision(false)
        }
        val elapsed = nowMs - lastSentAtMs
        if (motionChanged && elapsed >= effectiveMinInterval(nowMs)) {
            return commit(nowMs, jpegSignature, Reason.MOTION)
        }
        return Decision(false)
    }

    private fun commit(nowMs: Long, signature: Int, reason: Reason): Decision {
        lastSentSignature = signature
        lastSentAtMs = nowMs
        recentSendTimes.addLast(nowMs)
        while (recentSendTimes.isNotEmpty() && nowMs - recentSendTimes.first() > 1000L) {
            recentSendTimes.removeFirst()
        }
        return Decision(true, reason)
    }

    private fun withinBurstCap(nowMs: Long): Boolean {
        while (recentSendTimes.isNotEmpty() && nowMs - recentSendTimes.first() > 1000L) {
            recentSendTimes.removeFirst()
        }
        return recentSendTimes.size < 4
    }
}