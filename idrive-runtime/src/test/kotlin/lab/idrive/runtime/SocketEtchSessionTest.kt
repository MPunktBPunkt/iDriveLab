package lab.idrive.runtime

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lab.idrive.protocol.etch.EtchFields
import lab.idrive.protocol.etch.EtchInts
import lab.idrive.protocol.etch.EtchSdbm
import lab.idrive.protocol.etch.EtchStruct
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.inReplyTo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SocketEtchSessionTest {
    private val resultName = "_result_cds_create"
    private val otherName = "_result_am_create"

    @Test
    fun `observer sees the last reply before EOF without a flow collector`() {
        withReplies(reply(1) + reply(2)) { session ->
            val seen = mutableListOf<Long?>()
            val observer: (StreamItem) -> Unit = { item ->
                if (session.closeInfo == null) seen.add(item.inReplyTo)
            }
            val removed = checkNotNull(session.observeDecoded(observer))
            val failing = checkNotNull(session.observeDecoded { error("observer failure") })
            val active = checkNotNull(session.observeDecoded(observer))
            removed.close()
            removed.close()
            session.send(byteArrayOf(1))
            session.awaitClosed()
            active.close()
            failing.close()
            assertEquals("EOF", session.closeInfo?.reason)
            assertEquals(listOf(1L, 2L), seen)
        }
    }

    @Test
    fun `correlation skips stale replies and unrelated methods`() {
        val id = 0x1_0000_0001L
        withReplies(reply(1) + reply(id, otherName) + reply(id)) { session ->
            val result = session.callCorrelated(byteArrayOf(1), resultName, 2_000, requestId = id)
            val item = (result as CallResult.Reply).item
            assertEquals(resultName, item.name)
            assertEquals(id, item.inReplyTo)
        }
    }

    @Test
    fun `correlation still accepts a legacy reply without an ID`() {
        withReplies(reply(null)) { session ->
            val result = session.callCorrelated(byteArrayOf(1), resultName, 2_000, requestId = 5)
            assertNull((result as CallResult.Reply).item.inReplyTo)
        }
    }

    @Test
    fun `ordinary call keeps name only matching and onOther`() {
        withReplies(reply(4, otherName) + reply(7)) { session ->
            val others = mutableListOf<String>()
            val result = session.call(byteArrayOf(1), resultName, 2_000) { others.add(it.name) }
            assertEquals(7L, (result as CallResult.Reply).item.inReplyTo)
            assertEquals(listOf(otherName), others)
        }
    }

    @Test
    fun `read failure exposes only a fixed code`() = runBlocking {
        val socket = object : Socket() {
            override fun getInputStream() = object : InputStream() {
                override fun read(): Int = throw SocketException("private endpoint")
            }
        }
        withTimeout(5_000) {
            SocketEtchSession.run(socket, simulatorOnly = false) { session ->
                session.awaitClosed()
                assertEquals("READ_ERROR", session.closeInfo?.reason)
            }
        }
    }

    private fun reply(id: Long?, name: String = resultName) = EtchStruct.encodeTop(
        EtchSdbm.bmwRemoting(name),
        buildList {
            if (id != null) add(EtchFields.inReplyTo to EtchInts.encodeMessageId(id))
            add(EtchFields.result to EtchInts.encode(7))
        },
    )

    // Release the complete response on flush, even if send has not yet returned.
    private fun withReplies(bytes: ByteArray, block: suspend (EtchSession) -> Unit) = runBlocking {
        val written = CountDownLatch(1)
        val socket = object : Socket() {
            override fun getInputStream(): InputStream {
                check(written.await(4, TimeUnit.SECONDS))
                return bytes.inputStream()
            }

            override fun getOutputStream() = object : ByteArrayOutputStream() {
                override fun flush() = written.countDown()
            }
        }
        withTimeout(5_000) {
            SocketEtchSession.run(socket, simulatorOnly = false) { session ->
                assertNull(session.closeInfo)
                block(session)
            }
        }
    }
}
