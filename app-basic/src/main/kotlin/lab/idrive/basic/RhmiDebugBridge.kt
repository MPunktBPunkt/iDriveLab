package lab.idrive.basic

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.feature.rhmi.RhmiDebugPort

/** Debug-build RHMI lab channel; release supplies a no-op implementation. */
internal interface RhmiDebugBridge {
    fun bindRhmiPhase(phase: () -> String)

    fun attachMenuPort(port: RhmiDebugPort?)

    fun onFieldEvent(event: BasicFieldEvent)

    fun createMenuDebugPort(): RhmiDebugPort?

    fun rawEtchEnabled(): Boolean

    val labOperator: RhmiLabOperatorFacade
}