package lab.idrive.console.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import lab.idrive.console.AuthPhase
import lab.idrive.console.LinkPeer
import lab.idrive.console.LinkPhase

private val BeaconShape = RoundedCornerShape(20.dp)

@Composable
fun LabStatusBeacon(
    phase: LinkPhase,
    authPhase: AuthPhase,
    peer: LinkPeer?,
    lastEvent: String,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = phase == LinkPhase.CONNECTED && authPhase == AuthPhase.AUTHENTICATED
    val linked = phase == LinkPhase.CONNECTED
    val palette = when {
        ready -> BeaconPalette(
            border = Live,
            fill = Brush.verticalGradient(listOf(Color(0xFF0E2A1E), Color(0xFF12171F))),
            title = "Lab bereit",
            kicker = "VERBUNDEN · AUTHENTICATED",
            accent = Live,
        )
        linked -> BeaconPalette(
            border = Amber,
            fill = Brush.verticalGradient(listOf(Color(0xFF2A220E), Color(0xFF12171F))),
            title = peer?.name ?: "Head Unit",
            kicker = "VERBUNDEN · ${authPhase.name}",
            accent = Amber,
        )
        phase == LinkPhase.CONNECTING || phase == LinkPhase.DISCONNECTING -> BeaconPalette(
            border = Amber,
            fill = Brush.verticalGradient(listOf(Color(0xFF1A1710), Panel)),
            title = peer?.name ?: "Verbinde…",
            kicker = if (phase == LinkPhase.DISCONNECTING) "TRENNE" else "VERBINDE",
            accent = Amber,
        )
        phase == LinkPhase.FAULT -> BeaconPalette(
            border = Fault,
            fill = Brush.verticalGradient(listOf(Color(0xFF2A1214), Panel)),
            title = "Verbindungsfehler",
            kicker = "FEHLER",
            accent = Fault,
        )
        else -> BeaconPalette(
            border = Signal.copy(alpha = 0.5f),
            fill = Brush.verticalGradient(listOf(Color(0xFF101820), Panel)),
            title = "Warte auf Head Unit",
            kicker = "BEREIT",
            accent = Signal,
        )
    }
    val pulse = phase == LinkPhase.CONNECTING || (linked && !ready)
    Box(
        modifier
            .fillMaxWidth()
            .clip(BeaconShape)
            .background(palette.fill)
            .border(1.5.dp, palette.border.copy(alpha = if (ready) 0.85f else 0.55f), BeaconShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BeaconOrb(color = palette.accent, pulse = pulse, solid = ready)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(palette.kicker, color = palette.accent, style = MaterialTheme.typography.labelMedium)
                Text(palette.title, style = MaterialTheme.typography.titleMedium)
                val meta = beaconMeta(phase, peer, lastEvent)
                if (meta.isNotBlank()) {
                    Text(meta, color = Mist, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (phase == LinkPhase.CONNECTING || phase == LinkPhase.CONNECTED || phase == LinkPhase.DISCONNECTING) {
                OutlinedButton(
                    onClick = onDisconnect,
                    enabled = phase != LinkPhase.DISCONNECTING,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (phase == LinkPhase.DISCONNECTING) "…" else "Trennen")
                }
            }
        }
    }
}

private data class BeaconPalette(
    val border: Color,
    val fill: Brush,
    val title: String,
    val kicker: String,
    val accent: Color,
)

private fun beaconMeta(phase: LinkPhase, peer: LinkPeer?, lastEvent: String): String {
    val transport = peer?.let {
        when (it.transport) {
            lab.idrive.console.link.LinkTransport.MYBMW_TUNNEL -> "Tunnel ${it.address}"
            lab.idrive.console.link.LinkTransport.RFCOMM -> "RFCOMM · ${it.address}"
        }
    }.orEmpty()
    return listOfNotNull(
        transport.takeIf { it.isNotBlank() },
        lastEvent.takeIf { it.isNotBlank() && phase == LinkPhase.CONNECTED }?.let { "· $it" },
    ).joinToString(" ")
}

@Composable
private fun BeaconOrb(color: Color, pulse: Boolean, solid: Boolean) {
    val transition = rememberInfiniteTransition(label = "beacon")
    val animated by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse),
        label = "beacon-alpha",
    )
    val alpha = when {
        solid -> 1f
        pulse -> animated
        else -> 0.75f
    }
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color.copy(alpha = 0.18f * alpha), radius = size.minDimension * 0.48f)
            drawCircle(color.copy(alpha = alpha), radius = size.minDimension * 0.28f)
        }
    }
}