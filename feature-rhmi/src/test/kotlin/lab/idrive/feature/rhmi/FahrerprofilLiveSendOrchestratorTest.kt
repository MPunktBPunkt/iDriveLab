package lab.idrive.feature.rhmi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FahrerprofilLiveSendOrchestratorTest {
    private fun payload(
        brake: Boolean? = false,
        clutch: Boolean? = false,
        motion: Int = 0,
        jpeg: ByteArray = byteArrayOf(1),
    ) = Id5LivePayload(
        strings = mapOf(447 to "50 · 2000"),
        images = mapOf(456 to jpeg),
        brakePressed = brake,
        clutchPressed = clutch,
        motionSignature = motion,
        lastCdsEventMs = 0L,
    )

    @Test
    fun brake_tap_holds_pressed_for_600ms_before_released_shows() {
        val o = FahrerprofilLiveSendOrchestrator()
        o.onPayload(payload(brake = true), 0, 0)
        val first = o.decide(0)
        assertNotNull(first?.image)
        o.markImageDispatched(0)
        o.onImageAck(50, 0)
        o.onPayload(payload(brake = false), 100, 100)
        o.tick(100)
        val hold = o.decide(200)
        assertNull(hold?.image)
        assertTrue(o.displayPedals().brakePressed == true)
        o.onPayload(payload(brake = false), 650, 650)
        o.tick(650)
        o.onPayload(payload(brake = false), 700, 700)
        val release = o.decide(700)
        assertNotNull(release?.image)
    }

    @Test
    fun twenty_pedal_edges_within_burst_cap() {
        val o = FahrerprofilLiveSendOrchestrator()
        var sent = 0
        for (i in 1..20) {
            val t = i * 50L
            val p = payload(brake = i % 2 == 1, motion = i, jpeg = byteArrayOf(i.toByte()))
            o.onPayload(p, t, t)
            val plan = o.decide(t)
            if (plan?.image != null) {
                sent++
                o.markImageDispatched(t)
                o.onImageAck(100, t)
            }
        }
        assertTrue(sent <= 4)
    }

    @Test
    fun slow_ack_widens_motion_gap() {
        val o = FahrerprofilLiveSendOrchestrator()
        o.onPayload(payload(motion = 1), 0, 0)
        val start = o.decide(0)
        assertNotNull(start?.image)
        o.markImageDispatched(0)
        repeat(4) { o.onImageAck(600, 0) }
        o.onPayload(payload(motion = 2, jpeg = byteArrayOf(2)), 300, 300)
        assertNull(o.decide(300)?.image)
        o.onPayload(payload(motion = 2, jpeg = byteArrayOf(2)), 1100, 1100)
        assertNotNull(o.decide(1100)?.image)
    }

    @Test
    fun image_timeout_clears_inflight() {
        val o = FahrerprofilLiveSendOrchestrator(imageTimeoutMs = 2_000)
        o.onPayload(payload(brake = false), 0, 0)
        o.decide(0)?.let {
            o.markImageDispatched(0)
        }
        assertTrue(o.checkImageTimeout(2_500))
        assertEquals(1, o.imageTimeoutCount())
        val next = o.decide(2_500)
        assertNotNull(next?.image)
    }

    @Test
    fun texts_skip_636_637() {
        val o = FahrerprofilLiveSendOrchestrator()
        val p = Id5LivePayload(
            strings = mapOf(636 to "a", 637 to "b", 447 to "x"),
            images = mapOf(456 to byteArrayOf(1)),
            brakePressed = false,
            clutchPressed = false,
            lastCdsEventMs = 0,
        )
        o.onPayload(p, 0, 0)
        val batch = o.decide(0)?.texts?.models.orEmpty()
        assertFalse(batch.containsKey(636))
        assertFalse(batch.containsKey(637))
        assertTrue(batch.containsKey(447))
    }
}