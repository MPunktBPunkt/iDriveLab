package lab.idrive.runtime

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.protocol.stream.StreamItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Collections

class CdsClientTest {
    private val fast = CdsPolicy(settleMs = 0, handleTimeoutMs = 500, spacingMs = 0)

    @Test
    fun `F20 pacing stays as measured`() {
        assertEquals(CdsPolicy(400, 8_000, 60, 1_000, 300), CdsPolicy.F20)
    }

    @Test
    fun `fast properties override the cadence only for themselves`() {
        val policy = CdsPolicy.F20.copy(fastProperties = setOf("sensors.PDCRangeFront", "vehicle.language"))
        assertEquals(300, policy.intervalFor("sensors.PDCRangeFront"))
        assertEquals(300, policy.intervalFor("vehicle.language"))
        assertEquals(1_000, policy.intervalFor("sensors.temperatureExterior"))
        assertEquals(300, policy.intervalFor("engine.RPMSpeed"))
        assertNull(policy.intervalFor("vehicle.country"))
        assertNull(CdsPolicy.F20.intervalFor("vehicle.language"))
    }

    @Test
    fun `only requested known properties are written`() = runBlocking {
        val session = FakeSession(handle = "7")
        val events = withTimeout(5_000) {
            coroutineScope {
                val result = async(start = CoroutineStart.UNDISPATCHED) {
                    CdsClient(session, fast)
                        .subscribe(listOf("driving.gear", "engine.consumption", "no.such.property"))
                        .take(2)
                        .toList()
                }
                // Create, then subscribe and get for each of the two SLOW properties.
                session.writes.first { it == 5 }
                session.event("engine.RPMSpeed", """{"RPMSpeed":800}""")
                session.event("driving.gear", """{"gear":0}""")
                session.event("engine.consumption", """{"error":400}""")
                result.await()
            }
        }

        val written = session.frames.drop(1).map { String(it, Charsets.ISO_8859_1) }
        assertTrue(written.all { "driving.gear" in it || "engine.consumption" in it })
        assertTrue(written.any { "driving.gear" in it } && written.any { "engine.consumption" in it })
        assertTrue(written.none { "no.such.property" in it })
        assertEquals(
            listOf(
                CdsEvent("driving.gear", """{"gear":0}""", Quality.VALUE),
                CdsEvent("engine.consumption", """{"error":400}""", Quality.ERROR),
            ),
            events,
        )
    }

    @Test
    fun `missing handle ends the flow without further writes`() = runBlocking {
        val session = FakeSession(handle = null)
        val events = withTimeout(5_000) { CdsClient(session, fast).subscribe(listOf("driving.gear")).toList() }
        assertEquals(1, session.frames.size)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `flow ends when the link closes`() = runBlocking {
        val session = FakeSession(handle = "7")
        val events = withTimeout(5_000) {
            coroutineScope {
                val result = async(start = CoroutineStart.UNDISPATCHED) {
                    CdsClient(session, fast).subscribe(listOf("driving.gear")).toList()
                }
                session.writes.first { it == 3 }
                session.close()
                result.await()
            }
        }
        assertTrue(events.isEmpty())
    }

    @Test
    fun `nothing is written without known properties`() = runBlocking {
        val session = FakeSession(handle = "7")
        val events = withTimeout(5_000) { CdsClient(session, fast).subscribe(listOf("no.such.property")).toList() }
        assertTrue(session.frames.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `legacy sessions inherit name only calls and unknown close details`() = runBlocking {
        val session = FakeSession(handle = "7")
        val result = session.callCorrelated(byteArrayOf(1), "_result_cds_create", 1_000, requestId = 42)
        assertEquals("7", (result as CallResult.Reply).item.semantic["result"])
        session.close()
        session.awaitClosed()
        assertNull(session.closeInfo)
    }

    private class FakeSession(private val handle: String?) : EtchSession {
        private val items = MutableSharedFlow<StreamItem>(extraBufferCapacity = 64)
        private val closed = CompletableDeferred<Unit>()
        private var nextId = 1L
        val frames: MutableList<ByteArray> = Collections.synchronizedList(mutableListOf())
        val writes = MutableStateFlow(0)

        override val incoming: SharedFlow<StreamItem> = items

        override fun nextId(): Long = nextId++

        override suspend fun send(frame: ByteArray): Boolean {
            frames += frame
            if (frames.size == 1) {
                val semantic = handle?.let { mapOf("result" to it) } ?: mapOf("exceptionText" to "denied")
                items.tryEmit(StreamItem("_result_cds_create", null, emptyMap(), semantic, "TEST", false))
            }
            writes.value = frames.size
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
            reply.await()?.let { CallResult.Reply(it) } ?: CallResult.TimedOut
        }

        override suspend fun awaitClosed() = closed.await()

        fun close() = closed.complete(Unit)

        suspend fun event(property: String, value: String) {
            items.emit(
                StreamItem(
                    "cds_onPropertyChangedEvent",
                    null,
                    emptyMap(),
                    mapOf("propertyName" to property, "propertyValue" to value),
                    "TEST",
                    false,
                ),
            )
        }
    }
}
