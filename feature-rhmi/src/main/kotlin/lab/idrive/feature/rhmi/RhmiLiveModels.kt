package lab.idrive.feature.rhmi

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.takeWhile
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.EtchSession

/** Each collection starts with the current, complete set of formatted label values. */
class RhmiLiveModels(
    val refreshActionId: Int,
    private val snapshots: Flow<Map<Int, String>>,
) {
    internal suspend fun publish(
        session: EtchSession,
        handle: Int,
        encoding: LinkEncoding,
        sendFrame: suspend (ByteArray) -> Boolean,
        onFailure: suspend (Int) -> Unit,
    ) {
        var previous = emptyMap<Int, String>()
        snapshots.distinctUntilChanged().conflate().takeWhile { snapshot ->
            val changed = snapshot.filter { (id, text) -> previous[id] != text }
            for ((id, text) in changed) {
                val frame = RhmiCalls.rhmiSetDataString(session.nextId(), handle, id, text, encoding)
                if (!sendFrame(frame)) {
                    onFailure(id)
                    return@takeWhile false
                }
            }
            if (previous.isEmpty()) {
                ConnectionDiagLog.event("rhmi", "snapshot_sent", mapOf("models" to changed.keys.joinToString(",")))
            }
            true
        }.collect { snapshot ->
            previous = snapshot
            // Keep only the latest snapshot during a burst. Never delay the incoming action handler.
            delay(500)
        }
    }
}
