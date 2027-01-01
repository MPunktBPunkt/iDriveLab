package lab.idrive.basic.driver

import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds

/** Mutable HU chrome strings for Fahrerprofil until full [DriverHuController] (Auftrag 2c). */
object FahrerprofilHuOverlay {
    @Volatile
    var recordingActive: Boolean = false

    @Volatile
    var feedback447Text: String? = null

    @Volatile
    var feedback447UntilMs: Long = 0L

    fun tooltip470(): String =
        if (recordingActive) "Aufnahme beenden" else "Aufnahme starten"

    fun recordingImageId(): Int =
        if (recordingActive) 1003 else 1002

    fun mergeShellStrings(base: Map<Int, String>, nowMs: Long): Map<Int, String> {
        val out = base.toMutableMap()
        out[464] = "Werte (folgt)"
        out[466] = "Ansicht wechseln"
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
        recordingActive = started
        feedback447Text = if (started) "Aufnahme läuft" else "Aufnahme beendet"
        feedback447UntilMs = nowMs + 2_000L
    }
}