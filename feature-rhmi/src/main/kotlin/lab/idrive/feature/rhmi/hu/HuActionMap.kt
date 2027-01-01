package lab.idrive.feature.rhmi.hu

import lab.idrive.feature.rhmi.RhmiId5MenuLab

/**
 * Press vs mark (select) actions derived from ID5 `ui_description.xml`.
 * Wire `actionId` values are **raAction** ids; XML `action` on buttons/lists references **combinedAction** ids.
 */
data class HuActionMap(
    /** raAction id → navigation int model + target hmi state (press / combinedAction). */
    val pressNavigation: Map<Int, RhmiId5MenuLab.NavigationTarget>,
    /** raAction ids that only move list focus (mark / selectAction), no navigation. */
    val markActionIds: Set<Int>,
    /** raAction ids for list row press with navigation (from list `action` → combinedAction). */
    val listPressActionIds: Set<Int>,
    /** raAction id → list model for mark actions. */
    val markToListModel: Map<Int, Int>,
) {
    fun isMark(actionId: Int): Boolean = actionId in markActionIds

    fun isListPress(actionId: Int): Boolean = actionId in listPressActionIds

    fun navigationForPress(actionId: Int): RhmiId5MenuLab.NavigationTarget? = pressNavigation[actionId]

    companion object {
        private val combinedBlock =
            Regex("""<combinedAction\s+id="(\d+)"[^>]*>[\s\S]*?<raAction\s+id="(\d+)"[\s\S]*?<hmiAction\s+id="\d+"\s+targetModel="(\d+)"""")
        private val hmiStateFromModel =
            Regex("""<hmiAction\s+id="\d+"\s+targetModel="(\d+)"""")
        private val targetStateByModel: Map<Int, Int> = mapOf(
            168 to 11, 172 to 16, 176 to 12, 180 to 18,
            259 to 11, 302 to 16, 331 to 18,
            338 to 11,
        )

        fun parse(xml: String): HuActionMap {
            val pressNav = linkedMapOf<Int, RhmiId5MenuLab.NavigationTarget>()
            combinedBlock.findAll(xml).forEach { m ->
                val raId = m.groupValues[2].toInt()
                val targetModel = m.groupValues[3].toInt()
                val state = targetStateByModel[targetModel] ?: return@forEach
                pressNav[raId] = RhmiId5MenuLab.NavigationTarget(targetModel, state)
            }
            // Entry button combinedAction 336 → raAction 336 target 338 state 11 (Apps popup path)
            pressNav.putIfAbsent(336, RhmiId5MenuLab.NavigationTarget(338, 11))

            val markToModel = linkedMapOf<Int, Int>()
            val markIds = mutableSetOf<Int>()
            Regex("""<list\s+[^>]*model="(\d+)"[^>]*selectAction="(\d+)"""")
                .findAll(xml)
                .forEach { m ->
                    val model = m.groupValues[1].toInt()
                    val select = m.groupValues[2].toInt()
                    markIds += select
                    markToModel[select] = model
                }
            Regex("""selectAction="(\d+)"""")
                .findAll(xml)
                .forEach { m -> markIds += m.groupValues[1].toInt() }

            val listPress = mutableSetOf<Int>()
            Regex("""<list\s+[^>]*action="(\d+)"[^>]*selectAction="(\d+)"""")
                .findAll(xml)
                .forEach { m ->
                    val actionAttr = m.groupValues[1].toInt()
                    val combinedSnippet = Regex(
                        """<combinedAction\s+id="$actionAttr"[^>]*>[\s\S]*?<raAction\s+id="(\d+)"""",
                    ).find(xml)
                    if (combinedSnippet != null) {
                        listPress += combinedSnippet.groupValues[1].toInt()
                    } else {
                        listPress += actionAttr
                    }
                }

            return HuActionMap(
                pressNavigation = pressNav,
                markActionIds = markIds.filter { it !in pressNav.keys }.toSet(),
                listPressActionIds = listPress,
                markToListModel = markToModel,
            )
        }

        /** Lazy map from bundled ID5 Spotify DESCRIPTION (loaded by app-basic at runtime when needed). */
        @Volatile
        private var cached: HuActionMap? = null

        fun fromDescriptionXml(xml: String): HuActionMap {
            cached?.let { return it }
            return synchronized(this) {
                cached ?: parse(xml).also { cached = it }
            }
        }

        /** Test / fallback map matching F20-measured A4 table without reading XML. */
        val ID5_SPOTIFY_MEASURED: HuActionMap by lazy {
            val press = mapOf(
                198 to RhmiId5MenuLab.NavigationTarget(168, 11),
                201 to RhmiId5MenuLab.NavigationTarget(172, 16),
                204 to RhmiId5MenuLab.NavigationTarget(176, 12),
                207 to RhmiId5MenuLab.NavigationTarget(180, 18),
                257 to RhmiId5MenuLab.NavigationTarget(259, 11),
                300 to RhmiId5MenuLab.NavigationTarget(302, 16),
                304 to RhmiId5MenuLab.NavigationTarget(302, 16),
                329 to RhmiId5MenuLab.NavigationTarget(331, 18),
                336 to RhmiId5MenuLab.NavigationTarget(338, 11),
            )
            val mark = setOf(
                238, 239, 240, 241, 242, 243,
                272, 273, 274, 275, 276, 278,
                315, 316, 317, 318, 319, 334,
            )
            val markModel = mapOf(
                272 to 515, 273 to 517, 274 to 519, 275 to 521, 276 to 523,
                278 to 530, 315 to 554, 316 to 556, 317 to 558, 318 to 560, 319 to 562,
                334 to 570,
            )
            val listPress = setOf(257, 277, 300, 303, 328) + setOf(256, 260, 263, 266, 269, 299, 306, 309, 312, 324)
            HuActionMap(press, mark, listPress, markModel)
        }
    }
}