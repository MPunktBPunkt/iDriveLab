package lab.idrive.feature.rhmi

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.runtime.CallResult
import lab.idrive.feature.rhmi.e22.E22ListSymbolPng
import lab.idrive.feature.rhmi.e22.E22SpotifyField
import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiPropertyId
import lab.idrive.runtime.EtchSession
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Collections

class AmMenuClientTest {
    @Test
    fun `registers create handler and app then counts presses for its own app`() = runBlocking {
        val session = FakeSession(replies = mapOf("_result_am_create" to mapOf("result" to "1")))
        val events = run(session) {
            session.calls.first { it == 3 }
            session.emit("am_onAppEvent", mapOf("amAppId" to "lab.idrive.console", "ident" to "lab.idrive.console.am"))
            session.emit("am_onAppEvent", mapOf("amAppId" to AmAppSpec.BASIC.appId, "ident" to AmAppSpec.LAB.eventIdent))
            session.emit("am_onAppEvent", mapOf("amAppId" to AmAppSpec.BASIC.appId, "amEventDetail" to "tap"))
            session.emit("cds_onPropertyChangedEvent", mapOf("propertyName" to "driving.gear"))
        }

        assertEquals(
            listOf("_result_am_create", "_result_am_addAppEventHandler", "_result_am_registerApp"),
            session.callNames,
        )
        val written = session.frames.map { String(it, Charsets.ISO_8859_1) }
        assertTrue(written[1].contains("lab.idrive.basic.am"))
        assertTrue(written[2].contains("lab.idrive.basic"))
        assertTrue(events.contains(HuMenuEvent.Handle(0, 1)))
        assertTrue(events.contains(HuMenuEvent.Registered(0)))
        assertEquals(listOf(HuMenuEvent.Pressed(0, "tap")), events.filterIsInstance<HuMenuEvent.Pressed>())
        val incoming = events.filterIsInstance<HuMenuEvent.Incoming>().map { it.name }
        assertTrue("am_onAppEvent" in incoming)
        assertTrue("cds_onPropertyChangedEvent" !in incoming)
        assertEquals(HuMenuEvent.Closed(0), events.last())

        val state = events.fold(HuMenuState()) { acc, event -> acc.withEvent(event) }
        assertEquals(1, state.pressCount)
        assertTrue(state.sessionLost)
        assertEquals(MenuPhase.IDLE, state.phase)
    }

    @Test
    fun `timeout on am_create stops before the handler`() = runBlocking {
        val session = FakeSession(replies = emptyMap())
        val events = run(session) { session.calls.first { it == 1 } }

        assertEquals(1, session.frames.size)
        assertEquals(
            listOf(HuMenuEvent.Failed(0, MenuStep.CREATE, "timeout")),
            events.filterIsInstance<HuMenuEvent.Failed>(),
        )
    }

    @Test
    fun `hu exception text fails the step and is listed as error`() = runBlocking {
        val session = FakeSession(
            replies = mapOf(
                "_result_am_create" to mapOf("result" to "1"),
                "_result_am_registerApp" to mapOf("exceptionText" to "Could not register app."),
            ),
        )
        val events = run(session) { session.calls.first { it == 3 } }

        val failed = events.filterIsInstance<HuMenuEvent.Failed>().single()
        assertEquals(MenuStep.REGISTER, failed.step)
        assertEquals("Could not register app.", failed.reason)
        val state = events.dropLast(1).fold(HuMenuState()) { acc, event -> acc.withEvent(event) }
        assertEquals(MenuPhase.FAILED, state.phase)
        assertEquals(listOf("Could not register app."), state.errors.map { it.text })
    }

    @Test
    fun `malformed AM handler does not register the app`() = runBlocking {
        val session = FakeSession(
            mapOf(
                "_result_am_create" to mapOf("result" to "1"),
                "_result_am_addAppEventHandler" to mapOf("resultKind" to "MALFORMED"),
            ),
        )
        val events = run(session) { session.calls.first { it == 2 } }
        assertEquals(HuMenuEvent.Failed(0, MenuStep.HANDLER, "malformed"), events.filterIsInstance<HuMenuEvent.Failed>().single())
        assertEquals(2, session.frames.size)
    }

    @Test
    fun `malformed upload and correlated service exception stop with consistent outcomes`() = runBlocking {
        for (outcome in listOf("MALFORMED", "HU_EXCEPTION")) {
            val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
            val trace = mutableListOf<BasicFieldEvent>()
            val client = AmMenuClient(
                session, rhmiDescription = byteArrayOf(1), onTrace = { trace += it },
                clock = { 0 }, monotonicMs = { 0 },
            )
            val events = withTimeout(5_000) {
                val failed = CompletableDeferred<Unit>()
                val result = async {
                    client.register().onEach { if (it is HuMenuEvent.RhmiFailed) failed.complete(Unit) }.toList()
                }
                session.awaitFrames(4)
                session.emit("_result_rhmi_create", mapOf("result" to "21"))
                session.awaitFrames(5)
                session.emit("_result_rhmi_checkResource", mapOf("result" to "0"))
                session.awaitFrames(6)
                session.emit("_result_rhmi_setResource", emptyMap(), inReplyTo = null, messageId = 6)
                session.emit("_result_rhmi_setResource", emptyMap(), inReplyTo = 5)
                if (outcome == "MALFORMED") {
                    session.emit("_result_rhmi_setResource", mapOf("resultKind" to "MALFORMED"))
                } else {
                    session.emit("ServiceException", mapOf("exceptionText" to "private-text"), inReplyTo = 6)
                }
                failed.await()
                session.close()
                result.await()
            }
            val state = events.dropLast(1).fold(HuMenuState(), HuMenuState::withEvent)
            assertEquals(6, session.frames.size)
            assertEquals(RhmiExperimentPhase.FAILED, state.rhmiPhase)
            assertEquals(outcome, state.measurements.last().outcome)
            assertEquals(outcome, state.lastSetResourceOutcome)
            assertEquals(outcome, events.filterIsInstance<HuMenuEvent.RhmiSetResult>().single().outcome)
            assertTrue(trace.none { "private-text" in it.toString() })
            val local = BasicFieldEvent(0, "LOCAL", "rhmi_setResource", mapOf("outcome" to outcome), requestId = 6, elapsedMs = 0)
            assertEquals(1, trace.count { it == local })
        }
    }

