package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import kotlin.math.min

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
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArcGauge(
                label = stringResource(R.string.gauge_rpm),
                value = telemetry.rpm,
                max = 7_000f,
                unit = stringResource(R.string.unit_rpm),
                accent = tone,
                modifier = Modifier.weight(1f),
            )
            ArcGauge(
                label = stringResource(R.string.gauge_speed),
                value = telemetry.speedKmh,
                max = 260f,
                unit = stringResource(R.string.unit_kmh),
                accent = tone,
                modifier = Modifier.weight(1f),
            )
        }
        FuelAndEnergyCard(
            tankPercent = telemetry.tankPercent,
            rangeKm = telemetry.rangeKm,
            consumption1 = telemetry.consumption1L100,
            consumption2 = telemetry.consumption2L100,
            accent = tone,
        )
        val lat = telemetry.gpsLatitude
        val lon = telemetry.gpsLongitude
        if (live && lat != null && lon != null) {
            GpsPositionCard(latitude = lat, longitude = lon, accent = tone)
        }
    }
}

@Composable
private fun GpsPositionCard(
    latitude: Double,
    longitude: Double,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val latText = "%.5f°".format(latitude)
    val lonText = "%.5f°".format(longitude)
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    ) {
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

@Composable
private fun ArcGauge(
    label: String,
    value: Float?,
    max: Float,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val display = value?.let { if (it >= 100f) it.toInt().toString() else "%.0f".format(it) } ?: "—"
    val progress = value?.let { min(it / max, 1f) } ?: 0f
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    Surface(
        modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Canvas(Modifier.fillMaxWidth().height(96.dp)) {
                val stroke = 10f
                val pad = stroke / 2f + 4f
                val arcSize = Size(size.width - pad * 2, size.width - pad * 2)
                val topLeft = Offset(pad, size.height - arcSize.height + pad)
                drawArc(
                    track,
                    210f,
                    120f,
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                val fill = if (progress > 0f) progress else 0.04f
                drawArc(
                    accent,
                    210f,
                    120f * fill,
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Text(display, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
