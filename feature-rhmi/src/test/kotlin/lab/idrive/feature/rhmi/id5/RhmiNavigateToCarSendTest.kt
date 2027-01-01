package lab.idrive.feature.rhmi.id5

import kotlinx.coroutines.runBlocking
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiNavigateToCarSendTest {
    @Test
    fun sends_setData_then_trigger_once() = runBlocking {
        val ops = mutableListOf<RhmiDebugOp>()
        val address = RhmiAddressWire.formatAddress(48.0, 11.0, "Ziel")
        val result = RhmiNavigateToCarSend.send(3, address) {
            ops += it
            RhmiDebugOpResult(true, detail = mapOf("huOutcome" to "OK"))
        }
        assertTrue(result.ok)
        assertEquals(2, ops.size)
        assertTrue(ops[0] is RhmiDebugOp.SetDataString)
        assertEquals(571, (ops[0] as RhmiDebugOp.SetDataString).modelId)
        val trigger = ops[1] as RhmiDebugOp.TriggerEvent
        assertEquals(2, trigger.eventId)
        assertEquals(1, trigger.args?.size)
    }
}