package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.hu.HuActionMap
import lab.idrive.feature.rhmi.hu.HuMenuNavigation
import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiDataTable.IconMenuRow

/**
 * AAIdrive-style ID5 toolbar labels and per-destination dummy lists (Desk / F20 lab).
 * Model IDs from [`ui_description.xml`](../../../app-basic/src/main/assets/rhmi/id5/ui_description.xml).
 */
object RhmiId5MenuLab {
    const val DUMMY_ROW_COUNT = 10
    const val FIELD_DEMO_ROW_COUNT = 3

    /** Rotating IMAGEDB ids for lab list rows (field-visible variety, toolbar defaults 154–157). */
    private val DUMMY_LIST_ICON_IDS = intArrayOf(
        RhmiDataTable.Id5SpotifyImageId.SONG,
        RhmiDataTable.Id5SpotifyImageId.SKIP_BACK,
        RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT,
        154,
        155,
        156,
        157,
    )

    private fun dummyRowIconId(rowIndex: Int): Int =
        DUMMY_LIST_ICON_IDS[(rowIndex - 1) % DUMMY_LIST_ICON_IDS.size]

    /** `hmiState` 11 — OEM zeigt bis zu fünf Listen nebeneinander. */
    val STATE_11_LIST_MODELS = listOf(515, 517, 519, 521, 523)

    data class Destination(
        val actionIds: Set<Int>,
        val titleModelId: Int,
        val listModelId: Int,
        val title: String,
        val rowPrefix: String = "Action",
    )

    /** OEM `hmiAction` → `raIntModel` + Ziel-`hmiState` (combinedAction in ui_description.xml). */
    data class NavigationTarget(val targetModelId: Int, val stateId: Int)

    private val navigationByTitle: Map<String, NavigationTarget> = mapOf(
        "Apps" to NavigationTarget(168, 11),
        "Durchsuchen" to NavigationTarget(172, 16),
        "Warteschlange" to NavigationTarget(176, 12),
        "Aktionen" to NavigationTarget(180, 18),
    )

    fun navigationTarget(destination: Destination): NavigationTarget? = navigationByTitle[destination.title]

    fun navigationTargetFor(actionId: Int, actionMap: HuActionMap, nav: HuMenuNavigation): NavigationTarget? =
        nav.targetFor(actionId)?.let { NavigationTarget(it.targetModelId, it.stateId) }
            ?: destinationForPress(actionId, actionMap)?.let { navigationTarget(it) }

    fun navigationTargetFor(actionId: Int, bindings: RhmiShellBindings): NavigationTarget? =
        navigationTargetFor(actionId, bindings.huActionMap, bindings.huNavigation)

    /** Toolbar tooltips on `audioHmiState` 24 (PlaybackView.initWidgetsLater in AAIdrive). */
    val TOOLBAR_TOOLTIPS: Map<Int, String> = mapOf(
        464 to "Apps",
        466 to "Durchsuchen",
        468 to "Warteschlange",
        470 to "Aktionen",
    )

    /** Spotify ID5 / `MusicImageIDsSpotify` — toolbar `imageIdModel` 473 / 475. */
    object ToolbarImage {
        const val SHUFFLE_MODEL = 473
        const val REPEAT_MODEL = 475
        const val SHUFFLE_OFF = 159
        const val SHUFFLE_ON = 152
        const val REPEAT_OFF = 1015
        const val REPEAT_ALL_ON = 1007
        const val REPEAT_ONE_ON = 1008
    }

    const val TOOLTIP_SHUFFLE_MODEL = 472
    const val TOOLTIP_REPEAT_MODEL = 474

    val SHUFFLE_PRESS = setOf(HuActionMap.TOOLBAR_SHUFFLE_PRESS)
    val REPEAT_PRESS = setOf(HuActionMap.TOOLBAR_REPEAT_PRESS)

    enum class RepeatMode { OFF, ALL, ONE }

    fun shuffleTooltip(shuffleOn: Boolean): String = if (shuffleOn) {
        "Zufallswiedergabe deaktivieren"
    } else {
        "Zufallswiedergabe aktivieren"
    }

    fun repeatTooltip(mode: RepeatMode): String = when (mode) {
        RepeatMode.OFF -> "Wiederholung aktivieren"
        RepeatMode.ALL -> "Alle Titel wiederholen"
        RepeatMode.ONE -> "Einen Titel wiederholen"
    }

    fun shuffleImageId(shuffleOn: Boolean): Int =
        if (shuffleOn) ToolbarImage.SHUFFLE_ON else ToolbarImage.SHUFFLE_OFF

    fun repeatImageId(mode: RepeatMode): Int = when (mode) {
        RepeatMode.OFF -> ToolbarImage.REPEAT_OFF
        RepeatMode.ALL -> ToolbarImage.REPEAT_ALL_ON
        RepeatMode.ONE -> ToolbarImage.REPEAT_ONE_ON
    }

    /** Opens an `hmiState` with a `raListModel` — not shuffle/repeat toggles. */
  val DESTINATIONS: List<Destination> = listOf(
        Destination(setOf(198, 238), 511, 515, "Apps"),
        Destination(setOf(201, 239, 298), 550, 556, "Durchsuchen"),
        Destination(setOf(204, 240), 524, 530, "Warteschlange"),
        Destination(setOf(207, 241), 569, 570, "Aktionen"),
    )

