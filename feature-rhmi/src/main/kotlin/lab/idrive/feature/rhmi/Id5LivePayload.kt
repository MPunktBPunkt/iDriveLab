package lab.idrive.feature.rhmi

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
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

            suspend fun runSendCycle() {
                val payload = ingestLock.withLock { latest } ?: return
                if (!payload.scene.state24Visible) return
                val now = nowMs()
                ingestLock.withLock {
                    orchestrator.onState24Focus(state24Focused)
                    orchestrator.tick(now)
                }
                val plan = orchestrator.decide(now) ?: return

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
                    if (!result.sent) {
                        onFailure(PidriveDescriptionIds.ShellNowPlaying.COVER_BIG)
                        return
                    }
                    orchestrator.onImageDispatched(
                        now,
                        imagePlan.displayBrake,
                        imagePlan.displayClutch,
                        imagePlan.motionStale,
                        payload.scene.motionSignature,
                    )
                    if (result.replyMs != null) {
                        orchestrator.onImageAck(result.replyMs)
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
            }

            launch {
                while (isActive) {
                    delay(tickMs)
                    sendLock.withLock { runSendCycle() }
                }
            }
            payloads.distinctUntilChanged { a, b -> a.contentEquals(b) }
                .conflate()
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