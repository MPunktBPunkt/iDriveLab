package lab.idrive.basic.debug

import kotlinx.coroutines.runBlocking
import lab.idrive.domain.RhmiDebugCommand
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class RhmiDebugCommandRouterTest {
    @Test
    fun `trace mode rejects rpc`() = runBlocking {
        val result = RhmiDebugCommandRouter.dispatch(
            RhmiDebugChannelMode.TRACE,
            port = null,
            RhmiDebugCommand(id = 1, command = "rhmi_diagnose"),
        )
        assertFalse(result.ok)
        assertEquals("rpc_disabled", result.error)
    }

    @Test
    fun `invalid command rejected`() = runBlocking {
        val result = RhmiDebugCommandRouter.dispatch(
            RhmiDebugChannelMode.RPC,
            port = null,
            RhmiDebugCommand(id = 2, command = "etch_forward"),
        )
        assertFalse(result.ok)
        assertEquals("command_not_allowed", result.error)
    }

    @Test
    fun `raw command allowed in rpc mode but needs active session`() = runBlocking {
        val result = RhmiDebugCommandRouter.dispatch(
            RhmiDebugChannelMode.RPC,
            port = null,
            RhmiDebugCommand(id = 4, command = "raw_etch_send", args = mapOf("frameBase64" to "AA==")),
        )
        assertFalse(result.ok)
        assertEquals("rhmi_session_inactive", result.error)
    }

    @Test
    fun `inactive session rejected for allowed rpc`() = runBlocking {
        val result = RhmiDebugCommandRouter.dispatch(
            RhmiDebugChannelMode.RPC,
            port = null,
            RhmiDebugCommand(id = 6, command = "rhmi_ack_action", args = mapOf("handle" to "21", "actionId" to "336")),
        )
        assertEquals("rhmi_session_inactive", result.error)
    }

    @Test
    fun `missing ack fields rejected when port present`() = runBlocking {
        val port = lab.idrive.feature.rhmi.RhmiDebugPort()
        val result = RhmiDebugCommandRouter.dispatch(
            RhmiDebugChannelMode.RPC,
            port = port,
            RhmiDebugCommand(id = 7, command = "rhmi_ack_action", args = mapOf("handle" to "21")),
        )
        assertEquals("missing_actionId", result.error)
    }
}