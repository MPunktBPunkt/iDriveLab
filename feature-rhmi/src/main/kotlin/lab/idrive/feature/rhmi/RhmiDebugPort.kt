package lab.idrive.feature.rhmi

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** Debug-build hook: host RPC runs on the same coroutine scope as the live menu client. */
class RhmiDebugPort {
    private val requests = Channel<Request>(capacity = Channel.BUFFERED)

    private data class Request(val command: RhmiDebugOp, val reply: CompletableDeferred<RhmiDebugOpResult>)

    suspend fun execute(command: RhmiDebugOp, timeoutMs: Long = 12_000): RhmiDebugOpResult =
        withTimeoutOrNull(timeoutMs) {
            val reply = CompletableDeferred<RhmiDebugOpResult>()
            requests.send(Request(command, reply))
            reply.await()
        } ?: RhmiDebugOpResult(ok = false, error = "timeout")

    /** Called from [AmMenuClient] while the HU session is active. */
    internal suspend fun run(handler: suspend (RhmiDebugOp) -> RhmiDebugOpResult) {
        for (request in requests) {
            val result = runCatching { handler(request.command) }
                .getOrElse { RhmiDebugOpResult(ok = false, error = it.message ?: it.javaClass.simpleName) }
            request.reply.complete(result)
        }
    }
}

sealed class RhmiDebugOp {
    abstract val provenance: String

    data class AckActionEvent(
        val handle: Int,
        val actionId: Int,
        val success: Boolean = true,
        val confirmId: Int? = null,
        val targetModelId: Int? = null,
        val targetStateId: Int? = null,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    data class SetProperty(
        val handle: Int,
        val componentId: Int,
        val propertyId: Int,
        val value: String,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    data class TriggerEvent(
        val handle: Int,
        val eventId: Int,
        val targetStateId: Int = 0,
        val args: Map<Int, lab.idrive.protocol.etch.RhmiTriggerArg>? = null,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    data class SetState(
        val handle: Int,
        val stateId: Int,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    data class SetDataString(
        val handle: Int,
        val modelId: Int,
        val text: String,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    data class SetDataImage(
        val handle: Int,
        val modelId: Int,
        val imageJpeg: ByteArray,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    /** Push demo playlist entry or custom title/artist/cover to bound ID5 shell models. */
    data class ShellApply(
        val trackIndex: Int? = null,
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val imageJpeg: ByteArray? = null,
        override val provenance: String = "ID5_LAB",
    ) : RhmiDebugOp()

    /** Send current [RhmiMultimediaShell] snapshot once (does not require HU menu tap). */
    data class ShellPublish(override val provenance: String = "ID5_LAB") : RhmiDebugOp()

    /** Phone-menu rows on ID5 playlist model (458 by default). */
    data class SetPhonePlaylist(
        val handle: Int,
        val rowLabels: List<String>,
        val listModelId: Int? = null,
        override val provenance: String = "ID5_LAB",
    ) : RhmiDebugOp()

    data class ReregisterHandlers(
        val handle: Int,
        val actionId: Int = lab.idrive.protocol.etch.RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD,
        val eventIdent: String,
        override val provenance: String = "DEBUG_RPC",
    ) : RhmiDebugOp()

    data class Diagnose(override val provenance: String = "DEBUG_RPC") : RhmiDebugOp()

    /** Raw Etch bytes — only when the debug channel is in raw mode. */
    data class RawEtchSend(
        val frameBase64: String,
        override val provenance: String = "DEBUG_RAW",
    ) : RhmiDebugOp()
}

data class RhmiDebugOpResult(
    val ok: Boolean,
    val error: String? = null,
    val wireRequestId: Long? = null,
    val detail: Map<String, String> = emptyMap(),
)