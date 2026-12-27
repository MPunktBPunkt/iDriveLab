package lab.idrive.basic.debug

import kotlinx.coroutines.flow.StateFlow
import lab.idrive.basic.RhmiLabOperatorFacade

internal class RhmiLabOperatorFacadeImpl(
    private val coordinator: RhmiLabOperatorCoordinator,
) : RhmiLabOperatorFacade {
    override val uiState: StateFlow<lab.idrive.basic.RhmiLabUiSnapshot> = coordinator.uiState

    override fun submitOperatorResponse(response: String, comment: String?) {
        coordinator.submitOperatorResponse(response, comment)
    }

    override fun sendChat(text: String) {
        coordinator.sendChat(text)
    }
}