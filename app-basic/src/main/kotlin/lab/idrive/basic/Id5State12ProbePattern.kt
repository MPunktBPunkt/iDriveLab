package lab.idrive.basic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.ByteArrayOutputStream

/** Forensic raster for State-12 probe JPEGs (exact stage dimensions). */
internal object Id5State12ProbePattern {
    fun jpeg(
        stage: lab.idrive.feature.rhmi.id5.Id5State12ProbeStage,
        quality: Int = 88,
    ): ByteArray {
        val width = stage.layoutWidth
        val height = stage.layoutHeight
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(240, 240, 240))

        val grid = Paint().apply {
            color = Color.rgb(200, 200, 200)
            strokeWidth = 1f
        }
        var x = 0
        while (x <= width) {
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), height.toFloat(), grid)
            x += 50
        }
        var y = 0
        while (y <= height) {
            canvas.drawLine(0f, y.toFloat(), width.toFloat(), y.toFloat(), grid)
            y += 50
        }

        val corner = 48.coerceAtMost(width / 4).coerceAtLeast(12)
        val corners = listOf(
            Triple(0, 0, Color.RED),
            Triple(width - corner, 0, Color.GREEN),
            Triple(0, height - corner, Color.BLUE),
            Triple(width - corner, height - corner, Color.YELLOW),
        )
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((cx, cy, color) in corners) {
            fill.color = color
            canvas.drawRect(
                cx.toFloat(),
                cy.toFloat(),
                (cx + corner).toFloat(),
                (cy + corner).toFloat(),
                fill,
            )
        }

        val axis = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (height * 0.045f).coerceIn(10f, 28f)
            typeface = Typeface.MONOSPACE
        }
        x = 0
        while (x <= width) {
            if (x % 100 == 0) {
                canvas.drawText("$x", (x + 2).toFloat(), axis.textSize + 2f, axis)
            }
            x += 100
        }
        y = 0
        while (y <= height) {
            if (y % 100 == 0 && y > 0) {
                canvas.drawText("$y", 4f, y.toFloat(), axis)
            }
            y += 100
        }

        val center = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = (minOf(width, height) * 0.22f).coerceIn(24f, 120f)
        }
        canvas.drawText(
            "S${stage.level}",
            width / 2f,
            height / 2f + center.textSize / 3f,
            center,
        )

        val border = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = Color.WHITE
        }
        canvas.drawRect(0.5f, 0.5f, width - 0.5f, height - 0.5f, border)

        return ByteArrayOutputStream().use { out ->
            check(bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(70, 95), out))
            bmp.recycle()
            out.toByteArray()
        }
    }
}