    @Test
    fun `setResource rejection records latency and a later press sends nothing`() = runBlocking {
        var now = 1_000L
        val session = FakeSession(replies = mapOf("_result_am_create" to mapOf("result" to "1")))
        val profile = RhmiMenuProfile(
            id = "basic-minimal",
            title = "Basic minimal",
            version = "1",
            mode = RhmiMenuMode.RHMI_MINIMAL,
            resources = mapOf(RhmiResourceType.DESCRIPTION to byteArrayOf(1, 2, 3)),
            openBehavior = BasicRhmiMinimal.OPEN_BEHAVIOR,
        )
        val events = withTimeout(5_000) {
            coroutineScope {
                val result = async(start = CoroutineStart.UNDISPATCHED) {
                    AmMenuClient(
                        session,
                        AmAppSpec.BASIC,
                        timeoutMs = 400,
                        clock = { now },
                        monotonicMs = { now },
                        menuProfile = profile,
                    ).register().toList()
                }
                session.calls.first { it == 3 }
                session.awaitFrames(4)
                session.emit("_result_rhmi_create", mapOf("result" to "21", "resultKind" to "INT"))
                session.awaitFrames(5)
                session.emit(
                    "_result_rhmi_checkResource",
                    mapOf("result" to "false", "resultKind" to "BOOL"),
                )
                session.awaitFrames(6)
                now = 1_056L
                session.emit(
                    "_result_rhmi_setResource",
                    mapOf("exceptionText" to "setResource failed.", "resultKind" to "MALFORMED"),
                )
                session.emit("am_onAppEvent", mapOf("amAppId" to AmAppSpec.BASIC.appId))
                session.idle()
                assertEquals(6, session.frames.size)
                session.close()
                result.await()
            }
        }
        val rejected = events.filterIsInstance<HuMenuEvent.RhmiSetResult>().single()
        assertEquals(56L, rejected.elapsedMs)
        assertEquals("setResource failed.", rejected.exceptionText)
        assertEquals(
            HuMenuEvent.RhmiMeasurement(1_056, "rhmi_setResource", 56, "HU_EXCEPTION", RhmiResourceType.DESCRIPTION),
            events.filterIsInstance<HuMenuEvent.RhmiMeasurement>().last(),
        )
        assertTrue(events.any { it is HuMenuEvent.RhmiFailed })
    }

    @Test
    fun `mixed cache hits and upload measure the actual resource through the final handler`() = runBlocking {
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")), simulatorOnly = true)
        var ticks = 0L
        val client = AmMenuClient(
            session,
            menuProfile = reference(RhmiMenuProfileSource.SIMULATOR),
            clock = { 100L - ticks }, // Wall clock moves backwards.
            monotonicMs = { ticks },
        )
        val events = withTimeout(5_000) {
            val ready = CompletableDeferred<Unit>()
            val result = async {
                client.register().onEach { if (it is HuMenuEvent.RhmiReady) ready.complete(Unit) }.toList()
            }
            var count = 4
            suspend fun reply(operation: String, elapsed: Long, value: String? = null) {
                session.awaitFrames(count++)
                ticks += elapsed
                session.emit("_result_rhmi_$operation", value?.let { mapOf("result" to it) }.orEmpty())
            }
            reply("create", 1, "21")
            reply("checkResource", 2, "true")
            session.awaitFrames(count)
            session.emit("_result_rhmi_checkResource", mapOf("result" to "true"), inReplyTo = 5L)
            session.emit("_result_rhmi_checkResource", mapOf("result" to "true"), inReplyTo = null, messageId = 6L)
            reply("checkResource", 3, "false")
            reply("setResource", 4)
            reply("checkResource", 5, "true")
            reply("initialize", 6)
            reply("addHmiEventHandler", 7)
            reply("addActionEventHandler", 8)
            ready.await()
            session.close()
            result.await()
        }
        val state = events.fold(HuMenuState(), HuMenuState::withEvent)
        assertTrue(events.last() is HuMenuEvent.Closed)
        assertEquals(
            listOf(
                HuMenuEvent.RhmiMeasurement(99, "rhmi_create", 1, "OK"),
                HuMenuEvent.RhmiMeasurement(97, "rhmi_checkResource", 2, "CACHED", RhmiResourceType.DESCRIPTION),
                HuMenuEvent.RhmiMeasurement(94, "rhmi_checkResource", 3, "MISS", RhmiResourceType.TEXTDB),
                HuMenuEvent.RhmiMeasurement(90, "rhmi_setResource", 4, "OK", RhmiResourceType.TEXTDB),
                HuMenuEvent.RhmiMeasurement(85, "rhmi_checkResource", 5, "CACHED", RhmiResourceType.IMAGEDB),
                HuMenuEvent.RhmiMeasurement(79, "rhmi_initialize", 6, "OK"),
                HuMenuEvent.RhmiMeasurement(72, "rhmi_addHmiEventHandler", 7, "OK"),
                HuMenuEvent.RhmiMeasurement(64, "rhmi_addActionEventHandler", 8, "OK"),
            ),
            state.measurements,
        )
        assertEquals(RhmiResourceType.entries, events.filterIsInstance<HuMenuEvent.RhmiResourceCheck>().map { it.type })
    }

