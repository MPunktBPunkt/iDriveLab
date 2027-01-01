package lab.idrive.protocol.etch

/**
 * `RHMIDataTable` payloads for ID5 model **458** (`PlayList`).
 *
 * Two shapes appear on the wire:
 * - **Phone menu** (Spotify-Quellenliste): 3 cells/row — bool, opaque bytes or JPEG, label.
 * - **Audio-HMI state 24** (links, Prev/Titel/Next): **10** cells/row per AAIdrive `PlaylistItem`.
 *
 * Custom row icons: `RHMIResourceData` (JPEG) or `RHMIResourceIdentifier` (IMAGEID) in the icon column;
 * primary label for audio-HMI is column index **2** (third cell).
 */
object RhmiDataTable {
    private val tableType: UInt = EtchSdbm.bmwRemoting("RHMIDataTable")
    private val fieldData: UInt = EtchSdbm.hash("data")
    private val fieldNumRows: UInt = EtchSdbm.hash("numRows")
    private val fieldVirtualTable: UInt = EtchSdbm.hash("virtualTable")
    private val fieldFromRow: UInt = EtchSdbm.hash("fromRow")
    private val fieldTotalRows: UInt = EtchSdbm.hash("totalRows")
    private val fieldNumColumns: UInt = EtchSdbm.hash("numColumns")
    private val fieldTotalColumns: UInt = EtchSdbm.hash("totalColumns")

    /** ID5 Spotify-shell skip icons (`MusicImageIDsSpotify`). */
    object Id5SpotifyImageId {
        const val SONG = 153
        const val SKIP_BACK = 160
        const val SKIP_NEXT = 161
    }

    data class IconMenuRow(
        val label: String,
        /** When null, uses the opaque 3-byte placeholder from iDriveSim phone-menu tests. */
        val iconJpeg: ByteArray? = null,
        val iconImageId: Int? = null,
    )

    /** Layout-aware list row (column mapping chosen by encoder). */
    data class StructuredListRow(
        val label: String,
        val iconJpeg: ByteArray? = null,
        val iconImageId: Int? = null,
        val leadingImageId: Int? = null,
        val selected: Boolean = false,
    )

    data class AudioPlaylistOptions(
        val centerTitle: String,
        val skipBackLabel: String = "Zurück",
        val skipNextLabel: String = "Weiter",
        val centerIconJpeg: ByteArray? = null,
        val centerIconImageId: Int = Id5SpotifyImageId.SONG,
        val skipBackEnabled: Boolean = true,
        val skipNextEnabled: Boolean = true,
        val centerAnimated: Boolean = false,
    )

    /** Phone-source menu (`Zurück` + Zeilen) — 3 columns per row. */
    fun encodePhoneMenuRows(rows: List<IconMenuRow>): ByteArray =
        encodeTable(rows.map { encodePhoneMenuRow(it) }, numColumns = 3)

    /** CustomActionsView-style row (AAIdrive reference): [IMAGEDATA, empty, text]. */
    fun encodeCustomActionsRows(rows: List<StructuredListRow>): ByteArray =
        encodeTable(rows.map { encodeCustomActionsRow(it) }, numColumns = 3)

    /** E22 field measured: [IMAGEDATA, empty, text] without 1,2,3 placeholder bytes. */
    fun encodeE22MeasuredCustomActionsRows(rows: List<StructuredListRow>): ByteArray =
        encodeTable(rows.map { encodeE22MeasuredCustomActionsRow(it) }, numColumns = 3)

    /** E22 Apps state 11 column: [empty text, IMAGEDATA 48×48, text]. */
    fun encodeE22AppsColumnRows(rows: List<StructuredListRow>): ByteArray =
        encodeTable(rows.map { encodeE22AppsColumnRow(it) }, numColumns = 3)

    /** E22 Warteschlange: four columns — title image id or empty, empty, empty, text. */
    fun encodeE22QueueRows(rows: List<StructuredListRow>): ByteArray =
        encodeTable(rows.map { encodeE22QueueRow(it) }, numColumns = 4)

    /** AppSwitcherView-style row (AAIdrive reference): [IMAGEID check, icon, text]. */
    fun encodeAppSwitcherRows(rows: List<StructuredListRow>): ByteArray =
        encodeTable(rows.map { encodeAppSwitcherRow(it) }, numColumns = 3)

