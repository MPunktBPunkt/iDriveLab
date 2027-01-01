package lab.idrive.protocol.etch

/**
 * Maps decoded RHMI callback `args` into [StreamItem.semantic] keys (F20-MEASURED grades in audit).
 */
object RhmiCallbackSemantics {
    fun fromArgs(
        method: String,
        eventId: Int?,
        args: Map<Int, EtchIntKeyedMap.Value>,
    ): Map<String, String> {
        val out = linkedMapOf<String, String>()
        fun intArg(key: Int): Long? = (args[key] as? EtchIntKeyedMap.Value.IntVal)?.v
        fun boolArg(key: Int): Boolean? = (args[key] as? EtchIntKeyedMap.Value.BoolVal)?.v
        fun strArg(key: Int): String? = (args[key] as? EtchIntKeyedMap.Value.StrVal)?.v

        when (method) {
            "rhmi_onActionEvent" -> {
                intArg(1)?.let { out["listIndex"] = it.toString() }
                strArg(8)?.let {
                    out["spellerTextLen"] = it.length.toString()
                    out["spellerText"] = it
                }
                boolArg(99)?.let { out["arg99"] = it.toString() }
                    ?: intArg(99)?.let { out["arg99"] = it.toString() }
            }
            "rhmi_onHmiEvent" -> when (eventId) {
                1 -> boolArg(4)?.let { out["focused"] = it.toString() }
                2 -> {
                    intArg(5)?.let { out["requestFrom"] = it.toString() }
                    intArg(6)?.let { out["requestCount"] = it.toString() }
                }
                11 -> boolArg(23)?.let { out["visible"] = it.toString() }
                    ?: intArg(23)?.let { out["visible"] = (it != 0L).toString() }
            }
        }
        return out
    }

    fun decodeArgsField(body: ByteArray): Map<Int, EtchIntKeyedMap.Value>? {
        val offset = EtchFieldReader.valueOffset(body, EtchFields.args) ?: return null
        return EtchIntKeyedMap.decodeAt(body, offset)
    }
}