package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiDataTable.IconMenuRow

/**
 * PiDrive RHMI lab UI on the proven ID5 State-24 shell (same DESCRIPTION as E22).
 * Demo content only — UI rendering ≠ audio/source capability (see docs/basic/PIDRIVE-RHMI-PROFILE.md).
 */
object RhmiPidriveLab {
    enum class SourceId(val wireLabel: String, val displayTitle: String) {
        FM("FM", "FM"),
        DAB("DAB", "DAB"),
        WEBRADIO("WEBRADIO", "Webradio"),
        MP3("MP3", "MP3"),
        AIRBAND("AIRBAND", "Airband"),
        SCANNER("SCANNER", "Scanner"),
    }

    enum class ImplementationState { DEMO, NOT_IMPLEMENTED }

    data class MediaItem(
        val id: String,
        val sourceId: SourceId,
        val title: String,
        val subtitle: String = "",
        val artist: String = "",
        val album: String = "",
        val frequency: String = "",
        val iconImageId: Int = RhmiDataTable.Id5SpotifyImageId.SONG,
        val coverJpeg: ByteArray? = null,
    )

    data class ActionItem(
        val id: String,
        val sourceId: SourceId?,
        val title: String,
        val implementation: ImplementationState = ImplementationState.DEMO,
        val iconImageId: Int = RhmiDataTable.Id5SpotifyImageId.SKIP_BACK,
    )

    data class PlaybackState(
        val sourceId: SourceId,
        val media: MediaItem?,
        val statusLabel: String,
    )

    data class SessionState(
        var activeScreen: Screen = Screen.SOURCES,
        var selectedSource: SourceId = SourceId.FM,
        var selectedMediaId: String? = null,
        var lastActionId: String? = null,
        var listFocusIndex: Int = 0,
    )

    enum class Screen(
        val title: String,
        val titleModelId: Int,
        val listModelId: Int,
        val actionIds: Set<Int>,
        val toolbarTooltipModel: Int,
        val toolbarImageModel: Int,
        val defaultToolbarImageId: Int,
    ) {
        SOURCES(
            "Quellen",
            511,
            515,
            setOf(198, 238, 336),
            464,
            465,
            1000,
        ),
        MEDIA(
            "Medien",
            550,
            554,
            setOf(201, 239, 298),
            466,
            467,
            RhmiDataTable.Id5SpotifyImageId.SONG,
        ),
        ACTIONS(
            "Aktionen",
            569,
            570,
            setOf(207, 241),
            468,
            469,
            RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT,
        ),
        NOW_PLAYING(
            "Aktuelle Wiedergabe",
            524,
            530,
            setOf(204, 240),
            470,
            471,
            RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT,
        ),
        DIAGNOSTICS(
            "Diagnose",
            511,
            517,
            setOf(210, 242),
            472,
            473,
            159,
        ),
        SETTINGS(
            "PiDrive",
            550,
            519,
            setOf(213, 243),
            474,
            475,
            1007,
        ),
    }

    val TOOLBAR_TOOLTIPS: Map<Int, String> = Screen.entries.associate { it.toolbarTooltipModel to it.title }

    val LIST_SELECT_ACTION_TO_MODEL: Map<Int, Int> = RhmiId5MenuLab.LIST_SELECT_ACTION_TO_MODEL

    val LIST_SCROLL_ACTION_IDS: Set<Int> = RhmiId5MenuLab.LIST_SCROLL_ACTION_IDS

    private val byAction: Map<Int, Screen> = buildMap {
        Screen.entries.forEach { screen ->
            screen.actionIds.forEach { put(it, screen) }
        }
    }

    fun screenFor(actionId: Int): Screen? = byAction[actionId]

    fun defaultScreen(): Screen = Screen.SOURCES

    fun sources(): List<SourceId> = SourceId.entries

    fun sourceRows(): List<IconMenuRow> = sources().map { source ->
        IconMenuRow(
            label = source.displayTitle,
            iconImageId = sourceIconImageId(source),
        )
    }

