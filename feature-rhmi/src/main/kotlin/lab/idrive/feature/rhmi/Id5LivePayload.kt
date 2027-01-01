package lab.idrive.feature.rhmi

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.takeWhile
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.EtchSession

/** Strings + optional JPEG models for ID5 State-24 shell (Fahrerprofil CDS dashboard). */
data class Id5LivePayload(
    val strings: Map<Int, String> = emptyMap(),
    val images: Map<Int, ByteArray> = emptyMap(),
) {
    fun contentEquals(other: Id5LivePayload): Boolean {
        if (strings != other.strings) return false
        if (images.size != other.images.size) return false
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
        payloads.distinctUntilChanged { a, b -> a.contentEquals(b) }
            .conflate()
            .takeWhile { payload ->
                val prior = previous
                val changedStrings = if (prior == null) payload.strings else {
                    payload.strings.filter { (id, text) -> prior.strings[id] != text }
                }
                val changedImages = if (prior == null) payload.images else {
                    payload.images.filter { (id, bytes) ->
                        prior.images[id]?.contentEquals(bytes) != true
                    }
                }
                for ((id, text) in changedStrings) {
                    if (!sendFrame(session.dataFrame(handle, id, text, encoding))) {
                        onFailure(id)
                        return@takeWhile false
                    }
                }
                for ((id, bytes) in changedImages) {
                    if (!sendFrame(session.imageFrame(handle, id, bytes, encoding))) {
                        onFailure(id)
                        return@takeWhile false
                    }
                }
                if (prior == null) {
                    ConnectionDiagLog.event(
                        "rhmi",
                        "id5_payload_sent",
                        mapOf(
                            "strings" to changedStrings.keys.joinToString(","),
                            "images" to changedImages.keys.joinToString(","),
                        ),
                    )
                }
                previous = payload
                delay(500)
                true
            }.collect { }
    }
}