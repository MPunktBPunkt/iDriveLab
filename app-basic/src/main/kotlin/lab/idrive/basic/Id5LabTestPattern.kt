package lab.idrive.basic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.ByteArrayOutputStream

/** Forensic test card for ID5 `raImageModel` slots (not toolbar imageIdModel 465+). */
internal object Id5LabTestPattern {
    fun jpeg(
        frame: Int,
        size: Int = 512,
        quality: Int = 88,
        modelId: Int = 456,
    ): ByteArray {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        canvas.drawColor(if (frame % 2 == 0) Color.WHITE else Color.LTGRAY)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.BLACK
        }
        canvas.drawRect(2f, 2f, size - 2f, size - 2f, border)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size * 0.055f
            typeface = Typeface.MONOSPACE
        }
        var y = size * 0.14f
        for (line in listOf(
            "ID5 LAB IMAGE TEST",
            "MODEL $modelId",
            "${size}x$size",
            "JPEG Q$quality",
            "FRAME %03d".format(frame),
            "0123456789",
            "ABCDEFGHIJ",
        )) {
            canvas.drawText(line, size * 0.06f, y, text)
            y += text.textSize * 1.35f
        }
        return ByteArrayOutputStream().use { out ->
            check(bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), out))
            bmp.recycle()
            out.toByteArray()
        }
    }
}