package lab.idrive.protocol

import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiTriggerArg
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiTriggerEventArgsTest {
    @Test
    fun visibleEventBuildsNonEmptyFrame() {
        val body = RhmiCalls.rhmiTriggerEventArgs(
            1L,
            21,
            11,
            mapOf(23 to RhmiTriggerArg.BoolValue(true)),
        )
        assertTrue(body.size > 32)
        assertEquals(
            RhmiCalls.rhmiTriggerEvent(3L, 21, 6, 24).size > 0,
            true,
        )
    }

    @Test
    fun multimediaEventBuildsNonEmptyFrame() {
        val body = RhmiCalls.rhmiTriggerEventArgs(
            2L,
            21,
            7,
            mapOf(0 to RhmiTriggerArg.NullArg),
        )
        assertTrue(body.size > 32)
    }
}