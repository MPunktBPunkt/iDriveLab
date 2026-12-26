package lab.idrive.basic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Forensic test card for ID5 `raImageModel` slots (not toolbar imageIdModel 465+). */
internal object Id5LabTestPattern {
    fun jpeg(
        frame: Int,
        width: Int = 512,
        height: Int = 288,
        quality: Int = 88,
        modelId: Int = 456,
    ): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        canvas.drawColor(if (frame % 2 == 0) Color.WHITE else Color.LTGRAY)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.BLACK
        }
        canvas.drawRect(2f, 2f, width - 2f, height - 2f, border)
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY }
        val barTop = height * 0.72f
        canvas.drawRect(width * 0.05f, barTop, width * 0.95f, barTop + height * 0.08f, bar)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = height * 0.065f
            typeface = Typeface.MONOSPACE
        }
        val timeLine = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        var y = height * 0.14f
        for (line in listOf(
            "ID5 MIRROR LAB",
            "MODEL $modelId",
            "FRAME: %03d".format(frame),
            "TIME: $timeLine",
            "${width}x$height",
            "JPEG Q$quality",
        )) {
            canvas.drawText(line, width * 0.06f, y, text)
            y += text.textSize * 1.28f
        }
        return ByteArrayOutputStream().use { out ->
            check(bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), out))
            bmp.recycle()
            out.toByteArray()
        }
    }
}