package lab.idrive.protocol

import lab.idrive.protocol.etch.EtchFields
import lab.idrive.protocol.etch.EtchResultField
import lab.idrive.protocol.etch.EtchResultKind
import lab.idrive.protocol.etch.EtchStruct
import lab.idrive.protocol.etch.EtchSdbm
import lab.idrive.protocol.etch.EtchNested
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EtchResultFieldTest {
    @Test
    fun readBooleanAndIntegerResults() {
        val boolTrue = resultBody(EtchNested.encodeBool(true))
        assertEquals(EtchResultKind.BOOL, EtchResultField.read(boolTrue).kind)
        assertEquals("true", EtchResultField.read(boolTrue).text)

        val boolFalse = resultBody(EtchNested.encodeBool(false))
        assertEquals("false", EtchResultField.read(boolFalse).text)

        val intBody = resultBody(lab.idrive.protocol.etch.EtchInts.encode(1))
        assertEquals(EtchResultKind.INT, EtchResultField.read(intBody).kind)
        assertEquals("1", EtchResultField.read(intBody).text)
    }

    private fun resultBody(resultBytes: ByteArray): ByteArray =
        EtchStruct.encodeTop(
            EtchSdbm.bmwRemoting("_result_rhmi_checkResource"),
            listOf(EtchFields.result to resultBytes),
        )
}