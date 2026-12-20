package lab.idrive.basic

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

private val VehicleAmber = Accent.AMBER.color

/** Car outline in fractions of the hero canvas; the car points up. */
private object CarFrame {
    const val LEFT = 0.36f
    const val RIGHT = 0.64f
    const val TOP = 0.22f
    const val BOTTOM = 0.78f
    const val FRONT_DOOR_TOP = 0.38f
    const val DOOR_SPLIT = 0.52f
    const val REAR_DOOR_BOTTOM = 0.64f
    const val PDC_RINGS = 3
    /** Arc pivot at the bumper line; rings grow outward without a large gap to the silhouette. */
    const val PDC_FRONT_Y = TOP + 0.02f
    const val PDC_REAR_Y = BOTTOM - 0.02f
    const val PDC_RADIUS_BASE = 0.24f
    const val PDC_RADIUS_STEP = 0.048f
}

/** `sensors.doors` keys with their side and row in the top-down view (left-hand drive). */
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

/** Matches [R.drawable.vehicle_hero] (`docs/basic/assets/vehicle_hero_source.png`). */
private const val HERO_ASPECT = 1086f / 1448f

@Composable
fun VehicleHero(state: VehicleState, accent: Color, live: Boolean, modifier: Modifier = Modifier) {
    val tone = if (live) accent else accent.copy(alpha = 0.35f)
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    BasicCard(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(HERO_ASPECT).padding(8.dp)) {
            Image(
                painter = painterResource(R.drawable.vehicle_hero),
                contentDescription = stringResource(R.string.vehicle_hero_content_description),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (live) 1f else 0.35f },
                contentScale = ContentScale.Fit,
            )
            Canvas(Modifier.fillMaxSize()) {
                drawPdcArcs(state.pdcFront, front = true, tone, track)
                drawPdcArcs(state.pdcRear, front = false, tone, track)
                for (door in DoorSlot.entries) {
                    val code = state.doorCodes[door.key]
                    drawDoor(door, deviating = code != null && code != VehicleState.RESTING_CODE)
                }
            }
            HeroLabels(state, tone, live)
        }
    }
}

/** Six segments, left to right; more lit rings for smaller raw readings, none for [VehicleState.PDC_CLEAR]. */
private fun DrawScope.drawPdcArcs(segments: List<Int>?, front: Boolean, tone: Color, track: Color) {
    val centerY = size.height * if (front) CarFrame.PDC_FRONT_Y else CarFrame.PDC_REAR_Y
    val center = Offset(size.width / 2f, centerY)
    val sweep = 18f
    val gap = 2f
    // Canvas angles grow clockwise from 3 o'clock; the front arc spans the top, the rear arc the bottom.
    val firstStart = if (front) 210f else 150f - sweep
    for (index in 0 until 6) {
        val start = if (front) firstStart + index * (sweep + gap) else firstStart - index * (sweep + gap)
        val lit = segments?.get(index)?.let { ringsFor(it) } ?: 0
        for (ring in 0 until CarFrame.PDC_RINGS) {
            val radius = size.width * (CarFrame.PDC_RADIUS_BASE + ring * CarFrame.PDC_RADIUS_STEP)
            val color = when {
                ring >= lit -> track
                lit == CarFrame.PDC_RINGS -> VehicleAmber
                lit == 2 -> BasicNeedlePurple
                else -> tone
            }
            drawArc(
                color,
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(size.width * 0.018f, cap = StrokeCap.Butt),
            )
        }
    }
}

/** Lit rings for a raw PDC reading; only the order of readings is used, not a unit. */
internal fun ringsFor(raw: Int): Int {
    if (raw >= VehicleState.PDC_CLEAR) return 0
    val closeness = (VehicleState.PDC_CLEAR - raw.coerceAtLeast(0)).toFloat() / VehicleState.PDC_CLEAR
    return ceil(closeness * CarFrame.PDC_RINGS).toInt().coerceIn(1, CarFrame.PDC_RINGS)
}

/** Non-resting door code: amber swing overlay on the hero bitmap. */
private fun DrawScope.drawDoor(door: DoorSlot, deviating: Boolean) {
    if (!deviating) return
    val x = size.width * if (door.left) CarFrame.LEFT else CarFrame.RIGHT
    val hingeY = size.height * if (door.front) CarFrame.FRONT_DOOR_TOP else CarFrame.DOOR_SPLIT
    val length = size.height * (CarFrame.DOOR_SPLIT - CarFrame.FRONT_DOOR_TOP) * 0.92f
    val stroke = size.width * 0.012f
    val angle = Math.toRadians(if (door.left) 125.0 else 55.0)
    val end = Offset(x + (cos(angle) * length).toFloat(), hingeY + (sin(angle) * length).toFloat())
    drawLine(VehicleAmber.copy(alpha = 0.3f), Offset(x, hingeY), end, stroke * 3, StrokeCap.Round)
    drawLine(VehicleAmber, Offset(x, hingeY), end, stroke, StrokeCap.Round)
}

/** Which occupant icon to draw from raw CDS presence (codes stay unmapped). */
internal enum class SeatOccupantVisual {
    None,
    BeltOpen,
    BeltFastened,
}

