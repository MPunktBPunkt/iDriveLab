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
        assertEquals(3, catalog[515]?.size)
        assertEquals(3, catalog[RhmiId5MenuLab.BROWSE_ACTIONS_LIST]?.size)
        assertEquals(3, catalog[RhmiId5MenuLab.BROWSE_CONTENT_LIST]?.size)
        assertEquals(3, catalog[530]?.size)
        assertEquals(3, catalog[570]?.size)
        assertEquals(5, RhmiId5MenuLab.STATE_11_LIST_MODELS.count { catalog.containsKey(it) })
    }

    @Test
    fun combinedActionNavigationTargets() {
        val bindings = TestShellBindings.id5Lab()
        val browse = RhmiId5MenuLab.navigationTargetFor(201, bindings)
        assertEquals(172, browse?.targetModelId)
        assertEquals(16, browse?.stateId)
        assertNull(RhmiId5MenuLab.navigationTargetFor(238, bindings))
        val apps = RhmiId5MenuLab.navigationTargetFor(198, bindings)
        assertEquals(168, apps?.targetModelId)
        assertEquals(11, apps?.stateId)
        val actions = RhmiId5MenuLab.navigationTargetFor(207, bindings)
        assertEquals(180, actions?.targetModelId)
        assertEquals(18, actions?.stateId)
    }

    @Test
    fun dummyRowsRotateListIconImageIds() {
        val dest = RhmiId5MenuLab.DESTINATIONS.first { it.title == "Durchsuchen" }
        val rows = RhmiId5MenuLab.dummyRows(dest, 3)
        assertEquals(3, rows.size)
        assertEquals(RhmiDataTable.Id5SpotifyImageId.SONG, rows[0].iconImageId)
        assertEquals(RhmiDataTable.Id5SpotifyImageId.SKIP_BACK, rows[1].iconImageId)
        assertEquals(RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT, rows[2].iconImageId)
        assertNotEquals(rows[0].iconImageId, rows[1].iconImageId)
    }

    @Test
    fun toolbarPressOpensDummyList() {
        val bindings = TestShellBindings.id5Lab()
        val shell = RhmiMultimediaShell(bindings, emptyList())
        val snap0 = shell.currentSnapshot()
        assertEquals(3, snap0.listLabels(515)?.size)
        assertEquals("App 1 (1)", snap0.listLabels(515)?.first())
        assertTrue(snap0.dataTables.containsKey(458))
        assertTrue(snap0.dataTables.containsKey(515))
        assertTrue(shell.onAction(198))
        val snap = shell.currentSnapshot()
        assertEquals("Apps", snap.strings[511])
        assertEquals("Aktionspunkt", snap.strings[513])
        assertEquals(3, snap.listLabels(515)?.size)
        assertTrue(snap.dataTables.containsKey(515))
        assertTrue(snap.phoneMenus.containsKey(554))
        assertTrue(snap.phoneMenus.containsKey(570))
        assertEquals("Apps", snap.strings[464])
        assertTrue(198 in bindings.trackedActionIds())
    }

    @Test
    fun shuffleToggleUpdatesTooltipWithoutListNavigation() {
        val bindings = TestShellBindings.id5Lab(playListModelId = null, albumModelId = null)
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(198)
        val before = shell.currentSnapshot()
        assertEquals("Apps", before.strings[511])
        assertEquals("Zufallswiedergabe aktivieren", before.strings[RhmiId5MenuLab.TOOLTIP_SHUFFLE_MODEL])
        shell.onAction(210)
        val after = shell.currentSnapshot()
        assertEquals("Apps", after.strings[511])
        assertEquals(3, after.listLabels(515)?.size)
        assertEquals("Zufallswiedergabe deaktivieren", after.strings[RhmiId5MenuLab.TOOLTIP_SHUFFLE_MODEL])
        assertEquals(RhmiId5MenuLab.ToolbarImage.SHUFFLE_ON, after.imageIds[RhmiId5MenuLab.ToolbarImage.SHUFFLE_MODEL])
    }

    @Test
    fun listSelectAppliesRowToShellMetadata() {
        val bindings = TestShellBindings.id5Lab(albumModelId = null)
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(204)
        shell.setPhoneMenuRows(530, listOf(RhmiDataTable.IconMenuRow("Punkt Nord")))
        shell.onAction(278, 0)
        shell.onAction(277, 0)
        val snap = shell.currentSnapshot()
        assertEquals("Punkt Nord", snap.strings[447])
        assertEquals("Warteschlange", snap.strings[445])
    }

    @Test
    fun browseUsesDurchsuchenTitle() {
        val bindings = TestShellBindings.id5Lab(playListModelId = null, albumModelId = null)
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(201)
        val snap = shell.currentSnapshot()
        assertEquals("Durchsuchen", snap.strings[550])
        assertEquals(3, snap.listLabels(RhmiId5MenuLab.BROWSE_CONTENT_LIST)?.size)
        assertEquals("Guten Tag", snap.listLabels(RhmiId5MenuLab.BROWSE_CONTENT_LIST)?.first())
        assertTrue(snap.dataTables.containsKey(RhmiId5MenuLab.BROWSE_CONTENT_LIST))
        assertEquals(3, snap.listLabels(RhmiId5MenuLab.BROWSE_ACTIONS_LIST)?.size)
        assertTrue(snap.dataTables.containsKey(RhmiId5MenuLab.BROWSE_ACTIONS_LIST))
    }

    @Test
    fun customActionsListUsesTableEncoder() {
        val bindings = TestShellBindings.id5Lab(playListModelId = null, albumModelId = null)
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(207)
        val snap = shell.currentSnapshot()
        assertEquals("Aktionen", snap.strings[569])
        assertTrue(snap.dataTables.containsKey(570))
        assertEquals(3, snap.listLabels(570)?.size)
    }
}