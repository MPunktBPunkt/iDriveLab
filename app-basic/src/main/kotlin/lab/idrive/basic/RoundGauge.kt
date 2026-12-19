package lab.idrive.basic

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** F20 Kombi-Skalierung (CPH2581-Feld): Drehzahl bis 6, Tacho bis 260 km/h. */
const val GAUGE_MAX_RPM = 6_000f

const val GAUGE_MAX_SPEED_KMH = 260f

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
    @DrawableRes dialBackground: Int,
    modifier: Modifier = Modifier,
) {
    val display = value?.let { if (it >= 100f) it.toInt().toString() else "%.0f".format(it) } ?: "—"
    val progress = value?.let { min(it / max, 1f) } ?: 0f
    Column(modifier.padding(horizontal = 4.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(horizontal = 2.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(dialBackground),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            Canvas(Modifier.fillMaxSize()) {
                val stroke = min(size.width, size.height) * 0.045f
                val pivot = Offset(size.width / 2f, size.height / 2f)
                val needleLen = min(size.width, size.height) * 0.40f
                val needleProgress = if (progress > 0f) progress else 0.03f
                val needleRad =
                    Math.toRadians((DIAL_START_DEG + DIAL_SWEEP_DEG * needleProgress).toDouble()).toFloat()
                val tip = Offset(
                    pivot.x + needleLen * cos(needleRad),
                    pivot.y + needleLen * sin(needleRad),
                )
                drawLine(needleColor, pivot, tip, stroke * 0.85f, StrokeCap.Round)
                drawCircle(needleColor, stroke * 0.75f, pivot)
            }
        }
        Text(display, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
        Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}