    fun mediaFor(source: SourceId): List<MediaItem> = RhmiPidriveDemoCatalog.mediaBySource[source].orEmpty()

    fun actionsFor(source: SourceId): List<ActionItem> =
        RhmiPidriveDemoCatalog.actions.filter { it.sourceId == null || it.sourceId == source }

    fun mediaRows(source: SourceId): List<IconMenuRow> =
        mediaFor(source).map { item ->
            IconMenuRow(
                label = item.title,
                iconImageId = item.iconImageId,
                iconJpeg = item.coverJpeg,
            )
        }

    fun actionRows(source: SourceId): List<IconMenuRow> =
        actionsFor(source).map { action ->
            IconMenuRow(label = action.title, iconImageId = action.iconImageId)
        }

    fun diagnosticsRows(): List<IconMenuRow> = listOf(
        IconMenuRow("Diagnose starten", iconImageId = 159),
        IconMenuRow("Verbindung", iconImageId = RhmiDataTable.Id5SpotifyImageId.SONG),
        IconMenuRow("RHMI-Status", iconImageId = 154),
        IconMenuRow("Quelle", iconImageId = 155),
        IconMenuRow("Audio-Status (DEMO)", iconImageId = 156),
    )

    fun settingsRows(): List<IconMenuRow> = listOf(
        IconMenuRow("PiDrive Status"),
        IconMenuRow("Einstellungen"),
        IconMenuRow("Favoriten"),
        IconMenuRow("Über PiDrive"),
    )

    fun nowPlayingPlaylistRows(playback: PlaybackState): List<IconMenuRow> {
        val media = playback.media
        return listOf(
            IconMenuRow("Zurück", iconImageId = RhmiDataTable.Id5SpotifyImageId.SKIP_BACK),
            IconMenuRow(
                media?.title ?: "—",
                iconImageId = media?.iconImageId ?: RhmiDataTable.Id5SpotifyImageId.SONG,
                iconJpeg = media?.coverJpeg,
            ),
            IconMenuRow("Weiter", iconImageId = RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT),
        )
    }

    fun listPayloads(session: SessionState): Map<Int, List<IconMenuRow>> = when (session.activeScreen) {
        Screen.SOURCES -> mapOf(Screen.SOURCES.listModelId to sourceRows())
        Screen.MEDIA -> mapOf(Screen.MEDIA.listModelId to mediaRows(session.selectedSource))
        Screen.ACTIONS -> mapOf(Screen.ACTIONS.listModelId to actionRows(session.selectedSource))
        Screen.NOW_PLAYING -> mapOf(
            Screen.NOW_PLAYING.listModelId to nowPlayingPlaylistRows(playbackState(session)),
        )
        Screen.DIAGNOSTICS -> mapOf(Screen.DIAGNOSTICS.listModelId to diagnosticsRows())
        Screen.SETTINGS -> mapOf(Screen.SETTINGS.listModelId to settingsRows())
    }

    fun playbackState(session: SessionState): PlaybackState {
        val media = session.selectedMediaId?.let { id ->
            mediaFor(session.selectedSource).firstOrNull { it.id == id }
        } ?: mediaFor(session.selectedSource).firstOrNull()
        val status = when (session.selectedSource) {
            SourceId.FM, SourceId.DAB -> "PLAYING · DEMO"
            SourceId.WEBRADIO, SourceId.MP3 -> "PLAYING · DEMO"
            SourceId.AIRBAND -> "LISTENING · DEMO"
            SourceId.SCANNER -> "SCANNING · DEMO"
        }
        return PlaybackState(session.selectedSource, media, status)
    }

