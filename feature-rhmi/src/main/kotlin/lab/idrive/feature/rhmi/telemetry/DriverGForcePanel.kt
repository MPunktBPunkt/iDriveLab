package lab.idrive.feature.rhmi.telemetry

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

data class DriverGForcePanelState(
    val lateralMps2: Float? = null,
    val longitudinalMps2: Float? = null,
    val gasPercent: Float? = null,
    val clutchPressed: Boolean? = null,
    val brakePressed: Boolean? = null,
    val motionStale: Boolean = false,
    val invertLateral: Boolean = false,
    val invertLongitudinal: Boolean = false,
)

class DriverGForceRenderer(private val sizePx: Int = SIZE_PX) {
    private val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clutchRect = RectF(6f, 6f, 156f, 48f)
    private val brakeRect = RectF(164f, 6f, 314f, 48f)

    fun draw(state: DriverGForcePanelState): Bitmap {
        canvas.drawColor(COLOR_BG)
        drawPedal("KUPPLUNG", clutchRect, state.clutchPressed, COLOR_CLUTCH_ON)
        drawPedal("BREMSE", brakeRect, state.brakePressed, COLOR_BRAKE_ON)
        drawRings()
        drawGas(state.gasPercent)
        drawDot(state)
        drawGLabel(state)
        return bitmap
    }

    fun pixel(x: Int, y: Int): Int = bitmap.getPixel(x, y)

    fun bitmap(): Bitmap = bitmap

    private fun drawPedal(label: String, rect: RectF, pressed: Boolean?, onColor: Int) {
        val r = 6f
        when (pressed) {
            true -> {
                fill.color = onColor
                canvas.drawRoundRect(rect, r, r, fill)
                text.color = Color.WHITE
                text.textSize = 22f
                drawCenteredText(label, rect, text)
            }
            false -> {
                stroke.color = Color.GRAY
                stroke.strokeWidth = 2f
                canvas.drawRoundRect(rect, r, r, stroke)
                text.color = Color.GRAY
                text.textSize = 22f
                drawCenteredText(label, rect, text)
            }
            null -> {
                stroke.color = Color.DKGRAY
                stroke.strokeWidth = 2f
                stroke.pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 6f), 0f)
                canvas.drawRoundRect(rect, r, r, stroke)
                stroke.pathEffect = null
                text.color = Color.DKGRAY
                text.textSize = 22f
                canvas.drawText("–", rect.centerX() - 6f, rect.centerY() + 8f, text)
            }
        }
    }

    private fun drawRings() {
        val cx = 130f
        val cy = 172f
        stroke.color = Color.GRAY
        stroke.strokeWidth = 2f
        canvas.drawCircle(cx, cy, 108f, stroke)
        canvas.drawCircle(cx, cy, 54f, stroke)
        text.color = Color.GRAY
        text.textSize = 16f
        canvas.drawText("1,0 g", cx + 108f - 44f, cy + 108f - 6f, text)
        canvas.drawText("0,5 g", cx + 54f - 44f, cy + 54f - 6f, text)
    }

    private fun drawCenteredText(label: String, rect: RectF, paint: Paint) {
        val width = paint.measureText(label)
        canvas.drawText(label, rect.centerX() - width / 2f, rect.centerY() + 8f, paint)
    }

    private fun drawGas(gasPercent: Float?) {
        val left = 262f
        val right = 312f
        val bottom = 282f
        val top = 82f
        val segmentH = (bottom - top) / SEGMENTS
        val lit = gasPercent?.let { ceil(it / 10f).toInt().coerceIn(0, SEGMENTS) } ?: 0
        text.color = Color.GRAY
        text.textSize = 18f
        canvas.drawText("GAS", left + 6f, top - 8f, text)
        for (i in 0 until SEGMENTS) {
            val segBottom = bottom - i * segmentH
            val segTop = segBottom - segmentH + 2f
            val segIndex = i + 1
            fill.color = if (segIndex <= lit) segmentColor(segIndex) else COLOR_GAS_OFF
            canvas.drawRect(left, segTop, right, segBottom, fill)
        }
        val gasText = gasPercent?.let { "${it.roundToInt()} %" } ?: "–"
        text.textSize = 20f
        val gasWidth = text.measureText(gasText)
        canvas.drawText(gasText, (left + right) / 2f - gasWidth / 2f, bottom + 22f, text)
    }

    private fun segmentColor(seg: Int): Int = when (seg) {
        in 1..4 -> COLOR_GAS_GREEN
        in 5..7 -> COLOR_GAS_YELLOW
        in 8..9 -> COLOR_GAS_ORANGE
        else -> COLOR_GAS_RED
    }

    private fun drawDot(state: DriverGForcePanelState) {
        val lat = state.lateralMps2 ?: return
        val lon = state.longitudinalMps2 ?: return
        var gLat = lat / GRAVITY
        var gLon = lon / GRAVITY
        if (state.invertLateral) gLat = -gLat
        if (state.invertLongitudinal) gLon = -gLon
        val mag = hypot(gLat.toDouble(), gLon.toDouble()).toFloat()
        val scale = if (mag > 1f) 1f / mag else 1f
        val px = 130f + gLat * scale * 108f
        val py = 172f + gLon * scale * 108f
        fill.color = if (state.motionStale) Color.GRAY else COLOR_DOT
        canvas.drawCircle(px, py, 10f, fill)
    }

    private fun drawGLabel(state: DriverGForcePanelState) {
        val lat = state.lateralMps2
        val lon = state.longitudinalMps2
        val magG = if (lat != null && lon != null) {
            hypot(lat.toDouble(), lon.toDouble()).toFloat() / GRAVITY
        } else {
            null
        }
        text.color = Color.LTGRAY
        text.textSize = 26f
        val label = magG?.let { String.format(Locale.GERMANY, "%.2f g", it) } ?: "– g"
        canvas.drawText(label, 12f, 308f, text)
    }

    fun toJpeg(quality: Int = JPEG_QUALITY): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    companion object {
        const val SIZE_PX = 320
        const val JPEG_QUALITY = 75
        const val STALE_CDS_MS = 5_000L
        private const val GRAVITY = 9.80665f
        private const val SEGMENTS = 10
        private const val COLOR_BG = 0xFF101317.toInt()
        private const val COLOR_CLUTCH_ON = 0xFF2E86DE.toInt()
        private const val COLOR_BRAKE_ON = 0xFFE03131.toInt()
        private const val COLOR_DOT = 0xFF00C8FF.toInt()
        private const val COLOR_GAS_OFF = 0xFF22272D.toInt()
        private const val COLOR_GAS_GREEN = 0xFF2FB35A.toInt()
        private const val COLOR_GAS_YELLOW = 0xFFF2C900.toInt()
        private const val COLOR_GAS_ORANGE = 0xFFF08C00.toInt()
        private const val COLOR_GAS_RED = 0xFFE03131.toInt()
    }
}

