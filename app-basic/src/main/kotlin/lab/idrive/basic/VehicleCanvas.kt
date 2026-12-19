package lab.idrive.basic

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

private val VehicleAmber = Accent.AMBER.color

internal const val PDC_RING_COUNT = 3

/** `sensors.doors` keys with their side and row in the vehicle tab cards (left-hand drive). */
internal enum class DoorSlot(val key: String, @StringRes val label: Int, val left: Boolean, val front: Boolean) {
    DRIVER("driver", R.string.door_driver, left = true, front = true),
    PASSENGER("passenger", R.string.door_passenger, left = false, front = true),
    DRIVER_REAR("driverRear", R.string.door_rear_left, left = true, front = false),
    PASSENGER_REAR("passengerRear", R.string.door_rear_right, left = false, front = false),
}

/** `sensors.seatbelt` key belonging to each seat; centerRear has no seat of its own. */
internal val Seat.beltKey: String
    get() = when (this) {
        Seat.DRIVER -> "driverFront"
        Seat.PASSENGER -> "passengerFront"
        Seat.REAR_LEFT -> "driverRear"
        Seat.REAR_RIGHT -> "passengerRear"
    }

/** Matches [R.drawable.vehicle_hero] (`docs/basic/vehicle_hero_source.png`). */
private const val HERO_ASPECT = 746f / 488f

@Composable
fun VehicleHero(state: VehicleState, accent: Color, live: Boolean, modifier: Modifier = Modifier) {
    val tone = if (live) accent else accent.copy(alpha = 0.35f)
    BasicCard(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(HERO_ASPECT).padding(8.dp)) {
            Image(
                painter = painterResource(R.drawable.vehicle_hero),
                contentDescription = stringResource(R.string.vehicle_hero_content_description),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(tone, BlendMode.SrcIn),
            )
            HeroLabels(state, tone)
        }
    }
}

/** Lit rings for a raw PDC reading; only the order of readings is used, not a unit. */
internal fun ringsFor(raw: Int): Int {
    if (raw >= VehicleState.PDC_CLEAR) return 0
    val closeness = (VehicleState.PDC_CLEAR - raw.coerceAtLeast(0)).toFloat() / VehicleState.PDC_CLEAR
    return ceil(closeness * PDC_RING_COUNT).toInt().coerceIn(1, PDC_RING_COUNT)
}

@Composable
private fun BoxScope.HeroLabels(state: VehicleState, tone: Color) {
    val unknown = stringResource(R.string.value_unknown)
    HeroBadge(
        stringResource(R.string.vehicle_exterior, temperatureText(state.exteriorC) ?: unknown),
        tone,
        Modifier.align(Alignment.TopStart),
    )
    HeroBadge(
        stringResource(R.string.vehicle_interior, temperatureText(state.interiorC) ?: unknown),
        tone,
        Modifier.align(Alignment.TopEnd),
    )
    val trunk = state.trunkCode
    HeroBadge(
        if (trunk == null) stringResource(R.string.vehicle_trunk)
        else stringResource(R.string.vehicle_trunk_code, trunk),
        if (state.trunkDeviating) VehicleAmber else tone,
        Modifier.align(Alignment.BottomEnd),
    )
}

@Composable
private fun HeroBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        contentColor = color,
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}