    fun metadataStrings(session: SessionState): Map<Int, String> {
        val playback = playbackState(session)
        val media = playback.media
        val title = media?.title ?: session.activeScreen.title
        val artist = buildString {
            append(playback.sourceId.displayTitle)
            media?.subtitle?.takeIf { it.isNotEmpty() }?.let { append(" · ").append(it) }
            media?.frequency?.takeIf { it.isNotEmpty() }?.let { append(" · ").append(it) }
            append(" · ").append(playback.statusLabel)
            session.lastActionId?.let { append(" · action=").append(it) }
        }
        val album = media?.album?.takeIf { it.isNotEmpty() } ?: "PiDrive Lab · DEMO"
        return mapOf(
            447 to title,
            445 to artist,
            446 to album,
            session.activeScreen.titleModelId to session.activeScreen.title,
        )
    }

    fun toolbarImageIds(): Map<Int, Int> = Screen.entries.associate { it.toolbarImageModel to it.defaultToolbarImageId }

    fun handleListSelection(session: SessionState, listModelId: Int): Boolean {
        val rows = listPayloads(session)[listModelId] ?: return false
        if (rows.isEmpty()) return false
        val index = session.listFocusIndex.coerceIn(0, rows.lastIndex)
        return when (listModelId) {
            Screen.SOURCES.listModelId -> {
                val source = sources().getOrNull(index) ?: return false
                session.selectedSource = source
                session.selectedMediaId = mediaFor(source).firstOrNull()?.id
                session.activeScreen = Screen.MEDIA
                session.listFocusIndex = 0
                true
            }
            Screen.MEDIA.listModelId -> {
                val item = mediaFor(session.selectedSource).getOrNull(index) ?: return false
                session.selectedMediaId = item.id
                session.activeScreen = Screen.NOW_PLAYING
                true
            }
            Screen.ACTIONS.listModelId -> {
                val action = actionsFor(session.selectedSource).getOrNull(index) ?: return false
                session.lastActionId = action.id
                true
            }
            Screen.DIAGNOSTICS.listModelId -> {
                session.lastActionId = "diag_$index"
                true
            }
            Screen.SETTINGS.listModelId -> {
                session.lastActionId = "settings_$index"
                true
            }
            else -> false
        }
    }

    fun allAckActionIds(): Set<Int> = buildSet {
        Screen.entries.forEach { addAll(it.actionIds) }
        addAll(LIST_SCROLL_ACTION_IDS)
        addAll(LIST_SELECT_ACTION_TO_MODEL.keys)
    }

    fun usesConfirmId(actionId: Int): Boolean =
        actionId in byAction.keys ||
            actionId in LIST_SCROLL_ACTION_IDS ||
            actionId in LIST_SELECT_ACTION_TO_MODEL.keys

    private fun sourceIconImageId(source: SourceId): Int = when (source) {
        SourceId.FM -> 160
        SourceId.DAB -> 161
        SourceId.WEBRADIO -> 153
        SourceId.MP3 -> RhmiDataTable.Id5SpotifyImageId.SONG
        SourceId.AIRBAND -> 154
        SourceId.SCANNER -> 155
    }
}

/** Synthetic PiDrive catalog — LAB/DEMO only. */
object RhmiPidriveDemoCatalog {
    val mediaBySource: Map<RhmiPidriveLab.SourceId, List<RhmiPidriveLab.MediaItem>> = buildMap {
        RhmiPidriveLab.SourceId.entries.forEach { source ->
            put(source, demoMedia(source))
        }
    }

    val actions: List<RhmiPidriveLab.ActionItem> = buildList {
        add(RhmiPidriveLab.ActionItem("fm_scan", RhmiPidriveLab.SourceId.FM, "FM Suchlauf"))
        add(RhmiPidriveLab.ActionItem("dab_scan", RhmiPidriveLab.SourceId.DAB, "DAB Suchlauf"))
        add(RhmiPidriveLab.ActionItem("web_genre", RhmiPidriveLab.SourceId.WEBRADIO, "Webradio Genre"))
        add(RhmiPidriveLab.ActionItem("mp3_shuffle", RhmiPidriveLab.SourceId.MP3, "Shuffle"))
        add(RhmiPidriveLab.ActionItem("airband_search", RhmiPidriveLab.SourceId.AIRBAND, "Kanal suchen"))
        add(RhmiPidriveLab.ActionItem("scanner_start", RhmiPidriveLab.SourceId.SCANNER, "Scan starten"))
        add(RhmiPidriveLab.ActionItem("scanner_stop", RhmiPidriveLab.SourceId.SCANNER, "Scan stoppen"))
    }

