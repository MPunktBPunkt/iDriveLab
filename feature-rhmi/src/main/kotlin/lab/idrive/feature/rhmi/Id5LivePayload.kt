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

/** Strings + optional JPEG models for ID5 State-24 shell (Fahrerprofil CDS dashboard). */
data class Id5LivePayload(
    val strings: Map<Int, String> = emptyMap(),
    val images: Map<Int, ByteArray> = emptyMap(),
    val coverPreviewSmall: ByteArray? = null,
    val pedalSignature: Int = 0,
    val motionSignature: Int = 0,
    val brakePressed: Boolean? = null,
    val clutchPressed: Boolean? = null,
    val lastCdsEventMs: Long? = null,
    val state24Visible: Boolean = true,
) {
    fun contentEquals(other: Id5LivePayload): Boolean {
        if (strings != other.strings) return false
        if (pedalSignature != other.pedalSignature) return false
        if (motionSignature != other.motionSignature) return false
        if (brakePressed != other.brakePressed) return false
        if (clutchPressed != other.clutchPressed) return false
        if (state24Visible != other.state24Visible) return false
        if (images.size != other.images.size) return false
        val previewSame = when {
            coverPreviewSmall == null && other.coverPreviewSmall == null -> true
            coverPreviewSmall != null && other.coverPreviewSmall != null ->
                coverPreviewSmall.contentEquals(other.coverPreviewSmall)
            else -> false
        }
        if (!previewSame) return false
        return images.all { (id, bytes) -> other.images[id]?.contentEquals(bytes) == true }
    }
}

data class RhmiLiveSetDataResult(
    val sent: Boolean,
    val replyMs: Long?,
)

typealias RhmiLiveSendFrame = suspend (RhmiNamedFrame, awaitHuReply: Boolean) -> RhmiLiveSetDataResult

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
            val gate = Mutex()
            var latest: Id5LivePayload? = null
            var lastCoverSmallAtMs = 0L

            suspend fun flush() = gate.withLock {
                val payload = latest ?: return@withLock
                if (!payload.state24Visible) return@withLock
                val now = nowMs()
                orchestrator.onState24Focus(state24Focused)
                orchestrator.onPayload(payload, now, payload.lastCdsEventMs)
                orchestrator.tick(now)
                val plan = orchestrator.decide(now) ?: return@withLock
                if (plan.image != null && plan.imageReason != null) {
                    orchestrator.markImageDispatched(now)
                    val frame = session.imageFrame(
                        handle,
                        PidriveDescriptionIds.ShellNowPlaying.COVER_BIG,
                        plan.image,
                        encoding,
                    )
                    val result = sendFrame(frame, awaitHuReply = true)
                    if (!result.sent) {
                        orchestrator.onImageNotSent()
                        onFailure(PidriveDescriptionIds.ShellNowPlaying.COVER_BIG)
                        return@withLock
                    }
                    if (result.replyMs != null) {
                        orchestrator.onImageAck(result.replyMs, nowMs())
                    } else {
                        orchestrator.onImageTimeout(nowMs())
                    }
                    ConnectionDiagLog.event(
                        "rhmi",
                        "fahrerprofil_cover",
                        mapOf(
                            "bytes" to plan.image.size.toString(),
                            "reason" to plan.imageReason.name.lowercase(),
                            "replyMs" to (result.replyMs?.toString() ?: "timeout"),
                            "timeouts" to orchestrator.imageTimeoutCount().toString(),
                        ),
                    )
                }
                for ((id, text) in plan.texts.models) {
                    if (!sendFrame(session.dataFrame(handle, id, text, encoding), awaitHuReply = false).sent) {
                        onFailure(id)
                        return@withLock
                    }
                }
                val small = payload.coverPreviewSmall
                val now2 = nowMs()
                if (small != null && now2 - lastCoverSmallAtMs >= 30_000L) {
                    if (sendFrame(
                            session.imageFrame(
                                handle,
                                PidriveDescriptionIds.ShellNowPlaying.COVER_SMALL,
                                small,
                                encoding,
                            ),
                            awaitHuReply = false,
                        ).sent
                    ) {
                        lastCoverSmallAtMs = now2
                    }
                }
            }

            launch {
                while (isActive) {
                    delay(tickMs)
                    flush()
                }
            }
            payloads.distinctUntilChanged { a, b -> a.contentEquals(b) }
                .conflate()
                .collect { payload ->
                    latest = payload
                    flush()
                }
        }
    }
}