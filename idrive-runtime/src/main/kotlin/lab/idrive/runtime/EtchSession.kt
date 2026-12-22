package lab.idrive.runtime

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.StreamMode
import java.io.IOException
import java.net.Socket
import java.util.concurrent.atomic.AtomicLong

/**
 * The authenticated Etch link of one tunnel connection. The runtime owns the only
 * reader; features send through [send] and observe [incoming].
 */
interface EtchSession {
    /** Explicit simulator route, never inferred from a normal myBMW loopback address. */
    val simulatorOnly: Boolean get() = false

    /** Decoded HU messages. Items emitted while nobody collects are not kept. */
    val incoming: SharedFlow<StreamItem>

    fun nextId(): Long

    /** Writes one frame; false when the link is gone. */
    suspend fun send(frame: ByteArray): Boolean

    /** Sends [frame] and waits for the first item named [resultName]. */
    suspend fun call(
        frame: ByteArray,
        resultName: String,
        timeoutMs: Long,
        onOther: (StreamItem) -> Unit = {},
    ): CallResult

    /** Returns once the peer closed the link or reading failed. */
    suspend fun awaitClosed()
}

sealed interface CallResult {
    data object NotSent : CallResult
    data object TimedOut : CallResult
    data class Reply(val item: StreamItem) : CallResult
}

internal class SocketEtchSession private constructor(
    private val socket: Socket,
    override val simulatorOnly: Boolean,
) : EtchSession {
    private val items = MutableSharedFlow<StreamItem>(extraBufferCapacity = 64)
    private val closed = CompletableDeferred<Unit>()
    private val ids = AtomicLong(1)

    override val incoming: SharedFlow<StreamItem> = items.asSharedFlow()

    override fun nextId(): Long = ids.getAndIncrement()

    override suspend fun send(frame: ByteArray): Boolean = withContext(Dispatchers.IO) {
        try {
            synchronized(socket) {
                socket.getOutputStream().write(frame)
                socket.getOutputStream().flush()
            }
            true
        } catch (_: IOException) {
            false
        }
    }

    override suspend fun call(
        frame: ByteArray,
        resultName: String,
        timeoutMs: Long,
        onOther: (StreamItem) -> Unit,
    ): CallResult = coroutineScope {
        // Subscribe before writing: a reply that arrives first would otherwise be lost.
        val reply = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(timeoutMs) {
                incoming.first { item -> (item.name == resultName).also { if (!it) onOther(item) } }
            }
        }
        if (!send(frame)) {
            reply.cancel()
            return@coroutineScope CallResult.NotSent
        }
        reply.await()?.let { CallResult.Reply(it) } ?: CallResult.TimedOut
    }

    override suspend fun awaitClosed() = closed.await()

    private suspend fun readLoop() {
        val decoder = ResearchStreamDecoder(StreamMode.TCP_ETCH)
        val buffer = ByteArray(8192)
        try {
            val input = socket.getInputStream()
            while (currentCoroutineContext().isActive) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                for (item in decoder.feed(buffer.copyOf(count))) items.emit(item)
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        } finally {
            closed.complete(Unit)
        }
    }

    companion object {
        /** Runs [block] on [socket] and returns when the link has closed. */
        suspend fun run(socket: Socket, simulatorOnly: Boolean, block: suspend (EtchSession) -> Unit) = coroutineScope {
            val session = SocketEtchSession(socket, simulatorOnly)
            val reader = launch(Dispatchers.IO) { session.readLoop() }
            try {
                block(session)
                session.awaitClosed()
            } finally {
                // A blocked read ignores cancellation; closing the socket releases it.
                if (!session.closed.isCompleted) runCatching { socket.close() }
                reader.cancel()
            }
        }
    }
}
