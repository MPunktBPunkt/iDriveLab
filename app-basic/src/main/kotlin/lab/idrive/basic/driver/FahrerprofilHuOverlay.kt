package lab.idrive.basic.driver

import java.util.concurrent.atomic.AtomicInteger
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds

/** Mutable HU chrome strings for Fahrerprofil until full [DriverHuController] (Auftrag 2d). */
object FahrerprofilHuOverlay {
    private val revision = AtomicInteger(0)

    @Volatile
    var recordingActive: Boolean = false

    @Volatile
    var feedback447Text: String? = null

    @Volatile
    var feedback447UntilMs: Long = 0L

    fun revision(): Int = revision.get()

    private fun bump() {
        revision.incrementAndGet()
    }

    fun setRecording(active: Boolean) {
        if (recordingActive != active) {
            recordingActive = active
            bump()
        }
    }

    fun tooltip470(): String =
        if (recordingActive) "Aufnahme beenden" else "Aufnahme starten"

    fun recordingImageId(): Int =
        if (recordingActive) 1003 else 1002

    /** @return true when a consumer should emit a fresh overlay payload. */
    fun refreshTick(nowMs: Long): Boolean {
        var changed = false
        if (feedback447Text != null && nowMs >= feedback447UntilMs) {
            feedback447Text = null
            bump()
            changed = true
        }
        return changed || feedback447Text != null
    }

    fun mergeShellStrings(base: Map<Int, String>, nowMs: Long): Map<Int, String> {
        val out = base.toMutableMap()
        out[464] = "Werte (folgt)"
        out[466] = "Ansicht (folgt)"
        out[468] = "Fahrten (folgt)"
        out[470] = tooltip470()
        out[472] = "Nullpunkt (folgt)"
        out[474] = "Spitzenwert (folgt)"
        val fb = feedback447Text
        if (fb != null && nowMs < feedback447UntilMs) {
            out[PidriveDescriptionIds.ShellNowPlaying.TRACK] = fb
        }
        return out
    }

    fun pulseRecordingFeedback(nowMs: Long, started: Boolean) {
        feedback447Text = if (started) "Aufnahme läuft" else "Aufnahme beendet"
        feedback447UntilMs = nowMs + 2_000L
        bump()
    }
}