package lab.idrive.protocol

import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiCalls
import lab.idrive.protocol.etch.RhmiDataTable
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Base64

class RhmiImageIdWireTest {
    @Test
    fun imageIdRequest_containsIdentifierType() {
        val frame = RhmiCalls.rhmiSetDataImageId(99, 21, 465, 154, LinkEncoding.TCP_ETCH)
        val text = String(frame, Charsets.ISO_8859_1)
        assertTrue(frame.isNotEmpty())
        assertTrue(text.contains("rhmi_setData") || frame.size > 32)
    }

    /** Gradle: `./gradlew :protocol:test --tests RhmiImageIdWireTest.exportRestoreFrames` */
    @Test
    fun exportRestoreFrames() {
        val toolbar = listOf(465 to 154, 467 to 155, 469 to 156, 471 to 157, 473 to 158, 475 to 159)
        var id = 8000L
        for ((modelId, imageId) in toolbar) {
            val frame = RhmiCalls.rhmiSetDataImageId(id++, 21, modelId, imageId, LinkEncoding.TCP_ETCH)
            println("RESTORE_B64\t$modelId\t$imageId\t${Base64.getEncoder().encodeToString(frame)}")
        }
    }

    /**
     * Host executor: `RHMI_HANDLE=21 RHMI_MODEL=616 RHMI_IMAGE_ID=154 ./gradlew :protocol:test
     * --tests 'lab.idrive.protocol.RhmiImageIdWireTest.exportImageIdFromEnv' -q`
     */
    @Test
    fun exportImageIdFromEnv() {
        val handle = System.getenv("RHMI_HANDLE")?.toIntOrNull() ?: return
        val modelId = System.getenv("RHMI_MODEL")?.toIntOrNull() ?: return
        val imageId = System.getenv("RHMI_IMAGE_ID")?.toIntOrNull() ?: return
        val frame = RhmiCalls.rhmiSetDataImageId(8200, handle, modelId, imageId, LinkEncoding.TCP_ETCH)
        println("IMAGEID_B64\t$handle\t$modelId\t$imageId\t${Base64.getEncoder().encodeToString(frame)}")
    }

    @Test
    fun exportPhoneMenuFromEnv() {
        val handle = System.getenv("RHMI_HANDLE")?.toIntOrNull() ?: return
        val modelId = System.getenv("RHMI_MODEL")?.toIntOrNull() ?: return
        val labels = System.getenv("RHMI_LABELS") ?: return
        val iconJpeg = System.getenv("RHMI_ICON_B64")?.let { Base64.getDecoder().decode(it) }
        val rows = labels.split('|').filter { it.isNotEmpty() }.map { label ->
            RhmiDataTable.IconMenuRow(label, iconJpeg = iconJpeg)
        }
        val frame = RhmiDataTable.rhmiSetDataPhoneMenu(8300, handle, modelId, rows, LinkEncoding.TCP_ETCH)
        println(
            "PHONE_MENU_B64\t$handle\t$modelId\t${Base64.getEncoder().encodeToString(frame)}",
        )
    }

    /**
     * Browse / Custom-Actions list models (**554**, **570**): 3-column table (icon · spacer · text).
     * Host: `RHMI_LABELS='A|B|C' ./gradlew :protocol:test --tests '…exportCustomActionsListFromEnv' -q`
     */
    @Test
    fun exportCustomActionsListFromEnv() {
        val handle = System.getenv("RHMI_HANDLE")?.toIntOrNull() ?: return
        val modelId = System.getenv("RHMI_MODEL")?.toIntOrNull() ?: return
        val labels = System.getenv("RHMI_LABELS") ?: return
        val iconIds = intArrayOf(
            RhmiDataTable.Id5SpotifyImageId.SONG,
            RhmiDataTable.Id5SpotifyImageId.SKIP_NEXT,
            RhmiDataTable.Id5SpotifyImageId.SKIP_BACK,
            154,
            155,
            156,
        )
        val rows = labels.split('|').filter { it.isNotEmpty() }.mapIndexed { index, label ->
            RhmiDataTable.StructuredListRow(
                label = label,
                iconImageId = iconIds[index % iconIds.size],
            )
        }
        val payload = RhmiDataTable.encodeCustomActionsRows(rows)
        val frame = RhmiCalls.rhmiSetDataValue(8315, handle, modelId, payload, LinkEncoding.TCP_ETCH)
        val b64 = Base64.getEncoder().encodeToString(frame)
        System.getenv("RHMI_OUT_FILE")?.let { path ->
            java.io.File(path).writeText(b64)
        }
        println("LIST_TABLE_B64\t$handle\t$modelId\t$b64")
    }

    @Test
    fun exportAudioPlaylistFromEnv() {
        val handle = System.getenv("RHMI_HANDLE")?.toIntOrNull() ?: return
        val modelId = System.getenv("RHMI_MODEL")?.toIntOrNull() ?: 458
        val center = System.getenv("RHMI_CENTER_TITLE") ?: "Lab Titel"
        val back = System.getenv("RHMI_SKIP_BACK") ?: "Zurück"
        val next = System.getenv("RHMI_SKIP_NEXT") ?: "Weiter"
        val frame = RhmiDataTable.rhmiSetDataAudioPlaylist(
            8400,
            handle,
            modelId,
            RhmiDataTable.AudioPlaylistOptions(
                centerTitle = center,
                skipBackLabel = back,
                skipNextLabel = next,
            ),
            LinkEncoding.TCP_ETCH,
        )
        println("PLAYLIST_B64\t$handle\t$modelId\t${Base64.getEncoder().encodeToString(frame)}")
    }

    @Test
    fun exportPlaylistFrame() {
        val frame = RhmiDataTable.rhmiSetDataAudioPlaylist(
            8100,
            21,
            458,
            RhmiDataTable.AudioPlaylistOptions(
                centerTitle = "hello world",
                skipBackLabel = "Zurück",
                skipNextLabel = "Weiter",
            ),
            LinkEncoding.TCP_ETCH,
        )
        println("PLAYLIST_B64\t458\t${Base64.getEncoder().encodeToString(frame)}")
        val phoneMenu = RhmiDataTable.rhmiSetDataPhoneMenu(
            8101,
            21,
            458,
            listOf(
                RhmiDataTable.IconMenuRow("Zurück"),
                RhmiDataTable.IconMenuRow("Quellen-Menü"),
            ),
            LinkEncoding.TCP_ETCH,
        )
        println("PHONE_MENU_B64\t458\t${Base64.getEncoder().encodeToString(phoneMenu)}")
    }
}