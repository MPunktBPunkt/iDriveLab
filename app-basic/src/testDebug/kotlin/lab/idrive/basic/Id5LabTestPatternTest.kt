package lab.idrive.basic

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Id5LabTestPatternTest {
    @Test
    fun testPatternJpegIsNonEmptyAndVariesByFrame() {
        val a = Id5LabTestPattern.jpeg(1, size = 256, quality = 88, modelId = 456)
        val b = Id5LabTestPattern.jpeg(2, size = 256, quality = 88, modelId = 456)
        assertTrue(a.size > 400)
        assertTrue(b.size > 400)
        assertTrue(!a.contentEquals(b))
    }
}