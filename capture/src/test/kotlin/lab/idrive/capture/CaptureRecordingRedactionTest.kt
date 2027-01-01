package lab.idrive.capture

import lab.idrive.protocol.stream.StreamItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CaptureRecordingRedactionTest {
    private fun action298(text: String): StreamItem = StreamItem(
        name = "rhmi_onActionEvent",
        raw = null,
        protocol = mapOf("actionId" to "298"),
        semantic = mapOf(
            "actionId" to "298",
            "spellerText" to text,
            "spellerTextLen" to text.length.toString(),
        ),
        evidence = "OBSERVED",
        unknown = false,
    )

    @Test
    fun `r1c action 298 never stores search plaintext`() {
        val item = action298("GEHEIM")
        val semantic = captureRecordingSemantic(item)
        assertFalse(semantic.containsKey("spellerText"))
        assertFalse(semantic.containsKey("text"))
        assertEquals("6", semantic["spellerTextLen"])
        assertNull(captureRecordingRawHex(item))
        val encoded = semantic.values.joinToString() + (captureRecordingRawHex(item) ?: "")
        assertFalse(encoded.contains("GEHEIM"))
    }
}