package lab.idrive.basic

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

@Composable
fun VehicleHero(state: VehicleState, accent: Color, live: Boolean, modifier: Modifier = Modifier) {
    val tone = if (live) accent else accent.copy(alpha = 0.35f)
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    BasicCard(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f / 1.1f).padding(12.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                drawGridAndGlow(tone, track)
                drawPdcArcs(state.pdcFront, front = true, tone, track)
                drawPdcArcs(state.pdcRear, front = false, tone, track)
                drawBody(tone, trunkDeviating = state.trunkDeviating)
                for (door in DoorSlot.entries) {
                    val code = state.doorCodes[door.key]
                    drawDoor(door, deviating = code != null && code != VehicleState.RESTING_CODE, tone)
                }
                drawSeats(tone, track)
            }
            HeroLabels(state, tone)
        }
    }
}

private fun DrawScope.drawGridAndGlow(tone: Color, track: Color) {
    val step = size.width / 12f
    var x = step
    while (x < size.width) {
        drawLine(track.copy(alpha = 0.12f), Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(track.copy(alpha = 0.12f), Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
    val center = Offset(size.width / 2f, size.height / 2f)
    drawCircle(
        Brush.radialGradient(listOf(tone.copy(alpha = 0.16f), Color.Transparent), center, size.width * 0.45f),
        radius = size.width * 0.45f,
        center = center,
    )
}

/** Six segments, left to right; more lit rings for smaller raw readings, none for [VehicleState.PDC_CLEAR]. */
private fun DrawScope.drawPdcArcs(segments: List<Int>?, front: Boolean, tone: Color, track: Color) {
    val center = Offset(size.width / 2f, size.height * if (front) CarFrame.TOP + 0.14f else CarFrame.BOTTOM - 0.14f)
    val sweep = 18f
    val gap = 2f
    // Canvas angles grow clockwise from 3 o'clock; the front arc spans the top, the rear arc the bottom.
    val firstStart = if (front) 210f else 150f - sweep
    for (index in 0 until 6) {
        val start = if (front) firstStart + index * (sweep + gap) else firstStart - index * (sweep + gap)
        val lit = segments?.get(index)?.let { ringsFor(it) } ?: 0
        for (ring in 0 until CarFrame.PDC_RINGS) {
            val radius = size.width * (0.2f + ring * 0.045f)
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

private fun DrawScope.drawBody(tone: Color, trunkDeviating: Boolean) {
    val left = size.width * CarFrame.LEFT
    val top = size.height * CarFrame.TOP
    val bodySize = Size(size.width * (CarFrame.RIGHT - CarFrame.LEFT), size.height * (CarFrame.BOTTOM - CarFrame.TOP))
    val corner = CornerRadius(size.width * 0.08f)
    drawRoundRect(tone.copy(alpha = 0.07f), Offset(left, top), bodySize, corner)
    drawRoundRect(tone, Offset(left, top), bodySize, corner, style = Stroke(size.width * 0.007f))
    val inset = size.width * 0.03f
    val windshield = size.height * (CarFrame.FRONT_DOOR_TOP - 0.02f)
    val rearWindow = size.height * (CarFrame.REAR_DOOR_BOTTOM + 0.04f)
    drawLine(tone, Offset(left + inset, windshield), Offset(left + bodySize.width - inset, windshield), 2f)
    drawLine(tone, Offset(left + inset, rearWindow), Offset(left + bodySize.width - inset, rearWindow), 2f)
    if (trunkDeviating) {
        val trunkTop = rearWindow + size.height * 0.015f
        drawRoundRect(
            VehicleAmber.copy(alpha = 0.35f),
            Offset(left + inset, trunkTop),
            Size(bodySize.width - 2 * inset, top + bodySize.height - trunkTop - inset),
            CornerRadius(size.width * 0.03f),
        )
    }
}

/** A resting door lies on the body; any other code swings it out in amber. */
private fun DrawScope.drawDoor(door: DoorSlot, deviating: Boolean, tone: Color) {
    val x = size.width * if (door.left) CarFrame.LEFT else CarFrame.RIGHT
    val hingeY = size.height * if (door.front) CarFrame.FRONT_DOOR_TOP else CarFrame.DOOR_SPLIT
    val length = size.height * (CarFrame.DOOR_SPLIT - CarFrame.FRONT_DOOR_TOP) * 0.92f
    val stroke = size.width * 0.012f
    if (!deviating) {
        drawLine(tone, Offset(x, hingeY), Offset(x, hingeY + length), stroke, StrokeCap.Round)
        return
    }
    val angle = Math.toRadians(if (door.left) 125.0 else 55.0)
    val end = Offset(x + (cos(angle) * length).toFloat(), hingeY + (sin(angle) * length).toFloat())
    drawLine(VehicleAmber.copy(alpha = 0.3f), Offset(x, hingeY), end, stroke * 3, StrokeCap.Round)
    drawLine(VehicleAmber, Offset(x, hingeY), end, stroke, StrokeCap.Round)
}

private fun DrawScope.drawSeats(tone: Color, track: Color) {
    val seatSize = Size(size.width * 0.085f, size.height * 0.075f)
    val corner = CornerRadius(size.width * 0.02f)
    for (seat in Seat.entries) {
        val center = seatCenter(seat)
        val topLeft = Offset(
            size.width * center.x - seatSize.width / 2f,
            size.height * center.y - seatSize.height / 2f,
        )
        drawRoundRect(track.copy(alpha = 0.25f), topLeft, seatSize, corner)
        drawRoundRect(tone.copy(alpha = 0.7f), topLeft, seatSize, corner, style = Stroke(2f))
    }
}

private fun seatCenter(seat: Seat): Offset = when (seat) {
    Seat.DRIVER -> Offset(0.44f, 0.44f)
    Seat.PASSENGER -> Offset(0.56f, 0.44f)
    Seat.REAR_LEFT -> Offset(0.44f, 0.6f)
    Seat.REAR_RIGHT -> Offset(0.56f, 0.6f)
}

/** Converts a fraction of the canvas into a [BiasAlignment]. */
private fun at(x: Float, y: Float) = BiasAlignment(x * 2f - 1f, y * 2f - 1f)

@Composable
private fun BoxScope.HeroLabels(state: VehicleState, tone: Color) {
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
    for (seat in Seat.entries) {
        val center = seatCenter(seat)
        Column(Modifier.align(at(center.x, center.y)), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.seat_code_short, state.seatCodes[seat]?.toString() ?: unknown),
                style = MaterialTheme.typography.labelSmall,
                color = tone,
            )
            Text(
                stringResource(R.string.belt_code_short, state.beltCodes[seat.beltKey]?.toString() ?: unknown),
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
    }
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
