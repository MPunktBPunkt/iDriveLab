package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds

/**
 * Schedules Fahrerprofil model **456** and throttled text models (JVM-testable).
 * Compares against the last **sent** visual state, not merely the last CDS sample.
 */
class FahrerprofilLiveSendOrchestrator(
    private val tickMs: Long = 100L,
    private val minImageGapMs: Long = 250L,
    private val motionMinGapMs: Long = 500L,
    private val slowMotionGapMs: Long = 1_000L,
    private val pedalHoldMs: Long = 600L,
    private val staleCdsMs: Long = 5_000L,
    private val slowAckThresholdMs: Long = 400L,
    private val imageTimeoutMs: Long = 2_000L,
) {
    enum class ImageReason { START, PEDAL, MOTION, STALE, FOCUS_RETURN }

    data class PedalDisplay(
        val brakePressed: Boolean?,
        val clutchPressed: Boolean?,
        val motionStale: Boolean,
    )

    data class TextBatch(val models: Map<Int, String>)

    data class Plan(
        val image: ByteArray?,
        val imageReason: ImageReason?,
        val texts: TextBatch,
    )

    private data class PedalHold(var display: Boolean?, var holdUntilMs: Long = 0L)

    private val brakeHold = PedalHold(display = null)
    private val clutchHold = PedalHold(display = null)

    private var lastSentVisualSig: Int? = null
    private var lastImageSentAtMs: Long = Long.MIN_VALUE
    private var pedalSendDueAtMs: Long = Long.MIN_VALUE
    private var lastMotionSentAtMs: Long = Long.MIN_VALUE
    private var lastCdsEventAtMs: Long? = null

    private var imageInFlight = false
    private var imageInFlightSinceMs: Long = 0L
    private var imageTimeouts = 0

    private val ackSamples = ArrayDeque<Long>(8)
    private val recentImageTimes = ArrayDeque<Long>(8)

    private var latestPayload: Id5LivePayload? = null
    private var latestNowMs: Long = 0L
    private var state24Focused: Boolean? = null
    private var focusReturnPending = false

    private var lastSentStrings: Map<Int, String> = emptyMap()
    private var last447AtMs = Long.MIN_VALUE
    private var last445446AtMs = Long.MIN_VALUE
    private var last462463AtMs = Long.MIN_VALUE

    fun imageTimeoutCount(): Int = imageTimeouts

    fun onState24Focus(focused: Boolean?) {
        val was = state24Focused
        state24Focused = focused
        if (was == false && focused == true) focusReturnPending = true
    }

    fun onPayload(payload: Id5LivePayload, nowMs: Long, lastCdsMs: Long?) {
        latestPayload = payload
        latestNowMs = nowMs
        if (lastCdsMs != null) lastCdsEventAtMs = lastCdsMs
        updatePedalFromFlags(payload.brakePressed, payload.clutchPressed, nowMs)
        if (pedalVisualChanged()) {
            val due = lastImageSentAtMs + minImageGapMs
            if (lastImageSentAtMs == Long.MIN_VALUE || nowMs >= due) {
                pedalSendDueAtMs = nowMs
            } else if (pedalSendDueAtMs == Long.MIN_VALUE || pedalSendDueAtMs > due) {
                pedalSendDueAtMs = due
            }
        }
    }

    fun tick(nowMs: Long) {
        latestNowMs = nowMs
        updatePedalHolds(latestPayload, nowMs)
    }

    fun onImageAck(replyMs: Long, nowMs: Long) {
        imageInFlight = false
        ackSamples.addLast(replyMs)
        if (ackSamples.size > 8) ackSamples.removeFirst()
        lastImageSentAtMs = nowMs
        recentImageTimes.addLast(nowMs)
        while (recentImageTimes.isNotEmpty() && nowMs - recentImageTimes.first() > 1_000L) {
            recentImageTimes.removeFirst()
        }
        visualSig()?.let { lastSentVisualSig = it }
        pedalSendDueAtMs = Long.MIN_VALUE
    }

    fun onImageNotSent() {
        imageInFlight = false
    }

    fun onImageTimeout(nowMs: Long) {
        imageInFlight = false
        imageTimeouts++
        lastImageSentAtMs = nowMs
        visualSig()?.let { lastSentVisualSig = it }
    }

    fun checkImageTimeout(nowMs: Long): Boolean {
        if (!imageInFlight) return false
        if (nowMs - imageInFlightSinceMs < imageTimeoutMs) return false
        onImageTimeout(nowMs)
        return true
    }

    fun markImageDispatched(nowMs: Long) {
        imageInFlight = true
        imageInFlightSinceMs = nowMs
    }

    fun decide(nowMs: Long = latestNowMs): Plan? {
        val payload = latestPayload ?: return null
        val focusedOk = state24Focused != false
        if (!focusedOk) return Plan(null, null, throttledTexts(payload, nowMs))

        checkImageTimeout(nowMs)

        val visual = visualSig() ?: return Plan(null, null, throttledTexts(payload, nowMs))
        val stale = lastCdsEventAtMs?.let { nowMs - it > staleCdsMs } == true

        var reason: ImageReason? = null
        if (imageInFlight) {
            return Plan(null, null, throttledTexts(payload, nowMs))
        }

        if (focusReturnPending && visual != lastSentVisualSig) {
            focusReturnPending = false
            reason = ImageReason.FOCUS_RETURN
        } else if (lastSentVisualSig == null) {
            reason = ImageReason.START
        } else if (visual != lastSentVisualSig) {
            if (stale) {
                reason = ImageReason.STALE
            }
            val pedalEdge = pedalSendDueAtMs != Long.MIN_VALUE && nowMs >= pedalSendDueAtMs
            if (reason == null && pedalEdge) {
                reason = ImageReason.PEDAL
            } else if (reason == null) {
                val motionGap = effectiveMotionGap()
                val motionDue = nowMs - lastMotionSentAtMs >= motionGap
                if (motionDue && withinBurstCap(nowMs)) {
                    reason = ImageReason.MOTION
                }
            }
        }

        val jpeg = if (reason != null) payload.images[PidriveDescriptionIds.ShellNowPlaying.COVER_BIG] else null
        if (jpeg != null && reason == ImageReason.MOTION) lastMotionSentAtMs = nowMs
        if (jpeg != null && reason == ImageReason.PEDAL) lastMotionSentAtMs = nowMs
        if (jpeg != null && reason == ImageReason.FOCUS_RETURN) lastMotionSentAtMs = nowMs
        if (jpeg != null && reason == ImageReason.STALE) lastMotionSentAtMs = nowMs

        return Plan(jpeg, reason, throttledTexts(payload, nowMs))
    }

    fun displayPedals(): PedalDisplay {
        val payload = latestPayload
        return PedalDisplay(
            brakePressed = brakeHold.display,
            clutchPressed = clutchHold.display,
            motionStale = payload?.let {
                it.images.isNotEmpty() && lastCdsEventAtMs?.let { t -> latestNowMs - t > staleCdsMs } == true
            } ?: false,
        )
    }

    private fun effectiveMotionGap(): Long {
        val avg = if (ackSamples.isEmpty()) null else ackSamples.average().toLong()
        return if (avg != null && avg > slowAckThresholdMs) slowMotionGapMs else motionMinGapMs
    }

    private fun withinBurstCap(nowMs: Long): Boolean {
        while (recentImageTimes.isNotEmpty() && nowMs - recentImageTimes.first() > 1_000L) {
            recentImageTimes.removeFirst()
        }
        return recentImageTimes.size < 4
    }

    private fun updatePedalHolds(payload: Id5LivePayload?, nowMs: Long) {
        if (payload == null) return
        updatePedalFromFlags(payload.brakePressed, payload.clutchPressed, nowMs)
    }

    private fun updatePedalFromFlags(brake: Boolean?, clutch: Boolean?, nowMs: Long) {
        updateOnePedal(brake, brakeHold, nowMs)
        updateOnePedal(clutch, clutchHold, nowMs)
    }

    private fun updateOnePedal(actual: Boolean?, hold: PedalHold, nowMs: Long) {
        when (actual) {
            true -> {
                hold.display = true
                hold.holdUntilMs = nowMs + pedalHoldMs
            }
            false -> {
                if (nowMs >= hold.holdUntilMs) hold.display = false
            }
            null -> {
                hold.display = null
                hold.holdUntilMs = 0L
            }
        }
    }

    private fun pedalVisualChanged(): Boolean {
        val sig = visualSig()
        return sig != null && sig != lastSentVisualSig
    }

    private fun visualSig(): Int? {
        val p = latestPayload ?: return null
        val b = brakeHold.display
        val c = clutchHold.display
        val motionStale = lastCdsEventAtMs?.let { latestNowMs - it > staleCdsMs } == true
        return listOf(
            b,
            c,
            p.motionSignature,
            motionStale,
        ).hashCode()
    }

    private fun throttledTexts(payload: Id5LivePayload, nowMs: Long): TextBatch {
        val out = linkedMapOf<Int, String>()
        val filtered = payload.strings.filterKeys { id ->
            id != PidriveDescriptionIds.MultimediaInfoPath.TEXT1 &&
                id != PidriveDescriptionIds.MultimediaInfoPath.TEXT2
        }
        for ((id, text) in filtered) {
            val allow = when (id) {
                PidriveDescriptionIds.ShellNowPlaying.TRACK -> {
                    if (text == lastSentStrings[id]) false
                    else nowMs - last447AtMs >= 1_000L
                }
                PidriveDescriptionIds.ShellNowPlaying.ARTIST,
                PidriveDescriptionIds.ShellNowPlaying.ALBUM,
                -> {
                    if (text == lastSentStrings[id]) false
                    else nowMs - last445446AtMs >= 2_000L
                }
                PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS,
                PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS,
                -> {
                    if (text == lastSentStrings[id]) false
                    else nowMs - last462463AtMs >= 10_000L
                }
                else -> text != lastSentStrings[id]
            }
            if (allow) out[id] = text
        }
        if (out.containsKey(PidriveDescriptionIds.ShellNowPlaying.TRACK)) last447AtMs = nowMs
        if (out.keys.any {
                it == PidriveDescriptionIds.ShellNowPlaying.ARTIST ||
                    it == PidriveDescriptionIds.ShellNowPlaying.ALBUM
            }
        ) {
            last445446AtMs = nowMs
        }
        if (out.keys.any {
                it == PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS ||
                    it == PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS
            }
        ) {
            last462463AtMs = nowMs
        }
        lastSentStrings = lastSentStrings + out
        return TextBatch(out)
    }

}