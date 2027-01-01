package lab.idrive.feature.rhmi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FahrerprofilImageSendPolicyTest {
    @Test
    fun step4_pedal_change_sends_one_image() {
        val policy = FahrerprofilImageSendPolicy()
        val first = policy.shouldSend(
            nowMs = 1000,
            jpegSignature = 1,
            pedalChanged = true,
            motionChanged = false,
        )
        assertTrue(first.send)
        assertEquals(FahrerprofilImageSendPolicy.Reason.PEDAL, first.reason)
        val second = policy.shouldSend(
            nowMs = 1005,
            jpegSignature = 1,
            pedalChanged = true,
            motionChanged = false,
        )
        assertFalse(second.send)
    }

    @Test
    fun step4_twenty_pedal_edges_in_one_second_at_most_four_frames() {
        val policy = FahrerprofilImageSendPolicy()
        val times = (1..20).map { 1000L + it * 50 }
        val sent = mutableListOf<Long>()
        times.forEachIndexed { i, t ->
            val d = policy.shouldSend(
                nowMs = t,
                jpegSignature = i,
                pedalChanged = true,
                motionChanged = false,
            )
            if (d.send) sent += t
        }
        assertEquals(4, sent.size)
        assertEquals(1800L, sent.last())
    }

    @Test
    fun step4_slow_ack_widens_interval() {
        val policy = FahrerprofilImageSendPolicy(minIntervalMs = 250, slowIntervalMs = 1000)
        repeat(4) { policy.onImageAck(600) }
        assertTrue((policy.averageAckMs() ?: 0) > 400)
        policy.shouldSend(
            nowMs = 0,
            jpegSignature = 1,
            pedalChanged = false,
            motionChanged = true,
            forceStart = true,
        )
        val blocked = policy.shouldSend(
            nowMs = 500,
            jpegSignature = 2,
            pedalChanged = false,
            motionChanged = true,
        )
        assertFalse(blocked.send)
        val ok = policy.shouldSend(
            nowMs = 1100,
            jpegSignature = 2,
            pedalChanged = false,
            motionChanged = true,
        )
        assertTrue(ok.send)
    }
}