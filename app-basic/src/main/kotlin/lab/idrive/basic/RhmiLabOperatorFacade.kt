package lab.idrive.basic

import kotlinx.coroutines.flow.StateFlow

/** Read-only snapshot for the LAB tab (release shows empty / tab hidden). */
data class RhmiLabUiSnapshot(
    val cursorConnected: Boolean = false,
    /** Debug server listening (RPC/TRACE); chat does not require car SAS auth. */
    val debugChannelOpen: Boolean = false,
    val debugMode: String = "OFF",
    val rhmiPhase: String = "OFF",
    val experimentId: String = "",
    val stepLabel: String = "",
    val statusLine: String = "",
    val instructionTitle: String = "",
    val instructionText: String = "",
    val expectedHint: String = "",
    val activeResponses: List<String> = emptyList(),
    val instructionId: String = "",
    val lastEvent: String? = null,
    val operatorBusy: Boolean = false,
    val lastOperatorStatus: String = "",
    val chatMessages: List<RhmiLabChatLine> = emptyList(),
) {
    companion object {
        val EMPTY = RhmiLabUiSnapshot()
    }
}

data class RhmiLabChatLine(
    val messageId: String,
    val timestamp: String,
    val text: String,
    val fromOperator: Boolean,
)

internal interface RhmiLabOperatorFacade {
    val uiState: StateFlow<RhmiLabUiSnapshot>

    fun submitOperatorResponse(response: String, comment: String?)

    fun sendChat(text: String)
}

internal object EmptyRhmiLabOperatorFacade : RhmiLabOperatorFacade {
    override val uiState: StateFlow<RhmiLabUiSnapshot> =
        kotlinx.coroutines.flow.MutableStateFlow(RhmiLabUiSnapshot.EMPTY)

    override fun submitOperatorResponse(response: String, comment: String?) = Unit

    override fun sendChat(text: String) = Unit
}