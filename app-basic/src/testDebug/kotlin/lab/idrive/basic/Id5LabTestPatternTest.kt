package lab.idrive.basic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Id5LabTestPatternTest {
    @Test
    fun testPatternJpegIsNonEmptyAndVariesByFrame() {
        val a = Id5LabTestPattern.jpeg(1, width = 256, height = 256, quality = 88, modelId = 456)
        val b = Id5LabTestPattern.jpeg(2, width = 256, height = 256, quality = 88, modelId = 456)
        assertTrue(a.size > 400)
        assertTrue(b.size > 400)
        assertTrue(!a.contentEquals(b))
    }

    @Test
    fun defaultMirrorLabSizeIs512By288() {
        val jpeg = Id5LabTestPattern.jpeg(1)
        assertTrue(jpeg.size > 800)
        assertEquals(512, Id5LabImageJournal.DEFAULT_WIDTH)
        assertEquals(288, Id5LabImageJournal.DEFAULT_HEIGHT)
    }
}