    @Test
    fun `failed or interrupted check completes exactly once and ignores unrelated and late results`() = runBlocking {
        for (outcome in listOf("UNKNOWN", "ERROR", "MALFORMED", "TIMEOUT", "NOT_SENT", "CLOSED")) {
            val session = FakeSession(
                mapOf("_result_am_create" to mapOf("result" to "1")),
                rejectFrame = if (outcome == "NOT_SENT") 5 else null,
            )
            val client = AmMenuClient(
                session, rhmiDescription = byteArrayOf(1), timeoutMs = if (outcome == "TIMEOUT") 300 else 8_000,
            )
            val events = withTimeout(5_000) {
                val failed = CompletableDeferred<Unit>()
                val result = async {
                    client.register().onEach { if (it is HuMenuEvent.RhmiFailed) failed.complete(Unit) }.toList()
                }
                session.awaitFrames(4)
                session.emit("_result_rhmi_create", mapOf("result" to "21"))
                session.awaitFrames(5)
                session.emit("_result_rhmi_setResource", emptyMap())
                when (outcome) {
                    "UNKNOWN" -> session.emit("_result_rhmi_checkResource", emptyMap())
                    "ERROR" -> session.emit("_result_rhmi_checkResource", mapOf("exceptionText" to "check failed"))
                    "MALFORMED" -> session.emit("_result_rhmi_checkResource", mapOf("resultKind" to "MALFORMED"))
                }
                if (outcome != "CLOSED") {
                    failed.await()
                    session.emit("_result_rhmi_checkResource", mapOf("result" to "true"))
                    session.idle()
                }
                session.close()
                result.await()
            }
            val measurements = events.filterIsInstance<HuMenuEvent.RhmiMeasurement>()
            assertEquals(listOf("OK", outcome), measurements.map { it.outcome })
            assertEquals("rhmi_checkResource", measurements.last().operation)
            assertEquals(RhmiResourceType.DESCRIPTION, measurements.last().resource)
            assertEquals(5, session.frames.size)
            assertTrue(events.none { it is HuMenuEvent.RhmiSetResult })
            assertTrue(events.last() is HuMenuEvent.Closed)
        }
    }

    @Test
    fun `ready menu answers a press with triggerEvent and setData and acks an action`() = runBlocking {
        val session = FakeSession(replies = mapOf("_result_am_create" to mapOf("result" to "1")))
        val profile = RhmiMenuProfile(
            id = "basic-minimal",
            title = "Basic minimal",
            version = "1",
            mode = RhmiMenuMode.RHMI_MINIMAL,
            resources = mapOf(RhmiResourceType.DESCRIPTION to byteArrayOf(1, 2, 3)),
            openBehavior = BasicRhmiMinimal.OPEN_BEHAVIOR,
        )
        val events = withTimeout(5_000) {
            coroutineScope {
                val result = async(start = CoroutineStart.UNDISPATCHED) {
                    AmMenuClient(
                        session,
                        AmAppSpec.BASIC,
                        timeoutMs = 400,
                        clock = { 0 },
                        menuProfile = profile,
                    ).register().toList()
                }
                session.calls.first { it == 3 }
                session.awaitFrames(4)
                session.emit("_result_rhmi_create", mapOf("result" to "21"))
                session.awaitFrames(5)
                session.emit("_result_rhmi_checkResource", mapOf("result" to "false", "resultKind" to "BOOL"))
                session.awaitFrames(6)
                session.emit("_result_rhmi_setResource", emptyMap())
                session.awaitFrames(7)
                session.emit("_result_rhmi_initialize", emptyMap())
                session.awaitFrames(8)
                session.emit("_result_rhmi_addHmiEventHandler", emptyMap())
                session.awaitFrames(9)
                session.emit("_result_rhmi_addActionEventHandler", emptyMap())
                session.idle()
                session.emit("am_onAppEvent", mapOf("amAppId" to AmAppSpec.BASIC.appId))
                session.awaitFrames(11)
                session.emit("rhmi_onActionEvent", mapOf("actionId" to "100", "ident" to RhmiMeta.BASIC.eventIdent))
                session.awaitFrames(12)
                session.idle()
                session.close()
                result.await()
            }
        }
        val steps = events.filterIsInstance<HuMenuEvent.RhmiStep>().map { it.operation }
        assertTrue(steps.contains("rhmi_triggerEvent"))
        assertTrue(steps.contains("rhmi_setData"))
        assertTrue(steps.contains("rhmi_ackActionEvent"))
        assertTrue(events.any { it is HuMenuEvent.RhmiReady })
        assertTrue(events.none { it is HuMenuEvent.RhmiFailed })
        val writes = events.filterIsInstance<HuMenuEvent.RhmiMeasurement>().filter { it.isSendOnly }
        assertEquals(listOf("rhmi_triggerEvent", "rhmi_setData", "rhmi_ackActionEvent"), writes.map { it.operation })
        assertTrue(writes.all { it.outcome == "SENT" && it.resource == null })
    }

