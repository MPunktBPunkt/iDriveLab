package lab.idrive.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

data class ExpertChartPoint(
    val elapsedMs: Long,
    val numeric: Double?,
)

@Composable
internal fun ExpertIntervalChart(samples: List<ExpertChartPoint>, modifier: Modifier = Modifier) {
    val numerics = samples.mapNotNull { it.numeric }
    if (numerics.size < 2) {
        Text(
            stringResource(R.string.expert_chart_waiting),
            style = MaterialTheme.typography.bodySmall,
            modifier = modifier,
        )
        return
    }
    val low = numerics.min()
    val high = numerics.max()
    val span = (high - low).takeIf { it > 0.0 } ?: 1.0
    val color = MaterialTheme.colorScheme.primary
    Text(
        stringResource(R.string.expert_chart_range, formatNum(low), formatNum(high)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Canvas(
        modifier
            .fillMaxWidth()
            .height(160.dp),
    ) {
        val plot = samples.mapNotNull { p -> p.numeric?.let { p.elapsedMs to it } }
        if (plot.size < 2) return@Canvas
        val t0 = plot.first().first
        val t1 = plot.last().first
        val timeSpan = (t1 - t0).toFloat().takeIf { it > 0f } ?: 1f
        val path = Path()
        plot.forEachIndexed { index, (t, v) ->
            val x = size.width * (t - t0) / timeSpan
            val y = size.height * (1f - ((v - low) / span).toFloat())
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 4f))
        plot.forEach { (t, v) ->
            val x = size.width * (t - t0) / timeSpan
            val y = size.height * (1f - ((v - low) / span).toFloat())
            drawCircle(color, radius = 5f, center = Offset(x, y))
        }
    }
}

private fun formatNum(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.2f".format(value)