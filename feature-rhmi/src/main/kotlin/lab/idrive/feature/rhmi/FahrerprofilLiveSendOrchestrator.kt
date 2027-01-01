package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds

/**
 * Schedules Fahrerprofil model **456** and throttled text models (JVM-testable).
 * JPEG bytes are produced at send time via [FahrerprofilChartRenderer].
 */
class FahrerprofilLiveSendOrchestrator(
    private val minImageGapMs: Long = 250L,
    private val motionMinGapMs: Long = 500L,
    private val slowMotionGapMs: Long = 1_000L,
    private val pedalHoldMs: Long = 600L,
    private val staleCdsMs: Long = 5_000L,
    private val slowAckThresholdMs: Long = 400L,
    private val imageTimeoutMs: Long = 2_000L,
) {
    enum class ImageReason { START, PEDAL, MOTION, STALE, FOCUS_RETURN }

    data class ImagePlan(
        val reason: ImageReason,
        val displayBrake: Boolean?,
        val displayClutch: Boolean?,
        val motionStale: Boolean,
    )

    data class TextBatch(val models: Map<Int, String>)

    data class Plan(
        val image: ImagePlan?,
        val texts: TextBatch,
    )

    private var rawBrake: Boolean? = null
    private var rawClutch: Boolean? = null
    private var motionSignature: Int = 0
    private var lastCdsEventAtMs: Long? = null
    private var strings: Map<Int, String> = emptyMap()

    private var lastSentBrake: Boolean? = null
    private var lastSentClutch: Boolean? = null
    private var lastSentMotionSig: Int? = null
    private var lastSentStale: Boolean? = null

    private var lastImageSentAtMs: Long? = null
    private var lastMotionSentAtMs: Long? = null
    private var brakeHoldUntilMs: Long? = null
    private var clutchHoldUntilMs: Long? = null
    private var pedalSendDueAtMs: Long? = null

    /** Pressed since the last image that did not show it; survives a release before the next send. */
    private var brakeLatched: Boolean = false
    private var clutchLatched: Boolean = false
    private var resendNeeded: Boolean = false

    private var imageInFlight = false
    private var imageInFlightSinceMs: Long? = null
    private var imageTimeouts = 0

    private val ackSamples = ArrayDeque<Long>(8)
    private val recentImageTimes = ArrayDeque<Long>(8)

    private var state24Focused: Boolean? = null
    private var focusReturnPending = false

    private var lastSentStrings: Map<Int, String> = emptyMap()
    private var last447AtMs: Long? = null
    private var last445446AtMs: Long? = null
    private var last462463AtMs: Long? = null

    fun imageTimeoutCount(): Int = imageTimeouts

    fun onState24Focus(focused: Boolean?) {
        val was = state24Focused
        state24Focused = focused
        if (was == false && focused == true) focusReturnPending = true
    }

    fun ingest(scene: Id5LiveScene, nowMs: Long) {
        val prevBrake = rawBrake
        val prevClutch = rawClutch
        rawBrake = scene.brakePressed
        rawClutch = scene.clutchPressed
        motionSignature = scene.motionSignature
        strings = scene.strings
        if (scene.lastCdsEventMs != null) lastCdsEventAtMs = scene.lastCdsEventMs

        if (scene.brakePressed == true && lastSentBrake != true) brakeLatched = true
        if (scene.clutchPressed == true && lastSentClutch != true) clutchLatched = true
        if (pedalRawChanged(prevBrake, scene.brakePressed) || pedalRawChanged(prevClutch, scene.clutchPressed)) {
            schedulePedalSend(nowMs)
        }
    }

    fun onImageAck(replyMs: Long) {
        imageInFlight = false
        imageInFlightSinceMs = null
        ackSamples.addLast(replyMs)
        if (ackSamples.size > 8) ackSamples.removeFirst()
    }

    fun onImageNotSent() {
        imageInFlight = false
        imageInFlightSinceMs = null
        resendNeeded = true
    }

    fun onImageTimeout() {
        imageInFlight = false
        imageInFlightSinceMs = null
        resendNeeded = true
        imageTimeouts++
    }

    fun checkImageTimeout(nowMs: Long): Boolean {
        if (!imageInFlight) return false
        val since = imageInFlightSinceMs ?: return false
        if (nowMs - since < imageTimeoutMs) return false
        onImageTimeout()
        return true
    }

    /** Call before the frame is written, so presses arriving during the HU reply are not lost. */
    fun onImageDispatched(
        nowMs: Long,
        displayBrake: Boolean?,
        displayClutch: Boolean?,
        motionStale: Boolean,
        motionSig: Int,
    ) {
        imageInFlight = true
        imageInFlightSinceMs = nowMs
        lastImageSentAtMs = nowMs
        if (displayBrake == true && lastSentBrake != true) brakeHoldUntilMs = nowMs + pedalHoldMs
        if (displayClutch == true && lastSentClutch != true) clutchHoldUntilMs = nowMs + pedalHoldMs
        if (displayBrake == true) brakeLatched = false
        if (displayClutch == true) clutchLatched = false
        resendNeeded = false
        lastSentBrake = displayBrake
        lastSentClutch = displayClutch
        lastSentMotionSig = motionSig
        lastSentStale = motionStale
        pedalSendDueAtMs = null
        recentImageTimes.addLast(nowMs)
        while (recentImageTimes.isNotEmpty() && nowMs - recentImageTimes.first() > 1_000L) {
            recentImageTimes.removeFirst()
        }
    }

    fun decide(nowMs: Long): Plan? {
        val focusedOk = state24Focused != false
        val texts = throttledTexts(nowMs)
        if (!focusedOk) return Plan(null, texts)

        checkImageTimeout(nowMs)
        if (imageInFlight) return Plan(null, texts)

        val stale = isStale(nowMs)
        val display = displayPedals(nowMs)
        val pedalChanged = pedalDisplayChanged(display)
        val motionChanged = resendNeeded || motionSignature != lastSentMotionSig || stale != (lastSentStale == true)
        val visualChanged = pedalChanged || motionChanged || lastSentMotionSig == null

        var reason: ImageReason? = null
        if (focusReturnPending && visualChanged) {
            focusReturnPending = false
            reason = ImageReason.FOCUS_RETURN
        } else if (lastSentMotionSig == null && lastSentBrake == null) {
            reason = ImageReason.START
        } else if (stale && lastSentStale != true) {
            reason = ImageReason.STALE
        } else if (pedalChanged && pedalSendAllowed(nowMs)) {
            reason = ImageReason.PEDAL
        } else if (motionChanged && !pedalChanged && motionSendAllowed(nowMs)) {
            reason = ImageReason.MOTION
        }

        val image = reason?.let {
            ImagePlan(
                reason = it,
                displayBrake = display.first,
                displayClutch = display.second,
                motionStale = stale,
            )
        }
        if (image != null && (reason == ImageReason.MOTION || reason == ImageReason.STALE)) {
            lastMotionSentAtMs = nowMs
        }
        return Plan(image, texts)
    }

    private fun schedulePedalSend(nowMs: Long) {
        val last = lastImageSentAtMs
        val due = if (last == null) nowMs else last + minImageGapMs
        pedalSendDueAtMs = when (val existing = pedalSendDueAtMs) {
            null -> due
            else -> minOf(existing, due)
        }
    }

    private fun pedalSendAllowed(nowMs: Long): Boolean {
        if (!withinBurstCap(nowMs)) return false
        val due = pedalSendDueAtMs ?: return gapOk(nowMs)
        return nowMs >= due && gapOk(nowMs)
    }

    private fun motionSendAllowed(nowMs: Long): Boolean {
        if (!withinBurstCap(nowMs)) return false
        if (!gapOk(nowMs)) return false
        val lastMotion = lastMotionSentAtMs
        val gap = effectiveMotionGap()
        return lastMotion == null || nowMs - lastMotion >= gap
    }

    private fun gapOk(nowMs: Long): Boolean {
        val last = lastImageSentAtMs ?: return true
        return nowMs - last >= minImageGapMs
    }

    private fun displayPedals(nowMs: Long): Pair<Boolean?, Boolean?> =
        displayOne(rawBrake, brakeLatched, brakeHoldUntilMs, nowMs) to
            displayOne(rawClutch, clutchLatched, clutchHoldUntilMs, nowMs)

    private fun displayOne(raw: Boolean?, latched: Boolean, holdUntilMs: Long?, nowMs: Long): Boolean? =
        if (latched || (holdUntilMs != null && nowMs < holdUntilMs)) true else raw

    private fun pedalDisplayChanged(display: Pair<Boolean?, Boolean?>): Boolean =
        display.first != lastSentBrake || display.second != lastSentClutch

    private fun isStale(nowMs: Long): Boolean =
        lastCdsEventAtMs?.let { nowMs - it > staleCdsMs } == true

    private fun pedalRawChanged(before: Boolean?, after: Boolean?): Boolean = before != after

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

    private fun elapsed(last: Long?, nowMs: Long, minGap: Long): Boolean =
        last == null || nowMs - last >= minGap

    private fun throttledTexts(nowMs: Long): TextBatch {
        val out = linkedMapOf<Int, String>()
        val filtered = strings.filterKeys { id ->
            id != PidriveDescriptionIds.MultimediaInfoPath.TEXT1 &&
                id != PidriveDescriptionIds.MultimediaInfoPath.TEXT2
        }
        for ((id, text) in filtered) {
            val allow = when (id) {
                PidriveDescriptionIds.ShellNowPlaying.TRACK ->
                    text != lastSentStrings[id] && elapsed(last447AtMs, nowMs, 1_000L)
                PidriveDescriptionIds.ShellNowPlaying.ARTIST,
                PidriveDescriptionIds.ShellNowPlaying.ALBUM,
                -> text != lastSentStrings[id] && elapsed(last445446AtMs, nowMs, 2_000L)
                PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS,
                PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS,
                -> text != lastSentStrings[id] && elapsed(last462463AtMs, nowMs, 10_000L)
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