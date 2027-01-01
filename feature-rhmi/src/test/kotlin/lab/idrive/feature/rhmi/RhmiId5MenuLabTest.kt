package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.RhmiDataTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiId5MenuLabTest {
    @Test
    fun entireLabCatalogContainsAllDestinations() {
        val catalog = RhmiId5MenuLab.entireLabCatalog()
        assertEquals(10, catalog[515]?.size)
        assertEquals(2, catalog[RhmiId5MenuLab.BROWSE_ACTIONS_LIST]?.size)
        assertEquals(6, catalog[RhmiId5MenuLab.BROWSE_CONTENT_LIST]?.size)
        assertEquals(10, catalog[530]?.size)
        assertEquals(10, catalog[570]?.size)
        assertEquals(5, RhmiId5MenuLab.STATE_11_LIST_MODELS.count { catalog.containsKey(it) })
    }

    @Test
    fun combinedActionNavigationTargets() {
        val browse = RhmiId5MenuLab.navigationTargetFor(201)
        assertEquals(172, browse?.targetModelId)
        assertEquals(16, browse?.stateId)
        assertNull(RhmiId5MenuLab.navigationTargetFor(238))
        val apps = RhmiId5MenuLab.navigationTargetFor(198)
        assertEquals(168, apps?.targetModelId)
        assertEquals(11, apps?.stateId)
        val actions = RhmiId5MenuLab.navigationTargetFor(207)
        assertEquals(180, actions?.targetModelId)
        assertEquals(18, actions?.stateId)
    }

    @Test
    fun dummyRowsRotateListIconImageIds() {
        val dest = RhmiId5MenuLab.DESTINATIONS.first()
        val rows = RhmiId5MenuLab.dummyRows(dest, 4)
        assertEquals(RhmiDataTable.Id5SpotifyImageId.SONG, rows[0].iconImageId)
        assertEquals(RhmiDataTable.Id5SpotifyImageId.SKIP_BACK, rows[1].iconImageId)
        assertEquals(RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT, rows[2].iconImageId)
        assertEquals(154, rows[3].iconImageId)
        assertNotEquals(rows[0].iconImageId, rows[1].iconImageId)
    }

    @Test
    fun toolbarPressOpensDummyList() {
        val bindings = RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = 446,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = 458,
            prevActionId = 1,
            nextActionId = 2,
            playPauseActionId = 3,
            searchActionId = 298,
            appSwitcherActionId = 336,
            id5MenuLab = true,
        )
        val shell = RhmiMultimediaShell(bindings, emptyList())
        val snap0 = shell.currentSnapshot()
        assertEquals(10, snap0.listLabels(515)?.size)
        assertEquals("App 1 (1)", snap0.listLabels(515)?.first())
        assertTrue(snap0.dataTables.containsKey(458))
        assertTrue(snap0.dataTables.containsKey(515))
        assertTrue(shell.onAction(198))
        val snap = shell.currentSnapshot()
        assertEquals("Apps", snap.strings[511])
        assertEquals("Aktionspunkt", snap.strings[513])
        assertEquals(10, snap.listLabels(515)?.size)
        assertTrue(snap.dataTables.containsKey(515))
        assertTrue(snap.phoneMenus.containsKey(554))
        assertTrue(snap.phoneMenus.containsKey(570))
        assertEquals("Apps", snap.strings[464])
        assertTrue(198 in bindings.trackedActionIds())
    }

    @Test
    fun shuffleToggleUpdatesTooltipWithoutListNavigation() {
        val bindings = RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = null,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = null,
            prevActionId = 1,
            nextActionId = 2,
            playPauseActionId = 3,
            searchActionId = 298,
            appSwitcherActionId = 336,
            id5MenuLab = true,
        )
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(198)
        val before = shell.currentSnapshot()
        assertEquals("Apps", before.strings[511])
        assertEquals("Zufallswiedergabe aktivieren", before.strings[RhmiId5MenuLab.TOOLTIP_SHUFFLE_MODEL])
        shell.onAction(210)
        val after = shell.currentSnapshot()
        assertEquals("Apps", after.strings[511])
        assertEquals(10, after.listLabels(515)?.size)
        assertEquals("Zufallswiedergabe deaktivieren", after.strings[RhmiId5MenuLab.TOOLTIP_SHUFFLE_MODEL])
        assertEquals(RhmiId5MenuLab.ToolbarImage.SHUFFLE_ON, after.imageIds[RhmiId5MenuLab.ToolbarImage.SHUFFLE_MODEL])
    }

    @Test
    fun listSelectAppliesRowToShellMetadata() {
        val bindings = RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = null,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = 458,
            prevActionId = 1,
            nextActionId = 2,
            playPauseActionId = 3,
            searchActionId = 298,
            appSwitcherActionId = 336,
            id5MenuLab = true,
        )
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(198)
        shell.setPhoneMenuRows(515, listOf(RhmiDataTable.IconMenuRow("Punkt Nord")))
        shell.onAction(272)
        val snap = shell.currentSnapshot()
        assertEquals("Punkt Nord", snap.strings[447])
        assertEquals("Apps", snap.strings[445])
    }

    @Test
    fun browseUsesDurchsuchenTitle() {
        val bindings = RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = null,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = null,
            prevActionId = 1,
            nextActionId = 2,
            playPauseActionId = 3,
            searchActionId = 298,
            appSwitcherActionId = 336,
            id5MenuLab = true,
        )
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(201)
        val snap = shell.currentSnapshot()
        assertEquals("Durchsuchen", snap.strings[550])
        assertEquals(6, snap.listLabels(RhmiId5MenuLab.BROWSE_CONTENT_LIST)?.size)
        assertEquals("Guten Tag", snap.listLabels(RhmiId5MenuLab.BROWSE_CONTENT_LIST)?.first())
        assertTrue(snap.dataTables.containsKey(RhmiId5MenuLab.BROWSE_CONTENT_LIST))
        assertEquals(2, snap.listLabels(RhmiId5MenuLab.BROWSE_ACTIONS_LIST)?.size)
        assertTrue(snap.dataTables.containsKey(RhmiId5MenuLab.BROWSE_ACTIONS_LIST))
    }

    @Test
    fun customActionsListUsesTableEncoder() {
        val bindings = RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = null,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = null,
            prevActionId = 1,
            nextActionId = 2,
            playPauseActionId = 3,
            searchActionId = 298,
            appSwitcherActionId = 336,
            id5MenuLab = true,
        )
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(207)
        val snap = shell.currentSnapshot()
        assertEquals("Aktionen", snap.strings[569])
        assertTrue(snap.dataTables.containsKey(570))
        assertEquals(10, snap.listLabels(570)?.size)
    }
}