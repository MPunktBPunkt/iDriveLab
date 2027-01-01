package lab.idrive.feature.rhmi.hu

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File

class HuActionMapTest {
    private val map = HuActionMap.ID5_SPOTIFY_MEASURED

    @Test
    fun button644PressMarkAndTarget() {
        assertEquals(168, map.navigationForPress(198)?.targetModelId)
        assertEquals(11, map.navigationForPress(198)?.stateId)
        assertEquals(true, map.isMark(238))
        assertNull(map.navigationForPress(238))
    }

    @Test
    fun list70ScrollMark() {
        assertEquals(true, map.listPressActionIds.contains(277))
        assertEquals(530, map.markToListModel[278])
    }

    @Test
    fun browseLists554Actions556Content() {
        assertEquals(554, map.markToListModel[315])
        assertEquals(556, map.markToListModel[316])
        assertEquals(302, map.navigationForPress(300)?.targetModelId)
    }

    @Test
    fun parsesBundledUiDescription() {
        val xml = File("app-basic/src/main/assets/rhmi/id5/ui_description.xml")
        if (!xml.isFile) return
        val parsed = HuActionMap.parse(xml.readText())
        assertEquals(168, parsed.navigationForPress(198)?.targetModelId)
        assertEquals(278, parsed.markToListModel[278]?.let { 530 } ?: parsed.markToListModel[278])
    }
}