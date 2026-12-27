package lab.idrive.basic.debug

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import lab.idrive.basic.RhmiLabChatLine
import lab.idrive.basic.RhmiLabUiSnapshot
import lab.idrive.domain.DomainJson
import lab.idrive.domain.RhmiDebugChatMessage
import lab.idrive.domain.RhmiDebugInstruction
import lab.idrive.domain.RhmiDebugInstructionClear
import lab.idrive.domain.RhmiDebugUserResponse
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

internal class RhmiLabOperatorCoordinator(
    private val sendWire: (String) -> Unit,
    private val isWireReady: () -> Boolean = { false },
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val _operator = MutableStateFlow(OperatorSlot())
    private val _chat = MutableStateFlow<List<RhmiLabChatLine>>(emptyList())
    private val _meta = MutableStateFlow(MetaSlot())

    @Volatile
    private var activeInstructionId: String? = null

    private val pendingOutboundChat = ArrayDeque<String>()

    private inline fun onMain(crossinline block: () -> Unit) {
        val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull()
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            block()
        } else {
            Handler(mainLooper).post { block() }
        }
    }

    fun operatorSlot(): OperatorSlot = _operator.value

    /** Test hook: simulate host already advanced instruction. */
    internal fun setActiveInstructionIdForTest(id: String?) {
        activeInstructionId = id
    }

    fun bindMeta(
        cursorConnected: Boolean? = null,
        debugChannelOpen: Boolean,
        debugMode: String,
        rhmiPhase: String,
        lastEvent: String?,
    ) {
        onMain {
            _meta.update {
                it.copy(
                    cursorConnected = cursorConnected ?: it.cursorConnected,
                    debugChannelOpen = debugChannelOpen,
                    debugMode = debugMode,
                    rhmiPhase = rhmiPhase,
                    lastEvent = lastEvent,
                )
            }
            publishUi()
        }
    }

    fun onHostConnected() {
        onMain {
            _meta.update { it.copy(cursorConnected = true) }
            flushPendingChat()
            publishUi()
        }
    }

    fun onHostDisconnected() {
        onMain {
            _meta.update { it.copy(cursorConnected = false) }
            publishUi()
        }
    }

    fun onInstruction(msg: RhmiDebugInstruction) {
        onMain {
            onInstructionOnMain(msg)
        }
    }

    private fun onInstructionOnMain(msg: RhmiDebugInstruction) {
        activeInstructionId = msg.instructionId
        _operator.value = OperatorSlot(
            instructionId = msg.instructionId,
            experimentId = msg.experimentId,
            stepId = msg.stepId,
            stepIndex = msg.stepIndex,
            stepCount = msg.stepCount,
            title = msg.title,
            text = msg.text,
            statusLine = msg.statusLine,
            expectedHint = msg.expectedHint,
            responses = msg.responses,
            lastStatus = "",
        )
        publishUi()
    }

    fun onInstructionClear(msg: RhmiDebugInstructionClear) {
        onMain { onInstructionClearOnMain(msg) }
    }

    private fun onInstructionClearOnMain(msg: RhmiDebugInstructionClear) {
        if (msg.experimentId.isNotEmpty() && _operator.value.experimentId.isNotEmpty() &&
            msg.experimentId != _operator.value.experimentId
        ) {
            return
        }
        activeInstructionId = null
        _operator.value = OperatorSlot()
        publishUi()
    }

    fun onChatFromHost(msg: RhmiDebugChatMessage) {
        onMain {
            appendChat(
                RhmiLabChatLine(
                    messageId = msg.messageId,
                    timestamp = msg.timestamp,
                    text = msg.text,
                    fromOperator = false,
                ),
            )
        }
    }

    fun submitOperatorResponse(response: String, comment: String?) {
        val slot = _operator.value
        val instructionId = slot.instructionId
        if (instructionId.isEmpty()) {
            _operator.update { it.copy(lastStatus = "no_active_instruction") }
            publishUi()
            return
        }
        if (instructionId != activeInstructionId) {
            sendUserResponse(
                instructionId = instructionId,
                experimentId = slot.experimentId,
                stepId = slot.stepId,
                response = response,
                comment = comment,
                rejected = "stale_instruction",
            )
            _operator.update { it.copy(lastStatus = "stale_instruction") }
            publishUi()
            return
        }
        if (response == "KOMMENTAR" && comment.isNullOrBlank()) {
            _operator.update { it.copy(lastStatus = "comment_required") }
            publishUi()
            return
        }
        _operator.update { it.copy(operatorBusy = true) }
        publishUi()
        sendUserResponse(
            instructionId = instructionId,
            experimentId = slot.experimentId,
            stepId = slot.stepId,
            response = response,
            comment = comment?.take(COMMENT_MAX),
            rejected = null,
        )
        _operator.update {
            it.copy(operatorBusy = false, lastStatus = "sent:$response")
        }
        publishUi()
    }

    fun sendChat(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > CHAT_MAX) return
        if (!_meta.value.debugChannelOpen) return
        val msg = RhmiDebugChatMessage(
            messageId = UUID.randomUUID().toString(),
            timestamp = nowIso(),
            text = trimmed,
            author = "operator",
        )
        appendChat(
            RhmiLabChatLine(
                messageId = msg.messageId,
                timestamp = msg.timestamp,
                text = msg.text,
                fromOperator = true,
            ),
        )
        val wire = DomainJson.json.encodeToString(msg)
        if (isWireReady()) {
            sendWire(wire)
        } else {
            pendingOutboundChat.addLast(wire)
        }
    }

    fun buildUiSnapshot(): RhmiLabUiSnapshot {
        val op = _operator.value
        val meta = _meta.value
        val stepLabel = if (op.stepCount > 0) {
            "Schritt ${op.stepIndex} / ${op.stepCount}"
        } else {
            ""
        }
        return RhmiLabUiSnapshot(
            cursorConnected = meta.cursorConnected,
            debugChannelOpen = meta.debugChannelOpen,
            debugMode = meta.debugMode,
            rhmiPhase = meta.rhmiPhase,
            experimentId = op.experimentId,
            stepLabel = stepLabel,
            statusLine = op.statusLine,
            instructionTitle = op.title,
            instructionText = op.text,
            expectedHint = op.expectedHint,
            activeResponses = op.responses,
            instructionId = op.instructionId,
            lastEvent = meta.lastEvent,
            operatorBusy = op.operatorBusy,
            lastOperatorStatus = op.lastStatus,
            chatMessages = _chat.value,
        )
    }

    private val _ui = MutableStateFlow(RhmiLabUiSnapshot.EMPTY)
    val uiState: StateFlow<RhmiLabUiSnapshot> = _ui.asStateFlow()

    private fun publishUi() {
        _ui.value = buildUiSnapshot()
    }

    private fun sendUserResponse(
        instructionId: String,
        experimentId: String,
        stepId: String,
        response: String,
        comment: String?,
        rejected: String?,
    ) {
        val wire = RhmiDebugUserResponse(
            instructionId = instructionId,
            experimentId = experimentId,
            stepId = stepId,
            response = response,
            comment = comment,
            timestamp = nowIso(),
            rejected = rejected,
        )
        sendWire(DomainJson.json.encodeToString(wire))
    }

    private fun flushPendingChat() {
        if (!isWireReady()) return
        while (pendingOutboundChat.isNotEmpty()) {
            sendWire(pendingOutboundChat.removeFirst())
        }
    }

    private fun appendChat(line: RhmiLabChatLine) {
        val next = (_chat.value + line).takeLast(CHAT_HISTORY_MAX)
        _chat.value = next
        publishUi()
    }

    private fun nowIso(): String =
        DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.now().atZone(zoneId))

    internal data class OperatorSlot(
        val instructionId: String = "",
        val experimentId: String = "",
        val stepId: String = "",
        val stepIndex: Int = 0,
        val stepCount: Int = 0,
        val title: String = "",
        val text: String = "",
        val statusLine: String = "",
        val expectedHint: String = "",
        val responses: List<String> = emptyList(),
        val operatorBusy: Boolean = false,
        val lastStatus: String = "",
    )

    private data class MetaSlot(
        val cursorConnected: Boolean = false,
        val debugChannelOpen: Boolean = false,
        val debugMode: String = "OFF",
        val rhmiPhase: String = "RHMI OFF",
        val lastEvent: String? = null,
    )

    companion object {
        const val COMMENT_MAX = 2000
        const val CHAT_MAX = 4000
        private const val CHAT_HISTORY_MAX = 120
    }
}