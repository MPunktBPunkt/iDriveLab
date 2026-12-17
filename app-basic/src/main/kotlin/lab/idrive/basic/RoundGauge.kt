package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** F20 HU `engine.RPMSpeed` — most F20 petrol/diesel redlines ~6500–7000; not 9000 (M-specific). */
const val GAUGE_MAX_RPM = 7_000f

const val GAUGE_MAX_SPEED_KMH = 250f

/** Degrees: Android canvas, 0° = 3 o'clock, clockwise. */
private const val DIAL_START_DEG = 135f

private const val DIAL_SWEEP_DEG = 270f

@Composable
fun RoundGauge(
    label: String,
    value: Float?,
    max: Float,
    unit: String,
    needleColor: Color,
    modifier: Modifier = Modifier,
) {
    val display = value?.let { if (it >= 100f) it.toInt().toString() else "%.0f".format(it) } ?: "—"
    val progress = value?.let { min(it / max, 1f) } ?: 0f
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val hub = basicCardColor()
    Column(modifier.padding(horizontal = 4.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(horizontal = 2.dp, vertical = 4.dp),
        ) {
            val stroke = min(size.width, size.height) * 0.045f
            val diameter = min(size.width, size.height) * 0.88f
            val left = (size.width - diameter) / 2f
            val top = (size.height - diameter) / 2f
            val arcTopLeft = Offset(left, top)
            val arcSize = Size(diameter, diameter)
            val pivot = Offset(left + diameter / 2f, top + diameter / 2f)
            val radius = diameter / 2f
            val needleProgress = if (progress > 0f) progress else 0.03f

            drawArc(
                track,
                DIAL_START_DEG,
                DIAL_SWEEP_DEG,
                false,
                arcTopLeft,
                arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            repeat(11) { tick ->
                val t = tick / 10f
                val angleRad = Math.toRadians((DIAL_START_DEG + DIAL_SWEEP_DEG * t).toDouble()).toFloat()
                val major = tick % 5 == 0
                val innerR = radius - stroke * if (major) 2.1f else 1.35f
                val outerR = radius - stroke * 0.35f
                drawLine(
                    track.copy(alpha = if (major) 0.95f else 0.55f),
                    Offset(pivot.x + innerR * cos(angleRad), pivot.y + innerR * sin(angleRad)),
                    Offset(pivot.x + outerR * cos(angleRad), pivot.y + outerR * sin(angleRad)),
                    if (major) stroke * 0.38f else stroke * 0.22f,
                    StrokeCap.Round,
                )
            }
            val needleRad = Math.toRadians((DIAL_START_DEG + DIAL_SWEEP_DEG * needleProgress).toDouble()).toFloat()
            val needleLen = radius - stroke * 1.1f
            val tip = Offset(
                pivot.x + needleLen * cos(needleRad),
                pivot.y + needleLen * sin(needleRad),
            )
            drawLine(needleColor, pivot, tip, stroke * 0.85f, StrokeCap.Round)
            drawCircle(needleColor, stroke * 0.8f, pivot)
            drawCircle(hub, stroke * 0.4f, pivot)
        }
        Text(display, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
        Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}