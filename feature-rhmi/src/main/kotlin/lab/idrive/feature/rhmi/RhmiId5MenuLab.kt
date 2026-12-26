package lab.idrive.feature.rhmi

/**
 * AAIdrive-style ID5 toolbar labels and per-destination dummy lists (Desk / F20 lab).
 * Model IDs from [`ui_description.xml`](../../../app-basic/src/main/assets/rhmi/id5/ui_description.xml).
 */
object RhmiId5MenuLab {
    const val DUMMY_ROW_COUNT = 5

    data class Destination(
        val actionIds: Set<Int>,
        val titleModelId: Int,
        val listModelId: Int,
        val title: String,
        val rowPrefix: String = "Action",
    )

    /** Toolbar tooltips on `audioHmiState` 24 (PlaybackView.initWidgetsLater in AAIdrive). */
    val TOOLBAR_TOOLTIPS: Map<Int, String> = mapOf(
        464 to "Apps",
        466 to "Durchsuchen",
        468 to "Warteschlange",
        470 to "Aktionen",
        472 to "Zufall",
        474 to "Wiederholen",
    )

    val DESTINATIONS: List<Destination> = listOf(
        Destination(setOf(198, 238, 336), 511, 515, "Apps"),
        Destination(setOf(201, 239, 298), 550, 554, "Durchsuchen"),
        Destination(setOf(204, 240), 524, 530, "Warteschlange"),
        Destination(setOf(207, 241), 569, 570, "Aktionen"),
        Destination(setOf(210, 242), 569, 570, "Zufall", rowPrefix = "Shuffle"),
        Destination(setOf(213, 243), 602, 606, "Wiederholen", rowPrefix = "Repeat"),
    )

    private val byAction: Map<Int, Destination> = buildMap {
        for (destination in DESTINATIONS) {
            for (id in destination.actionIds) put(id, destination)
        }
    }

    fun destinationFor(actionId: Int): Destination? = byAction[actionId]

    fun defaultDestination(): Destination = DESTINATIONS.first()

    fun dummyLabels(prefix: String, count: Int = DUMMY_ROW_COUNT): List<String> =
        (1..count).map { "$prefix$it" }

    /** Demo: Warteschlange-Profil ohne „Nächster“ (Audible-ähnlich am F20). */
    fun playlistSkipFlags(destination: Destination): Pair<Boolean, Boolean> = when (destination.title) {
        "Warteschlange" -> true to false
        else -> true to true
    }

    fun toolbarAckActionIds(): Set<Int> = buildSet {
        DESTINATIONS.flatMap { it.actionIds }.forEach { add(it) }
        addAll(TOOLBAR_PRESS)
        addAll(TOOLBAR_SELECT)
        addAll(LIST_NAV_ACTION_IDS)
    }

    /** List row focus / scroll actions seen in AAIdrive labdbg (App switcher + browse). */
    private val LIST_NAV_ACTION_IDS = setOf(
        256, 257, 260, 263, 266, 269,
        272, 273, 274, 275, 276,
        277, 278,
        299, 303, 306, 309, 312,
        315, 316, 317, 318, 319,
        324, 328, 333, 334,
        339, 355,
        381, 397,
    )

    fun allAckActionIds(): Set<Int> = toolbarAckActionIds()

    fun usesConfirmId(actionId: Int): Boolean =
        actionId in byAction.keys || actionId in LIST_NAV_ACTION_IDS ||
            actionId in TOOLBAR_PRESS || actionId in TOOLBAR_SELECT

    private val TOOLBAR_PRESS = setOf(198, 201, 204, 207, 210, 213)
    private val TOOLBAR_SELECT = setOf(238, 239, 240, 241, 242, 243)
}