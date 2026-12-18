package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.min

@Composable
/** [tankLiters] from CDS; illustration fill assumes ~65 L nominal diesel tank for gauge only. */
fun FuelAndEnergyCard(
    tankLiters: Int?,
    rangeKm: Int?,
    consumption1: Float?,
    consumption2: Float?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    BasicCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GasStationTankIllustration(
                    tankLiters = tankLiters,
                    accent = accent,
                    track = track,
                    modifier = Modifier.width(118.dp).height(92.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.gauge_fuel),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        tankLiters?.let { stringResource(R.string.fuel_level, it) }
                            ?: stringResource(R.string.value_unknown),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        rangeKm?.let { stringResource(R.string.fuel_range, it) }
                            ?: stringResource(R.string.value_unknown),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ConsumptionTwinChart(
                first = consumption1,
                second = consumption2,
                accent = accent,
                track = track,
            )
        }
    }
}

@Composable
private fun GasStationTankIllustration(
    tankLiters: Int?,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    val nominalTankLiters = 65f
    val level = tankLiters?.coerceIn(0, 120)?.div(nominalTankLiters)?.coerceIn(0f, 1f) ?: 0f
    Canvas(modifier) {
        val u = min(size.width, size.height) / 100f
        fun sx(x: Float) = x * u
        fun sy(y: Float) = y * u

        val canopy = Path().apply {
            moveTo(sx(8f), sy(28f))
            lineTo(sx(92f), sy(28f))
            lineTo(sx(86f), sy(18f))
            lineTo(sx(14f), sy(18f))
            close()
        }
        drawPath(canopy, accent.copy(alpha = 0.2f))
        drawPath(canopy, accent, style = Stroke(2.2f * u, cap = StrokeCap.Round))

        repeat(2) { index ->
            val cx = sx(if (index == 0) 30f else 62f)
            drawLine(track, Offset(cx, sy(30f)), Offset(cx, sy(78f)), 4f * u, StrokeCap.Round)
            drawLine(accent, Offset(cx, sy(32f)), Offset(cx, sy(44f)), 3f * u, StrokeCap.Round)
            drawRect(
                accent.copy(alpha = 0.35f),
                topLeft = Offset(cx - 5f * u, sy(44f)),
                size = Size(10f * u, 8f * u),
            )
        }

        val tankLeft = sx(74f)
        val tankTop = sy(36f)
        val tankW = sx(20f) - tankLeft
        val tankH = sy(84f) - tankTop
        drawRoundRect(
            track,
            topLeft = Offset(tankLeft, tankTop),
            size = Size(tankW, tankH),
            cornerRadius = CornerRadius(6f * u, 6f * u),
            style = Stroke(2.5f * u),
        )
        val fillH = tankH * if (level > 0f) level else 0.05f
        if (fillH > 0f) {
            drawRoundRect(
                accent.copy(alpha = 0.85f),
                topLeft = Offset(tankLeft + 2.5f * u, tankTop + tankH - fillH),
                size = Size(tankW - 5f * u, fillH - 2f * u),
                cornerRadius = CornerRadius(4f * u, 4f * u),
            )
        }
        drawCircle(accent, 2.8f * u, Offset(tankLeft + tankW / 2f, tankTop - 4f * u))
    }
}

@Composable
private fun ConsumptionTwinChart(
    first: Float?,
    second: Float?,
    accent: Color,
    track: Color,
) {
    val maxScale = 16f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.gauge_consumption),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.fillMaxWidth().height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ConsumptionBar(
                label = stringResource(R.string.consumption_1),
                value = first,
                max = maxScale,
                accent = accent,
                track = track,
                modifier = Modifier.weight(1f),
            )
            ConsumptionBar(
                label = stringResource(R.string.consumption_2),
                value = second,
                max = maxScale,
                accent = accent.copy(alpha = 0.72f),
                track = track,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ConsumptionBar(
    label: String,
    value: Float?,
    max: Float,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    val fraction = value?.let { min(it / max, 1f) } ?: 0.04f
    val display = value?.let { "%.1f".format(it) } ?: "—"
    Surface(
        modifier.height(96.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
    ) {
        Column(
            Modifier.padding(10.dp).fillMaxWidth().fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.weight(1f).width(36.dp), contentAlignment = Alignment.BottomCenter) {
                Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                    val barW = size.width * 0.55f
                    val left = (size.width - barW) / 2f
                    drawRoundRect(
                        track,
                        topLeft = Offset(left, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                    val fillH = size.height * fraction
                    drawRoundRect(
                        accent,
                        topLeft = Offset(left, size.height - fillH),
                        size = Size(barW, fillH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
            Text(display, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.unit_l100km),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}