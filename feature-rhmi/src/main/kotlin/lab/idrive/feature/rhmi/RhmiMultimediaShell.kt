package lab.idrive.feature.rhmi

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import lab.idrive.feature.rhmi.pidrive.PidriveListEncoder
import lab.idrive.feature.rhmi.pidrive.PidriveListLayout
import lab.idrive.feature.rhmi.e22.E22SpotifyField
import lab.idrive.protocol.etch.RhmiDataTable

/** Local demo queue for the ID5 reference shell — metadata only, no AV session. */
class RhmiMultimediaShell(
    val bindings: RhmiShellBindings,
    tracks: List<RhmiMultimediaTrack>,
    /** E22 Spotify field: defer list tables until HU page focus (not id5-basic-lab). */
    val e22SpotifyField: Boolean = false,
) {
    private val allTracks = tracks.ifEmpty {
        listOf(
            RhmiMultimediaTrack("iDrive Basic", "Lab", RhmiJpegPlaceholders.PIXEL_1X1),
        )
    }
    private val searchQuery = MutableStateFlow("")
    private val index = MutableStateFlow(0)
    private val playing = MutableStateFlow(true)
    private var metadataOverride: RhmiMultimediaTrack? = null
    private var albumOverride: String? = null
    private var id5MenuDestination: RhmiId5MenuLab.Destination? = null
    private var id5ShuffleOn = false
    private var id5RepeatMode = RhmiId5MenuLab.RepeatMode.OFF
    private val id5ListRowOverrides: MutableMap<Int, List<RhmiDataTable.IconMenuRow>> = mutableMapOf()
    private var id5ListFocusIndex = 0
    private var e22SubpageFocused = false
    private val pidriveSession = RhmiPidriveLab.SessionState()
    private val snapshot = MutableSharedFlow<RhmiMultimediaSnapshot>(replay = 1, extraBufferCapacity = 1)

    val snapshots: SharedFlow<RhmiMultimediaSnapshot> = snapshot.asSharedFlow()

    init {
        if (bindings.id5MenuLab) {
            id5MenuDestination = RhmiId5MenuLab.defaultDestination()
        }
        if (bindings.pidriveMenu) {
            pidriveSession.activeScreen = RhmiPidriveLab.defaultScreen()
            pidriveSession.selectedSource = RhmiPidriveLab.SourceId.MP3
            pidriveSession.selectedMediaId = "mp3_1"
            syncPidriveMetadataOverride()
        }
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

    fun onAction(actionId: Int, listIndex: Int? = null): Boolean {
        val map = bindings.huActionMap
        if (bindings.id5MenuLab || bindings.pidriveMenu) {
            if (map.isMark(actionId)) {
                listIndex?.let { index ->
                    if (bindings.id5MenuLab) id5ListFocusIndex = index
                    if (bindings.pidriveMenu) pidriveSession.listFocusIndex = index
                }
                if (!(e22SpotifyField && e22SubpageFocused)) {
                    publish()
                }
                return true
            }
        }
        if (bindings.id5MenuLab) {
            if (actionId in RhmiId5MenuLab.SHUFFLE_PRESS) {
                id5ShuffleOn = !id5ShuffleOn
                publish()
                return true
            }
            if (actionId in RhmiId5MenuLab.REPEAT_PRESS) {
                id5RepeatMode = when (id5RepeatMode) {
                    RhmiId5MenuLab.RepeatMode.OFF -> RhmiId5MenuLab.RepeatMode.ALL
                    RhmiId5MenuLab.RepeatMode.ALL -> RhmiId5MenuLab.RepeatMode.ONE
                    RhmiId5MenuLab.RepeatMode.ONE -> RhmiId5MenuLab.RepeatMode.OFF
                }
                publish()
                return true
            }
            RhmiId5MenuLab.destinationForPress(actionId, map)?.let { destination ->
                id5MenuDestination = destination
                id5ListFocusIndex = 0
                publish()
                return true
            }
            val pressListModel = (map.binding(actionId) as? lab.idrive.feature.rhmi.hu.HuActionBinding.Press)?.listModelId
            if (pressListModel != null) {
                val idx = listIndex
                if (idx == null || idx < 0) {
                    publish()
                    return true
                }
                id5ListFocusIndex = idx
                applyId5ListSelection(pressListModel)
                publish()
                return true
            }
            if (map.isKnown(actionId)) return true
        }
        if (bindings.pidriveMenu) {
            RhmiPidriveLab.screenForToolbarPress(actionId)?.let { screen ->
                pidriveSession.activeScreen = screen
                pidriveSession.listFocusIndex = 0
                pidriveSession.observation = pidriveSession.observation.copy(
                    requestedVisibleHmiStateId = screen.descriptionHmiStateId,
                    requestedHmiStateId = screen.descriptionHmiStateId,
                )
                publish()
                return true
            }
            val pressListModel = (map.binding(actionId) as? lab.idrive.feature.rhmi.hu.HuActionBinding.Press)?.listModelId
            if (pressListModel != null) {
                val idx = listIndex
                if (idx == null || idx < 0) {
                    publish()
                    return true
                }
                pidriveSession.listFocusIndex = idx
                if (RhmiPidriveLab.handleListSelection(pidriveSession, pressListModel)) {
                    syncPidriveMetadataOverride()
                }
                publish()
                return true
            }
            if (map.isKnown(actionId)) return true
        }
        return when (actionId) {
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
            bindings.entryActionId -> {
                publish()
                true
            }
            bindings.searchActionId, bindings.appSwitcherActionId -> true
            else -> false
        }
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

    /** Host/Lab: replace list rows (wire + snapshot) for one `raListModel`. */
    fun setPhoneMenuRows(modelId: Int, rows: List<RhmiDataTable.IconMenuRow>) {
        if (rows.isEmpty()) return
        id5ListRowOverrides[modelId] = rows
        id5ListFocusIndex = 0
        publish()
    }

    fun pidriveState(): RhmiPidriveLab.SessionState = pidriveSession

    fun setE22SubpageFocused(focused: Boolean) {
        if (!e22SpotifyField) return
        e22SubpageFocused = focused
    }

    fun syncId5DestinationForHmiState(stateId: Int) {
        if (!bindings.id5MenuLab) return
        val dest = RhmiId5MenuLab.DESTINATIONS.firstOrNull { dest ->
            RhmiId5MenuLab.navigationTarget(dest)?.stateId == stateId
        } ?: return
        id5MenuDestination = dest
    }

    fun listRowsForModel(modelId: Int): List<RhmiDataTable.IconMenuRow>? {
        id5ListRowOverrides[modelId]?.let { return it }
        if (!bindings.id5MenuLab) return null
        val destination = id5MenuDestination ?: RhmiId5MenuLab.defaultDestination()
        return RhmiId5MenuLab.allListPayloads(destination)[modelId]
            ?: RhmiId5MenuLab.entireLabCatalog()[modelId]
    }

    fun pidriveDiagnostics() = RhmiPidriveLab.diagnosticsView(pidriveSession)

    private fun syncPidriveMetadataOverride() {
        val playback = RhmiPidriveLab.playbackState(pidriveSession)
        val media = playback.media
        val cover = media?.coverJpeg ?: currentTrack().coverJpeg
        metadataOverride = RhmiMultimediaTrack(
            title = media?.title ?: pidriveSession.activeScreen.title,
            artist = buildString {
                append(playback.sourceId.displayTitle)
                media?.artist?.takeIf { it.isNotEmpty() }?.let { append(" · ").append(it) }
                append(" · ").append(playback.statusLabel)
            },
            coverJpeg = cover,
        )
        albumOverride = media?.album?.takeIf { it.isNotEmpty() }
    }

    private fun applyId5ListSelection(listModelId: Int): Boolean {
        if (listModelId == RhmiId5MenuLab.BROWSE_ACTIONS_LIST) {
            val browseDest = RhmiId5MenuLab.destinationFor(201, bindings.huActionMap) ?: return false
            val actionRows = id5ListRowOverrides[listModelId]
                ?: RhmiId5MenuLab.allListPayloads(browseDest)[listModelId]
                ?: return false
            if (actionRows.isEmpty()) return false
            val index = id5ListFocusIndex.coerceIn(0, actionRows.lastIndex)
            val label = actionRows[index].label
            setMetadata(
                title = currentTrack().title,
                artist = "$label · Durchsuchen",
                coverJpeg = currentTrack().coverJpeg,
                album = albumOverride,
            )
            return true
        }
        val rows = phoneMenuRows(listModelId) ?: return false
        if (rows.isEmpty()) return false
        val index = id5ListFocusIndex.coerceIn(0, rows.lastIndex)
        val row = rows[index]
        val cover = row.iconJpeg ?: metadataOverride?.coverJpeg ?: currentTrack().coverJpeg
        val subtitle = when (listModelId) {
            RhmiId5MenuLab.BROWSE_CONTENT_LIST -> "Durchsuchen"
            515 -> "Apps"
            570 -> "Aktionen"
            530 -> "Warteschlange"
            else -> "Ausgewählt · $listModelId"
        }
        setMetadata(row.label, subtitle, cover, albumOverride)
        return true
    }

    private fun phoneMenuRows(listModelId: Int): List<RhmiDataTable.IconMenuRow>? {
        id5ListRowOverrides[listModelId]?.let { return it }
        val destination = id5MenuDestination ?: return null
        val payloads = RhmiId5MenuLab.allListPayloads(destination)
        return payloads[listModelId]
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
            if (bindings.id5MenuLab) {
                putAll(RhmiId5MenuLab.TOOLBAR_TOOLTIPS)
                put(RhmiId5MenuLab.TOOLTIP_SHUFFLE_MODEL, RhmiId5MenuLab.shuffleTooltip(id5ShuffleOn))
                put(RhmiId5MenuLab.TOOLTIP_REPEAT_MODEL, RhmiId5MenuLab.repeatTooltip(id5RepeatMode))
                id5MenuDestination?.let { destination ->
                    put(destination.titleModelId, destination.title)
                    if (destination.title == "Apps") {
                        put(513, "Aktionspunkt")
                        put(514, "Beschreibung")
                    }
                }
            }
            if (bindings.pidriveMenu) {
                putAll(RhmiPidriveLab.TOOLBAR_TOOLTIPS)
                putAll(RhmiPidriveLab.metadataStrings(pidriveSession))
                putAll(RhmiPidriveLab.experimentalStrings(pidriveSession))
            }
        }
        val images = buildMap {
            if (bindings.pidriveMenu) {
                val cover = RhmiPidriveLab.playbackState(pidriveSession).media?.coverJpeg ?: track.coverJpeg
                bindings.albumArtBigModelId?.let { put(it, cover) }
                bindings.albumArtSmallModelId?.let { put(it, cover) }
            } else {
                bindings.albumArtBigModelId?.let { put(it, track.coverJpeg) }
                bindings.albumArtSmallModelId?.let { put(it, track.coverJpeg) }
            }
        }
        val phoneMenusData = if (bindings.pidriveMenu) {
            val encodedLists = RhmiPidriveLab.listEncodedPayloads(pidriveSession).toMutableMap()
            val menus = RhmiPidriveLab.allListCatalog(pidriveSession).toMutableMap()
            id5ListRowOverrides.forEach { (modelId, rows) ->
                menus[modelId] = rows
                val layout = RhmiPidriveLab.Screen.entries.find { it.listModelId == modelId }?.listLayout
                    ?: PidriveListLayout.PHONE_MENU_ICON_MID
                encodedLists[modelId] = PidriveListEncoder.fromIconMenuRows(layout, rows)
            }
            val playback = RhmiPidriveLab.playbackState(pidriveSession)
            val tables = buildMap {
                bindings.playListModelId?.let { playListId ->
                    put(
                        playListId,
                        RhmiDataTable.encodeAudioHmiPlaylist(
                            RhmiDataTable.AudioPlaylistOptions(
                                centerTitle = playback.media?.title ?: "PiDrive",
                                skipBackLabel = "Zurück",
                                skipNextLabel = "Weiter",
                                centerIconImageId = playback.media?.iconImageId
                                    ?: RhmiDataTable.Id5SpotifyImageId.SONG,
                                centerIconJpeg = playback.media?.coverJpeg,
                            ),
                        ),
                    )
                }
                putAll(encodedLists)
            }
            Triple(menus, tables, RhmiPidriveLab.toolbarImageIds())
        } else if (bindings.id5MenuLab) {
            val destination = id5MenuDestination ?: RhmiId5MenuLab.defaultDestination()
            val menus = RhmiId5MenuLab.entireLabCatalog().toMutableMap()
            menus.putAll(RhmiId5MenuLab.allListPayloads(destination))
            id5ListRowOverrides.forEach { (modelId, rows) -> menus[modelId] = rows }
            val listTables = menus.mapValues { (modelId, rows) ->
                if (e22SpotifyField && modelId in E22SpotifyField.DEFERRED_TABLE_MODELS) {
                    ByteArray(0)
                } else if (e22SpotifyField) {
                    E22SpotifyField.encodeTable(modelId, rows)
                } else {
                    Id5ListWire.encodeRows(modelId, rows)
                }
            }
            val tables = buildMap {
                bindings.playListModelId?.let { playListId ->
                    val skip = RhmiId5MenuLab.playlistSkipFlags(destination)
                    put(
                        playListId,
                        RhmiDataTable.encodeAudioHmiPlaylist(
                            RhmiDataTable.AudioPlaylistOptions(
                                centerTitle = track.title,
                                skipBackLabel = "Zurück",
                                skipNextLabel = "Nächster",
                                skipBackEnabled = skip.first,
                                skipNextEnabled = skip.second,
                                centerIconImageId = RhmiDataTable.Id5SpotifyImageId.SONG,
                            ),
                        ),
                    )
                }
                listTables.forEach { (modelId, bytes) ->
                    if (bytes.isNotEmpty()) put(modelId, bytes)
                }
            }
            val imageIds = mapOf(
                RhmiId5MenuLab.ToolbarImage.SHUFFLE_MODEL to RhmiId5MenuLab.shuffleImageId(id5ShuffleOn),
                RhmiId5MenuLab.ToolbarImage.REPEAT_MODEL to RhmiId5MenuLab.repeatImageId(id5RepeatMode),
            )
            Triple(menus, tables, imageIds)
        } else {
            Triple(emptyMap<Int, List<RhmiDataTable.IconMenuRow>>(), emptyMap(), emptyMap<Int, Int>())
        }
        val (phoneMenus, dataTables, toolbarImageIds) = phoneMenusData
        return RhmiMultimediaSnapshot(strings, images, phoneMenus, dataTables, toolbarImageIds)
    }
}

data class RhmiMultimediaSnapshot(
    val strings: Map<Int, String>,
    val images: Map<Int, ByteArray>,
    val phoneMenus: Map<Int, List<RhmiDataTable.IconMenuRow>> = emptyMap(),
    val dataTables: Map<Int, ByteArray> = emptyMap(),
    val imageIds: Map<Int, Int> = emptyMap(),
) {
    fun listLabels(modelId: Int): List<String>? = phoneMenus[modelId]?.map { it.label }
}

@Deprecated("Use RhmiJpegPlaceholders.PIXEL_1X1", ReplaceWith("RhmiJpegPlaceholders.PIXEL_1X1"))
internal object MinimalJpeg {
    val ONE_BY_ONE: ByteArray = RhmiJpegPlaceholders.PIXEL_1X1
}