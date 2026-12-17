package lab.idrive.runtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ConnectionDiagLogTest {
    @Test
    fun ringBufferKeepsLatest() {
        val tag = "ring-${System.nanoTime()}"
        repeat(90) { index ->
            ConnectionDiagLog.event(tag, index.toString())
        }
        val tagged = ConnectionDiagLog.snapshot().filter { it.tag == tag }
        assertEquals(80, tagged.size)
        assertEquals("10", tagged.first().message)
        assertEquals("89", tagged.last().message)
    }
}