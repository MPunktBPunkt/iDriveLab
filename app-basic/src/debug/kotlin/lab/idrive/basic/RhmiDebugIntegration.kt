package lab.idrive.basic

import lab.idrive.basic.debug.RhmiDebugChannel
import lab.idrive.basic.debug.RhmiDebugChannelMode
import lab.idrive.basic.debug.RhmiLabOperatorFacadeImpl
import lab.idrive.domain.BasicFieldEvent
import lab.idrive.feature.rhmi.RhmiDebugPort

internal val BasicApplication.rhmiDebugChannel: RhmiDebugChannel
    get() = (rhmiDebug as RhmiDebugBridgeImpl).channel

internal fun rhmiDebugBridge(app: BasicApplication): RhmiDebugBridge =
    RhmiDebugBridgeImpl(RhmiDebugChannel(app))

internal class RhmiDebugBridgeImpl(
    val channel: RhmiDebugChannel,
) : RhmiDebugBridge {
    override val labOperator: RhmiLabOperatorFacade =
        RhmiLabOperatorFacadeImpl(channel.labOperatorCoordinator)

    override fun bindRhmiPhase(phase: () -> String) = channel.bindRhmiPhase(phase)

    override fun attachMenuPort(port: RhmiDebugPort?) = channel.attachMenuDebugPort(port)

    override fun onFieldEvent(event: BasicFieldEvent) = channel.onFieldEvent(event)

    override fun createMenuDebugPort(): RhmiDebugPort = RhmiDebugPort()

    override fun rawEtchEnabled(): Boolean =
        channel.settings().channelMode == RhmiDebugChannelMode.RAW_ETCH ||
            channel.settings().channelMode == RhmiDebugChannelMode.RPC
}