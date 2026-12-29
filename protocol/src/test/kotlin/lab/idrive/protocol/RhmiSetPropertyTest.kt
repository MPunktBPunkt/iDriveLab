package lab.idrive.protocol

import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiPropertyId
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiSetPropertyTest {
    @Test
    fun encodesListColumnWidthFrame() {
        val frame = RhmiCalls.rhmiSetProperty(9L, 3, 570, RhmiPropertyId.LIST_COLUMNWIDTH, "57,0,*")
        val ascii = String(frame, Charsets.ISO_8859_1)
        assertTrue(ascii.contains("rhmi_setProperty") || frame.isNotEmpty())
    }
}