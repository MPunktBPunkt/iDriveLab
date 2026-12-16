package lab.idrive.console.lab

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import lab.idrive.protocol.etch.RhmiCalls
import java.io.ByteArrayOutputStream

/** Generated locally; never renders captured values or binary resource contents. */
internal fun rhmiStatusImage(): ByteArray {
    val bitmap = Bitmap.createBitmap(240, 100, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(16, 31, 47))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 32f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(RhmiCalls.LAB_NAME, 120f, 61f, paint)
        val out = ByteArrayOutputStream()
        check(bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out))
        return out.toByteArray()
    } finally {
        bitmap.recycle()
    }
}
