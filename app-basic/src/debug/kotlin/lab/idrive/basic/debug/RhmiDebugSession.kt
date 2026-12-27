package lab.idrive.basic.debug

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.domain.DomainJson
import lab.idrive.domain.RhmiDebugAuthResult
import lab.idrive.domain.RhmiDebugCommand
import lab.idrive.domain.RhmiDebugHello
import lab.idrive.domain.RhmiDebugProtocol
import lab.idrive.domain.RhmiDebugResult
import lab.idrive.domain.RhmiDebugStatus
import lab.idrive.domain.RhmiDebugChatMessage
import lab.idrive.domain.RhmiDebugInstruction
import lab.idrive.domain.RhmiDebugInstructionClear
import lab.idrive.domain.RhmiDebugTraceEvent
import lab.idrive.feature.rhmi.RhmiDebugPort
import lab.idrive.domain.RhmiDebugAuth
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.net.Socket
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

internal class RhmiDebugSession(
    private val socket: Socket,
    val debugSessionId: String = UUID.randomUUID().toString(),
    private val expectedToken: String,
    private val tokenAuthRequired: Boolean,
    private val mode: RhmiDebugChannelMode,
    private val transport: RhmiDebugTransport,
    private val rawEtchActive: () -> Boolean,
    private val rhmiPhase: () -> String,
    private val debugPort: () -> RhmiDebugPort?,
    private val labOperator: RhmiLabOperatorCoordinator? = null,
    private val onLiveStatusChanged: ((RhmiDebugLiveStatus) -> Unit)? = null,
) {
    private val authenticated = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)

    fun isAuthenticated(): Boolean = authenticated.get()
    private val rxCount = AtomicLong()
    private val txCount = AtomicLong()
    private val lastEvent = AtomicReference<String?>(null)
    private val lastActionId = AtomicReference<Int?>(null)

    private val _status = MutableStateFlow(initialStatus())
    val statusFlow: StateFlow<RhmiDebugLiveStatus> = _status.asStateFlow()

    private fun initialStatus() = RhmiDebugLiveStatus(
        hostReachable = true,
        channelConnected = false,
        rhmiPhase = rhmiPhase(),
        rxCount = 0,
        txCount = 0,
        lastEvent = null,
        lastActionId = null,
        debugSessionId = debugSessionId,
    )

    fun onFieldEvent(event: BasicFieldEvent) {
        if (mode == RhmiDebugChannelMode.OFF) return
        if (!authenticated.get()) return
        if (event.direction == "RX") rxCount.incrementAndGet() else if (event.direction == "TX") txCount.incrementAndGet()
        lastEvent.set(event.operation)
        event.fields["actionId"]?.toIntOrNull()?.let { lastActionId.set(it) }
        pushTrace(event)
        refreshStatus()
    }

    suspend fun run(reader: BufferedReader, writer: BufferedWriter) {
        try {
            writeLine(
                writer,
                DomainJson.json.encodeToString(
                    RhmiDebugHello(
                        debugSessionId = debugSessionId,
                        tokenRequired = tokenAuthRequired,
                        mode = mode.name,
                        transport = transport.name,
                    ),
                ),
            )
            if (!tokenAuthRequired) {
                grantAuthenticated(writer)
            }
            while (!closed.get()) {
                val line = reader.readLine() ?: break
                handleLine(writer, line)
            }
        } catch (_: IOException) {
            // disconnect
        } finally {
            closed.set(true)
            labOperator?.onHostDisconnected()
            runCatching { socket.close() }
            refreshStatus(disconnected = true)
        }
    }

    private fun emitLiveStatus() {
        onLiveStatusChanged?.invoke(_status.value)
    }

    private suspend fun handleLine(writer: BufferedWriter, line: String) {
        val type = runCatching {
            DomainJson.json.decodeFromString<Map<String, kotlinx.serialization.json.JsonElement>>(line)["type"]
                ?.toString()?.trim('"')
        }.getOrNull() ?: return
        when (type) {
            "debug_auth" -> handleAuth(writer, line)
            "debug_command" -> handleCommand(writer, line)
            "debug_instruction" -> handleInstruction(line)
            "debug_instruction_clear" -> handleInstructionClear(line)
            "debug_chat_message" -> handleChatFromHost(line)
            "debug_ping" -> writeLine(writer, """{"protocol":1,"type":"debug_pong","debugSessionId":"$debugSessionId"}""")
            "debug_status_request" -> writeStatus(writer)
        }
    }

    private fun handleInstruction(line: String) {
        if (!authenticated.get()) return
        val msg = runCatching { DomainJson.json.decodeFromString<RhmiDebugInstruction>(line) }.getOrNull()
            ?: return
        if (msg.protocol != RhmiDebugProtocol.VERSION) return
        labOperator?.onInstruction(msg)
    }

    private fun handleInstructionClear(line: String) {
        if (!authenticated.get()) return
        val msg = runCatching { DomainJson.json.decodeFromString<RhmiDebugInstructionClear>(line) }.getOrNull()
            ?: return
        if (msg.protocol != RhmiDebugProtocol.VERSION) return
        labOperator?.onInstructionClear(msg)
    }

    private fun handleChatFromHost(line: String) {
        if (!authenticated.get()) return
        val msg = runCatching { DomainJson.json.decodeFromString<RhmiDebugChatMessage>(line) }.getOrNull()
            ?: return
        if (msg.protocol != RhmiDebugProtocol.VERSION) return
        if (msg.author == "operator") return
        labOperator?.onChatFromHost(msg)
    }

    fun forceClose() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { socket.close() }
    }

    fun sendLabWireLine(text: String) {
        if (!authenticated.get()) return
        val writer = liveWriter ?: return
        runCatching {
            synchronized(this) {
                writer.write(text)
                writer.newLine()
                writer.flush()
            }
        }
    }

    private suspend fun handleAuth(writer: BufferedWriter, line: String) {
        if (authenticated.get()) return
        val msg = runCatching { DomainJson.json.decodeFromString<RhmiDebugAuth>(line) }.getOrNull()
        val ok = msg != null && msg.protocol == RhmiDebugProtocol.VERSION &&
            (!tokenAuthRequired || msg.token == expectedToken)
        if (!ok) {
            writeLine(
                writer,
                DomainJson.json.encodeToString(
                    RhmiDebugAuthResult(
                        ok = false,
                        debugSessionId = debugSessionId,
                        reason = "bad_token",
                    ),
                ),
            )
            closed.set(true)
            socket.close()
            return
        }
        grantAuthenticated(writer)
    }

    private suspend fun grantAuthenticated(writer: BufferedWriter) {
        if (!authenticated.compareAndSet(false, true)) return
        writeLine(
            writer,
            DomainJson.json.encodeToString(
                RhmiDebugAuthResult(
                    ok = true,
                    debugSessionId = debugSessionId,
                ),
            ),
        )
        labOperator?.onHostConnected()
        _status.update { it.copy(channelConnected = true) }
        writeStatus(writer)
    }

    private suspend fun handleCommand(writer: BufferedWriter, line: String) {
        if (!authenticated.get()) {
            writeResult(writer, 0, false, "not_authenticated")
            return
        }
        if (mode == RhmiDebugChannelMode.TRACE) {
            val id = runCatching { DomainJson.json.decodeFromString<RhmiDebugCommand>(line).id }.getOrDefault(0)
            writeResult(writer, id, false, "trace_only")
            return
        }
        val command = runCatching { DomainJson.json.decodeFromString<RhmiDebugCommand>(line) }.getOrNull()
            ?: return writeResult(writer, 0, false, "malformed")
        if (command.protocol != RhmiDebugProtocol.VERSION) {
            return writeResult(writer, command.id, false, "bad_protocol")
        }
        val result = RhmiDebugCommandRouter.dispatch(
            mode = if (rawEtchActive()) RhmiDebugChannelMode.RAW_ETCH else mode,
            port = debugPort(),
            message = command,
        )
        val data = if (result.detail.isEmpty()) {
            null
        } else {
            kotlinx.serialization.json.buildJsonObject {
                result.detail.forEach { (k, v) -> put(k, kotlinx.serialization.json.JsonPrimitive(v)) }
                result.wireRequestId?.let { put("wireRequestId", kotlinx.serialization.json.JsonPrimitive(it)) }
            }
        }
        writeLine(
            writer,
            DomainJson.json.encodeToString(
                RhmiDebugResult(
                    id = command.id,
                    ok = result.ok,
                    error = result.error,
                    debugSessionId = debugSessionId,
                    data = data,
                ),
            ),
        )
    }

    private fun pushTrace(event: BasicFieldEvent) {
        if (mode == RhmiDebugChannelMode.OFF) return
        val payload = RhmiDebugTraceEvent.fromFieldEvent(
            debugSessionId,
            event,
            rhmiPhase(),
            transport.name,
        )
        // best-effort; ignore IO errors
        runCatching { writeTraceLine(DomainJson.json.encodeToString(payload)) }
    }

    @Volatile
    private var liveWriter: BufferedWriter? = null

    fun attachWriter(writer: BufferedWriter) {
        liveWriter = writer
    }

    private fun writeTraceLine(text: String) {
        val writer = liveWriter ?: return
        synchronized(this) {
            writer.write(text)
            writer.newLine()
            writer.flush()
        }
    }

    private suspend fun writeStatus(writer: BufferedWriter) {
        val status = RhmiDebugStatus(
            debugSessionId = debugSessionId,
            mode = mode.name,
            transport = transport.name,
            hostReachable = !socket.isClosed,
            channelConnected = authenticated.get(),
            rhmiPhase = rhmiPhase(),
            rxCount = rxCount.get(),
            txCount = txCount.get(),
            lastEvent = lastEvent.get(),
            lastActionId = lastActionId.get(),
        )
        writeLine(writer, DomainJson.json.encodeToString(status))
        _status.value = RhmiDebugLiveStatus(
            hostReachable = status.hostReachable,
            channelConnected = status.channelConnected,
            rhmiPhase = status.rhmiPhase,
            rxCount = status.rxCount,
            txCount = status.txCount,
            lastEvent = status.lastEvent,
            lastActionId = status.lastActionId,
            debugSessionId = debugSessionId,
        )
        emitLiveStatus()
    }

    private suspend fun writeResult(writer: BufferedWriter, id: Long, ok: Boolean, error: String) {
        writeLine(
            writer,
            DomainJson.json.encodeToString(
                RhmiDebugResult(id = id, ok = ok, error = error, debugSessionId = debugSessionId),
            ),
        )
    }

    private fun refreshStatus(disconnected: Boolean = false) {
        _status.update {
            it.copy(
                channelConnected = authenticated.get() && !disconnected,
                rhmiPhase = rhmiPhase(),
                rxCount = rxCount.get(),
                txCount = txCount.get(),
                lastEvent = lastEvent.get(),
                lastActionId = lastActionId.get(),
                hostReachable = !disconnected,
            )
        }
        emitLiveStatus()
    }

    companion object {
        suspend fun writeLine(writer: BufferedWriter, text: String) {
            writer.write(text)
            writer.newLine()
            writer.flush()
        }
    }
}

internal data class RhmiDebugLiveStatus(
    val hostReachable: Boolean,
    val channelConnected: Boolean,
    val rhmiPhase: String,
    val rxCount: Long,
    val txCount: Long,
    val lastEvent: String?,
    val lastActionId: Int?,
    val debugSessionId: String,
)