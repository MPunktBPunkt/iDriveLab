package lab.idrive.protocol.etch

/** How `_result_*`.`result` was read from an Etch body. */
enum class EtchResultKind {
    INT,
    BOOL,
    STRING,
    BYTES,
    MISSING,
    MALFORMED,
}

data class EtchResultValue(
    val kind: EtchResultKind,
    val text: String = "",
)

object EtchResultField {
    fun read(data: ByteArray): EtchResultValue {
        val at = EtchFieldReader.valueOffset(data, EtchFields.result)
            ?: return EtchResultValue(EtchResultKind.MISSING)
        if (at >= data.size) return EtchResultValue(EtchResultKind.MALFORMED)
        return when (data[at]) {
            EtchConstants.TC_BOOL_TRUE -> EtchResultValue(EtchResultKind.BOOL, "true")
            EtchConstants.TC_BOOL_FALSE -> EtchResultValue(EtchResultKind.BOOL, "false")
            else -> {
                EtchInts.decode(data, at)?.let { return EtchResultValue(EtchResultKind.INT, it.value.toString()) }
                EtchStrings.decode(data, at)?.let { return EtchResultValue(EtchResultKind.STRING, it.text) }
                EtchFieldReader.bytesField(data, EtchFields.result)?.let {
                    return EtchResultValue(EtchResultKind.BYTES, "[${it.size} bytes]")
                }
                EtchResultValue(EtchResultKind.MALFORMED)
            }
        }
    }
}