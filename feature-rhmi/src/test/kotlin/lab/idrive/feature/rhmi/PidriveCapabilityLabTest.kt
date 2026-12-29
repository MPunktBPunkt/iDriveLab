package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.ActionResearchMode
import lab.idrive.feature.rhmi.pidrive.MediaRowPresentation
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.feature.rhmi.pidrive.PidriveEvidenceTier
import lab.idrive.feature.rhmi.pidrive.PidriveHuUnknown
import lab.idrive.feature.rhmi.pidrive.PidriveResearchConfig
import lab.idrive.feature.rhmi.pidrive.PidriveResearchOperations
import lab.idrive.feature.rhmi.pidrive.PidriveWirePhase
import lab.idrive.feature.rhmi.pidrive.ResearchTechnique
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PidriveCapabilityLabTest {
    @Test
    fun eachScreenHasPrimaryTechnique() {
        RhmiPidriveLab.Screen.entries.forEach { screen ->
            assertNotNull(PidriveResearchConfig.screenPrimaryTechnique[screen])
        }
    }

    @Test
    fun actionResearchModesFromConfig() {
        assertEquals(ActionResearchMode.ACK_TARGET_STATE, PidriveResearchConfig.actionResearchMode["fm_scan"])
        assertEquals(ActionResearchMode.POPUP_A, PidriveResearchConfig.actionResearchMode["popup_a"])
    }

    @Test
    fun ackPlanUsesDescriptionIds() {
        val plan = PidriveResearchOperations.planForAction(ActionResearchMode.ACK_TARGET_STATE, "x")!!
        assertEquals(384, plan.ackStep?.targetModelId)
        assertEquals(16, plan.ackStep?.targetStateId)
        assertEquals(PidriveEvidenceTier.UNKNOWN, plan.evidenceTier)
    }

    @Test
    fun modelIdSeparation() {
        assertNotEquals(PidriveDescriptionIds.MultimediaInfoPath.TEXT1, PidriveDescriptionIds.InstrumentCluster.TEXT)
        assertNotEquals(PidriveDescriptionIds.StatusbarPath.TEXT, PidriveDescriptionIds.ShellNowPlaying.STATUS_BAR_IMAGE_IN_SHELL)
        assertNotEquals(570, PidriveDescriptionIds.ShellNowPlaying.PLAYLIST)
        assertNotEquals(18, PidriveDescriptionIds.AUDIO_HMI_STATE)
    }

    @Test
    fun requestedStateDiffersFromObservedByDefault() {
        val session = RhmiPidriveLab.SessionState(activeScreen = RhmiPidriveLab.Screen.ACTIONS)
        session.listFocusIndex = 0
        RhmiPidriveLab.handleListSelection(session, RhmiPidriveLab.Screen.ACTIONS.listModelId)
        assertEquals(PidriveWirePhase.REQUESTED, session.observation.lastWirePhase)
        assertEquals(PidriveHuUnknown.SENTINEL, session.observation.observedLogicalScreen)
    }

    @Test
    fun reconnectResetsObserved() {
        val session = RhmiPidriveLab.SessionState()
        session.observation = session.observation.withObserved("MEDIA", 16, true)
        RhmiPidriveLab.onReconnect(session)
        assertEquals(PidriveHuUnknown.SENTINEL, session.observation.observedLogicalScreen)
    }

    @Test
    fun diagnosticEntryTogglesFlags() {
        val session = RhmiPidriveLab.SessionState(activeScreen = RhmiPidriveLab.Screen.DIAGNOSTICS)
        val idx = PidriveResearchConfig.diagnosticEntries.indexOfFirst { it.id == "diag_statusbar" }
        session.listFocusIndex = idx
        RhmiPidriveLab.handleListSelection(session, RhmiPidriveLab.Screen.DIAGNOSTICS.listModelId)
        assertTrue(session.experimentalFlags.statusbar)
    }

    @Test
    fun mediaPresentationSplit() {
        val fm = RhmiPidriveLab.mediaFor(RhmiPidriveLab.SourceId.FM).first()
        val mp3 = RhmiPidriveLab.mediaFor(RhmiPidriveLab.SourceId.MP3).first()
        assertEquals(MediaRowPresentation.IMAGEID_TEXT, fm.presentation)
        assertEquals(MediaRowPresentation.IMAGEDATA_TEXT, mp3.presentation)
    }

    @Test
    fun fullscreenAndStreamStayUnknownInSummary() {
        val summary = RhmiPidriveLab.capabilitySummary()
        assertEquals(PidriveEvidenceTier.UNKNOWN, summary["fullscreen.stream.f20"])
        assertEquals(PidriveEvidenceTier.UNKNOWN, summary["fullscreen.image.f20"])
        assertEquals(PidriveEvidenceTier.MEASURED, summary["state24.shell.track_artist"])
    }

    @Test
    fun popupMissionsMatchDescriptionEvents() {
        val a = PidriveResearchOperations.planForAction(ActionResearchMode.POPUP_A, "")!!
        val b = PidriveResearchOperations.planForAction(ActionResearchMode.POPUP_B, "")!!
        assertEquals(PidriveResearchConfig.MISSION_POPUP_13, a.missionId)
        assertEquals(PidriveResearchConfig.MISSION_POPUP_19, b.missionId)
    }

    @Test
    fun sourcesScreenTechniqueIsListAppSwitcher() {
        assertEquals(
            ResearchTechnique.LIST_APP_SWITCHER,
            RhmiPidriveLab.primaryTechnique(RhmiPidriveLab.Screen.SOURCES),
        )
    }

    @Test
    fun demoOnlyActionHasNoWirePlan() {
        val action = RhmiPidriveDemoCatalog.actions.first { it.id == "dab_scan" }
        assertNull(PidriveResearchOperations.planForAction(action.researchMode, action.title))
    }
}