object DriverGForcePanel {
    fun renderJpeg(
        renderer: DriverGForceRenderer,
        state: DriverGForcePanelState,
        quality: Int = DriverGForceRenderer.JPEG_QUALITY,
    ): ByteArray {
        renderer.draw(state)
        return renderer.toJpeg(quality)
    }

    fun renderJpeg(
        state: DriverGForcePanelState,
        quality: Int = DriverGForceRenderer.JPEG_QUALITY,
    ): ByteArray = renderJpeg(DriverGForceRenderer(), state, quality)

    fun renderArgb(state: DriverGForcePanelState): DriverGForceRenderer {
        val renderer = DriverGForceRenderer()
        renderer.draw(state)
        return renderer
    }

    fun renderBitmap(renderer: DriverGForceRenderer, state: DriverGForcePanelState): Bitmap {
        renderer.draw(state)
        return renderer.bitmap().copy(renderer.bitmap().config ?: Bitmap.Config.ARGB_8888, false)
    }

    fun renderBitmap(state: DriverGForcePanelState): Bitmap =
        renderBitmap(DriverGForceRenderer(), state)

    fun motionStale(lastCdsEventMs: Long?, nowMs: Long): Boolean {
        if (lastCdsEventMs == null) return false
        return nowMs - lastCdsEventMs > DriverGForceRenderer.STALE_CDS_MS
    }

    fun litGasSegments(gasPercent: Float?): Int =
        gasPercent?.let { ceil(it / 10f).toInt().coerceIn(0, 10) } ?: 0
}