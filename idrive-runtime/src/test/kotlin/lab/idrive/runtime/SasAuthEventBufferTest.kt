package lab.idrive.runtime

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import lab.idrive.security.SasAuthEvent
import lab.idrive.security.SasAuthPhase
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Regression: auth must not block when nothing collects [MyBmwTunnelSas.authEvents]. */
class SasAuthEventBufferTest {
    @Test
    fun `tryEmit survives many attempts without collectors`() {
        val events = MutableSharedFlow<SasAuthEvent>(
            extraBufferCapacity = 16,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        repeat(50) { attempt ->
            repeat(12) { step ->
                assertTrue(
                    events.tryEmit(SasAuthEvent(SasAuthPhase.START, mapOf("attempt" to attempt.toString()))),
                    "step $step attempt $attempt",
                )
            }
        }
    }
}