    private fun demoMedia(source: RhmiPidriveLab.SourceId): List<RhmiPidriveLab.MediaItem> = when (source) {
        RhmiPidriveLab.SourceId.FM -> (1..4).map { i ->
            RhmiPidriveLab.MediaItem(
                "fm_$i",
                source,
                "FM Sender $i",
                subtitle = "FM · DEMO",
                frequency = "9${i}.0 MHz",
                iconImageId = 160,
            )
        }
        RhmiPidriveLab.SourceId.DAB -> (1..3).map { i ->
            RhmiPidriveLab.MediaItem(
                "dab_$i",
                source,
                "DAB Sender $i",
                subtitle = "DAB · DEMO",
                iconImageId = 161,
            )
        }
        RhmiPidriveLab.SourceId.WEBRADIO -> listOf(
            demoStream("web_rock", "PiDrive Rock", "Eclectic Rock"),
            demoStream("web_electronic", "PiDrive Electronic", "Electronic"),
            demoStream("web_chill", "PiDrive Chill", "Ambient"),
            demoStream("web_news", "PiDrive News", "News"),
        )
        RhmiPidriveLab.SourceId.MP3 -> listOf(
            RhmiPidriveLab.MediaItem(
                "mp3_1",
                source,
                "Midnight Drive",
                artist = "PiDrive Demo",
                album = "Lab Collection",
                subtitle = "MP3 · DEMO",
                iconImageId = RhmiDataTable.Id5SpotifyImageId.SONG,
                coverJpeg = RhmiPidriveCovers.COVER_01,
            ),
            RhmiPidriveLab.MediaItem(
                "mp3_2",
                source,
                "Digital Highway",
                artist = "PiDrive Demo",
                album = "Lab Collection",
                subtitle = "MP3 · DEMO",
                coverJpeg = RhmiPidriveCovers.COVER_02,
            ),
            RhmiPidriveLab.MediaItem(
                "mp3_3",
                source,
                "Open Road",
                artist = "PiDrive Demo",
                album = "Lab Collection",
                coverJpeg = RhmiPidriveCovers.COVER_03,
            ),
        )
        RhmiPidriveLab.SourceId.AIRBAND -> listOf(
            bandItem("tower", "Tower", "118.700 MHz"),
            bandItem("ground", "Ground", "121.900 MHz"),
            bandItem("approach", "Approach", "128.950 MHz"),
            bandItem("atis", "ATIS", "120.100 MHz"),
        )
        RhmiPidriveLab.SourceId.SCANNER -> (1..3).map { i ->
            RhmiPidriveLab.MediaItem(
                "scan_$i",
                source,
                "Scanner Channel $i",
                subtitle = "Scanner · DEMO",
                frequency = "123.45$i MHz",
                iconImageId = 155,
            )
        }
    }

    private fun demoStream(id: String, title: String, genre: String) = RhmiPidriveLab.MediaItem(
        id,
        RhmiPidriveLab.SourceId.WEBRADIO,
        title,
        subtitle = genre,
        album = "Webradio · DEMO",
        iconImageId = 153,
    )

    private fun bandItem(id: String, title: String, frequency: String) = RhmiPidriveLab.MediaItem(
        id,
        RhmiPidriveLab.SourceId.AIRBAND,
        title,
        subtitle = "Airband · DEMO",
        frequency = frequency,
        iconImageId = 154,
    )
}

internal object RhmiPidriveCovers {
    val COVER_01: ByteArray = byteArrayOf(0x01, 0x10, 0x01)
    val COVER_02: ByteArray = byteArrayOf(0x02, 0x20, 0x02)
    val COVER_03: ByteArray = byteArrayOf(0x03, 0x30, 0x03)
}