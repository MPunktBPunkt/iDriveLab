package lab.idrive.basic.driver

import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FahrerprofilHuOverlayTest {
    @Test
    fun phone_trip_start_updates_recording_chrome_strings() {
        FahrerprofilHuOverlay.setRecording(false)
        FahrerprofilHuOverlay.setRecording(true)
        val merged = FahrerprofilHuOverlay.mergeShellStrings(emptyMap(), 1_000L)
        assertEquals("Aufnahme beenden", merged[470])
        assertEquals(1003, FahrerprofilHuOverlay.recordingImageId())
    }

    @Test
    fun feedback_447_expires_without_new_cds() {
        FahrerprofilHuOverlay.setRecording(false)
        FahrerprofilHuOverlay.pulseRecordingFeedback(1_000L, true)
        val during = FahrerprofilHuOverlay.mergeShellStrings(
            mapOf(PidriveDescriptionIds.ShellNowPlaying.TRACK to "12 km/h · 2000 rpm"),
            1_500L,
        )
        assertEquals("Aufnahme läuft", during[PidriveDescriptionIds.ShellNowPlaying.TRACK])
        assertTrue(FahrerprofilHuOverlay.refreshTick(3_100))
        val after = FahrerprofilHuOverlay.mergeShellStrings(
            mapOf(PidriveDescriptionIds.ShellNowPlaying.TRACK to "12 km/h · 2000 rpm"),
            3_100L,
        )
        assertEquals("12 km/h · 2000 rpm", after[PidriveDescriptionIds.ShellNowPlaying.TRACK])
    }
}