package lab.idrive.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RhmiDebugLabOperatorTest {
    @Test
    fun instruction_roundTrip() {
        val msg = RhmiDebugInstruction(
            instructionId = "i-1",
            experimentId = "EXP-1",
            stepId = "03",
            stepIndex = 3,
            stepCount = 7,
            title = "Toolbar",
            text = "Drücke die Taste.",
            statusLine = "WAITING_FOR_OPERATOR",
            responses = listOf("ERLEDIGT", "BEENDEN"),
        )
        val json = DomainJson.json.encodeToString(msg)
        val back = DomainJson.json.decodeFromString<RhmiDebugInstruction>(json)
        assertEquals("debug_instruction", back.type)
        assertEquals("i-1", back.instructionId)
        assertEquals(2, back.responses.size)
    }

    @Test
    fun userResponse_staleField() {
        val msg = RhmiDebugUserResponse(
            instructionId = "old",
            response = "ERLEDIGT",
            timestamp = "2026-12-28T15:43:21.123+01:00",
            rejected = "stale_instruction",
        )
        val back = DomainJson.json.decodeFromString<RhmiDebugUserResponse>(DomainJson.json.encodeToString(msg))
        assertEquals("stale_instruction", back.rejected)
    }
}