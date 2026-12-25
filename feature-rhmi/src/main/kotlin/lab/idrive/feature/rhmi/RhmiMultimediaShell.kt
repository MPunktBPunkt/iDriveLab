package lab.idrive.feature.rhmi

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update

/** Local demo queue for the ID5 reference shell — metadata only, no AV session. */
class RhmiMultimediaShell(
    val bindings: RhmiShellBindings,
    tracks: List<RhmiMultimediaTrack>,
) {
    private val allTracks = tracks.ifEmpty {
        listOf(
            RhmiMultimediaTrack("iDrive Basic", "Lab", MinimalJpeg.ONE_BY_ONE),
        )
    }
    private val searchQuery = MutableStateFlow("")
    private val index = MutableStateFlow(0)
    private val playing = MutableStateFlow(true)
    private var metadataOverride: RhmiMultimediaTrack? = null
    private var albumOverride: String? = null
    private val snapshot = MutableSharedFlow<RhmiMultimediaSnapshot>(replay = 1, extraBufferCapacity = 1)

    val snapshots: SharedFlow<RhmiMultimediaSnapshot> = snapshot.asSharedFlow()

    init {
        snapshot.tryEmit(buildSnapshot())
    }

    fun onSearchText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        searchQuery.value = trimmed
        val match = allTracks.indexOfFirst { track ->
            track.title.contains(trimmed, ignoreCase = true) ||
                track.artist.contains(trimmed, ignoreCase = true)
        }
        if (match >= 0) index.value = match
        publish()
    }

    fun onAction(actionId: Int): Boolean = when (actionId) {
        bindings.prevActionId -> {
            index.update { (it - 1).coerceAtLeast(0) }
            publish()
            true
        }
        bindings.nextActionId -> {
            index.update { (it + 1).coerceAtMost(allTracks.lastIndex) }
            publish()
            true
        }
        bindings.playPauseActionId -> {
            playing.update { !it }
            publish()
            true
        }
        bindings.searchActionId, bindings.appSwitcherActionId, bindings.entryActionId -> true
        else -> false
    }

    fun currentTrack(): RhmiMultimediaTrack =
        metadataOverride ?: run {
            val visible = filteredTracks()
            val safeIndex = index.value.coerceIn(0, visible.lastIndex.coerceAtLeast(0))
            visible[safeIndex]
        }

    /** Latest metadata/cover the HU should receive (for debug RPC and publisher). */
    fun currentSnapshot(): RhmiMultimediaSnapshot = buildSnapshot()

    fun selectTrackIndex(trackIndex: Int) {
        metadataOverride = null
        index.value = trackIndex.coerceIn(0, allTracks.lastIndex)
        publish()
    }

    fun setMetadata(title: String, artist: String, coverJpeg: ByteArray, album: String? = null) {
        metadataOverride = RhmiMultimediaTrack(title.trim(), artist.trim(), coverJpeg)
        albumOverride = album?.trim()?.takeIf { it.isNotEmpty() }
        publish()
    }

    fun publish() {
        snapshot.tryEmit(buildSnapshot())
    }

    private fun filteredTracks(): List<RhmiMultimediaTrack> {
        val query = searchQuery.value.trim()
        if (query.isEmpty()) return allTracks
        return allTracks.filter { track ->
            track.title.contains(query, ignoreCase = true) ||
                track.artist.contains(query, ignoreCase = true)
        }.ifEmpty { allTracks }
    }

    private fun buildSnapshot(): RhmiMultimediaSnapshot {
        val track = currentTrack()
        val strings = buildMap {
            bindings.titleModelId?.let { put(it, track.title) }
            bindings.artistModelId?.let { put(it, track.artist) }
            bindings.albumModelId?.let { id ->
                albumOverride?.let { put(id, it) }
            }
            if (!playing.value) bindings.titleModelId?.let { put(it, "${track.title} (pause)") }
        }
        val images = buildMap {
            bindings.albumArtBigModelId?.let { put(it, track.coverJpeg) }
            bindings.albumArtSmallModelId?.let { put(it, track.coverJpeg) }
        }
        return RhmiMultimediaSnapshot(strings, images)
    }
}

data class RhmiMultimediaSnapshot(
    val strings: Map<Int, String>,
    val images: Map<Int, ByteArray>,
)

internal object MinimalJpeg {
    /** Tiny placeholder cover for simulator tests; field traces log only the byte length. */
    val ONE_BY_ONE: ByteArray = byteArrayOf(0x01, 0x02, 0x03, 0x04)
}