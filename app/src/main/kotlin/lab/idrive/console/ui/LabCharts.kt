package lab.idrive.console.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import lab.idrive.console.RegisterRow
import lab.idrive.domain.CdsOutcome

private val ChartShape = RoundedCornerShape(16.dp)

@Composable
fun MetricChartGrid(
    pinned: Set<String>,
    history: Map<String, List<Float>>,
    registers: List<RegisterRow>,
    onTogglePin: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Live-Kurven", style = MaterialTheme.typography.titleMedium)
        Text(
            "Tippe einen Namen an, um ihn zu pinnen. Werte kommen aus CDS-Subscribe nach AUTHENTICATED.",
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
        if (pinned.isEmpty()) {
            Text("Keine Pins — wähle z. B. driving.speedActual unten.", color = Amber, style = MaterialTheme.typography.bodyMedium)
        } else {
            pinned.forEach { name ->
                val row = registers.find { it.name == name }
                MetricChartCard(
                    name = name,
                    samples = history[name].orEmpty(),
                    reading = row?.reading.orEmpty(),
                    outcome = row?.outcome.orEmpty(),
                    onUnpin = { onTogglePin(name) },
                )
            }
        }
        RegisterPinRow(
            registers = registers.filter {
                it.outcome == CdsOutcome.RESPONSE && extractChartSample(it.reading) != null
            },
            pinned = pinned,
            onTogglePin = onTogglePin,
        )
    }
}

@Composable
private fun MetricChartCard(
    name: String,
    samples: List<Float>,
    reading: String,
    outcome: String,
    onUnpin: () -> Unit,
) {
    val last = samples.lastOrNull()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ChartShape)
            .background(PanelRaised)
            .border(1.dp, Line, ChartShape)
            .clickable(onClick = onUnpin)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.labelLarge)
            Text(
                last?.let { formatSample(it) } ?: "—",
                color = Live,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Sparkline(samples = samples, color = Live, modifier = Modifier.fillMaxWidth().height(64.dp))
        Text(
            buildString {
                append(outcome.ifBlank { "—" })
                if (reading.isNotBlank()) append(" · ${reading.take(72)}")
                append(" · Tippen = Pin lösen")
            },
            color = Mist,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun RegisterPinRow(
    registers: List<RegisterRow>,
    pinned: Set<String>,
    onTogglePin: (String) -> Unit,
) {
    if (registers.isEmpty()) {
        return
    }
    Text("Pinnbare Werte", color = Signal, style = MaterialTheme.typography.labelLarge)
    registers.take(16).forEach { row ->
        val active = row.name in pinned
        Text(
            (if (active) "● " else "○ ") + row.name,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) Color(0xFF142033) else Panel)
                .clickable { onTogglePin(row.name) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            color = if (active) Live else Paper,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun Sparkline(
    samples: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        if (samples.size < 2) {
            drawLine(
                color = color.copy(alpha = 0.25f),
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1.5f,
            )
            return@Canvas
        }
        val min = samples.min()
        val max = samples.max()
        val span = (max - min).coerceAtLeast(0.001f)
        val path = Path()
        samples.forEachIndexed { index, value ->
            val x = size.width * index / (samples.size - 1).coerceAtLeast(1)
            val y = size.height - ((value - min) / span) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = color, style = Stroke(width = 2.5f))
        drawLine(
            color = Line,
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 1f,
        )
    }
}

private fun formatSample(v: Float): String {
    return if (kotlin.math.abs(v - v.toLong()) < 0.05f) {
        v.toLong().toString()
    } else {
        "%.1f".format(v)
    }
}