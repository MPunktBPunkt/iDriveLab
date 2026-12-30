package lab.idrive.basic

import lab.idrive.domain.CdsGroup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BasicSectionCdsTest {
    @Test
    fun readsOnlyTheShownGroupsOnce() {
        val properties = BasicSection.cdsProperties
        assertEquals(CdsGroup.propertiesOf(CdsGroup.entries), properties)
        assertEquals(22, properties.size)
        assertTrue("driving.gear" in properties && "engine.consumption" in properties)
        assertTrue("sensors.PDCRangeRear" in properties && "sensors.seatbelt" in properties)
        assertEquals(BasicSection.SETTINGS, BasicSection.entries.last())
        assertTrue(BasicSection.SETTINGS.cds.isEmpty())
        assertTrue(BasicSection.EXPERT.cds.isEmpty())
        assertTrue(BasicSection.MENU.cds.isEmpty())
        for (expertMode in listOf(false, true)) {
            val drawer = BasicSection.drawerEntries(expertMode)
            assertEquals(BasicSection.SETTINGS, drawer.last())
            assertTrue(drawer.indexOf(BasicSection.MENU) < drawer.indexOf(BasicSection.SETTINGS))
            if (BuildConfig.DEBUG) {
                assertEquals(BasicSection.LAB, drawer[drawer.size - 2])
            }
        }
    }
}