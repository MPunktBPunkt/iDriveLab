package lab.idrive.feature.rhmi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiInstallTimelineTest {
    @Test
    fun skipsSetResourceWhenCached() {
        val state = HuMenuState(
            rhmiPhase = RhmiExperimentPhase.READY,
            lastRhmiResourceCheck = "DESCRIPTION cached (result=1)",
            log = listOf(
                HuLogLine(1, true, "rhmi_create"),
                HuLogLine(2, true, "rhmi_checkResource(DESCRIPTION)"),
                HuLogLine(3, true, "rhmi_initialize"),
            ),
        )
        val set = state.rhmiInstallSteps().first { it.id == "set" }
        assertEquals(RhmiInstallStepStatus.SKIPPED, set.status)
    }

    @Test
    fun emptyWhenRhmiNeverStarted() {
        assertTrue(HuMenuState().rhmiInstallSteps().isEmpty())
    }
}