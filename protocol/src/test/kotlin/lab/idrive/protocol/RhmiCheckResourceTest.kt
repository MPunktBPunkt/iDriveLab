package lab.idrive.protocol

import lab.idrive.protocol.etch.RhmiResourceCacheFlag
import lab.idrive.protocol.etch.parseRhmiResourceCacheFlag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RhmiCheckResourceTest {
    @Test
    fun rejectsMisleadingFlags() {
        for ((kind, value) in listOf(
            "STRING" to "1", "BYTES" to "0", "MISSING" to "true",
            "BOOL" to "1", "INT" to "false", "MALFORMED" to "true", "OTHER" to "0",
        )) {
            val reply = mapOf("resultKind" to kind, "result" to value)
            assertEquals(RhmiResourceCacheFlag.MALFORMED, parseRhmiResourceCacheFlag(reply))
            assertEquals(RhmiResourceCacheFlag.ERROR, parseRhmiResourceCacheFlag(reply + ("exceptionText" to "rejected")))
        }
    }

    @Test
    fun parseNumericAndBooleanResults() {
        assertEquals(RhmiResourceCacheFlag.CACHED, parseRhmiResourceCacheFlag(mapOf("result" to "1")))
        assertEquals(RhmiResourceCacheFlag.MISS, parseRhmiResourceCacheFlag(mapOf("result" to "0")))
        assertEquals(RhmiResourceCacheFlag.CACHED, parseRhmiResourceCacheFlag(mapOf("result" to "true")))
        assertEquals(RhmiResourceCacheFlag.MISS, parseRhmiResourceCacheFlag(mapOf("result" to "false")))
        assertEquals(RhmiResourceCacheFlag.UNKNOWN, parseRhmiResourceCacheFlag(emptyMap()))
        assertEquals(RhmiResourceCacheFlag.ERROR, parseRhmiResourceCacheFlag(mapOf("exceptionText" to "nope")))
        assertEquals(
            RhmiResourceCacheFlag.MALFORMED,
            parseRhmiResourceCacheFlag(mapOf("resultKind" to "MALFORMED")),
        )
    }
}