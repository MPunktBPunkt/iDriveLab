package lab.idrive.runtime

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
import lab.idrive.protocol.stream.inReplyTo
import java.io.IOException
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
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

    /**
     * Observe each decoded item on the reader before [incoming] and EOF. The callback must
     * return promptly without blocking. Close the registration to detach; null if unsupported.
     */
    fun observeDecoded(observer: (StreamItem) -> Unit): AutoCloseable? = null

    /** Null while open or when the implementation does not report close details. */
    val closeInfo: SessionCloseInfo? get() = null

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

    /** Match explicit reply IDs when supported, falling back to the name for legacy replies. */
    suspend fun callCorrelated(
        frame: ByteArray,
        resultName: String,
        timeoutMs: Long,
        requestId: Long,
    ): CallResult = call(frame, resultName, timeoutMs)

    /** Returns once the link has ended and any [closeInfo] has been published. */
    suspend fun awaitClosed()
}

/** Epoch milliseconds and a fixed transport code, never payloads or exception text. */
data class SessionCloseInfo(val atMs: Long, val reason: String)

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
    private val observers = CopyOnWriteArrayList<(StreamItem) -> Unit>()
    private val closed = MutableStateFlow<SessionCloseInfo?>(null)
    private val ids = AtomicLong(1)

    override val incoming: SharedFlow<StreamItem> = items.asSharedFlow()
    override val closeInfo: SessionCloseInfo? get() = closed.value

    override fun observeDecoded(observer: (StreamItem) -> Unit): AutoCloseable {
        // Each registration has its own identity, even when the callback is reused.
        val registration: (StreamItem) -> Unit = { item -> runCatching { observer(item) } }
        observers.add(registration)
        return AutoCloseable { observers.remove(registration) }
    }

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
    ): CallResult = awaitReply(frame, resultName, timeoutMs, null, onOther)

    override suspend fun callCorrelated(
        frame: ByteArray,
        resultName: String,
        timeoutMs: Long,
        requestId: Long,
    ): CallResult = awaitReply(frame, resultName, timeoutMs, requestId) {}

    private suspend fun awaitReply(
        frame: ByteArray,
        resultName: String,
        timeoutMs: Long,
        requestId: Long?,
        onOther: (StreamItem) -> Unit,
    ): CallResult = coroutineScope {
        // Subscribe before writing: a reply that arrives first would otherwise be lost.
        val reply = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(timeoutMs) {
                incoming.first { item ->
                    if (item.name != resultName) {
                        onOther(item)
                        return@first false
                    }
                    if (requestId == null) return@first true
                    val replyId = item.inReplyTo
                    replyId == null || replyId == requestId
                }
            }
        }
        if (!send(frame)) {
            reply.cancel()
            return@coroutineScope CallResult.NotSent
        }
        reply.await()?.let { CallResult.Reply(it) } ?: CallResult.TimedOut
    }

    override suspend fun awaitClosed() {
        closed.first { it != null }
    }

    private fun finish(reason: String): Boolean =
        closed.compareAndSet(null, SessionCloseInfo(System.currentTimeMillis(), reason))

    private suspend fun readLoop() {
        val decoder = ResearchStreamDecoder(StreamMode.TCP_ETCH)
        val buffer = ByteArray(8192)
        var reason = "READ_ERROR"
        try {
            val input = socket.getInputStream()
            while (currentCoroutineContext().isActive) {
                val count = input.read(buffer)
                if (count < 0) {
                    reason = "EOF"
                    break
                }
                if (count == 0) continue
                val decoded = try {
                    decoder.feed(buffer.copyOf(count))
                } catch (_: Exception) {
                    reason = "DECODER_ERROR"
                    break
                }
                for (item in decoded) {
                    if (observers.isNotEmpty()) {
                        for (observer in observers) observer(item)
                    }
                    items.emit(item)
                }
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        } finally {
            finish(if (socket.isClosed || !currentCoroutineContext().isActive) "LOCAL_CLOSE" else reason)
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
                // Publish even if cancelled before the reader starts, then unblock a pending read.
                if (session.finish("LOCAL_CLOSE")) runCatching { socket.close() }
                reader.cancel()
            }
        }
    }
}