    fun destinationFor(actionId: Int, actionMap: HuActionMap): Destination? =
        DESTINATIONS.firstOrNull { actionId in it.actionIds }

    fun destinationForPress(actionId: Int, actionMap: HuActionMap): Destination? =
        DESTINATIONS.firstOrNull { dest ->
            dest.actionIds.any { it == actionId && !actionMap.isMark(it) && it != 298 }
        } ?: if (actionId == 336 && !actionMap.isMark(336)) DESTINATIONS.first() else null

    fun defaultDestination(): Destination = DESTINATIONS.first()

    fun dummyLabels(prefix: String, count: Int = DUMMY_ROW_COUNT): List<String> =
        (1..count).map { index -> "$prefix $index" }

    fun rowLabelPrefix(destination: Destination): String = when (destination.title) {
        "Apps" -> "App"
        "Durchsuchen" -> "Bibliothek"
        "Warteschlange" -> "Titel"
        "Aktionen" -> "Aktion"
        else -> destination.rowPrefix
    }

    fun dummyRows(destination: Destination, count: Int = FIELD_DEMO_ROW_COUNT): List<IconMenuRow> {
        val rowCount = when (destination.title) {
            "Apps", "Warteschlange", "Aktionen", "Durchsuchen" -> FIELD_DEMO_ROW_COUNT
            else -> count
        }
        val labels = when (destination.title) {
            "Warteschlange" -> (1..rowCount).map { i -> "Titel $i" }
            "Aktionen" -> (1..rowCount).map { i -> "Aktion $i" }
            "Durchsuchen" -> listOf("Guten Tag", "Deine Bibliothek", "Durchsuchen").take(rowCount)
            else -> {
                val prefix = rowLabelPrefix(destination)
                (1..rowCount).map { index -> "$prefix $index" }
            }
        }
        return labels.mapIndexed { index, label ->
            IconMenuRow(
                label = label,
                iconImageId = if (destination.title == "Durchsuchen") {
                    dummyRowIconId(index + 1)
                } else {
                    null
                },
            )
        }
    }

    /** Primary list + bei Apps alle OEM-Spaltenlisten mit je [DUMMY_ROW_COUNT] Zeilen. */
    fun allListPayloads(destination: Destination): Map<Int, List<IconMenuRow>> {
        if (destination.title == "Durchsuchen") {
            return mapOf(
                BROWSE_CONTENT_LIST to dummyRows(destination),
                BROWSE_ACTIONS_LIST to listOf(
                    IconMenuRow("Suche"),
                    IconMenuRow("Filter"),
                    IconMenuRow("Sortieren"),
                ),
            )
        }
        if (destination.title != "Apps") {
            return mapOf(destination.listModelId to dummyRows(destination))
        }
        return STATE_11_LIST_MODELS.associateWith { modelId ->
            val column = STATE_11_LIST_MODELS.indexOf(modelId) + 1
            (1..FIELD_DEMO_ROW_COUNT).map { index ->
                IconMenuRow(
                    label = "App $index ($column)",
                )
            }
        }
    }

    /** Alle Toolbar-Ziele mit wählbaren Demo-Zeilen (Wire-Katalog für jeden Listen-Screen). */
    fun entireLabCatalog(): Map<Int, List<IconMenuRow>> = buildMap {
        DESTINATIONS.forEach { destination ->
            putAll(allListPayloads(destination))
        }
    }

    /** Demo: Warteschlange-Profil ohne „Nächster“ (Audible-ähnlich am F20). */
    fun playlistSkipFlags(destination: Destination): Pair<Boolean, Boolean> = when (destination.title) {
        "Warteschlange" -> true to false
        else -> true to true
    }

    fun toolbarAckActionIds(actionMap: HuActionMap): Set<Int> = actionMap.trackedActionIds(
        setOf(336, 298, HuActionMap.TOOLBAR_SHUFFLE_PRESS, HuActionMap.TOOLBAR_REPEAT_PRESS),
    )

    /** Browse state 16 — F20: **554** = Aktionen (Suche/Filter), **556** = Inhalte. */
    const val BROWSE_ACTIONS_LIST = 554
    const val BROWSE_CONTENT_LIST = 556

    fun markListModel(actionMap: HuActionMap, actionId: Int): Int? =
        actionMap.markListModel(actionId)
            ?: when (actionId) {
                280 -> PidriveDescriptionIds.PopupOverlay.LIST_PRIMARY
                282 -> PidriveDescriptionIds.PopupOverlay.LIST_SECONDARY
                else -> null
            }

    private val BROWSE_DEMO_ROWS: List<Pair<String, Int>> = listOf(
        "Guten Tag" to RhmiDataTable.Id5SpotifyImageId.SONG,
        "Deine Bibliothek" to RhmiDataTable.Id5SpotifyImageId.SKIP_BACK,
        "Durchsuchen" to RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT,
        "Spotify" to 154,
        "Made for You" to 155,
        "Neuigkeiten" to 156,
    )

    private val BROWSE_ACTION_ROWS: List<Pair<String, Int>> = listOf(
        "Suche" to RhmiDataTable.Id5SpotifyImageId.SONG,
        "Filter" to RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT,
    )

    fun usesConfirmId(actionId: Int, actionMap: HuActionMap): Boolean =
        actionMap.isKnown(actionId) || actionId == 336 || actionId == 298
}