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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lab.idrive.domain.BasicCdsValues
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
            consumptionL100 = telemetry.consumption1L100,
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
                    dialBackground = R.drawable.gauge_rpm_dial,
                    modifier = Modifier.weight(1f),
                )
                RoundGauge(
                    label = stringResource(R.string.gauge_speed),
                    value = telemetry.speedKmh,
                    max = GAUGE_MAX_SPEED_KMH,
                    unit = stringResource(R.string.unit_kmh),
                    needleColor = needle,
                    dialBackground = R.drawable.gauge_speed_dial,
                    modifier = Modifier.weight(1f),
                )
            }
            GearCodeRow(
                gearCode = telemetry.gearCode,
                color = tone,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            EngineDynamicsRow(
                torqueNm = telemetry.torqueNm,
                accelLongitudinal = telemetry.accelLongitudinalMps2,
                accelLateral = telemetry.accelLateralMps2,
                live = live,
                accent = tone,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        FuelAndEnergyCard(
            tankLiters = telemetry.tankLiters,
            rangeKm = telemetry.rangeKm,
            consumption1 = telemetry.consumption1L100,
            consumption2 = telemetry.consumption2L100,
            accent = tone,
        )
        ConsumptionCounterCard(
            raw = telemetry.consumptionRaw,
            ratePerS = telemetry.consumptionRatePerS,
            color = tone,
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
    consumptionL100: Float?,
    live: Boolean,
    accent: Color,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(R.string.value_unknown)
    val locale = Locale.getDefault()
    val dec = DecimalFormat("#0.0", DecimalFormatSymbols.getInstance(locale))
    val totalText = odometerKm?.let { NumberFormat.getIntegerInstance(locale).format(it) } ?: unknown
    val tripKnown = tripDistanceKm > 0f || live
    val tripText = if (tripKnown) dec.format(tripDistanceKm) else unknown
    val tripLiters = BasicCdsValues.tripFuelLiters(tripDistanceKm, consumptionL100)
    val fuelText = tripLiters?.let { dec.format(it) } ?: unknown
    val valueColor = if (live) accent else accent.copy(alpha = 0.35f)
    val cachedColor = if (odometerKm != null || tripKnown) accent.copy(alpha = 0.35f) else valueColor
    val totalColor = if (live) accent else if (odometerKm != null) cachedColor else accent.copy(alpha = 0.35f)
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
                        color = totalColor,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.odometer_trip),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.odometer_trip_value, tripText),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (live) accent else if (tripKnown) cachedColor else accent.copy(alpha = 0.35f),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.trip_fuel_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.trip_fuel_value, fuelText),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (live && tripLiters != null) accent
                            else if (tripLiters != null) cachedColor else accent.copy(alpha = 0.35f),
                        )
                    }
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
private fun GearCodeRow(gearCode: Int?, color: Color, modifier: Modifier = Modifier) {
    if (gearCode != null && BasicCdsValues.gearIsReverse(gearCode)) {
        Text(
            stringResource(R.string.gear_reverse_letter),
            modifier = modifier.fillMaxWidth(),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 56.sp, lineHeight = 60.sp),
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center,
        )
        return
    }
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.gauge_gear),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val label = gearCode?.toString() ?: stringResource(R.string.value_unknown)
        Text(
            label,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

/** `engine.consumption` looks like a rising counter; neither unit nor meaning is established. */
@Composable
private fun ConsumptionCounterCard(raw: Long?, ratePerS: Float?, color: Color, modifier: Modifier = Modifier) {
    val unknown = stringResource(R.string.value_unknown)
    val locale = Locale.getDefault()
    val rawText = raw?.let { NumberFormat.getIntegerInstance(locale).format(it) } ?: unknown
    val decOne = DecimalFormat("0.0", DecimalFormatSymbols.getInstance(locale))
    val instantL100 = ratePerS?.let { BasicCdsValues.consumptionInstantLitersPer100Km(it) }
    val instantText = instantL100?.let { decOne.format(it) }
    val rateRawText = ratePerS?.let { decOne.format(it) }
    BasicCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.consumption_counter_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.consumption_counter_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    rawText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = color,
                )
                Text(
                    instantText?.let { stringResource(R.string.consumption_counter_instant_l100, it) }
                        ?: unknown,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = color,
                )
                if (rateRawText != null) {
                    Text(
                        stringResource(R.string.consumption_counter_rate_raw, rateRawText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineDynamicsRow(
    torqueNm: Float?,
    accelLongitudinal: Float?,
    accelLateral: Float?,
    live: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(R.string.value_unknown)
    val locale = Locale.getDefault()
    val dec = DecimalFormat("0.0", DecimalFormatSymbols.getInstance(locale))
    val torqueText = torqueNm?.let { dec.format(it) } ?: unknown
    val longText = accelLongitudinal?.let { dec.format(it) } ?: unknown
    val latText = accelLateral?.let { dec.format(it) } ?: unknown
    val color = if (live) accent else accent.copy(alpha = 0.35f)
    if (!live && torqueNm == null && accelLongitudinal == null && accelLateral == null) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.gauge_torque),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.torque_value, torqueText),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = color,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                stringResource(R.string.gauge_acceleration),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.acceleration_longitudinal, longText),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = color,
                )
                Text(
                    stringResource(R.string.acceleration_lateral, latText),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = color,
                )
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
