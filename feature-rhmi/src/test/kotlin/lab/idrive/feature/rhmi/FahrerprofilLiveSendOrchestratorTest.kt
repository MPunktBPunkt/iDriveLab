package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class FahrerprofilLiveSendOrchestratorTest {
    companion object {
        private const val T0 = 1_798_844_000_000L

        private fun chartTag(displayBrake: Boolean?, displayClutch: Boolean?, motionStale: Boolean): String {
            val b = when (displayBrake) {
                true -> 'B'
                false -> 'b'
                null -> '?'
            }
            val c = when (displayClutch) {
                true -> 'C'
                false -> 'c'
                null -> '?'
            }
            val s = if (motionStale) 'S' else 's'
            return "$b$c$s"
        }

        private val testRenderer = FahrerprofilChartRenderer { brake, clutch, stale ->
            val tag = chartTag(brake, clutch, stale).toByteArray()
            FahrerprofilChartBytes(tag, tag)
        }

        private fun shellStrings(): Map<Int, String> = mapOf(
            PidriveDescriptionIds.ShellNowPlaying.TRACK to "50 · 2000",
            PidriveDescriptionIds.ShellNowPlaying.ARTIST to "artist",
            PidriveDescriptionIds.ShellNowPlaying.ALBUM to "album 2",
            PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS to "||||",
            PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS to "====",
        )

        private fun scene(
            brake: Boolean? = false,
            clutch: Boolean? = false,
            motion: Int = 0,
            strings: Map<Int, String> = shellStrings(),
            lastCds: Long? = T0,
        ) = Id5LiveScene(
            strings = strings,
            motionSignature = motion,
            brakePressed = brake,
            clutchPressed = clutch,
            lastCdsEventMs = lastCds,
        )

        private fun renderPlanImage(plan: FahrerprofilLiveSendOrchestrator.Plan): String {
            val image = plan.image ?: error("no image")
            return chartTag(image.displayBrake, image.displayClutch, image.motionStale)
        }
    }

  private fun step(
        o: FahrerprofilLiveSendOrchestrator,
        s: Id5LiveScene,
        nowMs: Long,
        ackMs: Long? = 50,
    ): FahrerprofilLiveSendOrchestrator.Plan? {
        o.ingest(s, nowMs)
        val plan = o.decide(nowMs) ?: return null
        val image = plan.image
        if (image != null) {
            val tag = renderPlanImage(plan)
            val rendered = testRenderer.render(image.displayBrake, image.displayClutch, image.motionStale)
            assertEquals(tag, String(rendered.coverBig))
            o.onImageDispatched(nowMs, image.displayBrake, image.displayClutch, image.motionStale, s.motionSignature)
            if (ackMs != null) o.onImageAck(ackMs)
        }
        return plan
    }

    @ParameterizedTest
    @ValueSource(longs = [50, 100, 200, 240])
    fun brake_tap_holds_pressed_then_released(brakeMs: Long) {
        val o = FahrerprofilLiveSendOrchestrator()
        val pressEnd = T0 + brakeMs
        val first = step(o, scene(brake = true, motion = 1), T0)
        assertNotNull(first?.image)
        assertEquals("Bcs", renderPlanImage(first!!))

        step(o, scene(brake = false, motion = 1), pressEnd)
        val duringHold = o.decide(pressEnd + 50)
        assertNull(duringHold?.image)

        val afterHold = step(o, scene(brake = false, motion = 1), T0 + 700)
        assertNotNull(afterHold?.image)
        assertEquals("bcs", renderPlanImage(afterHold!!))
    }

    @Test
    fun brake_100ms_after_motion_send_with_200ms_ack() {
        val o = FahrerprofilLiveSendOrchestrator()
        step(o, scene(motion = 1), T0, ackMs = 200)
        val brakeOn = T0 + 300
        val pressed = step(o, scene(brake = true, motion = 1), brakeOn)
        assertNotNull(pressed?.image)
        assertEquals("Bcs", renderPlanImage(pressed!!))

        step(o, scene(brake = false, motion = 1), brakeOn + 150)
        assertNull(o.decide(brakeOn + 200)?.image)

        val released = step(o, scene(brake = false, motion = 1), brakeOn + 800)
        assertNotNull(released?.image)
        assertEquals("bcs", renderPlanImage(released!!))
    }

    @Test
    fun motion_during_pedal_hold_keeps_pressed_chart() {
        val o = FahrerprofilLiveSendOrchestrator()
        step(o, scene(brake = true, motion = 1), T0)
        step(o, scene(brake = false, motion = 1), T0 + 100)
        val motionWhileHold = step(o, scene(brake = false, motion = 99), T0 + 300, ackMs = 50)
        assertNotNull(motionWhileHold?.image)
        assertEquals(FahrerprofilLiveSendOrchestrator.ImageReason.MOTION, motionWhileHold?.image?.reason)
        assertEquals("Bcs", renderPlanImage(motionWhileHold!!))
    }

    @Test
    fun first_tick_sends_all_shell_text_models() {
        val o = FahrerprofilLiveSendOrchestrator()
        o.ingest(scene(), T0)
        val texts = o.decide(T0)?.texts?.models.orEmpty()
        assertEquals(
            setOf(447, 445, 446, 462, 463),
            texts.keys,
        )
    }

    @Test
    fun sixty_seconds_motion_capped_and_motion_reason_only() {
        val o = FahrerprofilLiveSendOrchestrator()
        var images = 0
        var texts447 = 0
        var t = T0
        val end = T0 + 60_000
        var motion = 0
        while (t <= end) {
            motion++
            val plan = step(o, scene(motion = motion, strings = shellStrings(), lastCds = t), t, ackMs = 50)
            if (plan?.image != null) {
                images++
                assertTrue(
                    plan.image!!.reason == FahrerprofilLiveSendOrchestrator.ImageReason.MOTION ||
                        plan.image!!.reason == FahrerprofilLiveSendOrchestrator.ImageReason.START,
                )
            }
            texts447 += plan?.texts?.models?.containsKey(447)?.let { if (it) 1 else 0 } ?: 0
            t += 300
        }
        assertTrue(images <= 121)
        assertTrue(texts447 <= 61)
    }

    @Test
    fun sixty_seconds_slow_ack_limits_images_and_serializes_inflight() {
        val o = FahrerprofilLiveSendOrchestrator()
        var images = 0
        var overlap = false
        var t = T0
        val end = T0 + 60_000
        var motion = 0
        while (t <= end) {
            motion++
            o.ingest(scene(motion = motion), t)
            val plan = o.decide(t)
            if (plan?.image != null) {
                if (o.checkImageTimeout(t)) overlap = true
                val img = plan.image!!
                o.onImageDispatched(t, img.displayBrake, img.displayClutch, img.motionStale, motion)
                images++
                o.onImageAck(600)
            }
            t += 300
        }
        assertTrue(images <= 61)
        assertFalse(overlap)
    }

    @Test
    fun cds_stale_sends_single_gray_image() {
        val o = FahrerprofilLiveSendOrchestrator()
        step(o, scene(motion = 1, lastCds = T0), T0)
        val staleAt = T0 + 5_001
        val stale = step(o, scene(motion = 1, lastCds = T0), staleAt)
        assertNotNull(stale?.image)
        assertEquals(FahrerprofilLiveSendOrchestrator.ImageReason.STALE, stale?.image?.reason)
        assertEquals("bcS", renderPlanImage(stale!!))
        val again = o.decide(staleAt + 1_000)
        assertNull(again?.image)
    }

    @Test
    fun missing_ack_allows_progress_after_timeout() {
        val o = FahrerprofilLiveSendOrchestrator(imageTimeoutMs = 2_000)
        o.ingest(scene(), T0)
        val first = o.decide(T0)
        assertNotNull(first?.image)
        val img = first!!.image!!
        o.onImageDispatched(T0, img.displayBrake, img.displayClutch, img.motionStale, 0)
        assertTrue(o.checkImageTimeout(T0 + 2_500))
        assertEquals(1, o.imageTimeoutCount())
        val next = step(o, scene(motion = 2), T0 + 2_500)
        assertNotNull(next?.image)
    }

    @Test
    fun slow_ack_widens_motion_gap() {
        val o = FahrerprofilLiveSendOrchestrator()
        step(o, scene(motion = 1), T0, ackMs = 600)
        step(o, scene(motion = 2), T0 + 500, ackMs = 600)
        repeat(2) { o.onImageAck(600) }
        o.ingest(scene(motion = 3), T0 + 800)
        assertNull(o.decide(T0 + 800)?.image)
        val later = step(o, scene(motion = 3), T0 + 1_600)
        assertNotNull(later?.image)
    }

    @Test
    fun texts_skip_636_637() {
        val o = FahrerprofilLiveSendOrchestrator()
        val strings = shellStrings() +
            mapOf(
                PidriveDescriptionIds.MultimediaInfoPath.TEXT1 to "a",
                PidriveDescriptionIds.MultimediaInfoPath.TEXT2 to "b",
            )
        o.ingest(scene(strings = strings), T0)
        val batch = o.decide(T0)?.texts?.models.orEmpty()
        assertFalse(batch.containsKey(PidriveDescriptionIds.MultimediaInfoPath.TEXT1))
        assertFalse(batch.containsKey(PidriveDescriptionIds.MultimediaInfoPath.TEXT2))
        assertTrue(batch.containsKey(PidriveDescriptionIds.ShellNowPlaying.TRACK))
    }

    @Test
    fun twenty_pedal_edges_within_burst_cap() {
        val o = FahrerprofilLiveSendOrchestrator()
        var sent = 0
        for (i in 1..20) {
            val t = T0 + i * 50L
            val plan = step(o, scene(brake = i % 2 == 1, motion = i), t)
            if (plan?.image != null) sent++
        }
        assertTrue(sent <= 4)
    }

    private fun drive(untilMs: Long, brakeAt: (Long) -> Boolean): List<Pair<Long, String>> {
        val o = FahrerprofilLiveSendOrchestrator()
        val sent = mutableListOf<Pair<Long, String>>()
        for (t in 0..untilMs step 50) {
            val plan = step(
                o,
                scene(brake = brakeAt(t), motion = (t / 100).toInt(), lastCds = T0 + t),
                T0 + t,
            )
            if (plan?.image != null) sent += t to renderPlanImage(plan)
        }
        return sent
    }

    @Test
    fun released_brake_clears_while_motion_continues() {
        val sent = drive(8_000) { it in 1_000..2_500 }
        assertTrue(sent.any { it.second == "Bcs" })
        assertTrue(sent.filter { it.first > 3_200 }.all { it.second == "bcs" })
    }

    @Test
    fun tap_inside_image_gap_is_still_shown() {
        val sent = drive(4_000) { it in 1_050..1_100 }
        assertTrue(sent.any { it.second == "Bcs" })
        assertEquals("bcs", sent.last().second)
    }

    @Test
    fun tap_during_hu_reply_is_still_shown() {
        val o = FahrerprofilLiveSendOrchestrator()
        step(o, scene(motion = 1), T0, ackMs = null)
        o.ingest(scene(brake = true, motion = 1), T0 + 50)
        o.ingest(scene(brake = false, motion = 1), T0 + 150)
        assertNull(o.decide(T0 + 200)?.image)
        o.onImageAck(400)
        assertEquals("Bcs", renderPlanImage(step(o, scene(motion = 1), T0 + 400)!!))
        assertNull(step(o, scene(motion = 1), T0 + 900)?.image)
        assertEquals("bcs", renderPlanImage(step(o, scene(motion = 1), T0 + 1_050)!!))
    }

    @Test
    fun lost_image_is_sent_again() {
        val o = FahrerprofilLiveSendOrchestrator()
        step(o, scene(motion = 1), T0, ackMs = null)
        o.onImageTimeout()
        assertNotNull(step(o, scene(motion = 1), T0 + 2_100)?.image)
    }
}