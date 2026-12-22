package lab.idrive.basic

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.BasicFieldRun
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class FieldTraceTest {
    private val run = BasicFieldRun(
        number = 1,
        startedAtMs = 1_000,
        version = "0.2.6.4",
        launch = "F20",
        profile = "basic-minimal",
        category = "Multimedia",
        iconSha256 = "icon",
        resourceSha256 = emptyMap(),
        focusEventId = 1,
        stateId = 2,
        labelModelId = 20,
    )

    @Test
    fun correlatesResultByIdAndListsMissingReplies(@TempDir dir: File) {
        val file = dir.resolve("1.jsonl")
        val trace = FieldTrace()
        var current = run
        current = trace.append(file, current, event("TX", "am_create", requestId = 10))
        current = trace.append(file, current, event("TX", "rhmi_triggerEvent", requestId = 22))
        current = trace.append(file, current, event("LOCAL", "rhmi_triggerEvent", requestId = 22, outcome = "SENT", elapsedMs = 3))
        current = trace.append(
            file,
            current,
            event("RX", "_result_am_create", inReplyTo = 10, fields = mapOf("resultKind" to "INT", "result" to "1")),
        )
        current = trace.append(file, current, event("LOCAL", "am_create", requestId = 10, outcome = "OK", elapsedMs = 12))
        current = trace.append(file, current, event("TX", "rhmi_create", requestId = 11))
        current = trace.append(file, current, event("LOCAL", "rhmi_create", requestId = 11, outcome = "TIMEOUT", elapsedMs = 40))
        current = trace.append(file, current, event("LOCAL", "SESSION_END", fields = mapOf("reason" to "MANUAL_RECONNECT")))
        val exported = current.withTrace(file)
        assertEquals("BY_ID", exported.timeline.single { it.operation == "_result_am_create" }.correlation)
        assertEquals(listOf("rhmi_create"), exported.analysis?.missingReplies)
        assertEquals(mapOf("rhmi_triggerEvent" to 1), exported.analysis?.unconfirmedWrites)
    }

    @Test
    fun includesAmStepsFromLocalOutcomes(@TempDir dir: File) = runBlocking {
        val journal = FieldJournal(dir)
        val recorder = withTimeout(2_000) {
            journal.begin(
                MenuLaunch.F20,
                BasicRhmiCatalog.profileAmOnly(),
                lab.idrive.protocol.etch.AmAppSpec.BASIC,
            )
        }
        recorder.trace(BasicFieldEvent(2, "LOCAL", "am_create", mapOf("outcome" to "OK"), requestId = 1, elapsedMs = 9))
        recorder.finish(reason = "MENU_ENDED")
        val exported = withTimeout(2_000) { journal.report(1).runs.single() }
        assertEquals("am_create", exported.steps.single().operation)
        assertEquals("OK", exported.steps.single().outcome)
        assertEquals("MENU_ENDED", exported.endReason)
        assertEquals(1, exported.timeline.count { it.operation == "SESSION_START" })
    }

    private fun event(
        direction: String,
        operation: String,
        at: Long = 1,
        requestId: Long? = null,
        inReplyTo: Long? = null,
        fields: Map<String, String> = emptyMap(),
        outcome: String? = null,
        elapsedMs: Long? = null,
    ) = BasicFieldEvent(
        atMs = at,
        direction = direction,
        operation = operation,
        fields = buildMap {
            putAll(fields)
            outcome?.let { put("outcome", it) }
        },
        requestId = requestId,
        inReplyTo = inReplyTo,
        elapsedMs = elapsedMs,
    )
}