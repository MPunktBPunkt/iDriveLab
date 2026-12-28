package lab.idrive.feature.rhmi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiPidriveLabTest {
    @Test
    fun mediaFilteredBySource() {
        val fm = RhmiPidriveLab.mediaFor(RhmiPidriveLab.SourceId.FM)
        val dab = RhmiPidriveLab.mediaFor(RhmiPidriveLab.SourceId.DAB)
        assertTrue(fm.all { it.sourceId == RhmiPidriveLab.SourceId.FM })
        assertTrue(dab.all { it.sourceId == RhmiPidriveLab.SourceId.DAB })
        assertTrue(fm.none { it.title.startsWith("DAB") })
    }

    @Test
    fun sourceSelectionSwitchesMediaScreen() {
        val session = RhmiPidriveLab.SessionState()
        session.listFocusIndex = 1
        val dabIndex = RhmiPidriveLab.sources().indexOf(RhmiPidriveLab.SourceId.DAB)
        session.listFocusIndex = dabIndex
        val ok = RhmiPidriveLab.handleListSelection(session, RhmiPidriveLab.Screen.SOURCES.listModelId)
        assertTrue(ok)
        assertEquals(RhmiPidriveLab.SourceId.DAB, session.selectedSource)
        assertEquals(RhmiPidriveLab.Screen.MEDIA, session.activeScreen)
    }

    @Test
    fun mediaSelectionUpdatesPlayback() {
        val session = RhmiPidriveLab.SessionState(activeScreen = RhmiPidriveLab.Screen.MEDIA)
        session.selectedSource = RhmiPidriveLab.SourceId.MP3
        session.listFocusIndex = 0
        RhmiPidriveLab.handleListSelection(session, RhmiPidriveLab.Screen.MEDIA.listModelId)
        val playback = RhmiPidriveLab.playbackState(session)
        assertEquals("Midnight Drive", playback.media?.title)
        assertEquals(RhmiPidriveLab.Screen.NOW_PLAYING, session.activeScreen)
    }

    @Test
    fun shellSelectionUpdatesMetadata() {
        val bindings = RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = 446,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = 458,
            prevActionId = 272,
            nextActionId = 334,
            playPauseActionId = 315,
            searchActionId = 298,
            appSwitcherActionId = 336,
            pidriveMenu = true,
        )
        val shell = RhmiMultimediaShell(bindings, emptyList())
        val session = shell.pidriveState()
        session.activeScreen = RhmiPidriveLab.Screen.MEDIA
        session.selectedSource = RhmiPidriveLab.SourceId.FM
        session.listFocusIndex = 1
        assertTrue(shell.onAction(315))
        val snap = shell.currentSnapshot()
        assertEquals("FM Sender 2", snap.strings[447])
    }
}