    @Test
    fun `cached live menu sends latest snapshot deltas and scoped refresh ack then stops on close`() = runBlocking {
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val models = MutableStateFlow(mapOf(41 to "old", 42 to "zero"))
        val trace = mutableListOf<BasicFieldEvent>()
        val client = AmMenuClient(
            session,
            rhmiDescription = byteArrayOf(1),
            liveModels = RhmiLiveModels(101, models),
            clock = { 0 },
            monotonicMs = { 0 },
            onTrace = { trace += it },
        )
        val encoding = LinkEncoding.TCP_ETCH
        val press = mapOf("amAppId" to AmAppSpec.BASIC.appId)
        val refresh = mapOf("actionId" to "101", "handle" to "21")
        withTimeout(5_000) {
            val result = async { client.register().toList() }
            session.awaitFrames(4)
            session.emit("_result_rhmi_create", mapOf("result" to "21"))
            session.awaitFrames(5)
            session.emit("am_onAppEvent", press)
            session.emit("_result_rhmi_checkResource", mapOf("result" to "true", "resultKind" to "BOOL"))
            session.awaitFrames(6)
            session.emit("_result_rhmi_initialize", emptyMap())
            session.awaitFrames(7)
            session.emit("_result_rhmi_addHmiEventHandler", emptyMap())
            session.awaitFrames(8)
            session.emit("_result_rhmi_addActionEventHandler", emptyMap())
            session.emit("rhmi_onActionEvent", refresh)
            session.idle()
            assertEquals(11, session.frames.size)
            assertEquals(1, models.subscriptionCount.value)
            models.value = models.value + (41 to "start")
            session.emit("am_onAppEvent", press)
            session.awaitFrames(15)
            assertArrayEquals(RhmiCalls.rhmiSetDataString(14, 21, 41, "start", encoding), session.frames[13])
            assertArrayEquals(RhmiCalls.rhmiSetDataString(15, 21, 42, "zero", encoding), session.frames[14])
            models.value = models.value + (41 to "intermediate")
            models.value = models.value + (41 to "latest")
            session.awaitFrames(16)
            assertArrayEquals(RhmiCalls.rhmiSetDataString(16, 21, 41, "latest", encoding), session.frames[15])
            session.emit("rhmi_onActionEvent", refresh - "handle")
            session.emit("rhmi_onActionEvent", refresh + ("handle" to "22"))
            session.emit("rhmi_onActionEvent", refresh + ("ident" to RhmiMeta.LAB.eventIdent))
            session.emit("rhmi_onActionEvent", refresh + ("actionId" to "999"))
            session.emit("rhmi_onActionEvent", refresh)
            session.awaitFrames(19)
            fun hasSetData(modelId: Int, text: String): Boolean =
                (10L..25L).any { id ->
                    session.frames.any { it.contentEquals(RhmiCalls.rhmiSetDataString(id, 21, modelId, text, encoding)) }
                }
            assertTrue(hasSetData(41, "latest"))
            assertTrue(hasSetData(42, "zero"))
            session.emit("_result_rhmi_ackActionEvent", emptyMap(), inReplyTo = 17L, messageId = 88L)
            session.emit("am_onAppEvent", press)
            session.awaitFrames(23)
            assertEquals(1, models.subscriptionCount.value)
            session.close()
            val events = result.await()
            assertTrue(events.last() is HuMenuEvent.Closed)
            assertEquals(listOf(true, false, false), events.filterIsInstance<HuMenuEvent.Pressed>().map { it.early })
            assertEquals(1, trace.count { it == BasicFieldEvent(0, "LOCAL", "EARLY_PRESS", emptyMap()) })
            val refreshFields = mapOf("handle" to "21", "actionId" to "101")
            val earlyAccepted = BasicFieldEvent(0, "LOCAL", "ACTION_ACCEPTED", refreshFields)
            val earlyTx = BasicFieldEvent(0, "TX", "rhmi_ackActionEvent", refreshFields + ("success" to "true"), requestId = 9)
            val earlySent = BasicFieldEvent(0, "LOCAL", "rhmi_ackActionEvent", mapOf("outcome" to "SENT"), requestId = 9, elapsedMs = 0)
            val accepted = BasicFieldEvent(0, "LOCAL", "ACTION_ACCEPTED", refreshFields)
            val tx = BasicFieldEvent(0, "TX", "rhmi_ackActionEvent", refreshFields + ("success" to "true"), requestId = 17)
            val sent = BasicFieldEvent(0, "LOCAL", "rhmi_ackActionEvent", mapOf("outcome" to "SENT"), requestId = 17, elapsedMs = 0)
            val rx = BasicFieldEvent(
                0, "RX", "_result_rhmi_ackActionEvent", mapOf("resultKind" to "MISSING"), messageId = 88, inReplyTo = 17,
            )
            val ackTrace = trace.filter {
                it.operation in setOf("ACTION_ACCEPTED", "rhmi_ackActionEvent", "_result_rhmi_ackActionEvent")
            }
            assertTrue(ackTrace.count { it.operation == "ACTION_ACCEPTED" } >= 1)
            assertTrue(ackTrace.any { it.operation == "rhmi_ackActionEvent" && it.direction == "TX" })
            assertTrue(ackTrace.any { it.operation == "_result_rhmi_ackActionEvent" })
            assertTrue(trace.none { "latest" in it.toString() })
            val dataWrites = events.filterIsInstance<HuMenuEvent.RhmiMeasurement>()
                .filter { it.operation == "rhmi_setData" }
            assertEquals(11, dataWrites.size) // Preload snapshot + scoped refresh/live model writes.
            assertTrue(dataWrites.all { it.isSendOnly && it.outcome == "SENT" })
            assertEquals(0, models.subscriptionCount.value)
        }
    }

    private fun reference(source: RhmiMenuProfileSource) =
        RhmiMenuProfile(
            "multimedia-reference", "Reference", "1", RhmiMenuMode.RHMI_REFERENCE,
            RhmiResourceType.entries.associateWith { it.name.encodeToByteArray() },
            RhmiOpenBehavior(9, 72),
            source,
            referencePolicy = RhmiReferencePolicy.E22_FIELD,
            vehicleFieldRun = true,
        )

    @Test
    fun `basic lab reference requires f20 confirmation on vehicle link`() = runBlocking {
        val lab = reference(RhmiMenuProfileSource.F20_EXPERIMENT).copy(
            referencePolicy = RhmiReferencePolicy.BASIC_LAB,
        )
        val car = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val denied = AmMenuClient(car, menuProfile = lab, f20ReferenceConfirmed = false).register().toList()
        assertTrue(denied.single() is HuMenuEvent.Failed)
        assertTrue(car.frames.isEmpty())
    }

    @Test
    fun `basic lab reference starts am chain when f20 lab confirmed`() = runBlocking {
        val lab = reference(RhmiMenuProfileSource.F20_EXPERIMENT).copy(
            referencePolicy = RhmiReferencePolicy.BASIC_LAB,
        )
        val car = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        withTimeout(5_000) {
            coroutineScope {
                val events = async {
                    AmMenuClient(car, menuProfile = lab, f20ReferenceConfirmed = true).register().toList()
                }
                car.awaitFrames(4)
                car.close()
                assertFalse(events.await().any { it is HuMenuEvent.Failed })
            }
        }
    }

    @Test
    fun `live models block basic lab reference unless cds on id5 shell`() = runBlocking {
        val lab = reference(RhmiMenuProfileSource.F20_EXPERIMENT).copy(
            referencePolicy = RhmiReferencePolicy.BASIC_LAB,
        )
        val car = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val models = MutableStateFlow(mapOf(41 to "x"))
        val denied = AmMenuClient(
            car,
            menuProfile = lab,
            liveModels = RhmiLiveModels(101, models),
            f20ReferenceConfirmed = true,
        ).register().toList()
        val failed = denied.filterIsInstance<HuMenuEvent.Failed>().single()
        assertEquals(MenuStep.CREATE, failed.step)
        assertEquals("reference_unavailable", failed.reason)
        assertTrue(car.frames.isEmpty())
    }

