package lab.idrive.feature.rhmi

import java.util.Collections
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.runtime.CallResult
import lab.idrive.runtime.EtchSession
import lab.idrive.protocol.stream.StreamItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiLiveId5PayloadTest {
    companion object {
        private const val T0 = 1_798_844_000_000L

        private fun strings() = mapOf(
            PidriveDescriptionIds.ShellNowPlaying.TRACK to "t",
            PidriveDescriptionIds.ShellNowPlaying.ARTIST to "a",
            PidriveDescriptionIds.ShellNowPlaying.ALBUM to "b",
            PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS to "p",
            PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS to "d",
        )

        private class NoopSession : EtchSession {
            override val incoming = kotlinx.coroutines.flow.MutableSharedFlow<StreamItem>(extraBufferCapacity = 8)
            override val simulatorOnly = false
            private var id = 1L
            override fun nextId(): Long = id++
            override suspend fun send(frame: ByteArray) = true
            override suspend fun call(
                frame: ByteArray,
                resultName: String,
                timeoutMs: Long,
                onOther: (StreamItem) -> Unit,
            ) = CallResult.TimedOut

            override suspend fun awaitClosed() {}
        }
    }

    @Test
    fun brake_tap_cover_bytes_show_pressed_then_released() = runBlocking {
        var now = T0
        val lastChartTag = AtomicReference<String>()
        val renderer = FahrerprofilChartRenderer { brake, clutch, stale ->
            val tag = "${brake == true}${clutch == true}$stale"
            lastChartTag.set(tag)
            val bytes = tag.toByteArray()
            FahrerprofilChartBytes(bytes, bytes)
        }
        val flow = MutableStateFlow(
            Id5LivePayload(
                Id5LiveScene(strings = strings(), motionSignature = 1, brakePressed = true, lastCdsEventMs = T0),
                renderer,
            ),
        )
        val pub = RhmiLiveId5Payload(0, flow, tickMs = 50, nowMs = { now })
        val coverTags = Collections.synchronizedList(mutableListOf<String>())
        val job = launch {
            pub.publish(
                session = NoopSession(),
                handle = 7,
                encoding = LinkEncoding.TCP_ETCH,
                sendFrame = { frame, await ->
                    if (frame.fields["modelId"] == "${PidriveDescriptionIds.ShellNowPlaying.COVER_BIG}") {
                        coverTags += lastChartTag.get()
                    }
                    RhmiLiveSetDataResult(true, if (await) 50 else null)
                },
                onFailure = {},
            )
        }
        kotlinx.coroutines.delay(150)
        now = T0 + 100
        flow.value = Id5LivePayload(
            Id5LiveScene(strings = strings(), motionSignature = 1, brakePressed = false, lastCdsEventMs = T0),
            renderer,
        )
        kotlinx.coroutines.delay(150)
        now = T0 + 750
        flow.value = Id5LivePayload(
            Id5LiveScene(strings = strings(), motionSignature = 1, brakePressed = false, lastCdsEventMs = T0),
            renderer,
        )
        kotlinx.coroutines.delay(200)
        job.cancel()

        assertTrue(coverTags.any { it.startsWith("true") })
        assertTrue(coverTags.any { it.startsWith("false") })
    }

    @Test
    fun first_cycle_emits_required_shell_text_models() = runBlocking {
        var now = T0
        val published = Collections.synchronizedList(mutableListOf<Int>())
        val renderer = FahrerprofilChartRenderer { _, _, _ ->
            FahrerprofilChartBytes(byteArrayOf(1), byteArrayOf(1))
        }
        val pub = RhmiLiveId5Payload(
            0,
            flowOf(Id5LivePayload(Id5LiveScene(strings = strings(), lastCdsEventMs = T0), renderer)),
            tickMs = 20,
            nowMs = { now },
        )
        val job = launch {
            pub.publish(
                session = NoopSession(),
                handle = 7,
                encoding = LinkEncoding.TCP_ETCH,
                sendFrame = { frame, _ ->
                    frame.fields["modelId"]?.toIntOrNull()?.let { published += it }
                    RhmiLiveSetDataResult(true, 10)
                },
                onFailure = {},
            )
        }
        kotlinx.coroutines.delay(400)
        job.cancel()

        assertTrue(PidriveDescriptionIds.ShellNowPlaying.TRACK in published)
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.ARTIST in published)
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.ALBUM in published)
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.PLAYBACK_PROGRESS in published)
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.DOWNLOAD_PROGRESS in published)
        assertTrue(PidriveDescriptionIds.ShellNowPlaying.COVER_BIG in published)
    }

    @Test
    fun publish_released_brake_clears_while_motion_continues() = runBlocking {
        var now = T0
        val lastTag = AtomicReference<String>()
        val renderer = FahrerprofilChartRenderer { brake, _, stale ->
            val tag = "${brake == true} false $stale"
            lastTag.set(tag)
            val bytes = tag.toByteArray()
            FahrerprofilChartBytes(bytes, bytes)
        }
        val flow = MutableStateFlow(
            Id5LivePayload(
                Id5LiveScene(strings = strings(), motionSignature = 0, lastCdsEventMs = T0),
                renderer,
            ),
        )
        val coverTags = Collections.synchronizedList(mutableListOf<String>())
        val job = launch {
            val pub = RhmiLiveId5Payload(0, flow, tickMs = 50, nowMs = { now })
            pub.publish(
                session = NoopSession(),
                handle = 7,
                encoding = LinkEncoding.TCP_ETCH,
                sendFrame = { frame, await ->
                    if (frame.fields["modelId"] == "${PidriveDescriptionIds.ShellNowPlaying.COVER_BIG}") {
                        lastTag.get()?.let { coverTags += it }
                    }
                    RhmiLiveSetDataResult(true, if (await) 30 else null)
                },
                onFailure = {},
            )
        }
        for (t in 0..8_000 step 100) {
            now = T0 + t
            val brake = t in 1_000..2_500
            flow.value = Id5LivePayload(
                Id5LiveScene(
                    strings = strings(),
                    motionSignature = t / 100,
                    brakePressed = brake,
                    clutchPressed = false,
                    lastCdsEventMs = now,
                ),
                renderer,
            )
            kotlinx.coroutines.delay(30)
        }
        job.cancel()
        assertTrue(coverTags.any { it.startsWith("true") })
        assertTrue(coverTags.takeLast(5).all { it.startsWith("false") })
    }

    @Test
    fun publish_keeps_motion_live_when_only_cds_clock_advances() = runBlocking {
        var now = T0
        val lastStale = AtomicReference<Boolean>()
        val renderer = FahrerprofilChartRenderer { _, _, stale ->
            lastStale.set(stale)
            val bytes = stale.toString().toByteArray()
            FahrerprofilChartBytes(bytes, bytes)
        }
        val flow = MutableStateFlow(
            Id5LivePayload(
                Id5LiveScene(
                    strings = strings(),
                    motionSignature = 1,
                    brakePressed = false,
                    lastCdsEventMs = T0,
                ),
                renderer,
            ),
        )
        val staleFlags = Collections.synchronizedList(mutableListOf<Boolean>())
        val job = launch {
            val pub = RhmiLiveId5Payload(0, flow, tickMs = 50, nowMs = { now })
            pub.publish(
                session = NoopSession(),
                handle = 7,
                encoding = LinkEncoding.TCP_ETCH,
                sendFrame = { frame, await ->
                    if (frame.fields["modelId"] == "${PidriveDescriptionIds.ShellNowPlaying.COVER_BIG}") {
                        lastStale.get()?.let { staleFlags += it }
                    }
                    RhmiLiveSetDataResult(true, if (await) 20 else null)
                },
                onFailure = {},
            )
        }
        repeat(12) { i ->
            now = T0 + i * 500L
            flow.value = Id5LivePayload(
                Id5LiveScene(
                    strings = strings(),
                    motionSignature = 1,
                    brakePressed = false,
                    lastCdsEventMs = now,
                ),
                renderer,
            )
            kotlinx.coroutines.delay(80)
        }
        job.cancel()
        assertTrue(staleFlags.isNotEmpty())
        assertTrue(staleFlags.all { !it })
    }
}