package lab.idrive.basic.debug

import lab.idrive.domain.RhmiDebugInstruction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicBoolean

class RhmiLabOperatorCoordinatorTest {
    private fun coordinator(): Triple<RhmiLabOperatorCoordinator, MutableList<String>, AtomicBoolean> {
        val lines = mutableListOf<String>()
        val wireReady = AtomicBoolean(false)
        val c = RhmiLabOperatorCoordinator(
            sendWire = { lines += it },
            isWireReady = { wireReady.get() },
            zoneId = ZoneOffset.of("+01:00"),
        )
        return Triple(c, lines, wireReady)
    }

    @Test
    fun instruction_updatesUi() {
        val (c, _, _) = coordinator()
        c.onInstruction(
            RhmiDebugInstruction(
                instructionId = "i-1",
                experimentId = "EXP-1",
                stepId = "03",
                stepIndex = 3,
                stepCount = 7,
                title = "T",
                text = "Drücke Taste",
                responses = listOf("ERLEDIGT", "BEENDEN"),
            ),
        )
        val ui = c.buildUiSnapshot()
        assertEquals("EXP-1", ui.experimentId)
        assertEquals("Drücke Taste", ui.instructionText)
        assertEquals(2, ui.activeResponses.size)
    }

    @Test
    fun erledigt_emitsUserResponse() {
        val (c, lines, wireReady) = coordinator()
        c.onInstruction(
            RhmiDebugInstruction(instructionId = "i-1", experimentId = "E", stepId = "1", text = "x", responses = listOf("ERLEDIGT")),
        )
        c.submitOperatorResponse("ERLEDIGT", null)
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("\"response\":\"ERLEDIGT\""))
        assertTrue(lines[0].contains("\"instructionId\":\"i-1\""))
    }

    @Test
    fun staleInstruction_emitsRejected() {
        val (c, lines, wireReady) = coordinator()
        c.onInstruction(
            RhmiDebugInstruction(instructionId = "i-1", text = "x", responses = listOf("ERLEDIGT")),
        )
        c.setActiveInstructionIdForTest("i-2")
        c.submitOperatorResponse("ERLEDIGT", null)
        assertTrue(lines[0].contains("stale_instruction"))
    }

    @Test
    fun comment_requiredForKommentar() {
        val (c, lines, wireReady) = coordinator()
        c.onInstruction(
            RhmiDebugInstruction(instructionId = "i-1", text = "x", responses = listOf("KOMMENTAR")),
        )
        c.submitOperatorResponse("KOMMENTAR", null)
        assertEquals(0, lines.size)
        assertEquals("comment_required", c.buildUiSnapshot().lastOperatorStatus)
    }

    @Test
    fun chat_doesNotHitOperatorWireAsResponse() {
        val (c, lines, wireReady) = coordinator()
        c.bindMeta(cursorConnected = false, debugChannelOpen = true, debugMode = "RPC", rhmiPhase = "OFF", lastEvent = null)
        wireReady.set(true)
        c.onHostConnected()
        c.sendChat("Hallo Cursor")
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("debug_chat_message"))
        assertTrue(lines[0].contains("operator"))
    }

    @Test
    fun chat_queuesWhileCursorDisconnected() {
        val (c, lines, wireReady) = coordinator()
        c.bindMeta(cursorConnected = false, debugChannelOpen = true, debugMode = "RPC", rhmiPhase = "OFF", lastEvent = null)
        c.sendChat("Wartet auf Cursor")
        assertEquals(1, c.buildUiSnapshot().chatMessages.size)
        assertEquals(0, lines.size)
        wireReady.set(true)
        c.onHostConnected()
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("Wartet auf Cursor"))
    }

    @Test
    fun disconnect_keepsInstruction() {
        val (c, _, _) = coordinator()
        c.onInstruction(RhmiDebugInstruction(instructionId = "i-1", text = "stay", responses = emptyList()))
        c.onHostDisconnected()
        val ui = c.buildUiSnapshot()
        assertEquals("stay", ui.instructionText)
        assertEquals(false, ui.cursorConnected)
    }
}