package lab.idrive.basic

import lab.idrive.feature.rhmi.HuError
import lab.idrive.feature.rhmi.HuLogLine
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MenuLogTextTest {
    @Test
    fun copiesPhaseErrorsAndLogInOrder() {
        val text = menuLogText(
            HuMenuState(
                phase = MenuPhase.FAILED,
                amHandle = 1,
                log = listOf(
                    HuLogLine(0, outgoing = true, name = "am_registerApp"),
                    HuLogLine(1, outgoing = false, name = "_result_am_registerApp", detail = "exceptionText=x"),
                ),
                errors = listOf(HuError(1, "_result_am_registerApp", "x")),
            ),
        )
        assertTrue("lab.idrive.basic" in text)
        assertTrue("phase=FAILED am=1" in text && "presses=0" in text)
        assertTrue(": x" in text)
        assertTrue(text.indexOf("-> am_registerApp") < text.indexOf("<- _result_am_registerApp exceptionText=x"))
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