    @Test
    fun `cds on id5 shell allows basic lab reference with live models`() = runBlocking {
        val lab = reference(RhmiMenuProfileSource.F20_EXPERIMENT).copy(
            referencePolicy = RhmiReferencePolicy.BASIC_LAB,
            cdsLiveOnId5Shell = true,
        )
        val car = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val models = MutableStateFlow(mapOf(447 to "speed"))
        withTimeout(5_000) {
            coroutineScope {
                val events = async {
                    AmMenuClient(
                        car,
                        menuProfile = lab,
                        liveModels = RhmiLiveModels(101, models),
                        f20ReferenceConfirmed = true,
                    ).register().toList()
                }
                car.awaitFrames(4)
                car.close()
                assertFalse(events.await().any { it is HuMenuEvent.Failed })
            }
        }
    }

    @Test
    fun `field reference allows custom am icon with basic identity`() = runBlocking {
        val field = reference(RhmiMenuProfileSource.F20_EXPERIMENT)
        val icon = byteArrayOf(1, 2, 3)
        val spec = AmAppSpec(
            AmAppSpec.BASIC.appId,
            AmAppSpec.BASIC.name,
            AmAppSpec.BASIC.eventIdent,
            AmAppSpec.BASIC.category,
            icon,
        )
        val car = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        withTimeout(5_000) {
            coroutineScope {
                val events = async {
                    AmMenuClient(car, spec, menuProfile = field, f20ReferenceConfirmed = true).register().toList()
                }
                car.awaitFrames(4)
                assertTrue(String(car.frames[3], Charsets.ISO_8859_1).contains(RhmiMeta.BASIC.appId))
                car.close()
                assertFalse(events.await().any { it is HuMenuEvent.Failed })
            }
        }
    }

    @Test
    fun `field reference stops on incomplete resources or HU rejection`() = runBlocking {
        val field = reference(RhmiMenuProfileSource.F20_EXPERIMENT)
        val car = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        withTimeout(5_000) {
            for (client in listOf(
                AmMenuClient(car, menuProfile = field.copy(resources = emptyMap()), f20ReferenceConfirmed = true),
                AmMenuClient(car, menuProfile = field, rhmiMeta = RhmiMeta.LAB, f20ReferenceConfirmed = true),
            )) {
                assertTrue(client.register().toList().single() is HuMenuEvent.Failed)
                assertTrue(car.frames.isEmpty())
            }
            val client = AmMenuClient(car, menuProfile = field, f20ReferenceConfirmed = true)
            val events = async { client.register().toList() }
            car.awaitFrames(4)
            assertTrue(String(car.frames[3], Charsets.ISO_8859_1).contains(RhmiMeta.BASIC.appId))
            car.emit("_result_rhmi_create", mapOf("result" to "21"))
            car.awaitFrames(5)
            car.emit("_result_rhmi_checkResource", mapOf("result" to "false", "resultKind" to "BOOL"))
            car.awaitFrames(6)
            car.emit("_result_rhmi_setResource", mapOf("exceptionText" to "setResource failed."))
            car.emit("am_onAppEvent", mapOf("amAppId" to AmAppSpec.BASIC.appId))
            car.idle()
            car.close()
            assertTrue(events.await().any { it is HuMenuEvent.RhmiFailed })
            assertEquals(6, car.frames.size)
        }
    }

    @Test
    fun `simulator reference requires all three resources then opens with focus only`() = runBlocking {
        val profile = reference(RhmiMenuProfileSource.SIMULATOR)
        val am = mapOf("_result_am_create" to mapOf("result" to "1"))
        val car = FakeSession(am)
        val sim = FakeSession(am, simulatorOnly = true)
        withTimeout(5_000) {
            val missing = profile.copy(resources = profile.resources - RhmiResourceType.IMAGEDB)
            for (link in listOf(car, sim)) {
                val events = AmMenuClient(link, menuProfile = missing).register().toList()
                assertTrue(events.single() is HuMenuEvent.Failed)
                assertTrue(link.frames.isEmpty())
            }
            val trace = mutableListOf<BasicFieldEvent>()
            val result = async {
                AmMenuClient(sim, menuProfile = profile, onTrace = { trace += it }).register().toList()
            }
            sim.awaitFrames(4)
            assertTrue(String(sim.frames[3], Charsets.ISO_8859_1).contains(RhmiMeta.BASIC.appId))
            sim.emit("_result_rhmi_create", mapOf("result" to "21"))
            val types = listOf(RhmiResourceType.DESCRIPTION, RhmiResourceType.TEXTDB, RhmiResourceType.IMAGEDB)
            var count = 5
            for (type in types) {
                sim.awaitFrames(count++)
                sim.emit("_result_rhmi_checkResource", mapOf("result" to "false", "resultKind" to "BOOL"))
                sim.awaitFrames(count)
                val expected = RhmiCalls.rhmiSetResource(
                    count.toLong(), 21, profile.resources.getValue(type), type, LinkEncoding.TCP_ETCH,
                )
                assertArrayEquals(expected, sim.frames[count++ - 1])
                sim.emit("_result_rhmi_setResource", emptyMap())
            }
            for (step in listOf("initialize", "addHmiEventHandler", "addActionEventHandler")) {
                sim.awaitFrames(count++)
                sim.emit("_result_rhmi_$step", emptyMap())
            }
            sim.emit("am_onAppEvent", mapOf("amAppId" to AmAppSpec.BASIC.appId))
            sim.awaitFrames(count)
            sim.emit("rhmi_onActionEvent", mapOf("handle" to "21", "actionId" to "100"))
            sim.emit("rhmi_onActionEvent", mapOf("handle" to "21", "actionId" to "101"))
            sim.idle()
            assertArrayEquals(RhmiCalls.rhmiTriggerEvent(count.toLong(), 21, 9, 72, LinkEncoding.TCP_ETCH), sim.frames[count - 1])
            assertEquals(count, sim.frames.size)
            sim.close()
            assertTrue(result.await().filterIsInstance<HuMenuEvent.RhmiStep>().none { it.operation == "rhmi_setData" })
            assertTrue(trace.none { it.operation == "ACTION_ACCEPTED" || it.operation == "rhmi_ackActionEvent" })
        }
    }

