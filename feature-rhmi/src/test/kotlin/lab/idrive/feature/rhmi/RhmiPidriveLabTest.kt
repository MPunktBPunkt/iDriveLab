package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.ACTION_PARAM_LISTINDEX
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.feature.rhmi.pidrive.PidriveEvidenceTier
import lab.idrive.feature.rhmi.pidrive.PidriveExperimentalFlags
import lab.idrive.feature.rhmi.pidrive.PidriveListLayout
import lab.idrive.protocol.etch.RhmiDataTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiPidriveLabTest {
    /** SOURCE-CODE-FACT: audioHmiState 24 toolbar buttons in F20 ui_description.xml. */
    private val state24ToolbarBySelectAction: List<Triple<Int, Int, Int>> = listOf(
        Triple(238, 464, 465),
        Triple(239, 466, 467),
        Triple(240, 468, 469),
        Triple(241, 470, 471),
        Triple(242, 472, 473),
        Triple(243, 474, 475),
    )

    @Test
    fun state24ToolbarSelectActionMapsToMatchingScreenTooltips() {
        state24ToolbarBySelectAction.forEach { (selectAction, tooltipModel, imageModel) ->
            val screen = RhmiPidriveLab.Screen.entries.single { selectAction in it.actionIds }
            assertEquals(tooltipModel, screen.toolbarTooltipModel, "selectAction=$selectAction tooltip")
            assertEquals(imageModel, screen.toolbarImageModel, "selectAction=$selectAction image")
        }
    }

    @Test
    fun combinedActionNavigationTargets() {
        val media = RhmiPidriveLab.navigationTargetFor(239)
        assertEquals(172, media?.targetModelId)
        assertEquals(16, media?.stateId)
        val diag = RhmiPidriveLab.navigationTargetFor(210)
        assertEquals(184, diag?.targetModelId)
        assertEquals(11, diag?.stateId)
    }

    @Test
    fun allListCatalogFillsEveryToolbarScreen() {
        val session = RhmiPidriveLab.SessionState()
        val catalog = RhmiPidriveLab.allListCatalog(session)
        assertTrue(catalog[RhmiPidriveLab.Screen.SOURCES.listModelId]!!.size >= 6)
        assertTrue(catalog[RhmiPidriveLab.Screen.MEDIA.listModelId]!!.isNotEmpty())
        assertTrue(catalog[RhmiPidriveLab.Screen.ACTIONS.listModelId]!!.isNotEmpty())
        assertTrue(catalog[RhmiPidriveLab.Screen.NOW_PLAYING.listModelId]!!.size >= 3)
        assertTrue(catalog[RhmiPidriveLab.Screen.DIAGNOSTICS.listModelId]!!.isNotEmpty())
        assertTrue(catalog[RhmiPidriveLab.Screen.SETTINGS.listModelId]!!.isNotEmpty())
    }

    @Test
    fun mediaFilteredBySource() {
        val fm = RhmiPidriveLab.mediaFor(RhmiPidriveLab.SourceId.FM)
        val dab = RhmiPidriveLab.mediaFor(RhmiPidriveLab.SourceId.DAB)
        assertTrue(fm.all { it.sourceId == RhmiPidriveLab.SourceId.FM })
        assertTrue(dab.all { it.sourceId == RhmiPidriveLab.SourceId.DAB })
    }

    @Test
    fun model570MapsToHmiState18Not24() {
        assertEquals(18, PidriveDescriptionIds.hmiStateForListModel(570))
        assertFalse(PidriveDescriptionIds.state24ContainsListModel(570))
        assertEquals(18, RhmiPidriveLab.Screen.ACTIONS.descriptionHmiStateId)
        assertEquals(570, RhmiPidriveLab.Screen.ACTIONS.listModelId)
    }

    @Test
    fun actionsScreenUsesCustomActionsListLayout() {
        assertEquals(PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST, RhmiPidriveLab.Screen.ACTIONS.listLayout)
    }

    @Test
    fun popupSourceListSelectsFmSource() {
        val session = RhmiPidriveLab.SessionState()
        val fmIndex = RhmiPidriveLab.sources().indexOf(RhmiPidriveLab.SourceId.FM)
        session.listFocusIndex = fmIndex
        val ok = RhmiPidriveLab.handleListSelection(
            session,
            PidriveDescriptionIds.PopupOverlay.LIST_PRIMARY,
        )
        assertTrue(ok)
        assertEquals(RhmiPidriveLab.SourceId.FM, session.selectedSource)
        assertFalse(session.sourcePopupOpen)
    }

    fun sourceSelectionRecordsListIndex() {
        val session = RhmiPidriveLab.SessionState()
        val dabIndex = RhmiPidriveLab.sources().indexOf(RhmiPidriveLab.SourceId.DAB)
        session.listFocusIndex = dabIndex
        val ok = RhmiPidriveLab.handleListSelection(session, RhmiPidriveLab.Screen.SOURCES.listModelId)
        assertTrue(ok)
        assertEquals(ACTION_PARAM_LISTINDEX, session.lastListSelection?.listIndexParam)
        assertEquals(dabIndex, session.lastListSelection?.rowIndex)
        assertEquals(RhmiPidriveLab.SourceId.DAB, session.selectedSource)
    }

    @Test
    fun experimentalPathsStayOffByDefault() {
        val session = RhmiPidriveLab.SessionState()
        assertTrue(RhmiPidriveLab.experimentalStrings(session).isEmpty())
    }

    @Test
    fun experimentalMultimediaInfoDoesNotAliasInstrumentCluster() {
        val session = RhmiPidriveLab.SessionState(
            experimentalFlags = PidriveExperimentalFlags(multimediaInfo = true, icPathA = true),
        )
        val strings = RhmiPidriveLab.experimentalStrings(session)
        assertTrue(strings.containsKey(PidriveDescriptionIds.MultimediaInfoPath.TEXT1))
        assertTrue(strings.containsKey(PidriveDescriptionIds.InstrumentCluster.TEXT))
        assertNotEquals(
            strings[PidriveDescriptionIds.MultimediaInfoPath.TEXT1],
            strings[PidriveDescriptionIds.InstrumentCluster.TEXT],
        )
    }

    @Test
    fun listEncodedPayloadsDifferByLayout() {
        val session = RhmiPidriveLab.SessionState(activeScreen = RhmiPidriveLab.Screen.ACTIONS)
        session.selectedSource = RhmiPidriveLab.SourceId.FM
        val custom = RhmiPidriveLab.listEncodedPayloads(session)[570]!!
        session.activeScreen = RhmiPidriveLab.Screen.MEDIA
        val phone = RhmiPidriveLab.listEncodedPayloads(session)[554]!!
        assertNotEquals(custom.contentHashCode(), phone.contentHashCode())
    }

    @Test
    fun capabilitySummaryKeepsUnknownForF20Paths() {
        val summary = RhmiPidriveLab.capabilitySummary()
        assertEquals(PidriveEvidenceTier.MEASURED, summary["state24.toolbar.imageid"])
        assertEquals(PidriveEvidenceTier.UNKNOWN, summary["combined_action.ack.f20"])
        assertEquals(PidriveEvidenceTier.STRUCTURAL_ONLY, summary["linkAction.navigate"])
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
        assertTrue(RhmiPidriveLab.handleListSelection(session, RhmiPidriveLab.Screen.MEDIA.listModelId))
        shell.publish()
        val snap = shell.currentSnapshot()
        assertEquals("FM Sender 2", snap.strings[447])
        assertEquals(RhmiPidriveLab.Screen.NOW_PLAYING, session.activeScreen)
        assertTrue(snap.dataTables.containsKey(530))
    }
}