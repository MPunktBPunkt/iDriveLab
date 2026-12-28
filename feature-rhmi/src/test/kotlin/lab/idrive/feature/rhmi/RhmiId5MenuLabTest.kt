package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.RhmiDataTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiId5MenuLabTest {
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
        assertTrue(shell.onAction(198))
        val snap = shell.currentSnapshot()
        assertEquals("Apps", snap.strings[511])
        assertEquals(10, snap.listLabels(515)?.size)
        assertEquals(5, snap.phoneMenus.keys.size)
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
        assertEquals("Ausgewählt · Liste 515", snap.strings[445])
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
        shell.onAction(239)
        val snap = shell.currentSnapshot()
        assertEquals("Durchsuchen", snap.strings[550])
        assertEquals(10, snap.listLabels(554)?.size)
        assertEquals("Bibliothek 1", snap.listLabels(554)?.first())
    }
}