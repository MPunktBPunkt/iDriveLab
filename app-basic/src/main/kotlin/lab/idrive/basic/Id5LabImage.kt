package lab.idrive.basic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream

internal object Id5LabImage {
    fun loadJpeg(context: Context, uri: Uri, maxEdge: Int = 512): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val raw = BitmapFactory.decodeStream(input) ?: return null
            val scaled = scale(raw, maxEdge)
            if (scaled !== raw) raw.recycle()
            ByteArrayOutputStream().use { out ->
                check(scaled.compress(Bitmap.CompressFormat.JPEG, 88, out))
                scaled.recycle()
                out.toByteArray()
            }
        }
    }.getOrNull()

    private fun scale(source: Bitmap, maxEdge: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return source
        val scale = maxEdge.toFloat() / longest
        val nw = (w * scale).toInt().coerceAtLeast(1)
        val nh = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, nw, nh, true)
    }
}