    fun encodePhoneMenuTextRows(labels: List<String>): ByteArray =
        encodePhoneMenuRows(labels.map { IconMenuRow(it) })

    /** Audio-HMI playlist: exactly three rows (skip back / now playing / skip next). */
    fun encodeAudioHmiPlaylist(options: AudioPlaylistOptions): ByteArray {
        val centerIcon = when {
            options.centerIconJpeg != null -> RhmiResourceWire.encodeImageData(options.centerIconJpeg)
            options.centerIconImageId != 0 -> RhmiResourceWire.encodeImageId(options.centerIconImageId)
            else -> phoneMenuPlaceholderIcon()
        }
        val rows = listOf(
            encodePlaylistItemRow(
                isAnimated = false,
                isEnabled = options.skipBackEnabled,
                leftImage = RhmiResourceWire.encodeImageId(Id5SpotifyImageId.SKIP_BACK),
                firstText = options.skipBackLabel,
            ),
            encodePlaylistItemRow(
                isAnimated = options.centerAnimated,
                isEnabled = true,
                leftImage = centerIcon,
                firstText = options.centerTitle,
            ),
            encodePlaylistItemRow(
                isAnimated = false,
                isEnabled = options.skipNextEnabled,
                leftImage = RhmiResourceWire.encodeImageId(Id5SpotifyImageId.SKIP_NEXT),
                firstText = options.skipNextLabel,
            ),
        )
        return encodeTable(rows, numColumns = 10)
    }

    /** @deprecated Use [encodePhoneMenuTextRows] — same wire shape. */
    fun encodeTextRows(labels: List<String>): ByteArray = encodePhoneMenuTextRows(labels)

    fun rhmiSetDataPlaylist(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        labels: List<String>,
        encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    ): ByteArray = rhmiSetDataAudioPlaylist(
        messageId,
        rhmiHandle,
        modelId,
        AudioPlaylistOptions(centerTitle = labels.getOrElse(1) { labels.firstOrNull().orEmpty() }),
        encoding,
    )

    fun rhmiSetDataPhoneMenu(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        rows: List<IconMenuRow>,
        encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    ): ByteArray = RhmiCalls.rhmiSetDataValue(
        messageId,
        rhmiHandle,
        modelId,
        encodePhoneMenuRows(rows),
        encoding,
    )

    fun rhmiSetDataAudioPlaylist(
        messageId: Long,
        rhmiHandle: Int,
        modelId: Int,
        options: AudioPlaylistOptions,
        encoding: LinkEncoding = LinkEncoding.TCP_ETCH,
    ): ByteArray = RhmiCalls.rhmiSetDataValue(
        messageId,
        rhmiHandle,
        modelId,
        encodeAudioHmiPlaylist(options),
        encoding,
    )

    /** AAIdrive `PlaylistItem` — width 10. */
    fun encodePlaylistItemRow(
        isAnimated: Boolean,
        isEnabled: Boolean,
        leftImage: ByteArray,
        firstText: String,
        secondText: String = "",
    ): ByteArray =
        encodeArray(
            dimensions = 1,
            cells = listOf(
                EtchNested.encodeBool(isAnimated),
                leftImage,
                EtchStrings.encode(firstText),
                EtchStrings.encode(""),
                EtchNested.encodeBool(false),
                EtchStrings.encode(""),
                EtchNested.encodeBool(false),
                EtchStrings.encode(secondText),
                EtchNested.encodeBool(secondText.isNotBlank()),
                EtchNested.encodeBool(isEnabled),
            ),
        )

    private fun encodeCustomActionsRow(row: StructuredListRow): ByteArray {
        val iconCell = when {
            row.iconJpeg != null -> RhmiResourceWire.encodeImageData(row.iconJpeg)
            row.iconImageId != null -> RhmiResourceWire.encodeImageId(row.iconImageId)
            else -> phoneMenuPlaceholderIcon()
        }
        return encodeArray(
            dimensions = 1,
            cells = listOf(
                iconCell,
                EtchStrings.encode(""),
                EtchStrings.encode(row.label),
            ),
        )
    }

