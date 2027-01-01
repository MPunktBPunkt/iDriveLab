package lab.idrive.feature.rhmi

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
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
    val state24Visible: Boolean = true,
) {
    fun contentEquals(other: Id5LivePayload): Boolean {
        if (strings != other.strings) return false
        if (pedalSignature != other.pedalSignature) return false
        if (motionSignature != other.motionSignature) return false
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

class RhmiLiveId5Payload(
    val refreshActionId: Int,
    private val payloads: Flow<Id5LivePayload>,
) {
    internal suspend fun publish(
        session: EtchSession,
        handle: Int,
        encoding: LinkEncoding,
        sendFrame: suspend (RhmiNamedFrame) -> Boolean,
        onFailure: suspend (Int) -> Unit,
    ) {
        var previous: Id5LivePayload? = null
        var lastCoverSmallAtMs = 0L
        val imagePolicy = FahrerprofilImageSendPolicy()
        payloads.distinctUntilChanged { a, b -> a.contentEquals(b) }
            .conflate()
            .collect { payload ->
                if (!payload.state24Visible) return@collect
                val prior = previous
                val changedStrings = if (prior == null) payload.strings else {
                    payload.strings.filter { (id, text) -> prior.strings[id] != text }
                }
                for ((id, text) in changedStrings) {
                    if (!sendFrame(session.dataFrame(handle, id, text, encoding))) {
                        onFailure(id)
                        return@collect
                    }
                }
                val now = System.currentTimeMillis()
                val coverBig = payload.images[PidriveDescriptionIds.ShellNowPlaying.COVER_BIG]
                if (coverBig != null) {
                    val pedalChanged = prior?.pedalSignature != payload.pedalSignature
                    val motionChanged = prior?.motionSignature != payload.motionSignature
                    val decision = imagePolicy.shouldSend(
                        nowMs = now,
                        jpegSignature = coverBig.contentHashCode(),
                        pedalChanged = pedalChanged,
                        motionChanged = motionChanged,
                        forceStart = prior == null,
                    )
                    if (decision.send) {
                        val started = System.currentTimeMillis()
                        if (!sendFrame(
                                session.imageFrame(
                                    handle,
                                    PidriveDescriptionIds.ShellNowPlaying.COVER_BIG,
                                    coverBig,
                                    encoding,
                                ),
                            )
                        ) {
                            onFailure(PidriveDescriptionIds.ShellNowPlaying.COVER_BIG)
                            return@collect
                        }
                        imagePolicy.onImageAck(System.currentTimeMillis() - started)
                        ConnectionDiagLog.event(
                            "rhmi",
                            "fahrerprofil_cover",
                            mapOf(
                                "bytes" to coverBig.size.toString(),
                                "reason" to (decision.reason?.name ?: "motion").lowercase(),
                            ),
                        )
                    }
                }
                val small = payload.coverPreviewSmall
                if (small != null && (prior == null || now - lastCoverSmallAtMs >= 30_000L)) {
                    if (sendFrame(
                            session.imageFrame(
                                handle,
                                PidriveDescriptionIds.ShellNowPlaying.COVER_SMALL,
                                small,
                                encoding,
                            ),
                        )
                    ) {
                        lastCoverSmallAtMs = now
                    }
                }
                if (prior == null) {
                    ConnectionDiagLog.event(
                        "rhmi",
                        "id5_payload_sent",
                        mapOf(
                            "strings" to changedStrings.keys.joinToString(","),
                        ),
                    )
                }
                previous = payload
            }
    }
}