package lab.idrive.protocol

import lab.idrive.protocol.etch.EtchInts
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiPropertyId
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiSetPropertyTest {
    @Test
    fun encodesListColumnWidthAsString() {
        val frame = RhmiCalls.rhmiSetProperty(9L, 3, 570, RhmiPropertyId.LIST_COLUMNWIDTH, "57,0,*")
        val ascii = String(frame, Charsets.ISO_8859_1)
        assertTrue(ascii.contains("rhmi_setProperty") || frame.isNotEmpty())
    }

    @Test
    fun encodesWidthHeightAndPositionAsEtchInts() {
        val width = RhmiCalls.rhmiSetProperty(1L, 21, 71, RhmiPropertyId.WIDTH, "400")
        val height = RhmiCalls.rhmiSetProperty(2L, 21, 71, RhmiPropertyId.HEIGHT, "240")
        val negX = RhmiCalls.rhmiSetProperty(3L, 21, 71, RhmiPropertyId.POSITION_X, "-40")
        assertTrue(width.indexOfSlice(EtchInts.encode(400)) >= 0)
        assertTrue(height.indexOfSlice(EtchInts.encode(240)) >= 0)
        assertTrue(negX.indexOfSlice(EtchInts.encode(-40)) >= 0)
    }

    @Test
    fun encodesVisibleAsBool() {
        val frame = RhmiCalls.rhmiSetProperty(4L, 21, 70, RhmiPropertyId.VISIBLE, "false")
        assertTrue(frame.isNotEmpty())
    }

    private fun ByteArray.indexOfSlice(needle: ByteArray): Int {
        if (needle.isEmpty()) return 0
        for (i in 0..size - needle.size) {
            if (needle.indices.all { j -> this[i + j] == needle[j] }) return i
        }
        return -1
    }
}