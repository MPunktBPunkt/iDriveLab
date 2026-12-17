package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lab.idrive.runtime.CarTelemetry
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun DriveGauges(
    telemetry: CarTelemetry,
    accent: Color,
    live: Boolean,
    modifier: Modifier = Modifier,
) {
    val tone = if (live) accent else accent.copy(alpha = 0.35f)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!live) {
            Text(
                stringResource(R.string.telemetry_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val needle = if (live) BasicNeedlePurple else BasicNeedlePurple.copy(alpha = 0.35f)
        BasicCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
                ArcGauge(
                    label = stringResource(R.string.gauge_rpm),
                    value = telemetry.rpm,
                    max = 7_000f,
                    unit = stringResource(R.string.unit_rpm),
                    needleColor = needle,
                    modifier = Modifier.weight(1f),
                )
                ArcGauge(
                    label = stringResource(R.string.gauge_speed),
                    value = telemetry.speedKmh,
                    max = 260f,
                    unit = stringResource(R.string.unit_kmh),
                    needleColor = needle,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        FuelAndEnergyCard(
            tankPercent = telemetry.tankPercent,
            rangeKm = telemetry.rangeKm,
            consumption1 = telemetry.consumption1L100,
            consumption2 = telemetry.consumption2L100,
            accent = tone,
        )
        if (live) {
            GpsPositionCard(
                latitude = telemetry.gpsLatitude,
                longitude = telemetry.gpsLongitude,
                accent = tone,
            )
        }
    }
}

@Composable
private fun GpsPositionCard(
    latitude: Double?,
    longitude: Double?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(R.string.value_unknown)
    val latText = latitude?.let { "%.5f°".format(it).replace('.', ',') } ?: unknown
    val lonText = longitude?.let { "%.5f°".format(it).replace('.', ',') } ?: unknown
    BasicCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.gauge_gps),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.gps_latitude, latText),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = accent,
            )
            Text(
                stringResource(R.string.gps_longitude, lonText),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = accent,
            )
        }
    }
}

private const val ARC_START_DEG = 210f
private const val ARC_SWEEP_DEG = 120f

@Composable
private fun ArcGauge(
    label: String,
    value: Float?,
    max: Float,
    unit: String,
    needleColor: Color,
    modifier: Modifier = Modifier,
) {
    val display = value?.let { if (it >= 100f) it.toInt().toString() else "%.0f".format(it) } ?: "—"
    val progress = value?.let { min(it / max, 1f) } ?: 0f
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val hub = basicCardColor()
    Column(modifier.padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Canvas(Modifier.fillMaxWidth().height(108.dp)) {
                val stroke = 8f
                val pad = stroke / 2f + 4f
                val arcSize = Size(size.width - pad * 2, size.width - pad * 2)
                val topLeft = Offset(pad, size.height - arcSize.height + pad)
                val pivot = Offset(topLeft.x + arcSize.width / 2f, topLeft.y + arcSize.height / 2f)
                val fill = if (progress > 0f) progress else 0.04f
                drawArc(
                    track,
                    ARC_START_DEG,
                    ARC_SWEEP_DEG,
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                repeat(5) { tick ->
                    val t = tick / 4f
                    val angleRad = Math.toRadians((ARC_START_DEG + ARC_SWEEP_DEG * t).toDouble()).toFloat()
                    val outerR = arcSize.width / 2f
                    val innerR = outerR - stroke * 1.8f
                    val cosA = cos(angleRad)
                    val sinA = sin(angleRad)
                    drawLine(
                        track.copy(alpha = 0.9f),
                        Offset(pivot.x + innerR * cosA, pivot.y + innerR * sinA),
                        Offset(pivot.x + outerR * cosA, pivot.y + outerR * sinA),
                        stroke * 0.35f,
                        StrokeCap.Round,
                    )
                }
                val needleRad = Math.toRadians((ARC_START_DEG + ARC_SWEEP_DEG * fill).toDouble()).toFloat()
                val needleLen = arcSize.width / 2f - stroke * 1.2f
                val tip = Offset(
                    pivot.x + needleLen * cos(needleRad),
                    pivot.y + needleLen * sin(needleRad),
                )
                drawLine(needleColor, pivot, tip, stroke * 0.95f, StrokeCap.Round)
                drawCircle(needleColor, stroke * 0.85f, pivot)
                drawCircle(hub, stroke * 0.42f, pivot)
            }
            Text(display, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
