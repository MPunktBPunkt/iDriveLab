package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.ACTION_PARAM_LISTINDEX
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.feature.rhmi.pidrive.PidriveDiagnosticsView
import lab.idrive.feature.rhmi.pidrive.PidriveEvidenceTier
import lab.idrive.feature.rhmi.pidrive.PidriveExperimentalFlags
import lab.idrive.feature.rhmi.pidrive.PidriveExperimentalWire
import lab.idrive.feature.rhmi.pidrive.PidriveListEncoder
import lab.idrive.feature.rhmi.pidrive.PidriveListLayout
import lab.idrive.feature.rhmi.pidrive.PidriveListRow
import lab.idrive.feature.rhmi.pidrive.PidriveListSelection
import lab.idrive.feature.rhmi.pidrive.ActionResearchMode
import lab.idrive.feature.rhmi.pidrive.MediaRowPresentation
import lab.idrive.feature.rhmi.pidrive.PidriveHuObservation
import lab.idrive.feature.rhmi.pidrive.PidriveCapabilityLabExecutor
import lab.idrive.feature.rhmi.pidrive.PidriveResearchConfig
import lab.idrive.feature.rhmi.pidrive.PidriveResearchOperations
import lab.idrive.feature.rhmi.pidrive.PidriveResearchWirePlan
import lab.idrive.feature.rhmi.pidrive.PidriveRhmiPrimitives
import lab.idrive.feature.rhmi.pidrive.PidriveWirePhase
import lab.idrive.feature.rhmi.pidrive.ResearchTechnique
import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiDataTable.IconMenuRow

