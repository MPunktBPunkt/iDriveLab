package lab.idrive.protocol.etch

/** Etch `args` map values for `rhmi_triggerEvent` (AAIdrive / DESCRIPTION-FACT shapes). */
sealed class RhmiTriggerArg {
    data class State(val stateId: Int) : RhmiTriggerArg()
    data class Component(val componentId: Int) : RhmiTriggerArg()
    data class Index(val value: Int) : RhmiTriggerArg()
    data class BoolValue(val value: Boolean) : RhmiTriggerArg()
    data object NullArg : RhmiTriggerArg()

    fun encode(): ByteArray = when (this) {
        is State -> EtchInts.encode(stateId.toLong())
        is Component -> EtchInts.encode(componentId.toLong())
        is Index -> EtchInts.encode(value.toLong())
        is BoolValue -> EtchNested.encodeBool(value)
        NullArg -> EtchNested.encodeNull()
    }
}