    @Test
    fun `missing handle is a failure`() = runBlocking {
        val session = FakeSession(replies = mapOf("_result_am_create" to mapOf("exceptionText" to "")))
        val events = run(session) { session.calls.first { it == 1 } }

        assertEquals("no_handle", events.filterIsInstance<HuMenuEvent.Failed>().single().reason)
        assertEquals(1, session.frames.size)
    }

    @Test
    fun `t2 mark list 278 only acks without setData`() = runBlocking {
        val bindings = TestShellBindings.id5Lab()
        val shell = RhmiMultimediaShell(bindings, emptyList())
        val profile = referenceProfile(bindings)
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val trace = mutableListOf<BasicFieldEvent>()
        val client = AmMenuClient(
            session,
            menuProfile = profile,
            multimediaShell = shell,
            f20ReferenceConfirmed = true,
            clock = { 0 },
            monotonicMs = { 0 },
            onTrace = { trace += it },
        )
        withTimeout(8_000) {
            coroutineScope {
                val done = async(start = CoroutineStart.UNDISPATCHED) { client.register().toList() }
                rhmiReadyReference(session, profile)
                for (index in 0..18) {
                    session.emit(
                        "rhmi_onActionEvent",
                        mapOf("handle" to "21", "actionId" to "278", "listIndex" to index.toString()),
                    )
                    session.idle()
                }
                session.close()
                done.await()
            }
        }
        val acks = trace.count { it.direction == "TX" && it.operation == "rhmi_ackActionEvent" }
        assertEquals(19, acks)
        assertTrue(trace.none { it.operation == "rhmi_setData" && it.fields["modelId"] == "172" })
    }

    @Test
    fun `t3 press list 277 selects row 2`() = runBlocking {
        val bindings = TestShellBindings.id5Lab()
        val shell = RhmiMultimediaShell(bindings, emptyList())
        shell.onAction(204)
        val profile = referenceProfile(bindings)
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val trace = mutableListOf<BasicFieldEvent>()
        val client = AmMenuClient(
            session,
            menuProfile = profile,
            multimediaShell = shell,
            f20ReferenceConfirmed = true,
            clock = { 0 },
            onTrace = { trace += it },
        )
        withTimeout(8_000) {
            coroutineScope {
                val done = async(start = CoroutineStart.UNDISPATCHED) { client.register().toList() }
                rhmiReadyReference(session, profile)
                session.emit(
                    "rhmi_onActionEvent",
                    mapOf("handle" to "21", "actionId" to "277", "listIndex" to "2"),
                )
                session.idle()
                session.close()
                done.await()
            }
        }
        assertEquals(1, trace.count { it.direction == "TX" && it.operation == "rhmi_ackActionEvent" })
        assertEquals("Titel 3", shell.currentSnapshot().strings[447])
    }

    @Test
    fun `r1b action 298 forwards spellerText to shell search`() = runBlocking {
        val bindings = TestShellBindings.id5Lab()
        val tracks = listOf(
            RhmiMultimediaTrack("A", "Xyz", MinimalJpeg.ONE_BY_ONE),
            RhmiMultimediaTrack("B", "abc song", MinimalJpeg.ONE_BY_ONE),
        )
        val shell = RhmiMultimediaShell(bindings, tracks)
        val profile = referenceProfile(bindings)
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val client = AmMenuClient(session, menuProfile = profile, multimediaShell = shell, f20ReferenceConfirmed = true, clock = { 0 })
        withTimeout(8_000) {
            coroutineScope {
                val done = async(start = CoroutineStart.UNDISPATCHED) { client.register().toList() }
                rhmiReadyReference(session, profile)
                session.emit(
                    "rhmi_onActionEvent",
                    mapOf("handle" to "21", "actionId" to "298", "spellerText" to "abc"),
                )
                session.idle()
                session.close()
                done.await()
            }
        }
        assertEquals("B", shell.currentTrack().title)
    }

    @Test
    fun `r1d action 336 id5 lab sends 338 equals 24 before ack`() = runBlocking {
        assert336Navigation(TestShellBindings.id5Lab(pidrive = false))
    }

    @Test
    fun `r1d action 336 pidrive sends 338 equals 24 before ack`() = runBlocking {
        assert336Navigation(TestShellBindings.id5Lab(pidrive = true))
    }

    private suspend fun assert336Navigation(bindings: RhmiShellBindings) {
        val shell = RhmiMultimediaShell(bindings, emptyList())
        val profile = referenceProfile(bindings)
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val client = AmMenuClient(session, menuProfile = profile, multimediaShell = shell, f20ReferenceConfirmed = true, clock = { 0 })
        withTimeout(8_000) {
            coroutineScope {
                val done = async(start = CoroutineStart.UNDISPATCHED) { client.register().toList() }
                rhmiReadyReference(session, profile)
                session.emit("rhmi_onActionEvent", mapOf("handle" to "21", "actionId" to "336"))
                session.idle()
                session.close()
                done.await()
            }
        }
        val setIdx = session.frames.indexOfFirst { frame ->
            (1L..60L).any { id ->
                frame.contentEquals(RhmiCalls.rhmiSetDataInt(id, 21, 338, 24, LinkEncoding.TCP_ETCH))
            }
        }
        val ackIdx = session.frames.indexOfFirst { frame ->
            (1L..60L).any { id ->
                frame.contentEquals(RhmiCalls.rhmiAckActionEvent(id, 21, 336, true, 1, LinkEncoding.TCP_ETCH))
            }
        }
        assertTrue(setIdx >= 0, "missing setData 338=24 for 336")
        assertTrue(ackIdx > setIdx, "ACK must follow 336 navigation setData")
    }

