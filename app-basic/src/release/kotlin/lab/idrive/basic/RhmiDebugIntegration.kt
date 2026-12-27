package lab.idrive.basic

import lab.idrive.domain.BasicFieldEvent
import lab.idrive.feature.rhmi.RhmiDebugPort

internal fun rhmiDebugBridge(app: BasicApplication): RhmiDebugBridge = object : RhmiDebugBridge {
    override fun bindRhmiPhase(phase: () -> String) = Unit

    override fun attachMenuPort(port: RhmiDebugPort?) = Unit

    override fun onFieldEvent(event: BasicFieldEvent) = Unit

    override fun createMenuDebugPort(): RhmiDebugPort? = null

    override fun rawEtchEnabled(): Boolean = false

    override val labOperator: RhmiLabOperatorFacade = EmptyRhmiLabOperatorFacade
}