package lab.idrive.basic.debug

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.RhmiDebugTraceEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RhmiDebugTraceEventTest {
    @Test
    fun `field event maps to rhmi_event wire shape`() {
        val event = BasicFieldEvent(
            atMs = 1_798_120_000_000,
            direction = "RX",
            operation = "rhmi_onActionEvent",
            fields = mapOf("actionId" to "336", "handle" to "21"),
            requestId = 99,
            messageId = 100,
        )
        val wire = RhmiDebugTraceEvent.fromFieldEvent(
            debugSessionId = "dbg-sess-1",
            event = event,
            rhmiPhase = "READY",
            transport = "VPN",
        )
        assertEquals("dbg-sess-1", wire.debugSessionId)
        assertEquals("RX", wire.direction)
        assertEquals("rhmi_onActionEvent", wire.operation)
        assertEquals("336", wire.fields["actionId"])
        assertEquals(99L, wire.requestId)
        assertEquals("READY", wire.rhmiPhase)
        assertEquals("VPN", wire.transport)
    }
}