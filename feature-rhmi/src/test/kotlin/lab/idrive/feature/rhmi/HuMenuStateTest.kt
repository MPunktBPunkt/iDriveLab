package lab.idrive.feature.rhmi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HuMenuStateTest {
    @Test
    fun `steps move the phase from registering to registered`() {
        val state = HuMenuState()
            .withEvent(HuMenuEvent.Outgoing(1, MenuStep.CREATE))
            .withEvent(HuMenuEvent.Handle(2, 1))
            .withEvent(HuMenuEvent.Outgoing(3, MenuStep.HANDLER))
        assertEquals(MenuPhase.REGISTERING, state.phase)
        assertEquals(MenuStep.HANDLER, state.step)
        assertEquals(1, state.amHandle)

        val registered = state.withEvent(HuMenuEvent.Registered(4))
        assertEquals(MenuPhase.REGISTERED, registered.phase)
        assertNull(registered.step)
        assertEquals(listOf("am_create", "am_addAppEventHandler"), registered.log.map { it.name })
        assertTrue(registered.log.all { it.outgoing })
    }

    @Test
    fun `presses are counted with the time of the last one`() {
        val state = HuMenuState(phase = MenuPhase.REGISTERED)
            .withEvent(HuMenuEvent.Pressed(10, ""))
            .withEvent(HuMenuEvent.Pressed(20, ""))
        assertEquals(2, state.pressCount)
        assertEquals(20L, state.lastPressAtMs)
    }

    @Test
    fun `an early press remains visible when ready until the next press or registration`() {
        val early = HuMenuState()
            .withEvent(HuMenuEvent.RhmiStarted(1))
            .withEvent(HuMenuEvent.Pressed(2, ""))
            .withEvent(HuMenuEvent.RhmiReady(3))
        assertTrue(early.earlyPress)
        assertFalse(early.withEvent(HuMenuEvent.Pressed(4, "")).earlyPress)
        assertFalse(early.withEvent(HuMenuEvent.Outgoing(5, MenuStep.CREATE)).earlyPress)
        assertFalse(HuMenuState(phase = MenuPhase.REGISTERED).withEvent(HuMenuEvent.Pressed(6, "")).earlyPress)
    }

    @Test
    fun `setResource displays explicit failure even without HU text`() {
        val failed = HuMenuState()
            .withEvent(HuMenuEvent.RhmiSetResult(1, 10, null, "MALFORMED"))
        assertEquals("MALFORMED", failed.lastSetResourceOutcome)
        val timeout = failed.withEvent(HuMenuEvent.RhmiMeasurement(2, "rhmi_setResource", 20, "TIMEOUT"))
        assertEquals("TIMEOUT", timeout.lastSetResourceOutcome)
        assertEquals(20L, timeout.lastSetResourceElapsedMs)
    }

    @Test
    fun `hu exception texts are listed verbatim and the log is bounded`() {
        var state = HuMenuState()
        repeat(HuMenuState.LOG_SIZE + 5) { index ->
            state = state.withEvent(HuMenuEvent.Incoming(index.toLong(), "rhmi_onHmiEvent", "eventId=$index", null))
        }
        state = state.withEvent(
            HuMenuEvent.Incoming(99, "_result_rhmi_setResource", "", "setResource failed."),
        )
        assertEquals(HuMenuState.LOG_SIZE, state.log.size)
        assertEquals("_result_rhmi_setResource", state.log.last().name)
        assertEquals(listOf(HuError(99, "_result_rhmi_setResource", "setResource failed.")), state.errors)

        val failed = state.withEvent(HuMenuEvent.Failed(100, MenuStep.REGISTER, "setResource failed."))
        assertEquals(MenuPhase.FAILED, failed.phase)
        assertEquals(1, failed.errors.size)
        val timeout = failed.withEvent(HuMenuEvent.Failed(101, MenuStep.CREATE, "timeout"))
        assertEquals("timeout", timeout.errors.last().text)

        val cleared = timeout.clearedLog()
        assertTrue(cleared.log.isEmpty() && cleared.errors.isEmpty())
        assertEquals(MenuPhase.FAILED, cleared.phase)
    }

    @Test
    fun `setResource latency is stored without treating malformed result as the cause`() {
        val state = HuMenuState().withEvent(
            HuMenuEvent.RhmiSetResult(10, elapsedMs = 56, exceptionText = "setResource failed."),
        )
        assertEquals(56L, state.lastSetResourceElapsedMs)
        assertEquals("HU_EXCEPTION", state.lastSetResourceOutcome)
    }

    @Test
    fun `bootstrap survives live traffic and close until a new run starts`() {
        val create = HuMenuEvent.RhmiMeasurement(1, "rhmi_create", 7, "OK")
        var state = HuMenuState().withEvent(create)
        repeat(HuMenuState.LOG_SIZE + 2) {
            state = state.withEvent(HuMenuEvent.RhmiMeasurement(it + 2L, "rhmi_setData", 1, "SENT"))
        }
        val closed = state.clearedLog().withEvent(HuMenuEvent.Closed(100))
        assertEquals(create, closed.measurements.first())
        assertEquals(HuMenuState.LOG_SIZE + 1, closed.measurements.size)
        assertEquals(4L, closed.measurements[1].atMs)
        assertTrue(closed.withEvent(HuMenuEvent.Outgoing(101, MenuStep.CREATE)).measurements.isEmpty())
        assertTrue(closed.withEvent(HuMenuEvent.RhmiStarted(101)).measurements.isEmpty())
    }

    @Test
    fun `closing the link drops the entry and flags it only when one was attempted`() {
        val idle = HuMenuState().withEvent(HuMenuEvent.Closed(1))
        assertFalse(idle.sessionLost)

        val lost = HuMenuState(phase = MenuPhase.REGISTERED, amHandle = 1, pressCount = 3)
            .withEvent(HuMenuEvent.Closed(2))
        assertEquals(MenuPhase.IDLE, lost.phase)
        assertNull(lost.amHandle)
        assertTrue(lost.sessionLost)
        assertEquals(3, lost.pressCount)
    }
}
