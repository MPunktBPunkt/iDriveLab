package lab.idrive.basic

import lab.idrive.feature.rhmi.HuError
import lab.idrive.feature.rhmi.HuLogLine
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MenuLogTextTest {
    @Test
    fun copiesPhaseAndOrderedOperationsWithoutFreeFormHuText() {
        val text = menuLogText(
            HuMenuState(
                phase = MenuPhase.FAILED,
                amHandle = 1,
                log = listOf(
                    HuLogLine(0, outgoing = true, name = "am_registerApp"),
                    HuLogLine(1, outgoing = false, name = "_result_am_registerApp", detail = "exceptionText=private"),
                ),
                errors = listOf(HuError(1, "_result_am_registerApp", "private")),
            ),
        )
        assertTrue("lab.idrive.basic" in text)
        assertTrue("phase=FAILED am=1" in text && "presses=0" in text)
        assertTrue(": HU_EXCEPTION" in text && "private" !in text)
        val start = text.indexOf("-> am_registerApp")
        assertTrue(start >= 0 && start < text.indexOf("<- _result_am_registerApp"))
    }

    @Test
    fun copiesSetResourceLatency() {
        val text = menuLogText(
            HuMenuState(
                lastSetResourceElapsedMs = 56,
                lastSetResourceOutcome = "HU_EXCEPTION",
            ),
        )
        assertTrue("setResource outcome=HU_EXCEPTION elapsedMs=56" in text)
    }
}
