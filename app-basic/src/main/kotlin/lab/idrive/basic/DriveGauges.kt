package lab.idrive.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lab.idrive.runtime.CarTelemetry
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DriveGauges(
    telemetry: CarTelemetry,
    tripDistanceKm: Float,
    accent: Color,
    live: Boolean,
    onResetTrip: () -> Unit,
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
        MileageCard(
            odometerKm = telemetry.odometerKm,
            tripDistanceKm = tripDistanceKm,
            live = live,
            accent = tone,
            onResetTrip = onResetTrip,
        )
        val needle = if (live) BasicNeedlePurple else BasicNeedlePurple.copy(alpha = 0.35f)
        BasicCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
                RoundGauge(
                    label = stringResource(R.string.gauge_rpm),
                    value = telemetry.rpm,
                    max = GAUGE_MAX_RPM,
                    unit = stringResource(R.string.unit_rpm),
                    needleColor = needle,
                    modifier = Modifier.weight(1f),
                )
                RoundGauge(
                    label = stringResource(R.string.gauge_speed),
                    value = telemetry.speedKmh,
                    max = GAUGE_MAX_SPEED_KMH,
                    unit = stringResource(R.string.unit_kmh),
                    needleColor = needle,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        FuelAndEnergyCard(
            tankLiters = telemetry.tankLiters,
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
private fun MileageCard(
    odometerKm: Int?,
    tripDistanceKm: Float,
    live: Boolean,
    accent: Color,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(R.string.value_unknown)
    val locale = Locale.getDefault()
    val totalText = odometerKm?.let { NumberFormat.getIntegerInstance(locale).format(it) } ?: unknown
    val tripPattern = DecimalFormat("#0.0", DecimalFormatSymbols.getInstance(locale))
    val tripText = if (live) tripPattern.format(tripDistanceKm) else unknown
    val valueColor = if (live) accent else accent.copy(alpha = 0.35f)
    BasicCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.odometer_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.odometer_total_value, totalText),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = valueColor,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.odometer_trip),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.odometer_trip_value, tripText),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = valueColor,
                    )
                }
            }
            TextButton(
                onClick = onResetTrip,
                enabled = live,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Text(stringResource(R.string.trip_reset))
            }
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
