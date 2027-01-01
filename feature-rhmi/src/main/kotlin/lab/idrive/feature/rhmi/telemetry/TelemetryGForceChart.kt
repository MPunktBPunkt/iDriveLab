package lab.idrive.feature.rhmi.telemetry

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import kotlin.math.hypot

/**
 * On-device G-force crosshair for RHMI cover slots (INFERENCE: HU accepts JPEG like album art).
 */
object TelemetryGForceChart {
    const val DEFAULT_SIZE_PX = 200
    private const val GRAVITY_MPS2 = 9.80665f

    fun renderJpeg(
        lateralMps2: Float?,
        longitudinalMps2: Float?,
        sizePx: Int = DEFAULT_SIZE_PX,
        quality: Int = 85,
    ): ByteArray {
        val lat = lateralMps2 ?: 0f
        val lon = longitudinalMps2 ?: 0f
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(24, 28, 32))
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            strokeWidth = 1f
        }
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        canvas.drawLine(cx, 0f, cx, sizePx.toFloat(), grid)
        canvas.drawLine(0f, cy, sizePx.toFloat(), cy, grid)
        val radius = sizePx * 0.38f
        canvas.drawCircle(cx, cy, radius, grid)
        val scale = radius / 4.5f // ~0.5g ring at half radius (INFERENCE)
        val px = (lat * scale).coerceIn(-radius, radius)
        val py = (-lon * scale).coerceIn(-radius, radius)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 180, 255) }
        canvas.drawCircle(cx + px, cy + py, sizePx * 0.04f, dot)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            textSize = sizePx * 0.08f
        }
        val magG = hypot(lat.toDouble(), lon.toDouble()).toFloat() / GRAVITY_MPS2
        canvas.drawText(String.format("%.2f g", magG), sizePx * 0.08f, sizePx * 0.92f, label)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}