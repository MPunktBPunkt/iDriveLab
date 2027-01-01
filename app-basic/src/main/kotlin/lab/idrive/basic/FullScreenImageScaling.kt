package lab.idrive.basic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

internal object FullScreenImageScaling {
    fun fitJpeg(
        input: ByteArray,
        targetWidth: Int,
        targetHeight: Int,
        quality: Int = 88,
    ): ByteArray {
        if (input.isEmpty() || targetWidth <= 0 || targetHeight <= 0) return input
        val decoded = BitmapFactory.decodeByteArray(input, 0, input.size)
            ?: return input
        val srcW = decoded.width.coerceAtLeast(1)
        val srcH = decoded.height.coerceAtLeast(1)
        val scale = min(targetWidth.toFloat() / srcW, targetHeight.toFloat() / srcH)
        val outW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val outH = (srcH * scale).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(android.graphics.Color.BLACK)
        val left = ((targetWidth - outW) / 2f)
        val top = ((targetHeight - outH) / 2f)
        val scaled = if (outW == srcW && outH == srcH) {
            decoded
        } else {
            Bitmap.createScaledBitmap(decoded, outW, outH, true)
        }
        canvas.drawBitmap(scaled, left, top, null)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return ByteArrayOutputStream().use { out ->
            check(bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(70, 95), out))
            bmp.recycle()
            out.toByteArray()
        }
    }
}