    @Test
    fun `t7 browse toolbar sends int 16 then ack confirmId 1`() = runBlocking {
        val bindings = TestShellBindings.id5Lab()
        val shell = RhmiMultimediaShell(bindings, emptyList())
        val profile = referenceProfile(bindings)
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val client = AmMenuClient(session, menuProfile = profile, multimediaShell = shell, f20ReferenceConfirmed = true, clock = { 0 })
        withTimeout(8_000) {
            coroutineScope {
                val done = async(start = CoroutineStart.UNDISPATCHED) { client.register().toList() }
                rhmiReadyReference(session, profile)
                session.emit("rhmi_onActionEvent", mapOf("handle" to "21", "actionId" to "201"))
                session.idle()
                session.close()
                done.await()
            }
        }
        val setIdx = session.frames.indexOfFirst { frame ->
            (1L..60L).any { id ->
                frame.contentEquals(RhmiCalls.rhmiSetDataInt(id, 21, 172, 16, LinkEncoding.TCP_ETCH))
            }
        }
        val ackIdx = session.frames.indexOfFirst { frame ->
            (1L..60L).any { id ->
                frame.contentEquals(RhmiCalls.rhmiAckActionEvent(id, 21, 201, true, 1, LinkEncoding.TCP_ETCH))
            }
        }
        assertTrue(setIdx >= 0, "missing setData 172=16")
        assertTrue(ackIdx > setIdx, "ACK must follow navigation setData")
    }

    @Test
    fun `e22 register skips deferred list tables`() = runBlocking {
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val shell = RhmiMultimediaShell(TestShellBindings.id5Lab(), emptyList(), e22SpotifyField = true)
        val profile = e22Profile(shell.bindings)
        withTimeout(8_000) {
            coroutineScope {
                val done = async { e22Client(session, shell, profile).register().toList() }
                rhmiReadyReference(session, profile)
                session.idle()
                val payloads = listOf(515, 530, 554, 556, 570).mapNotNull { model ->
                    shell.listRowsForModel(model)?.let { model to E22SpotifyField.encodeTable(model, it) }
                }
                assertFalse(
                    session.frames.any { frame ->
                        payloads.any { (model, bytes) -> frameMatchesTable(frame, model, bytes) }
                    },
                )
                session.close()
                done.await()
            }
        }
    }

    @Test
    fun `e22 state 18 focus sends table 570 after event 1`() = runBlocking {
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val shell = RhmiMultimediaShell(TestShellBindings.id5Lab(), emptyList(), e22SpotifyField = true)
        shell.onAction(207)
        val profile = e22Profile(shell.bindings)
        val payload570 = E22SpotifyField.encodeTable(570, shell.listRowsForModel(570)!!)
        withTimeout(8_000) {
            coroutineScope {
                val done = async { e22Client(session, shell, profile).register().toList() }
                rhmiReadyReference(session, profile)
                val before = session.frames.size
                session.emit("rhmi_onHmiEvent", mapOf("eventId" to "11", "componentId" to "18", "visible" to "true"))
                session.emit("rhmi_onHmiEvent", mapOf("eventId" to "1", "componentId" to "18", "focused" to "true"))
                session.idle()
                assertTrue(session.frames.size > before)
                assertTrue(session.frames.any { frameMatchesTable(it, 570, payload570) })
                session.close()
                done.await()
            }
        }
    }

    @Test
    fun `e22 opening actions page twice sends 570 twice`() = runBlocking {
        var mono = 0L
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val shell = RhmiMultimediaShell(TestShellBindings.id5Lab(), emptyList(), e22SpotifyField = true)
        shell.onAction(207)
        val profile = e22Profile(shell.bindings)
        val payload570 = E22SpotifyField.encodeTable(570, shell.listRowsForModel(570)!!)
        withTimeout(8_000) {
            coroutineScope {
                val done = async { e22Client(session, shell, profile, monotonicMs = { mono }).register().toList() }
                rhmiReadyReference(session, profile)
                repeat(2) {
                    session.emit("rhmi_onHmiEvent", mapOf("eventId" to "1", "componentId" to "18", "focused" to "false"))
                    mono += 400
                    session.emit("rhmi_onHmiEvent", mapOf("eventId" to "1", "componentId" to "18", "focused" to "true"))
                    session.idle()
                }
                assertEquals(2, session.frames.count { frameMatchesTable(it, 570, payload570) })
                session.close()
                done.await()
            }
        }
    }

    @Test
    fun `e22 state 12 sends queue width properties and four column table`() = runBlocking {
        val session = FakeSession(mapOf("_result_am_create" to mapOf("result" to "1")))
        val shell = RhmiMultimediaShell(TestShellBindings.id5Lab(), emptyList(), e22SpotifyField = true)
        shell.onAction(204)
        val profile = e22Profile(shell.bindings)
        val payload530 = E22SpotifyField.encodeTable(530, shell.listRowsForModel(530)!!)
        withTimeout(8_000) {
            coroutineScope {
                val done = async { e22Client(session, shell, profile).register().toList() }
                rhmiReadyReference(session, profile)
                session.emit("rhmi_onHmiEvent", mapOf("eventId" to "1", "componentId" to "12", "focused" to "true"))
                session.idle()
                assertTrue(frameMatchesProperty(session.frames, 70, RhmiPropertyId.LIST_COLUMNWIDTH, "57,0,10,*"))
                assertTrue(frameMatchesProperty(session.frames, 70, RhmiPropertyId.ENABLED, "true"))
                assertTrue(frameMatchesProperty(session.frames, 70, RhmiPropertyId.SELECTABLE, "true"))
                assertTrue(session.frames.any { frameMatchesTable(it, 530, payload530) })
                assertEquals(4, payload530.tableNumColumns())
                session.close()
                done.await()
            }
        }
    }

    @Test
    fun `e22 table 570 uses png row icons not placeholder bytes`() {
        val rows = RhmiId5MenuLab.dummyRows(
            RhmiId5MenuLab.DESTINATIONS.first { it.title == "Aktionen" },
        )
        val table = E22SpotifyField.encodeTable(570, rows)
        assertTrue(table.indexOfSlice(E22ListSymbolPng.ROW_1) >= 0)
        assertTrue(table.indexOfSlice(E22ListSymbolPng.ROW_2) >= 0)
        assertTrue(table.indexOfSlice(E22ListSymbolPng.ROW_3) >= 0)
        assertTrue(table.size > 200)
    }

