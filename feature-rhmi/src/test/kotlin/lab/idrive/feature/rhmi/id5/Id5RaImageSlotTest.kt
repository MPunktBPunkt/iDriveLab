package lab.idrive.feature.rhmi.id5

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class Id5RaImageSlotTest {
    @Test
    fun componentIdsMatchDescriptionXml() {
        assertEquals(27, Id5RaImageSlot.Image441State10.componentId)
        assertEquals(38, Id5RaImageSlot.Image453State10.componentId)
        assertEquals(71, Id5RaImageSlot.Image528State12.componentId)
        assertEquals(137, Id5RaImageSlot.Image615State23.componentId)
        assertNull(Id5RaImageSlot.CoverState24.componentId)
    }

    @Test
    fun imageIdModel443NotInSlots() {
        assertEquals(null, Id5RaImageSlot.fromModelId(443))
        assertEquals(false, Id5RaImageSlot.fullscreenChoices.any { it.modelId == 443 })
    }
}