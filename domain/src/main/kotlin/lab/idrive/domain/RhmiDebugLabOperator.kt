package lab.idrive.domain

import kotlinx.serialization.Serializable

/** Host → phone: current human-in-the-loop step (no RHMI research semantics in the APK). */
@Serializable
data class RhmiDebugInstruction(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_instruction",
    val instructionId: String,
    val experimentId: String = "",
    val stepId: String = "",
    val stepIndex: Int = 0,
    val stepCount: Int = 0,
    val title: String = "",
    val text: String,
    val statusLine: String = "",
    val expectedHint: String = "",
    val responses: List<String> = emptyList(),
)

/** Host → phone: dismiss current instruction UI (optional). */
@Serializable
data class RhmiDebugInstructionClear(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_instruction_clear",
    val experimentId: String = "",
)

/** Phone → host: operator button or observation answer. */
@Serializable
data class RhmiDebugUserResponse(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_user_response",
    val instructionId: String,
    val experimentId: String = "",
    val stepId: String = "",
    val response: String,
    val comment: String? = null,
    val timestamp: String,
    val rejected: String? = null,
)

/** Bidirectional chat (communication only; never executes RPC). */
@Serializable
data class RhmiDebugChatMessage(
    val protocol: Int = RhmiDebugProtocol.VERSION,
    val type: String = "debug_chat_message",
    val messageId: String,
    val timestamp: String,
    val text: String,
    val author: String = "operator",
)