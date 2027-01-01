package lab.idrive.feature.rhmi

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.EtchSession

class RhmiLiveId5Payload(
    val refreshActionId: Int,
    private val payloads: Flow<Id5LivePayload>,
    private val tickMs: Long = 100L,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    @Volatile
    var state24Focused: Boolean? = null

    internal suspend fun publish(
        session: EtchSession,
        handle: Int,
        encoding: LinkEncoding,
        sendFrame: RhmiLiveSendFrame,
        onFailure: suspend (Int) -> Unit,
    ) {
        coroutineScope {
            val orchestrator = FahrerprofilLiveSendOrchestrator()
            val ingestLock = Mutex()
            val sendLock = Mutex()
            var latest: Id5LivePayload? = null
            var lastCoverSmallAtMs: Long? = null
            var lastRecordingImage471: Int? = null

            suspend fun runSendCycle() {
                val now = nowMs()
                val (payload, plan) = ingestLock.withLock {
                    val current = latest ?: return
                    if (!current.scene.state24Visible) return
                    orchestrator.onState24Focus(state24Focused)
                    val decided = orchestrator.decide(now) ?: return
                    decided.image?.let {
                        orchestrator.onImageDispatched(
                            now,
                            it.displayBrake,
                            it.displayClutch,
                            it.motionStale,
                            current.scene.motionSignature,
                        )
                    }
                    current to decided
                }

                val imagePlan = plan.image
                val chart = imagePlan?.let {
                    payload.renderChart.render(
                        it.displayBrake,
                        it.displayClutch,
                        it.motionStale,
                    )
                }
                if (imagePlan != null && chart != null) {
                    val frame = session.imageFrame(
                        handle,
                        PidriveDescriptionIds.ShellNowPlaying.COVER_BIG,
                        chart.coverBig,
                        encoding,
                    )
                    val result = sendFrame(frame, true)
                    ingestLock.withLock {
                        when {
                            !result.sent -> orchestrator.onImageNotSent()
                            result.replyMs != null -> orchestrator.onImageAck(result.replyMs)
                            else -> orchestrator.onImageTimeout()
                        }
                    }
                    if (!result.sent) {
                        onFailure(PidriveDescriptionIds.ShellNowPlaying.COVER_BIG)
                        return
                    }
                    ConnectionDiagLog.event(
                        "rhmi",
                        "fahrerprofil_cover",
                        mapOf(
                            "bytes" to chart.coverBig.size.toString(),
                            "reason" to imagePlan.reason.name.lowercase(),
                            "replyMs" to (result.replyMs?.toString() ?: "timeout"),
                            "timeouts" to orchestrator.imageTimeoutCount().toString(),
                        ),
                    )
                    val lastSmall = lastCoverSmallAtMs
                    val now2 = nowMs()
                    if (lastSmall == null || now2 - lastSmall >= 30_000L) {
                        if (sendFrame(
                                session.imageFrame(
                                    handle,
                                    PidriveDescriptionIds.ShellNowPlaying.COVER_SMALL,
                                    chart.coverSmall,
                                    encoding,
                                ),
                                false,
                            ).sent
                        ) {
                            lastCoverSmallAtMs = now2
                        }
                    }
                }

                for ((id, text) in plan.texts.models) {
                    if (!sendFrame(session.dataFrame(handle, id, text, encoding), false).sent) {
                        onFailure(id)
                        return
                    }
                }
                val image471 = payload.scene.recordingToolbarImageId
                if (image471 != null && image471 != lastRecordingImage471) {
                    if (sendFrame(
                            session.imageIdFrame(handle, 471, image471, encoding),
                            false,
                        ).sent
                    ) {
                        lastRecordingImage471 = image471
                    }
                }
            }

            launch {
                while (isActive) {
                    delay(tickMs)
                    sendLock.withLock { runSendCycle() }
                }
            }
            // No content filter: unchanged values still prove that CDS is alive.
            payloads.conflate()
                .collect { payload ->
                    ingestLock.withLock {
                        latest = payload
                        orchestrator.ingest(payload.scene, nowMs())
                    }
                    launch { sendLock.withLock { runSendCycle() } }
                }
        }
    }
}