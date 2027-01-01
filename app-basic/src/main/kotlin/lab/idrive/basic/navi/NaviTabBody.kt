package lab.idrive.basic.navi

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import lab.idrive.basic.BasicCard
import lab.idrive.basic.Dashboard
import lab.idrive.basic.R
import lab.idrive.domain.CarPosition
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import org.maplibre.android.geometry.LatLng

data class NaviDestination(val latitude: Double, val longitude: Double, val name: String)

@Composable
fun NaviTabBody(
    dashboard: Dashboard,
    menu: HuMenuState,
    position: CarPosition?,
    destination: NaviDestination?,
    onDestination: (NaviDestination?) -> Unit,
    onSendToCar: suspend (NaviDestination) -> String,
    path: List<LatLng>,
    onClearPath: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var consent by remember { mutableStateOf(NaviMapConsent.isGranted(context)) }
    var bearingUp by remember { mutableStateOf(true) }
    var recenterTick by remember { mutableStateOf(0) }
    var confirmTarget by remember { mutableStateOf<NaviDestination?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val online = rememberOnline(context)
    val defaultDestName = stringResource(R.string.navi_default_destination_name)

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        position?.let { pos ->
            val ageSec = ((System.currentTimeMillis() - pos.observedAtMs) / 1000).coerceAtLeast(0)
            val color = if (pos.stale) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            Text(
                stringResource(
                    R.string.navi_position_line,
                    "%.5f".format(pos.latitude),
                    "%.5f".format(pos.longitude),
                    pos.displayHeadingDeg?.let { "%.0f°".format(it) } ?: "—",
                    ageSec,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
        } ?: Text(stringResource(R.string.navi_position_none), style = MaterialTheme.typography.bodySmall)

        if (!consent) {
            BasicCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.navi_map_consent_body), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = {
                        NaviMapConsent.grant(context)
                        consent = true
                    }) { Text(stringResource(R.string.navi_map_consent_accept)) }
                }
            }
        } else if (!online) {
            Text(stringResource(R.string.navi_map_offline), style = MaterialTheme.typography.bodySmall)
        } else {
            NaviMapView(
                position = position,
                destination = destination?.let { LatLng(it.latitude, it.longitude) },
                path = path,
                bearingUp = bearingUp,
                recenterTick = recenterTick,
                modifier = Modifier.fillMaxWidth().height(280.dp),
                onLongPress = { point ->
                    onDestination(
                        NaviDestination(point.latitude, point.longitude, defaultDestName),
                    )
                },
            )
            Text(stringResource(R.string.navi_osm_attribution), style = MaterialTheme.typography.labelSmall)
        }

        destination?.let { dest ->
            Text(
                stringResource(R.string.navi_destination_line, dest.name, "%.5f".format(dest.latitude), "%.5f".format(dest.longitude)),
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { recenterTick++ },
                enabled = consent && online && position != null,
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.navi_center_on_car)) }
            OutlinedButton(onClick = { bearingUp = !bearingUp }, modifier = Modifier.weight(1f)) {
                Text(
                    if (bearingUp) stringResource(R.string.navi_bearing_up) else stringResource(R.string.navi_north_up),
                )
            }
            OutlinedButton(onClick = { onClearPath() }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.navi_clear_track))
            }
        }

        val speed = dashboard.telemetry.speedKmh
        val canSend = menu.phase == MenuPhase.REGISTERED &&
            menu.rhmiPhase == RhmiExperimentPhase.READY &&
            destination != null &&
            speed != null && speed <= 0.5f &&
            dashboard.authenticated

        Button(
            onClick = { confirmTarget = destination },
            enabled = canSend,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.navi_send_to_car)) }

        status?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        }
    }

  confirmTarget?.let { target ->
        val distM = position?.let { haversineM(it.latitude, it.longitude, target.latitude, target.longitude) }
        AlertDialog(
            onDismissRequest = { confirmTarget = null },
            title = { Text(stringResource(R.string.navi_send_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.navi_send_confirm_body,
                        target.name,
                        distM?.let { "%.0f m".format(it) } ?: "—",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val t = confirmTarget
                        confirmTarget = null
                        if (t != null) {
                            scope.launch {
                                val raw = onSendToCar(t)
                                status = when (raw) {
                                    "check_hu" -> context.getString(R.string.navi_send_status_check_hu)
                                    else -> raw
                                }
                            }
                        }
                    },
                ) { Text(stringResource(R.string.navi_send_confirm_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmTarget = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun rememberOnline(context: android.content.Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}