package lab.idrive.basic

import lab.idrive.feature.cds.Seat
import lab.idrive.feature.cds.VehicleState

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val CardAmber = Accent.AMBER.color

/** Vehicle tab: top-down hero and four status cards. Codes stay raw until their meaning is measured. */
@Composable
fun VehicleBody(state: VehicleState, accent: Color, live: Boolean, modifier: Modifier = Modifier) {
    val tone = if (live) accent else accent.copy(alpha = 0.35f)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!live) {
            Text(
                stringResource(R.string.telemetry_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        VehicleHero(state, accent, live)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ClimateCard(state, tone, Modifier.weight(1f).fillMaxHeight())
            OpeningsCard(state, tone, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OccupancyCard(state, tone, Modifier.weight(1f).fillMaxHeight())
            ParkingCard(state, tone, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
internal fun temperatureText(celsius: Float?): String? = celsius?.let {
    val number = DecimalFormat("0.0", DecimalFormatSymbols.getInstance(Locale.getDefault())).format(it)
    stringResource(R.string.temperature_value, number)
}

@Composable
private fun StatusCard(title: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    BasicCard(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            content()
        }
    }
}

@Composable
private fun CardLine(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CardHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ClimateCard(state: VehicleState, tone: Color, modifier: Modifier) {
    StatusCard(stringResource(R.string.card_climate), modifier) {
        TemperatureRow(stringResource(R.string.climate_interior), state.interiorC, state.interiorHistory, tone)
        TemperatureRow(stringResource(R.string.climate_exterior), state.exteriorC, state.exteriorHistory, tone)
    }
}

@Composable
private fun TemperatureRow(label: String, celsius: Float?, history: List<Float>, tone: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            CardHint(label)
            Text(
                temperatureText(celsius) ?: stringResource(R.string.value_unknown),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = tone,
                maxLines = 1,
            )
        }
        Sparkline(history, tone, Modifier.width(52.dp).height(24.dp))
    }
}

/** Shape of the values seen since the app started; no axis, no unit. */
@Composable
private fun Sparkline(values: List<Float>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val low = values.min()
        val span = (values.max() - low).takeIf { it > 0f } ?: 1f
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = size.width * index / (values.size - 1)
            val y = size.height * (1f - (value - low) / span)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(3f))
    }
}

@Composable
private fun OpeningsCard(state: VehicleState, tone: Color, modifier: Modifier) {
    StatusCard(stringResource(R.string.card_openings), modifier) {
        val deviating = state.doorsDeviating
        when {
            state.doorCodes.isEmpty() -> CardLine(stringResource(R.string.doors_unknown))
            deviating.isEmpty() -> CardLine(stringResource(R.string.doors_resting), tone)
            else -> {
                for (key in deviating) {
                    val label = DoorSlot.entries.firstOrNull { it.key == key }?.let { stringResource(it.label) } ?: key
                    CardLine(stringResource(R.string.labelled_code, label, state.doorCodes.getValue(key)), CardAmber)
                }
            }
        }
        val trunk = state.trunkCode
        val trunkLabel = stringResource(R.string.vehicle_trunk)
        when {
            trunk == null -> CardLine(stringResource(R.string.labelled_unknown, trunkLabel))
            state.trunkDeviating -> CardLine(stringResource(R.string.labelled_code, trunkLabel, trunk), CardAmber)
            else -> CardLine(stringResource(R.string.labelled_resting, trunkLabel), tone)
        }
        CardHint(stringResource(R.string.codes_hint))
    }
}

@Composable
private fun OccupancyCard(state: VehicleState, tone: Color, modifier: Modifier) {
    val unknown = stringResource(R.string.value_unknown)
    StatusCard(stringResource(R.string.card_occupancy), modifier) {
        for (seat in Seat.entries) {
            CardLine(
                stringResource(
                    R.string.seat_belt_line,
                    stringResource(seat.label),
                    state.seatCodes[seat]?.toString() ?: unknown,
                    state.beltCodes[seat.beltKey]?.toString() ?: unknown,
                ),
                tone,
            )
        }
        CardLine(
            stringResource(R.string.belt_center_line, state.beltCodes["centerRear"]?.toString() ?: unknown),
            tone,
        )
        CardHint(stringResource(R.string.codes_hint))
    }
}

@Composable
private fun ParkingCard(state: VehicleState, tone: Color, modifier: Modifier) {
    val unknown = stringResource(R.string.value_unknown)
    StatusCard(stringResource(R.string.card_parking), modifier) {
        CardLine(stringResource(R.string.pdc_status_code, state.pdcStatus?.toString() ?: unknown), tone)
        CardLine(stringResource(R.string.pdc_front_line, pdcText(state.pdcFront, state.pdcNearestFront)), tone)
        CardLine(stringResource(R.string.pdc_rear_line, pdcText(state.pdcRear, state.pdcNearestRear)), tone)
        CardHint(stringResource(R.string.pdc_hint))
    }
}

@Composable
private fun pdcText(segments: List<Int>?, nearest: Int?): String = when {
    segments == null -> stringResource(R.string.value_unknown)
    nearest == null -> stringResource(R.string.pdc_clear)
    else -> stringResource(R.string.pdc_raw, nearest)
}

private val Seat.label: Int
    get() = when (this) {
        Seat.DRIVER -> R.string.seat_driver
        Seat.PASSENGER -> R.string.seat_passenger
        Seat.REAR_LEFT -> R.string.door_rear_left
        Seat.REAR_RIGHT -> R.string.door_rear_right
    }
