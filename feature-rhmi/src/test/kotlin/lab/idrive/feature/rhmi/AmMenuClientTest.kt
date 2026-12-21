package lab.idrive.feature.rhmi

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.runtime.CallResult
import lab.idrive.runtime.EtchSession
import org.junit.jupiter.api.Assertions.assertEquals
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
    fun `missing handle is a failure`() = runBlocking {
        val session = FakeSession(replies = mapOf("_result_am_create" to mapOf("exceptionText" to "")))
        val events = run(session) { session.calls.first { it == 1 } }

        assertEquals("no_handle", events.filterIsInstance<HuMenuEvent.Failed>().single().reason)
        assertEquals(1, session.frames.size)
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

    private class FakeSession(private val replies: Map<String, Map<String, String>>) : EtchSession {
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
            return true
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

        fun close() = closed.complete(Unit)

        suspend fun emit(name: String, semantic: Map<String, String>) {
            items.emit(StreamItem(name, null, emptyMap(), semantic, "TEST", false))
        }
    }
}
