package lab.idrive.basic

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lab.idrive.domain.BasicFieldReport
import lab.idrive.domain.DomainJson
import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuStep
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.withEvent
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.RhmiResourceType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class FieldJournalTest {
    @Test
    fun sendOnlySelectedRunWithLatestCommentAndRetryAfterNetworkFailure(
        @TempDir dir: File,
    ) = runBlocking {
        val worker = CoroutineScope(Job())
        try {
            withTimeout(5_000) {
                val journal = FieldJournal(dir, worker)
                val profile = BasicRhmiCatalog.profileAmOnly()
                journal.begin(MenuLaunch.F20, profile, AmAppSpec.BASIC).finish()
                journal.begin(MenuLaunch.NORMAL, profile, AmAppSpec.BASIC)
                journal.comment(2, "other private note")
                journal.comment(1, "gelber Kreis")
                journal.observe(1, HuObservation.SPINNER, true)
                val paths = mutableSetOf<String>()
                val failed = runCatching {
                    journal.sendRun(1) { path, _ ->
                        paths.add(path)
                        error("offline")
                    }
                }
                assertTrue(failed.isFailure)
                val note = "Gelber Kreis\nHU schaltet ab – nach dem Tipp."
                journal.comment(1, note)
                journal.sendRun(1) { path, json ->
                    assertTrue(path.startsWith("idrive-lab/inbox/basic-menu/run-") && path.endsWith(".json"))
                    assertTrue(paths.add(path))
                    val sent = DomainJson.json.decodeFromString<BasicFieldReport>(json)
                    assertNotNull(sent.exportedAtMs)
                    assertEquals(note, sent.runs.single().comment)
                    assertEquals(1L, sent.runs.single().number)
                    assertEquals(true, sent.runs.single().observations["SPINNER"])
                    assertFalse("private" in json || "sasTrace" in json || "password" in json || "server" in json)
                }
                val restored = FieldJournal(dir, worker).report()
                assertEquals(listOf(note, "other private note"), restored.runs.map { it.comment })
                journal.comment(2, "x".repeat(FIELD_COMMENT_LIMIT + 4))
                assertEquals(FIELD_COMMENT_LIMIT, journal.report().runs.last().comment.length)
                val missing = runCatching {
                    journal.sendRun(3) { _, _ -> error("missing run must never be uploaded") }
                }
                assertTrue(missing.exceptionOrNull() is NoSuchElementException)
            }
        } finally {
            worker.cancel()
        }
    }

    @Test
    fun exportSealsOpenRunWithSnapshotReason(
        @TempDir dir: File,
    ) = runBlocking {
        val worker = CoroutineScope(Job())
        try {
            withTimeout(5_000) {
                val journal = FieldJournal(dir, worker)
                journal.begin(MenuLaunch.F20, BasicRhmiCatalog.profileAmOnly(), AmAppSpec.BASIC, phone = true)
                journal.sendRun(1) { _, json ->
                    val sent = DomainJson.json.decodeFromString<BasicFieldReport>(json).runs.single()
                    assertEquals("EXPORT_SNAPSHOT", sent.endReason)
                    assertNotNull(sent.endedAtMs)
                }
            }
        } finally {
            worker.cancel()
        }
    }

    @Test
    fun historySurvivesReconnectAndRestartWithoutPayloads(
        @TempDir dir: File,
    ) = runBlocking {
        val worker = CoroutineScope(Job())
        try {
            withTimeout(5_000) {
                val journal = FieldJournal(dir, worker)
                val profile = RhmiMenuProfile(
                    BasicRhmiCatalog.PROFILE_MINIMAL,
                    "Minimal",
                    "1",
                    RhmiMenuMode.RHMI_MINIMAL,
                    resources = mapOf(RhmiResourceType.DESCRIPTION to "private XML".encodeToByteArray()),
                    sha256Hex = mapOf(RhmiResourceType.DESCRIPTION to "digest"),
                )
                val first = journal.begin(MenuLaunch.F20, profile, AmAppSpec.BASIC)
                var menu = HuMenuState()
                val events = listOf(
                    HuMenuEvent.Outgoing(1, MenuStep.CREATE),
                    HuMenuEvent.Handle(2, 7),
                    HuMenuEvent.Registered(3),
                    HuMenuEvent.RhmiStarted(4),
                    HuMenuEvent.RhmiMeasurement(5, "rhmi_checkResource", 12, "MISS", RhmiResourceType.DESCRIPTION),
                    HuMenuEvent.RhmiMeasurement(6, "rhmi_setResource", 56, "HU_EXCEPTION", RhmiResourceType.DESCRIPTION),
                    HuMenuEvent.RhmiFailed(7, "setResource failed."),
                    HuMenuEvent.Pressed(8, "private details"),
                    HuMenuEvent.Closed(9),
                )
                for (event in events) {
                    menu = menu.withEvent(event)
                    first.record(event, menu)
                }
                journal.observe(1, HuObservation.ENTRY_VISIBLE, true)
                journal.begin(MenuLaunch.SIMULATOR, profile, AmAppSpec.BASIC)
                first.finish()
                journal.observe(1, HuObservation.VIEW_OPENED, false)
                journal.observe(1, HuObservation.SPINNER, true)
                journal.observe(1, HuObservation.SPINNER, null)
                val report = journal.report()
                val json = DomainJson.pretty.encodeToString(report)
                assertFalse("private" in json)
                assertEquals(report, DomainJson.json.decodeFromString<BasicFieldReport>(json))
                assertEquals(listOf("F20", "SIMULATOR"), report.runs.map { it.launch })
                val run = report.runs.first()
                assertEquals(mapOf("ENTRY_VISIBLE" to true, "VIEW_OPENED" to false), run.observations)
                assertEquals("FAILED", run.rhmiPhase)
                assertEquals(7, run.amHandle)
                assertEquals(1, run.presses)
                assertEquals(listOf("MISS", "HU_EXCEPTION"), run.steps.map { it.outcome })
                assertEquals(56L, run.steps.last().elapsedMs)
                assertEquals("DESCRIPTION", run.steps.last().resource)
                assertNotNull(run.endedAtMs)
                assertTrue(report.runs.last().steps.isEmpty())
                assertTrue(report.runs.last().observations.isEmpty())
                val restored = FieldJournal(dir, worker)
                assertEquals(report, restored.report())
                restored.begin(MenuLaunch.F20, BasicRhmiCatalog.profileAmOnly(), AmAppSpec.BASIC)
                assertEquals(3L, restored.report().runs.last().number)
            }
        } finally {
            worker.cancel()
        }
    }

    @Test
    fun lateHuErrorSurvivesCloseWithoutReplacingReadyOrIncludingRawDetails(
        @TempDir dir: File,
    ) = runBlocking {
        val worker = CoroutineScope(Job())
        try {
            val journal = FieldJournal(dir, worker)
            val profile = BasicRhmiCatalog.profileAmOnly()
            val recorder = journal.begin(MenuLaunch.F20, profile, AmAppSpec.BASIC)
            var state = HuMenuState()
            for (event in listOf(
                HuMenuEvent.Registered(1),
                HuMenuEvent.RhmiReady(2),
                HuMenuEvent.Incoming(3, "_result_rhmi_triggerEvent", "private", "focus failed"),
                HuMenuEvent.Closed(4),
            )) {
                state = state.withEvent(event)
                recorder.record(event, state)
            }
            recorder.finish()
            val run = withTimeout(5_000) { journal.report().runs.single() }
            assertEquals("READY", run.rhmiPhase)
            assertEquals("focus failed", run.errors.single().text)
            assertEquals("_result_rhmi_triggerEvent", run.errors.single().operation)
            assertFalse("private" in DomainJson.json.encodeToString(run))
        } finally {
            worker.cancel()
        }
    }

    @Test
    fun unreadableRecordDoesNotOverwriteHistoryOrReuseNumbers(
        @TempDir dir: File,
    ) = runBlocking {
        val worker = CoroutineScope(Job())
        try {
            dir.resolve("7.json").writeText("incomplete")
            val journal = FieldJournal(dir, worker)
            journal.begin(MenuLaunch.F20, BasicRhmiCatalog.profileAmOnly(), AmAppSpec.BASIC)
            val report = withTimeout(5_000) { journal.report() }
            assertEquals(8L, report.runs.single().number)
            assertTrue(journal.state.value.storageError)
            assertEquals("incomplete", dir.resolve("7.json").readText())
        } finally {
            worker.cancel()
        }
    }
}
