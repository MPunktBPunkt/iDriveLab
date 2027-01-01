package lab.idrive.feature.rhmi.e22

import lab.idrive.feature.rhmi.RhmiId5MenuLab
import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiDataTable.IconMenuRow
import lab.idrive.protocol.etch.RhmiDataTable.StructuredListRow
import lab.idrive.protocol.etch.RhmiPropertyId

/** E22 Spotify field profile (`id5-spotify-basic-rhmi`) list-on-page-open behavior. */
object E22SpotifyField {
    const val PROFILE_ID = "id5-spotify-basic-rhmi"

    val PAGE_STATE_IDS = setOf(11, 12, 16, 18)

    val DEFERRED_TABLE_MODELS: Set<Int> = setOf(
        515, 517, 519, 521, 523,
        530,
        RhmiId5MenuLab.BROWSE_ACTIONS_LIST,
        RhmiId5MenuLab.BROWSE_CONTENT_LIST,
        570,
    )

  /** Spotify shell: running title icon in queue column 0, row 0. */
    const val QUEUE_NOW_PLAYING_IMAGE_ID = 150

    data class PageOpenPlan(
        val stateId: Int,
        val properties: List<Triple<Int, Int, String>>,
        val titleModels: List<Int>,
        val listModelIds: List<Int>,
    )

    fun pagePlanFor(stateId: Int): PageOpenPlan? = when (stateId) {
        11 -> PageOpenPlan(
            stateId = 11,
            properties = listOf(
                Triple(60, RhmiPropertyId.VISIBLE, "true"),
                Triple(60, RhmiPropertyId.SELECTABLE, "true"),
            ),
            titleModels = listOf(511, 513, 514),
            listModelIds = RhmiId5MenuLab.STATE_11_LIST_MODELS,
        )
        12 -> PageOpenPlan(
            stateId = 12,
            properties = listOf(
                Triple(70, RhmiPropertyId.LIST_COLUMNWIDTH, "57,0,10,*"),
                Triple(70, RhmiPropertyId.ENABLED, "true"),
                Triple(70, RhmiPropertyId.SELECTABLE, "true"),
            ),
            titleModels = listOf(524),
            listModelIds = listOf(530),
        )
        16 -> PageOpenPlan(
            stateId = 16,
            properties = listOf(
                Triple(82, RhmiPropertyId.VISIBLE, "true"),
                Triple(84, RhmiPropertyId.VISIBLE, "true"),
            ),
            titleModels = listOf(550),
            listModelIds = listOf(RhmiId5MenuLab.BROWSE_ACTIONS_LIST, RhmiId5MenuLab.BROWSE_CONTENT_LIST),
        )
        18 -> PageOpenPlan(
            stateId = 18,
            properties = emptyList(),
            titleModels = listOf(569),
            listModelIds = listOf(570),
        )
        else -> null
    }

    fun structuredRows(modelId: Int, rows: List<IconMenuRow>): List<StructuredListRow> =
        rows.mapIndexed { index, row ->
            when (modelId) {
                530 -> StructuredListRow(
                    label = row.label,
                    leadingImageId = if (index == 0) QUEUE_NOW_PLAYING_IMAGE_ID else null,
                )
                in RhmiId5MenuLab.STATE_11_LIST_MODELS -> StructuredListRow(
                    label = row.label,
                    iconJpeg = row.iconJpeg ?: E22ListSymbolPng.forRowIndex(index),
                )
                570 -> StructuredListRow(
                    label = row.label,
                    iconJpeg = row.iconJpeg ?: E22ListSymbolPng.forRowIndex(index),
                )
                RhmiId5MenuLab.BROWSE_ACTIONS_LIST, RhmiId5MenuLab.BROWSE_CONTENT_LIST -> StructuredListRow(
                    label = row.label,
                    iconJpeg = row.iconJpeg ?: E22ListSymbolPng.forRowIndex(index),
                )
                else -> StructuredListRow(
                    label = row.label,
                    iconJpeg = row.iconJpeg,
                    iconImageId = row.iconImageId,
                )
            }
        }

    fun encodeTable(modelId: Int, rows: List<IconMenuRow>): ByteArray {
        val structured = structuredRows(modelId, rows)
        return when (modelId) {
            in RhmiId5MenuLab.STATE_11_LIST_MODELS ->
                RhmiDataTable.encodeE22AppsColumnRows(structured)
            530 -> RhmiDataTable.encodeE22QueueRows(structured)
            570, RhmiId5MenuLab.BROWSE_ACTIONS_LIST, RhmiId5MenuLab.BROWSE_CONTENT_LIST ->
                RhmiDataTable.encodeE22MeasuredCustomActionsRows(structured)
            else -> RhmiDataTable.encodeE22MeasuredCustomActionsRows(structured)
        }
    }
}