    private fun referenceProfile(bindings: RhmiShellBindings) = RhmiMenuProfile(
        "multimedia-reference",
        "Reference",
        "1",
        RhmiMenuMode.RHMI_REFERENCE,
        RhmiResourceType.entries.associateWith { byteArrayOf(1) },
        RhmiOpenBehavior(9, 72),
        shellBindings = bindings,
        referencePolicy = RhmiReferencePolicy.BASIC_LAB,
        vehicleFieldRun = true,
        huActionMap = bindings.huActionMap,
        huNavigation = bindings.huNavigation,
    )

    private suspend fun rhmiReadyReference(session: FakeSession, profile: RhmiMenuProfile) {
        session.awaitFrames(4)
        session.emit("_result_rhmi_create", mapOf("result" to "21"))
        var frameCount = 5
        for (type in RhmiResourceType.entries) {
            check(profile.resources.containsKey(type)) { "missing resource $type" }
            session.awaitFrames(frameCount++)
            session.emit("_result_rhmi_checkResource", mapOf("result" to "false", "resultKind" to "BOOL"))
            session.awaitFrames(frameCount++)
            session.emit("_result_rhmi_setResource", emptyMap())
        }
        for (step in listOf("initialize", "addHmiEventHandler", "addActionEventHandler")) {
            session.awaitFrames(frameCount++)
            session.emit("_result_rhmi_$step", emptyMap())
        }
        session.idle()
    }

    private suspend fun run(session: FakeSession, drive: suspend () -> Unit): List<HuMenuEvent> =
        withTimeout(5_000) {
            coroutineScope {
                val result = async(start = CoroutineStart.UNDISPATCHED) {
                    AmMenuClient(session, AmAppSpec.BASIC, timeoutMs = 200, clock = { 0 }).register().toList()
                }
                drive()
                session.idle()
                session.close()
                result.await()
            }
        }

    private class FakeSession(
        private val replies: Map<String, Map<String, String>>,
        override val simulatorOnly: Boolean = false,
        private val rejectFrame: Int? = null,
    ) : EtchSession {
        private val items = MutableSharedFlow<StreamItem>(extraBufferCapacity = 64)
        private val closed = CompletableDeferred<Unit>()
        private var nextId = 1L
        val frames: MutableList<ByteArray> = Collections.synchronizedList(mutableListOf())
        val callNames: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val calls = MutableStateFlow(0)

        override val incoming: SharedFlow<StreamItem> = items

        override fun nextId(): Long = nextId++

        override suspend fun send(frame: ByteArray): Boolean {
            frames += frame
            return frames.size != rejectFrame
        }

        override suspend fun call(
            frame: ByteArray,
            resultName: String,
            timeoutMs: Long,
            onOther: (StreamItem) -> Unit,
        ): CallResult = coroutineScope {
            val reply = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(timeoutMs) { incoming.first { it.name == resultName } }
            }
            send(frame)
            callNames += resultName
            // Void AM results answer empty by default; am_create only answers when configured.
            val semantic = replies[resultName] ?: emptyMap<String, String>().takeIf { resultName != "_result_am_create" }
            semantic?.let { emit(resultName, it) }
            val result = reply.await()?.let { CallResult.Reply(it) } ?: CallResult.TimedOut
            calls.value = callNames.size
            result
        }

        override suspend fun awaitClosed() = closed.await()

        suspend fun idle() = kotlinx.coroutines.delay(50)

        suspend fun awaitFrames(count: Int) {
            withTimeout(2_000) {
                while (frames.size < count) kotlinx.coroutines.delay(10)
            }
        }

        fun close() = closed.complete(Unit)

        suspend fun emit(
            name: String,
            semantic: Map<String, String>,
            inReplyTo: Long? = if (name.startsWith("_result_")) frames.size.toLong() else null,
            messageId: Long? = null,
        ) {
            val protocol = buildMap {
                inReplyTo?.let { put("inReplyTo", it.toString()) }
                messageId?.let { put("messageId", it.toString()) }
            }
            items.emit(StreamItem(name, null, protocol, semantic, "TEST", false))
        }
    }

    private fun e22Profile(bindings: RhmiShellBindings) = RhmiMenuProfile(
        E22SpotifyField.PROFILE_ID,
        "E22",
        "1",
        RhmiMenuMode.RHMI_REFERENCE,
        RhmiResourceType.entries.associateWith { byteArrayOf(1) },
        RhmiOpenBehavior(9, 72),
        shellBindings = bindings,
        referencePolicy = RhmiReferencePolicy.E22_FIELD,
        vehicleFieldRun = true,
        rhmiMeta = RhmiMeta.BASIC,
        huActionMap = bindings.huActionMap,
        huNavigation = bindings.huNavigation,
    )

    private fun e22Client(
        session: FakeSession,
        shell: RhmiMultimediaShell,
        profile: RhmiMenuProfile,
        monotonicMs: () -> Long = { 0L },
    ) = AmMenuClient(
        session,
        AmAppSpec.BASIC,
        menuProfile = profile,
        multimediaShell = shell,
        f20ReferenceConfirmed = true,
        clock = { 0 },
        monotonicMs = monotonicMs,
        encoding = LinkEncoding.TCP_ETCH,
    )

    private fun frameMatchesTable(frame: ByteArray, modelId: Int, payload: ByteArray): Boolean =
        (1L..80L).any { id ->
            frame.contentEquals(RhmiCalls.rhmiSetDataValue(id, 21, modelId, payload, LinkEncoding.TCP_ETCH))
        }

    private fun frameMatchesProperty(
        frames: List<ByteArray>,
        componentId: Int,
        propertyId: Int,
        value: String,
    ): Boolean = frames.any { frame ->
        (1L..80L).any { id ->
            frame.contentEquals(
                RhmiCalls.rhmiSetProperty(id, 21, componentId, propertyId, value, LinkEncoding.TCP_ETCH),
            )
        }
    }

    private fun ByteArray.tableNumColumns(): Int {
        val s = joinToString("") { "%02x".format(it) }
        val m = Regex("""1c0{6}03(\d{2})""").findAll(s).lastOrNull() ?: return 0
        return m.groupValues[1].toInt(16)
    }

    private fun ByteArray.indexOfSlice(needle: ByteArray): Int {
        if (needle.isEmpty()) return 0
        for (i in 0..size - needle.size) {
            if (needle.indices.all { j -> this[i + j] == needle[j] }) return i
        }
        return -1
    }
}
