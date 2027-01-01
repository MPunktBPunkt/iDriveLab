package lab.idrive.feature.rhmi

import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.takeWhile
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.runtime.EtchSession

internal class RhmiMultimediaPublisher(
    private val shell: RhmiMultimediaShell,
) {
    private var previous: RhmiMultimediaSnapshot? = null

    fun reset() {
        previous = null
    }

    suspend fun publish(
        session: EtchSession,
        handle: Int,
        encoding: LinkEncoding,
        sendFrame: suspend (RhmiNamedFrame) -> Boolean,
        onFailure: suspend (Int) -> Unit,
    ) {
        shell.snapshots.conflate().takeWhile { snapshot ->
            val previousSnapshot = previous
            val changedStrings = if (previousSnapshot == null) {
                snapshot.strings
            } else {
                snapshot.strings.filter { (id, text) -> previousSnapshot.strings[id] != text }
            }
            val changedImages = if (previousSnapshot == null) {
                snapshot.images
            } else {
                snapshot.images.filter { (id, bytes) ->
                    previousSnapshot.images[id]?.contentEquals(bytes) != true
                }
            }
            val changedMenus = if (previousSnapshot == null) {
                snapshot.phoneMenus
            } else {
                snapshot.phoneMenus.filter { (id, rows) ->
                    previousSnapshot.phoneMenus[id] != rows
                }
            }
            val changedTables = if (previousSnapshot == null) {
                snapshot.dataTables
            } else {
                snapshot.dataTables.filter { (id, bytes) ->
                    previousSnapshot.dataTables[id]?.contentEquals(bytes) != true
                }
            }
            val changedImageIds = if (previousSnapshot == null) {
                snapshot.imageIds
            } else {
                snapshot.imageIds.filter { (id, imageId) ->
                    previousSnapshot.imageIds[id] != imageId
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
            for ((id, rows) in changedMenus) {
                if (changedTables.containsKey(id)) continue
                if (!sendFrame(session.phoneMenuFrame(handle, id, rows, encoding))) {
                    onFailure(id)
                    return@takeWhile false
                }
            }
            for ((id, bytes) in changedTables) {
                if (bytes.isEmpty()) continue
                if (!sendFrame(session.audioPlaylistFrame(handle, id, bytes, encoding))) {
                    onFailure(id)
                    return@takeWhile false
                }
            }
            for ((id, imageId) in changedImageIds) {
                if (!sendFrame(session.imageIdFrame(handle, id, imageId, encoding))) {
                    onFailure(id)
                    return@takeWhile false
                }
            }
            if (previousSnapshot == null) {
                ConnectionDiagLog.event(
                    "rhmi",
                    "shell_snapshot",
                    mapOf(
                        "strings" to changedStrings.keys.joinToString(","),
                        "images" to changedImages.map { "${it.key}:${it.value.size}" }.joinToString(","),
                        "phoneMenus" to changedMenus.map { "${it.key}:${it.value.size}" }.joinToString(","),
                        "tables" to changedTables.map { "${it.key}:${it.value.size}" }.joinToString(","),
                        "imageIds" to changedImageIds.entries.joinToString(",") { "${it.key}:${it.value}" },
                    ),
                )
            }
            previous = snapshot
            true
        }.collect { }
    }
}