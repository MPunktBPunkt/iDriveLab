package lab.idrive.feature.rhmi.e22

import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.zip.Inflater
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** A truncated PNG still starts with a valid signature, so decode every chunk and all pixel rows. */
class E22ListSymbolPngTest {
    @Test
    fun icons_are_distinct_complete_48x48_pngs() {
        val icons = (0..2).map { E22ListSymbolPng.forRowIndex(it) }
        assertEquals(3, icons.map { it.toList() }.toSet().size)
        icons.forEach(::assertCompletePng)
    }

    private fun assertCompletePng(png: ByteArray) {
        val buffer = ByteBuffer.wrap(png)
        assertEquals(0x89504E470D0A1A0AuL.toLong(), buffer.long)
        var idat = ByteArray(0)
        var last = ""
        while (buffer.hasRemaining()) {
            val length = buffer.int
            val body = ByteArray(length + 4).also(buffer::get)
            val crc = CRC32().apply { update(body) }.value
            last = String(body, 0, 4, Charsets.US_ASCII)
            assertEquals(crc, buffer.int.toLong() and 0xFFFFFFFFL, last)
            val data = body.copyOfRange(4, body.size)
            if (last == "IHDR") {
                assertEquals(48, ByteBuffer.wrap(data).getInt(0))
                assertEquals(48, ByteBuffer.wrap(data).getInt(4))
            }
            if (last == "IDAT") idat += data
        }
        assertEquals("IEND", last)
        val inflater = Inflater().apply { setInput(idat) }
        val rows = ByteArray(48 * (1 + 48 * 4) + 1)
        var size = 0
        while (!inflater.finished()) {
            val n = inflater.inflate(rows, size, rows.size - size)
            check(n > 0) { "truncated pixel data after $size bytes" }
            size += n
        }
        check(size >= 48 * (1 + 6)) { "too few pixel bytes: $size" }
    }
}