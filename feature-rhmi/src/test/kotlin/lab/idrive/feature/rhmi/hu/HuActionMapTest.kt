package lab.idrive.feature.rhmi.hu

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets

class HuActionMapTest {
    private val xml: String = requireNotNull(
        javaClass.getResourceAsStream("/id5/ui_description.xml"),
    ) { "bundled test resource id5/ui_description.xml missing" }.readBytes().toString(StandardCharsets.UTF_8)

    private val map = HuActionMap.fromDescriptionXml(xml)

    @Test
    fun t1_wirePressAndMarkFromXml() {
        assertTrue(map.isPress(257))
        assertTrue(map.isPress(277))
        assertTrue(map.isPress(300))
        assertTrue(map.isPress(304))
        assertTrue(map.isPress(329))
        assertTrue(map.isMark(272))
        assertTrue(map.isMark(278))
        assertTrue(map.isMark(315))
        assertTrue(map.isMark(316))
        assertTrue(map.isMark(334))
        assertFalse(map.isKnown(256))
        assertFalse(map.isKnown(299))
        assertFalse(map.isKnown(303))
        assertFalse(map.isKnown(328))
    }

    @Test
    fun button644PressMark() {
        assertTrue(map.isPress(198))
        assertTrue(map.isMark(238))
        assertNull(HuActionMap.navigationForProfileId("id5-basic-lab").targetFor(238))
        assertEquals(168, HuActionMap.navigationForProfileId("id5-basic-lab").targetFor(198)?.targetModelId)
        assertNull(HuActionMap.navigationForProfileId(HuActionMap.PROFILE_FAHRERPROFIL_BASIC_RHMI).targetFor(198))
        assertEquals(
            338,
            HuActionMap.navigationForProfileId(HuActionMap.PROFILE_FAHRERPROFIL_BASIC_RHMI).targetFor(336)?.targetModelId,
        )
    }

    @Test
    fun hmiStatesIncludePopupStates() {
        assertTrue(13 in map.hmiStateIds)
        assertTrue(19 in map.hmiStateIds)
        assertTrue(24 in map.hmiStateIds)
    }

    /** B1: combinedAction and *Action attributes resolve to wire ids (spot-check against F20 contract table). */
    @Test
    fun b1_contractActionIdsKnown() {
        val required = listOf(336, 234, 298, 222, 226, 230, 237, 291, 295)
        required.forEach { id ->
            assertTrue(map.isKnown(id), "actionId $id must be known from ui_description.xml")
        }
        assertTrue(map.isPress(336))
        assertTrue(map.isPress(234))
        assertTrue(map.isPress(298))
    }
}