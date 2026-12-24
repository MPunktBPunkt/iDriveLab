package lab.idrive.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Wire JSON for the RHMI lab debug channel (`protocol` version **1**). */
object RhmiDebugProtocol {
    const val VERSION = 1
}

@Serializable
data class RhmiDebugEnvelope(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String,
    val id: Long? = null,
    val debugSessionId: String? = null,
)

@Serializable
data class RhmiDebugHello(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_hello",
    val debugSessionId: String,
    val tokenRequired: Boolean = true,
    val mode: String,
    val transport: String,
)

@Serializable
data class RhmiDebugAuth(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_auth",
    val token: String,
)

@Serializable
data class RhmiDebugAuthResult(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_auth_result",
    val ok: Boolean,
    val debugSessionId: String,
    val reason: String? = null,
)

@Serializable
data class RhmiDebugCommand(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_command",
    val id: Long,
    val command: String,
    val args: Map<String, String> = emptyMap(),
    /** RPC provenance tag for field evidence (E22: BASIC vs DEBUG_RPC vs DEBUG_RULE). */
    val source: String = "DEBUG_RPC",
)

@Serializable
data class RhmiDebugResult(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_result",
    val id: Long,
    val ok: Boolean,
    val error: String? = null,
    val debugSessionId: String? = null,
    val data: JsonObject? = null,
)

/** Field trace event streamed to the host; maps from [BasicFieldEvent] plus session metadata. */
@Serializable
data class RhmiDebugTraceEvent(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "rhmi_event",
    val debugSessionId: String,
    val atMs: Long,
    val direction: String,
    val operation: String,
    val fields: Map<String, String> = emptyMap(),
    val requestId: Long? = null,
    val messageId: Long? = null,
    val inReplyTo: Long? = null,
    val elapsedMs: Long? = null,
    val rhmiPhase: String? = null,
    val transport: String? = null,
) {
    companion object {
        fun fromFieldEvent(
            debugSessionId: String,
            event: BasicFieldEvent,
            rhmiPhase: String?,
            transport: String?,
        ): RhmiDebugTraceEvent = RhmiDebugTraceEvent(
            debugSessionId = debugSessionId,
            atMs = event.atMs,
            direction = event.direction,
            operation = event.operation,
            fields = event.fields,
            requestId = event.requestId,
            messageId = event.messageId,
            inReplyTo = event.inReplyTo,
            elapsedMs = event.elapsedMs,
            rhmiPhase = rhmiPhase,
            transport = transport,
        )
    }
}

@Serializable
data class RhmiDebugStatus(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_status",
    val debugSessionId: String,
    val mode: String,
    val transport: String,
    val hostReachable: Boolean,
    val channelConnected: Boolean,
    val rhmiPhase: String,
    val rxCount: Long,
    val txCount: Long,
    val lastEvent: String?,
    val lastActionId: Int?,
)