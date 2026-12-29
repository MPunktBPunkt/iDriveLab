package lab.idrive.feature.rhmi.pidrive

import lab.idrive.protocol.etch.RhmiDataTable
import lab.idrive.protocol.etch.RhmiDataTable.IconMenuRow

/**
 * Per-view list wire shape (SOURCE-CODE-FACT references in RHMI-LIST-MECHANICS.md).
 * Column meaning is layout-dependent — not global.
 */
enum class PidriveListLayout(
    val evidence: PidriveEvidenceTier,
    val columnWidthDesk: String?,
    val notes: String,
) {
    PHONE_MENU_ICON_MID(
        PidriveEvidenceTier.SOURCE_CODE_FACT,
        null,
        "Basic encodePhoneMenuRow: [bool, icon, text] — App-switcher-like desk default",
    ),
    CUSTOM_ACTIONS_IMAGEDATA_FIRST(
        PidriveEvidenceTier.SOURCE_CODE_FACT,
        "57,0,*",
        "AAIdrive CustomActionsView structural reference: [IMAGEDATA 48×48, empty, text]",
    ),
    APP_SWITCHER_CHECKMARK_ICON_TEXT(
        PidriveEvidenceTier.SOURCE_CODE_FACT,
        null,
        "AAIdrive AppSwitcherView reference: [IMAGEID check, IMAGEDATA/icon, text]",
    ),
}

typealias PidriveListRow = RhmiDataTable.StructuredListRow

object PidriveListEncoder {
    fun encode(layout: PidriveListLayout, rows: List<PidriveListRow>): ByteArray = when (layout) {
        PidriveListLayout.PHONE_MENU_ICON_MID -> RhmiDataTable.encodePhoneMenuRows(
            rows.map {
                IconMenuRow(
                    label = it.label,
                    iconJpeg = it.iconJpeg,
                    iconImageId = it.iconImageId,
                )
            },
        )
        PidriveListLayout.CUSTOM_ACTIONS_IMAGEDATA_FIRST ->
            RhmiDataTable.encodeCustomActionsRows(rows)
        PidriveListLayout.APP_SWITCHER_CHECKMARK_ICON_TEXT ->
            RhmiDataTable.encodeAppSwitcherRows(rows)
    }

    fun fromIconMenuRows(layout: PidriveListLayout, rows: List<IconMenuRow>): ByteArray =
        encode(
            layout,
            rows.map {
                PidriveListRow(
                    label = it.label,
                    iconJpeg = it.iconJpeg,
                    iconImageId = it.iconImageId,
                )
            },
        )
}