/**
 * PiDrive RHMI lab UI on the proven ID5 State-24 **shell** (same DESCRIPTION as E22).
 * List models may belong to other `hmiState`s — see [Screen.descriptionHmiStateId].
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
        val presentation: MediaRowPresentation = MediaRowPresentation.IMAGEID_TEXT,
    )

    data class ActionItem(
        val id: String,
        val sourceId: SourceId?,
        val title: String,
        val implementation: ImplementationState = ImplementationState.DEMO,
        val iconImageId: Int = RhmiDataTable.Id5SpotifyImageId.SKIP_BACK,
        val researchMode: ActionResearchMode = ActionResearchMode.DEMO_ONLY,
    )

    data class PlaybackState(
        val sourceId: SourceId,
        val media: MediaItem?,
        val statusLabel: String,
    )

    data class SessionState(
        var activeScreen: Screen = Screen.SOURCES,
        var sourcePopupOpen: Boolean = false,
        var selectedSource: SourceId = SourceId.FM,
        var selectedMediaId: String? = null,
        var lastActionId: String? = null,
        var listFocusIndex: Int = 0,
        var lastListSelection: PidriveListSelection? = null,
        var experimentalFlags: PidriveExperimentalFlags = PidriveExperimentalFlags(),
        var observation: PidriveHuObservation = PidriveHuObservation(),
        var lastWirePlan: PidriveResearchWirePlan? = null,
        var lastActionResearchMode: ActionResearchMode? = null,
    )

    enum class Screen(
        val title: String,
        val titleModelId: Int,
        val listModelId: Int,
        val descriptionHmiStateId: Int,
        val listLayout: PidriveListLayout,
        val structuralAnalogNote: String,
        val actionIds: Set<Int>,
        val toolbarTooltipModel: Int,
        val toolbarImageModel: Int,
        val defaultToolbarImageId: Int,
    ) {
        SOURCES(
            "Quellen",
            511,
            515,
            11,
            PidriveListLayout.APP_SWITCHER_CHECKMARK_ICON_TEXT,
            "Structurally similar to AppSwitcherView — F20 binding DESCRIPTION-FACT only",
            setOf(198, 238, 336),
            464,
            465,
            1000,
        ),
        MEDIA(
            "Medien",
            550,
            554,
            16,
            PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST,
            "Browse/list state 16 — CustomActions-style encoder (57,0,* / IMAGEDATA)",
            setOf(201, 239, 298),
            466,
            467,
            RhmiDataTable.Id5SpotifyImageId.SONG,
        ),
        NOW_PLAYING(
            "Warteschlange",
            524,
            530,
            12,
            PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST,
            "Queue state 12 / list 530",
            setOf(204, 240),
            468,
            469,
            1009,
        ),
        ACTIONS(
            "Aktionen",
            569,
            570,
            18,
            PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST,
            "Custom actions state 18 / list 570",
            setOf(207, 241),
            470,
            471,
            1007,
        ),
        DIAGNOSTICS(
            "Diagnose",
            511,
            517,
            11,
            PidriveListLayout.PHONE_MENU_ICON_MID,
            "Secondary list on state 11",
            setOf(210, 242),
            472,
            473,
            1006,
        ),
        SETTINGS(
            "PiDrive",
            550,
            519,
            11,
            PidriveListLayout.PHONE_MENU_ICON_MID,
            "Settings list on state 11",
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

    /** OEM `combinedAction` → `raIntModel` + Ziel-`hmiState` (wie E22 / ui_description.xml). */
    fun navigationTargetFor(actionId: Int): RhmiId5MenuLab.NavigationTarget? =
        if (RhmiId5MenuLab.actionMap.isMark(actionId)) {
            null
        } else {
            when (screenFor(actionId)) {
                Screen.SOURCES -> RhmiId5MenuLab.NavigationTarget(168, 11)
                Screen.MEDIA -> RhmiId5MenuLab.NavigationTarget(172, 16)
                Screen.NOW_PLAYING -> RhmiId5MenuLab.NavigationTarget(176, 12)
                Screen.ACTIONS -> RhmiId5MenuLab.NavigationTarget(180, 18)
                Screen.DIAGNOSTICS -> RhmiId5MenuLab.NavigationTarget(184, 11)
                Screen.SETTINGS -> RhmiId5MenuLab.NavigationTarget(188, 11)
                null -> null
            }
        }

    fun defaultScreen(): Screen = Screen.SOURCES

    fun primaryTechnique(screen: Screen): ResearchTechnique =
        PidriveResearchConfig.screenPrimaryTechnique[screen] ?: ResearchTechnique.DEMO_ONLY

    fun techniquesFor(screen: Screen): List<ResearchTechnique> =
        PidriveResearchConfig.screenTechniques[screen].orEmpty()

    fun sources(): List<SourceId> = SourceId.entries

    fun sourceRows(): List<IconMenuRow> = sources().mapIndexed { index, source ->
        IconMenuRow(
            label = source.displayTitle,
            iconImageId = sourceIconImageId(source),
        )
    }

    const val SOURCE_POPUP_TITLE = "Quellen"

    fun encodeSourcePopupList(session: SessionState): ByteArray {
        val selectedIndex = sources().indexOf(session.selectedSource).coerceAtLeast(0)
        val structured = sources().mapIndexed { index, source ->
            PidriveListRow(
                label = source.displayTitle,
                iconImageId = sourceIconImageId(source),
                selected = index == selectedIndex,
            )
        }
        return PidriveListEncoder.encode(PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST, structured)
    }

    fun mediaFor(source: SourceId): List<MediaItem> = RhmiPidriveDemoCatalog.mediaBySource[source].orEmpty()

    fun actionsFor(source: SourceId): List<ActionItem> =
        RhmiPidriveDemoCatalog.actions.filter { it.sourceId == null || it.sourceId == source }

    fun mediaRows(source: SourceId): List<IconMenuRow> =
        mediaFor(source).map { item ->
            when (item.presentation) {
                MediaRowPresentation.IMAGEID_TEXT -> IconMenuRow(
                    label = item.title,
                    iconImageId = item.iconImageId,
                    iconJpeg = null,
                )
                MediaRowPresentation.IMAGEDATA_TEXT -> IconMenuRow(
                    label = item.title,
                    iconImageId = RhmiDataTable.Id5SpotifyImageId.SONG,
                    iconJpeg = item.coverJpeg ?: RhmiPidriveCovers.COVER_01,
                )
            }
        }

    fun actionRows(source: SourceId): List<IconMenuRow> =
        actionsFor(source).map { action ->
            val label = if (action.implementation == ImplementationState.NOT_IMPLEMENTED) {
                "${action.title} (in Entwicklung)"
            } else {
                action.title
            }
            IconMenuRow(label = label, iconImageId = action.iconImageId)
        }

    fun diagnosticsRows(session: SessionState): List<IconMenuRow> =
        PidriveResearchConfig.diagnosticEntries.mapIndexed { index, entry ->
            IconMenuRow(entry.userLabel, iconImageId = 154 + (index % 4))
        } + listOfNotNull(
            session.lastListSelection?.let { sel ->
                IconMenuRow("letzter Listenindex: ${sel.rowIndex} (Modell ${sel.listModelId})")
            },
        )

    fun settingsRows(): List<IconMenuRow> =
        PidriveResearchConfig.advancedLabEntries.map { IconMenuRow(it.userLabel) }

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

    fun listPayloads(session: SessionState): Map<Int, List<IconMenuRow>> =
        allListCatalog(session).filterKeys { modelId ->
            Screen.entries.any { it.listModelId == modelId && it == session.activeScreen }
        }

    /** Demo-Inhalte für alle PiDrive-Listen (jede Toolbar-Seite wählbar). */
    fun allListCatalog(session: SessionState): Map<Int, List<IconMenuRow>> = buildMap {
        put(PidriveDescriptionIds.PopupOverlay.LIST_PRIMARY, sourceRows())
        put(Screen.SOURCES.listModelId, sourceRows())
        put(Screen.MEDIA.listModelId, mediaRows(session.selectedSource))
        put(Screen.ACTIONS.listModelId, actionRows(session.selectedSource))
        put(Screen.NOW_PLAYING.listModelId, nowPlayingPlaylistRows(playbackState(session)))
        put(Screen.DIAGNOSTICS.listModelId, diagnosticsRows(session))
        put(Screen.SETTINGS.listModelId, settingsRows())
    }

    /** Wire-shaped list bytes per model, respecting per-screen [PidriveListLayout]. */
    fun listEncodedPayloads(session: SessionState): Map<Int, ByteArray> {
        val payloads = allListCatalog(session)
        val selectedSourceIndex = sources().indexOf(session.selectedSource).coerceAtLeast(0)
        return payloads.mapValues { (modelId, rows) ->
            when (modelId) {
                Screen.SOURCES.listModelId -> {
                    val structured = sources().mapIndexed { index, source ->
                        PidriveListRow(
                            label = source.displayTitle,
                            iconImageId = sourceIconImageId(source),
                            selected = index == selectedSourceIndex,
                        )
                    }
                    PidriveListEncoder.encode(PidriveListLayout.APP_SWITCHER_CHECKMARK_ICON_TEXT, structured)
                }
                Screen.ACTIONS.listModelId -> {
                    val structured = actionsFor(session.selectedSource)
                        .filter { it.implementation != ImplementationState.NOT_IMPLEMENTED }
                        .map { action ->
                            PidriveListRow(
                                label = action.title,
                                iconJpeg = actionIconPlaceholder(),
                                iconImageId = null,
                            )
                        }
                    PidriveListEncoder.encode(PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST, structured)
                }
                Screen.MEDIA.listModelId -> {
                    val structured = mediaFor(session.selectedSource).map { item ->
                        PidriveListRow(
                            label = item.title,
                            iconJpeg = item.coverJpeg ?: actionIconPlaceholder(),
                            iconImageId = if (item.coverJpeg == null) item.iconImageId else null,
                        )
                    }
                    PidriveListEncoder.encode(PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST, structured)
                }
                else -> Id5ListWire.encodeRows(modelId, rows)
            }
        }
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

    /** Path A — MEASURED on F20 for shell models. */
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
        return buildMap {
            put(PidriveDescriptionIds.ShellNowPlaying.TRACK, title)
            put(PidriveDescriptionIds.ShellNowPlaying.ARTIST, artist)
            put(PidriveDescriptionIds.ShellNowPlaying.ALBUM, album)
            put(session.activeScreen.titleModelId, screenTitleLine(session))
        }
    }

    private fun screenTitleLine(session: SessionState): String {
        val screen = session.activeScreen
        return when (screen) {
            Screen.ACTIONS -> "${screen.title} · ${actionRows(session.selectedSource).size} verfügbar"
            Screen.DIAGNOSTICS -> buildString {
                append(screen.title)
                session.lastListSelection?.let { append(" · Listenindex ").append(it.rowIndex) }
            }
            Screen.MEDIA -> "${screen.title} · ${mediaRows(session.selectedSource).size} Einträge"
            else -> screen.title
        }
    }

    /** Paths B/C and statusbar — only when [SessionState.experimentalFlags] enabled (F20 UNKNOWN). */
    fun experimentalWire(session: SessionState): PidriveExperimentalWire {
        val playback = playbackState(session)
        val media = playback.media
        val title = media?.title ?: session.activeScreen.title
        val artist = media?.artist?.takeIf { it.isNotEmpty() }
            ?: "${playback.sourceId.displayTitle} · ${playback.statusLabel}"
        val flags = session.experimentalFlags
        return PidriveExperimentalWire(
            statusbarText = if (flags.statusbar) "PiDrive · $title" else null,
            multimediaTitle = if (flags.multimediaInfo) title else null,
            multimediaArtist = if (flags.multimediaInfo) artist else null,
            icDirectTitle = if (flags.icPathA) "IC-A $title" else null,
            icDirectArtist = if (flags.icPathA) artist else null,
            icMultimediaTitle = if (flags.icPathB) "IC-B $title" else null,
            icMultimediaArtist = if (flags.icPathB) artist else null,
        )
    }

    fun experimentalStrings(session: SessionState): Map<Int, String> {
        val wire = experimentalWire(session)
        return buildMap {
            wire.statusbarText?.let { put(PidriveDescriptionIds.StatusbarPath.TEXT, it) }
            wire.multimediaTitle?.let { put(PidriveDescriptionIds.MultimediaInfoPath.TEXT1, it) }
            wire.multimediaArtist?.let { put(PidriveDescriptionIds.MultimediaInfoPath.TEXT2, it) }
            wire.icDirectTitle?.let { put(PidriveDescriptionIds.InstrumentCluster.TEXT, it) }
            wire.icDirectArtist?.let { put(PidriveDescriptionIds.InstrumentCluster.ADDITIONAL_TEXT, it) }
            if (wire.icMultimediaTitle != null) {
                put(PidriveDescriptionIds.MultimediaInfoPath.TEXT1, wire.icMultimediaTitle!!)
            }
            if (wire.icMultimediaArtist != null) {
                put(PidriveDescriptionIds.MultimediaInfoPath.TEXT2, wire.icMultimediaArtist!!)
            }
        }
    }

    fun toolbarImageIds(): Map<Int, Int> = Screen.entries.associate { it.toolbarImageModel to it.defaultToolbarImageId }

    fun handleListSelection(session: SessionState, listModelId: Int): Boolean {
        val rows = allListCatalog(session)[listModelId] ?: return false
        if (rows.isEmpty()) return false
        val index = session.listFocusIndex.coerceIn(0, rows.lastIndex)
        session.lastListSelection = PidriveListSelection(
            listModelId = listModelId,
            rowIndex = index,
            descriptionHmiStateId = PidriveDescriptionIds.hmiStateForListModel(listModelId),
            listIndexParam = ACTION_PARAM_LISTINDEX,
        )
        val ok = when (listModelId) {
            PidriveDescriptionIds.PopupOverlay.LIST_PRIMARY -> {
                val source = sources().getOrNull(index) ?: return false
                session.selectedSource = source
                session.selectedMediaId = mediaFor(source).firstOrNull()?.id
                session.sourcePopupOpen = false
                session.activeScreen = Screen.NOW_PLAYING
                session.listFocusIndex = 0
                true
            }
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
                session.lastActionResearchMode = action.researchMode
                session.lastWirePlan = PidriveResearchOperations.planForAction(action.researchMode, action.title)
                session.observation = session.observation.markRequested(
                    opId = action.id,
                    missionId = session.lastWirePlan?.missionId,
                    screen = session.activeScreen.name,
                    visibleStateId = PidriveDescriptionIds.AUDIO_HMI_STATE,
                    owningStateId = Screen.ACTIONS.descriptionHmiStateId,
                )
                true
            }
            Screen.DIAGNOSTICS.listModelId -> {
                val entry = PidriveResearchConfig.diagnosticEntries.getOrNull(index) ?: return false
                session.lastActionId = entry.id
                entry.toggles?.let { toggle -> session.experimentalFlags = toggle(session.experimentalFlags) }
                session.lastWirePlan = PidriveResearchOperations.planForDiagnostic(entry)
                session.observation = session.observation.markRequested(
                    opId = entry.id,
                    missionId = entry.missionId,
                    screen = session.activeScreen.name,
                    visibleStateId = session.activeScreen.descriptionHmiStateId,
                    owningStateId = session.activeScreen.descriptionHmiStateId,
                )
                true
            }
            Screen.SETTINGS.listModelId -> {
                val entry = PidriveResearchConfig.advancedLabEntries.getOrNull(index) ?: return false
                session.lastActionId = entry.id
                when (entry.technique) {
                    ResearchTechnique.FULLSCREEN_IMAGE ->
                        session.experimentalFlags = session.experimentalFlags.copy(fullscreenImageLab = true)
                    ResearchTechnique.FRAME_UPDATE ->
                        session.experimentalFlags = session.experimentalFlags.copy(frameUpdateLab = true)
                    ResearchTechnique.STREAM ->
                        session.experimentalFlags = session.experimentalFlags.copy(streamLab = true)
                    ResearchTechnique.MAP ->
                        session.experimentalFlags = session.experimentalFlags.copy(mapLab = true)
                    else -> {}
                }
                session.lastWirePlan = PidriveResearchWirePlan(
                    opId = entry.id,
                    missionId = entry.missionId,
                    technique = entry.technique,
                    evidenceTier = entry.evidenceDefault,
                    notes = entry.userLabel,
                )
                session.observation = session.observation.markRequested(
                    opId = entry.id,
                    missionId = entry.missionId,
                    screen = session.activeScreen.name,
                    visibleStateId = PidriveDescriptionIds.AUDIO_HMI_STATE,
                    owningStateId = null,
                )
                true
            }
            Screen.NOW_PLAYING.listModelId -> {
                val items = mediaFor(session.selectedSource)
                if (items.isEmpty()) return false
                val currentIdx = session.selectedMediaId?.let { id ->
                    items.indexOfFirst { it.id == id }
                }?.takeIf { it >= 0 } ?: 0
                val newIdx = when (index) {
                    0 -> (currentIdx - 1).coerceAtLeast(0)
                    2 -> (currentIdx + 1).coerceAtMost(items.lastIndex)
                    else -> currentIdx
                }
                session.selectedMediaId = items[newIdx].id
                true
            }
            else -> false
        }
        return ok
    }

    fun diagnosticsView(session: SessionState): PidriveDiagnosticsView = PidriveDiagnosticsView(
        activeLogicalScreen = session.activeScreen.name,
        descriptionHmiStateForList = session.activeScreen.descriptionHmiStateId,
        lastListSelection = session.lastListSelection,
        lastActionId = session.lastActionId,
        experimentalFlags = session.experimentalFlags,
        capabilitySummary = capabilitySummary(),
        observation = session.observation,
        lastWirePlan = session.lastWirePlan,
        lastActionResearchMode = session.lastActionResearchMode,
        primaryTechnique = primaryTechnique(session.activeScreen),
    )

    fun capabilitySummary(): Map<String, PidriveEvidenceTier> = mapOf(
        "state24.toolbar.imageid" to PidriveEvidenceTier.MEASURED,
        "state24.tooltips" to PidriveEvidenceTier.MEASURED,
        "state24.shell.track_artist" to PidriveEvidenceTier.MEASURED,
        "state18.list570.imagedata" to PidriveEvidenceTier.UNKNOWN,
        "list.selection.f20" to PidriveEvidenceTier.UNKNOWN,
        "listindex.f20" to PidriveEvidenceTier.UNKNOWN,
        "focus.f20" to PidriveEvidenceTier.UNKNOWN,
        "combined_action.ack.f20" to PidriveEvidenceTier.UNKNOWN,
        "popup.event1.f20" to PidriveEvidenceTier.UNKNOWN,
        "popup.event5.f20" to PidriveEvidenceTier.UNKNOWN,
        "visible.event11.f20" to PidriveEvidenceTier.UNKNOWN,
        "statusbar.event8.f20" to PidriveEvidenceTier.UNKNOWN,
        "multimediaInfo.event7.f20" to PidriveEvidenceTier.UNKNOWN,
        "instrumentCluster.direct.f20" to PidriveEvidenceTier.UNKNOWN,
        "instrumentCluster.multimedia.f20" to PidriveEvidenceTier.UNKNOWN,
        "fullscreen.image.f20" to PidriveEvidenceTier.UNKNOWN,
        "fullscreen.frame_update.f20" to PidriveEvidenceTier.UNKNOWN,
        "fullscreen.stream.f20" to PidriveEvidenceTier.UNKNOWN,
        "map.f20" to PidriveEvidenceTier.UNKNOWN,
        "linkAction.navigate" to PidriveEvidenceTier.STRUCTURAL_ONLY,
    )

    fun markHuObserved(session: SessionState, screen: Screen, visible: Boolean?) {
        session.observation = session.observation.withObserved(
            screen = screen.name,
            stateId = screen.descriptionHmiStateId,
            visible = visible,
        )
    }

    fun onReconnect(session: SessionState) {
        PidriveCapabilityLabExecutor.onReconnect(session)
        session.lastWirePhaseClear()
    }

    private fun SessionState.lastWirePhaseClear() {
        observation = observation.copy(lastWirePhase = PidriveWirePhase.IDLE)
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

    private fun actionIconPlaceholder(): ByteArray = RhmiPidriveCovers.COVER_01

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
        add(
            RhmiPidriveLab.ActionItem(
                "fm_scan",
                RhmiPidriveLab.SourceId.FM,
                "FM Suchlauf",
                researchMode = ActionResearchMode.ACK_TARGET_STATE,
            ),
        )
        add(RhmiPidriveLab.ActionItem("dab_scan", RhmiPidriveLab.SourceId.DAB, "DAB Suchlauf"))
        add(RhmiPidriveLab.ActionItem("web_genre", RhmiPidriveLab.SourceId.WEBRADIO, "Webradio Genre"))
        add(RhmiPidriveLab.ActionItem("mp3_shuffle", RhmiPidriveLab.SourceId.MP3, "Shuffle"))
        add(
            RhmiPidriveLab.ActionItem(
                "airband_search",
                RhmiPidriveLab.SourceId.AIRBAND,
                "Kanal suchen",
                researchMode = ActionResearchMode.FOCUS,
            ),
        )
        add(
            RhmiPidriveLab.ActionItem(
                "scanner_start",
                RhmiPidriveLab.SourceId.SCANNER,
                "Scan starten",
                researchMode = ActionResearchMode.LISTINDEX,
            ),
        )
        add(RhmiPidriveLab.ActionItem("scanner_stop", RhmiPidriveLab.SourceId.SCANNER, "Scan stoppen"))
        add(RhmiPidriveLab.ActionItem("popup_a", null, "Popup testen", researchMode = ActionResearchMode.POPUP_A))
        add(RhmiPidriveLab.ActionItem("popup_b", null, "Popup Overlay", researchMode = ActionResearchMode.POPUP_B))
        add(
            RhmiPidriveLab.ActionItem(
                "visible_probe",
                null,
                "Sichtbarkeit testen",
                researchMode = ActionResearchMode.VISIBLE,
            ),
        )
        add(
            RhmiPidriveLab.ActionItem(
                "statusbar_probe",
                null,
                "Statusleiste testen",
                researchMode = ActionResearchMode.STATUSBAR,
            ),
        )
        add(
            RhmiPidriveLab.ActionItem(
                "mm_info_probe",
                null,
                "MultimediaInfo testen",
                researchMode = ActionResearchMode.MULTIMEDIA_INFO,
            ),
        )
        add(
            RhmiPidriveLab.ActionItem(
                "ic_a_probe",
                null,
                "Instrument Cluster A",
                researchMode = ActionResearchMode.INSTRUMENT_CLUSTER_A,
            ),
        )
        add(
            RhmiPidriveLab.ActionItem(
                "ic_b_probe",
                null,
                "Instrument Cluster B",
                researchMode = ActionResearchMode.INSTRUMENT_CLUSTER_B,
            ),
        )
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
                presentation = MediaRowPresentation.IMAGEDATA_TEXT,
            ),
            RhmiPidriveLab.MediaItem(
                "mp3_2",
                source,
                "Digital Highway",
                artist = "PiDrive Demo",
                album = "Lab Collection",
                subtitle = "MP3 · DEMO",
                coverJpeg = RhmiPidriveCovers.COVER_02,
                presentation = MediaRowPresentation.IMAGEDATA_TEXT,
            ),
            RhmiPidriveLab.MediaItem(
                "mp3_3",
                source,
                "Open Road",
                artist = "PiDrive Demo",
                album = "Lab Collection",
                coverJpeg = RhmiPidriveCovers.COVER_03,
                presentation = MediaRowPresentation.IMAGEDATA_TEXT,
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
        coverJpeg = RhmiPidriveCovers.COVER_01,
        presentation = MediaRowPresentation.IMAGEDATA_TEXT,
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
    val COVER_01: ByteArray = RhmiJpegPlaceholders.COVER_A
    val COVER_02: ByteArray = RhmiJpegPlaceholders.COVER_B
    val COVER_03: ByteArray = RhmiJpegPlaceholders.COVER_C
}