/** No seat reading → empty; seat only → red belt art; seatbelt key present → green belt art. */
internal fun seatOccupantVisual(seatCode: Int?, beltCode: Int?): SeatOccupantVisual = when {
    seatCode == null -> SeatOccupantVisual.None
    beltCode != null -> SeatOccupantVisual.BeltFastened
    else -> SeatOccupantVisual.BeltOpen
}

internal fun centerRearOccupantVisual(beltCode: Int?): SeatOccupantVisual =
    if (beltCode == null) SeatOccupantVisual.None else SeatOccupantVisual.BeltFastened

private object HeroSeatLayout {
    const val FRONT_ICON_WIDTH = 0.13f
    const val REAR_ICON_WIDTH = 0.105f
}

/** Converts a fraction of the canvas into a [BiasAlignment]. */
private fun at(x: Float, y: Float) = BiasAlignment(x * 2f - 1f, y * 2f - 1f)

@Composable
private fun BoxScope.SeatOccupantIcon(
    visual: SeatOccupantVisual,
    x: Float,
    y: Float,
    widthFraction: Float,
    live: Boolean,
) {
    if (visual == SeatOccupantVisual.None) return
    val icon = when (visual) {
        SeatOccupantVisual.BeltOpen -> R.drawable.seat_occupant_belt_open
        SeatOccupantVisual.BeltFastened -> R.drawable.seat_occupant_belt_fastened
        SeatOccupantVisual.None -> return
    }
    Image(
        painter = painterResource(icon),
        contentDescription = stringResource(R.string.seat_occupant_content_description),
        modifier = Modifier
            .align(at(x, y))
            .fillMaxWidth(widthFraction)
            .graphicsLayer {
                rotationZ = 180f
                alpha = if (live) 1f else 0.35f
            },
        contentScale = ContentScale.Fit,
    )
}

@Composable
private fun BoxScope.HeroLabels(state: VehicleState, tone: Color, live: Boolean) {
    val unknown = stringResource(R.string.value_unknown)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    HeroText(stringResource(R.string.vehicle_pdc_front), muted, Modifier.align(Alignment.TopCenter))
    HeroText(stringResource(R.string.vehicle_pdc_rear), muted, Modifier.align(Alignment.BottomCenter))
    HeroBadge(
        stringResource(R.string.vehicle_exterior, temperatureText(state.exteriorC) ?: unknown),
        tone,
        Modifier.align(Alignment.TopEnd),
    )
    HeroBadge(
        stringResource(R.string.vehicle_interior, temperatureText(state.interiorC) ?: unknown),
        tone,
        Modifier.align(at(0.5f, 0.52f)),
    )
    val trunk = state.trunkCode
    HeroBadge(
        if (trunk == null) stringResource(R.string.vehicle_trunk)
        else stringResource(R.string.vehicle_trunk_code, trunk),
        if (state.trunkDeviating) VehicleAmber else tone,
        Modifier.align(Alignment.BottomEnd),
    )
    for (door in DoorSlot.entries) {
        val code = state.doorCodes[door.key]
        val deviating = code != null && code != VehicleState.RESTING_CODE
        Column(
            Modifier.align(at(if (door.left) 0.12f else 0.88f, if (door.front) 0.42f else 0.58f)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HeroText(stringResource(door.label), muted)
            if (deviating) HeroBadge(stringResource(R.string.code_value, code ?: 0), VehicleAmber)
        }
    }
    SeatOccupantIcon(
        seatOccupantVisual(state.seatCodes[Seat.DRIVER], state.beltCodes[Seat.DRIVER.beltKey]),
        x = 0.44f,
        y = 0.44f,
        widthFraction = HeroSeatLayout.FRONT_ICON_WIDTH,
        live = live,
    )
    SeatOccupantIcon(
        seatOccupantVisual(state.seatCodes[Seat.PASSENGER], state.beltCodes[Seat.PASSENGER.beltKey]),
        x = 0.56f,
        y = 0.44f,
        widthFraction = HeroSeatLayout.FRONT_ICON_WIDTH,
        live = live,
    )
    SeatOccupantIcon(
        seatOccupantVisual(state.seatCodes[Seat.REAR_LEFT], state.beltCodes[Seat.REAR_LEFT.beltKey]),
        x = 0.40f,
        y = 0.62f,
        widthFraction = HeroSeatLayout.REAR_ICON_WIDTH,
        live = live,
    )
    SeatOccupantIcon(
        centerRearOccupantVisual(state.beltCodes["centerRear"]),
        x = 0.50f,
        y = 0.62f,
        widthFraction = HeroSeatLayout.REAR_ICON_WIDTH,
        live = live,
    )
    SeatOccupantIcon(
        seatOccupantVisual(state.seatCodes[Seat.REAR_RIGHT], state.beltCodes[Seat.REAR_RIGHT.beltKey]),
        x = 0.60f,
        y = 0.62f,
        widthFraction = HeroSeatLayout.REAR_ICON_WIDTH,
        live = live,
    )
}

@Composable
private fun HeroText(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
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
        )
    }
}
