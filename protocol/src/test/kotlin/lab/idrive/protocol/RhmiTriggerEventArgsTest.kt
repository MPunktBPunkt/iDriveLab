package lab.idrive.protocol

import lab.idrive.protocol.bcl.BclCommand
import lab.idrive.protocol.bcl.BclConstants
import lab.idrive.protocol.bcl.BclEncoder
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiTriggerArg
import lab.idrive.protocol.stream.ResearchStreamDecoder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RhmiTriggerEventArgsTest {
    @Test
    fun visibleEventEncodesAsTriggerEvent() {
        val body = RhmiCalls.rhmiTriggerEventArgs(
            1L,
            21,
            11,
            mapOf(23 to RhmiTriggerArg.BoolValue(true)),
        )
        val method = decodeMethod(body)
        assertEquals("rhmi_triggerEvent", method)
    }

    @Test
    fun multimediaEventEncodesNullArg0() {
        val body = RhmiCalls.rhmiTriggerEventArgs(
            2L,
            21,
            7,
            mapOf(0 to RhmiTriggerArg.NullArg),
        )
        assertEquals("rhmi_triggerEvent", decodeMethod(body))
    }

    private fun decodeMethod(etchBody: ByteArray): String? {
        val frame = BclEncoder.frame(BclCommand.DATA.code, BclConstants.ETCH_PORT, MenuCalls.PHONE_SRC, etchBody)
        return ResearchStreamDecoder().feed(frame).single { it.protocol["layer"] == "ETCH" }.semantic["method"]
    }
}