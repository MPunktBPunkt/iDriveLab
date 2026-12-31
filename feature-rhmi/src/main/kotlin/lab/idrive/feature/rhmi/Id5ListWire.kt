package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.PidriveDescriptionIds
import lab.idrive.feature.rhmi.pidrive.PidriveListEncoder
import lab.idrive.feature.rhmi.pidrive.PidriveListLayout
import lab.idrive.protocol.etch.RhmiDataTable.IconMenuRow

/** Wire encoding for ID5 `raListModel`s (column width is in DESCRIPTION `LIST_COLUMNWIDTH`). */
object Id5ListWire {
    private val STATE_11_APP_SWITCHER_MODELS =
        RhmiId5MenuLab.STATE_11_LIST_MODELS + listOf(517, 519)

    fun layoutForListModel(modelId: Int): PidriveListLayout = when (modelId) {
        in STATE_11_APP_SWITCHER_MODELS ->
            PidriveListLayout.APP_SWITCHER_CHECKMARK_ICON_TEXT
        554, 556, 530, 570, PidriveDescriptionIds.PopupOverlay.LIST_PRIMARY ->
            PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST
        else -> PidriveListLayout.PHONE_MENU_ICON_MID
    }

    fun encodeRows(modelId: Int, rows: List<IconMenuRow>): ByteArray =
        PidriveListEncoder.fromIconMenuRows(layoutForListModel(modelId), rows)
}