    private fun encodeE22MeasuredCustomActionsRow(row: StructuredListRow): ByteArray {
        val iconCell = when {
            row.iconJpeg != null -> RhmiResourceWire.encodeImageData(row.iconJpeg)
            row.iconImageId != null -> RhmiResourceWire.encodeImageId(row.iconImageId)
            else -> emptyListCell()
        }
        return encodeArray(
            dimensions = 1,
            cells = listOf(
                iconCell,
                EtchStrings.encode(""),
                EtchStrings.encode(row.label),
            ),
        )
    }

    private fun encodeE22AppsColumnRow(row: StructuredListRow): ByteArray {
        val iconCell = when {
            row.iconJpeg != null -> RhmiResourceWire.encodeImageData(row.iconJpeg)
            row.iconImageId != null -> RhmiResourceWire.encodeImageId(row.iconImageId)
            else -> emptyListCell()
        }
        return encodeArray(
            dimensions = 1,
            cells = listOf(
                EtchStrings.encode(""),
                iconCell,
                EtchStrings.encode(row.label),
            ),
        )
    }

    private fun encodeE22QueueRow(row: StructuredListRow): ByteArray {
        val firstCell = when {
            row.leadingImageId != null && row.leadingImageId != 0 ->
                RhmiResourceWire.encodeImageId(row.leadingImageId!!)
            else -> emptyListCell()
        }
        return encodeArray(
            dimensions = 1,
            cells = listOf(
                firstCell,
                EtchStrings.encode(""),
                EtchStrings.encode(""),
                EtchStrings.encode(row.label),
            ),
        )
    }

    private fun emptyListCell(): ByteArray = EtchStrings.encode("")

    private fun encodeAppSwitcherRow(row: StructuredListRow): ByteArray {
        val checkId = row.leadingImageId ?: if (row.selected) Id5SpotifyImageId.SONG else 0
        val iconCell = when {
            row.iconJpeg != null -> RhmiResourceWire.encodeImageData(row.iconJpeg)
            row.iconImageId != null -> RhmiResourceWire.encodeImageId(row.iconImageId)
            else -> phoneMenuPlaceholderIcon()
        }
        return encodeArray(
            dimensions = 1,
            cells = listOf(
                if (checkId != 0) RhmiResourceWire.encodeImageId(checkId) else phoneMenuPlaceholderIcon(),
                iconCell,
                EtchStrings.encode(row.label),
            ),
        )
    }

    private fun encodePhoneMenuRow(row: IconMenuRow): ByteArray {
        val iconCell = when {
            row.iconJpeg != null -> RhmiResourceWire.encodeImageData(row.iconJpeg)
            row.iconImageId != null -> RhmiResourceWire.encodeImageId(row.iconImageId)
            else -> phoneMenuPlaceholderIcon()
        }
        return encodeArray(
            dimensions = 1,
            cells = listOf(
                EtchNested.encodeBool(false),
                iconCell,
                EtchStrings.encode(row.label),
            ),
        )
    }

    private fun phoneMenuPlaceholderIcon(): ByteArray =
        byteArrayOf(EtchConstants.TC_BYTES) + EtchInts.encode(3) + byteArrayOf(1, 2, 3)

    private fun encodeTable(rowCells: List<ByteArray>, numColumns: Int): ByteArray {
        val dataArray = encodeRowArray(rowCells)
        val numRows = rowCells.size
        return EtchNested.encodeCustom(
            tableType,
            listOf(
                fieldData to dataArray,
                fieldNumRows to EtchInts.encode(numRows.toLong()),
                fieldVirtualTable to EtchNested.encodeBool(false),
                fieldFromRow to EtchInts.encode(0),
                fieldTotalRows to EtchInts.encode(numRows.toLong()),
                fieldNumColumns to EtchInts.encode(numColumns.toLong()),
                fieldTotalColumns to EtchInts.encode(numColumns.toLong()),
            ),
        )
    }

    private fun encodeRowArray(rows: List<ByteArray>): ByteArray = encodeArray(2, rows)

    private fun encodeArray(dimensions: Int, cells: List<ByteArray>): ByteArray {
        val body = ArrayList<Byte>()
        body += EtchConstants.TC_ARRAY
        body += EtchConstants.TC_ANY
        body.addAll(EtchInts.encode(dimensions.toLong()).asList())
        body.addAll(EtchInts.encode(cells.size.toLong()).asList())
        for (cell in cells) {
            body.addAll(cell.asList())
        }
        body += EtchConstants.TC_NONE
        return body.toByteArray()
    }
}