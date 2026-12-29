package lab.idrive.protocol

import lab.idrive.protocol.etch.EtchConstants
import lab.idrive.protocol.etch.EtchInts
import lab.idrive.protocol.etch.RhmiDataTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiDataTableTest {
    @Test
    fun phoneMenuRow_extracts_label_after_icon_column() {
        val table = RhmiDataTable.encodePhoneMenuTextRows(listOf("Zurück", "Lab Zeile"))
        val strings = extractUtf8Strings(table)
        assertEquals(listOf("Zurück", "Lab Zeile"), strings)
    }

    @Test
    fun audioHmiPlaylist_puts_titles_in_third_column_strings() {
        val table = RhmiDataTable.encodeAudioHmiPlaylist(
            RhmiDataTable.AudioPlaylistOptions(
                centerTitle = "hello world",
                skipBackLabel = "Back",
                skipNextLabel = "Next",
            ),
        )
        val strings = extractUtf8Strings(table)
        assertTrue(strings.contains("Back"))
        assertTrue(strings.contains("hello world"))
        assertTrue(strings.contains("Next"))
        // Primary lines appear before empty right-side placeholders in each row.
        assertEquals("Back", strings.first())
        assertEquals("hello world", strings[1])
        assertEquals("Next", strings[2])
    }

    @Test
    fun customActionsLayout_places_label_after_empty_spacer() {
        val table = RhmiDataTable.encodeCustomActionsRows(
            listOf(
                RhmiDataTable.StructuredListRow(
                    label = "PiDrive Aktion",
                    iconImageId = RhmiDataTable.Id5SpotifyImageId.SONG,
                ),
            ),
        )
        val strings = extractUtf8Strings(table)
        assertTrue(strings.contains("PiDrive Aktion"))
    }

    @Test
    fun custom_jpeg_icon_row_still_carries_label() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
        val table = RhmiDataTable.encodePhoneMenuRows(
            listOf(
                RhmiDataTable.IconMenuRow("Mit Icon", iconJpeg = jpeg),
            ),
        )
        val strings = extractUtf8Strings(table)
        assertEquals(listOf("Mit Icon"), strings)
        assertTrue(table.contains(0xFF.toByte()))
    }

    private fun extractUtf8Strings(msg: ByteArray): List<String> {
        val rows = ArrayList<String>()
        var i = 0
        while (i < msg.size) {
            if (msg[i] == EtchConstants.TC_EMPTY_STRING) {
                rows += ""
                i++
                continue
            }
            if (msg[i] != EtchConstants.TC_STRING || i + 1 >= msg.size) {
                i++
                continue
            }
            val length = EtchInts.decode(msg, i + 1) ?: run {
                i++
                continue
            }
            val start = i + 1 + length.size
            val end = start + length.value.toInt()
            if (end > msg.size) break
            rows += msg.copyOfRange(start, end).decodeToString()
            i = end
        }
        return rows.filter { it.isNotEmpty() }
    }
}