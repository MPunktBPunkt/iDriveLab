package lab.idrive.basic

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.BasicFieldAnalysis
import lab.idrive.domain.BasicFieldRun
import lab.idrive.domain.DomainJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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
        current = trace.append(
            file,
            current,
            event(
                "RX",
                "_result_rhmi_addActionEventHandler",
                inReplyTo = 9,
                fields = mapOf("resultKind" to "MISSING", "bodyLength" to "28"),
            ),
        )
        current = trace.append(file, current, event("TX", "rhmi_create", requestId = 11))
        current = trace.append(file, current, event("LOCAL", "rhmi_create", requestId = 11, outcome = "TIMEOUT", elapsedMs = 40))
        current = trace.append(file, current, event("LOCAL", "SESSION_END", fields = mapOf("reason" to "MANUAL_RECONNECT")))
        val exported = current.withTrace(file)
        assertEquals("BY_ID", exported.timeline.single { it.operation == "_result_am_create" }.correlation)
        assertEquals(
            mapOf("_result_rhmi_addActionEventHandler" to "VOID_ACCEPT_28B"),
            exported.analysis?.handlerReplyMarkers,
        )
        assertEquals(listOf("rhmi_create"), exported.analysis?.missingReplies)
        assertEquals(mapOf("rhmi_triggerEvent" to 1), exported.analysis?.unconfirmedWrites)
    }

    @Test
    fun pairsOnlyTheLatestRefreshAndWaitsForItsOwnReply(@TempDir dir: File) {
        val file = dir.resolve("1.jsonl")
        val trace = FieldTrace()
        var current = run.copy(profile = "basic-vehicle", rhmiHandle = 21)
        val target = mapOf("handle" to "21", "actionId" to "101")
        val ack = target + ("success" to "true")
        fun append(row: BasicFieldEvent) {
            current = trace.append(file, current, row)
        }
        append(event("TX", "rhmi_triggerEvent", requestId = 1, fields = mapOf("handle" to "21")))
        append(event("LOCAL", "rhmi_triggerEvent", requestId = 1, outcome = "SENT"))
        append(event("RX", "_result_rhmi_triggerEvent", inReplyTo = 1))
        append(event("LOCAL", "ACTION_ACCEPTED", fields = target + ("actionId" to "100")))
        append(event("LOCAL", "ACTION_ACCEPTED", fields = target + ("handle" to "22")))
        assertNull(current.analysis?.interaction?.actionId)
        append(event("LOCAL", "ACTION_ACCEPTED", fields = target))
        append(event("TX", "rhmi_ackActionEvent", requestId = 2, fields = ack + ("handle" to "22")))
        append(event("TX", "rhmi_ackActionEvent", requestId = 3, fields = ack + ("success" to "false")))
        append(event("TX", "rhmi_ackActionEvent", requestId = 4, fields = ack + ("actionId" to "100")))
        assertNull(current.analysis?.interaction?.ackRequestId)
        append(event("TX", "rhmi_ackActionEvent", requestId = 5, fields = ack))
        append(event("LOCAL", "rhmi_ackActionEvent", requestId = 5, outcome = "SENT"))
        val first = requireNotNull(current.analysis?.interaction)
        assertEquals("OK", first.focusReply)
        assertEquals(101, first.actionId)
        assertEquals(6L, first.actionSequence)
        assertEquals(true, first.ackSent)
        assertNull(first.ackReply)
        append(event("LOCAL", "ACTION_ACCEPTED", fields = target))
        append(event("TX", "rhmi_ackActionEvent", requestId = 6, fields = ack))
        append(event("RX", "_result_rhmi_ackActionEvent", inReplyTo = 5))
        append(event("RX", "_result_rhmi_triggerEvent", inReplyTo = 6))
        append(event("RX", "_result_rhmi_ackActionEvent"))
        assertNull(current.analysis?.interaction?.ackReply)
        append(event("RX", "_result_rhmi_ackActionEvent", inReplyTo = 6, fields = mapOf("resultKind" to "MISSING")))
        assertEquals(false, current.analysis?.interaction?.ackSent)
        append(event("LOCAL", "rhmi_ackActionEvent", requestId = 6, outcome = "SENT"))
        val second = requireNotNull(current.analysis?.interaction)
        assertEquals(true, second.ackSent)
        assertEquals("OK", second.ackReply)
        assertEquals(emptyMap<String, Int>(), current.analysis?.unconfirmedWrites)
        val link = current.withTrace(file).timeline.single { it.direction == "TX" && it.requestId == 6L }
        assertEquals(second.actionSequence.toString(), link.fields["actionSequence"])
    }

    @Test
    fun noCrossSessionOrReferenceAckAndNoSuccessOnError(@TempDir dir: File) {
        val target = mapOf("handle" to "21", "actionId" to "101")
        val trace = FieldTrace()
        val file = dir.resolve("1.jsonl")
        var ref = run.copy(profile = "multimedia-reference")
        ref = trace.append(file, ref, event("TX", "rhmi_triggerEvent", requestId = 2, fields = target))
        ref = trace.append(file, ref, event("LOCAL", "rhmi_triggerEvent", requestId = 2, outcome = "SENT"))
        ref = trace.append(file, ref, event("RX", "ServiceException", inReplyTo = 2))
        ref = trace.append(file, ref, event("LOCAL", "ACTION_ACCEPTED", fields = target))
        assertEquals("HU_EXCEPTION", ref.analysis?.interaction?.focusReply)
        assertNull(ref.analysis?.interaction?.actionId)
        ref = trace.append(file, ref, event("LOCAL", "SESSION_END"))
        val late = event("RX", "_result_rhmi_triggerEvent", inReplyTo = 2)
        assertEquals(ref, trace.append(file, ref, late))
        val next = FieldTrace().append(dir.resolve("2.jsonl"), run.copy(number = 2), late)
        assertNull(next.analysis?.interaction?.focusReply)
    }

    @Test
    fun legacyAnalysisDoesNotInventAnInteraction() {
        val json = """{"lastStep":null,"missingReplies":[],"pendingReplies":[],
            "unconfirmedWrites":{},"unknownMessages":0,"decoderFaults":0}"""
        assertNull(DomainJson.json.decodeFromString<BasicFieldAnalysis>(json).interaction)
    }

    @Test
    fun includesAmStepsFromLocalOutcomes(@TempDir dir: File) = runBlocking {
        val journal = FieldJournal(dir)
        val recorder = withTimeout(2_000) {
            journal.begin(
                MenuLaunch.F20,
                BasicRhmiCatalog.profileAmOnly(),
                lab.idrive.protocol.etch.AmAppSpec.BASIC,
                phone = true,
            )
        }
        recorder.trace(BasicFieldEvent(2, "LOCAL", "am_create", mapOf("outcome" to "OK"), requestId = 1, elapsedMs = 9))
        recorder.finish(reason = "MENU_ENDED")
        val exported = withTimeout(2_000) { journal.report(1).runs.single() }
        assertEquals("PHONE", exported.launchSource)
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