package lab.idrive.basic

import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.runtime.CdsEvent
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpertClipboardTextTest {
    @Test
    fun singleIncludesRawAndScalar() {
        val text = ExpertClipboardText.formatSingle(
            "controls.startStopStatus",
            CdsEvent("controls.startStopStatus", """{"startStopStatus":130}""", Quality.VALUE),
        )
        assertTrue(text.contains("kind=single"))
        assertTrue(text.contains("scalar=130"))
        assertTrue(text.contains(""""startStopStatus":130"""))
    }

    @Test
    fun intervalTabSeparatesSamples() {
        val text = ExpertClipboardText.formatInterval(
            "controls.startStopStatus",
            1000L,
            listOf(
                ExpertChartPoint(0, 10.0),
                ExpertChartPoint(1000, 11.5),
            ),
            CdsEvent("controls.startStopStatus", """{"startStopStatus":11}""", Quality.VALUE),
        )
        assertTrue(text.contains("kind=interval"))
        assertTrue(text.contains("interval_ms=1000"))
        assertTrue(text.contains("0\t10"))
        assertTrue(text.contains("1000\t11.5"))
    }
}