package lab.idrive.basic.navi

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import lab.idrive.basic.BasicCard
import lab.idrive.basic.Dashboard
import lab.idrive.basic.R
import lab.idrive.domain.CarPosition
import org.maplibre.android.geometry.LatLng

data class NaviDestination(val latitude: Double, val longitude: Double, val name: String)

@Composable
fun NaviTabBody(
    dashboard: Dashboard,
    position: CarPosition?,
    destination: NaviDestination?,
    route: NaviRoutePlan?,
    routeLoading: Boolean,
    routeError: String?,
    gpsTestRunning: Boolean,
    gpsTestReport: GpsTestReport?,
    savedDestinations: List<NaviSavedDestinations.Entry>,
    simulationMode: Boolean,
    darkMap: Boolean,
    path: List<LatLng>,
    destinationLocked: Boolean,
    onDestination: (NaviDestination?) -> Unit,
    onComputeRoute: suspend () -> Unit,
    onStartGpsTest: () -> Unit,
    onStopGpsTest: () -> Unit,
    onSaveDestination: (NaviDestination) -> Unit,
    onPickSaved: (NaviSavedDestinations.Entry) -> Unit,
    onSimulationMode: (Boolean) -> Unit,
    onDarkMap: (Boolean) -> Unit,
    onClearPath: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var consent by remember { mutableStateOf(NaviMapConsent.isGranted(context)) }
    var bearingUp by remember { mutableStateOf(true) }
    var recenterTick by remember { mutableStateOf(0) }
    var followCar by remember { mutableStateOf(true) }
    val online = rememberOnline(context)
    val defaultDestName = stringResource(R.string.navi_default_destination_name)

    // BasicScreen already scrolls; a nested verticalScroll gets infinite height and crashes.
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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

        if (simulationMode) {
            Text(stringResource(R.string.navi_simulation_active), style = MaterialTheme.typography.labelSmall)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { onSimulationMode(!simulationMode) }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.navi_toggle_simulation))
            }
            OutlinedButton(onClick = { onDarkMap(!darkMap) }, modifier = Modifier.weight(1f)) {
                Text(if (darkMap) stringResource(R.string.navi_map_dark) else stringResource(R.string.navi_map_light))
            }
        }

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
            val mapModifier = Modifier.fillMaxWidth().height(280.dp)
            val mapStub = NaviMapViewTesting.content
            if (mapStub != null) {
                mapStub(mapModifier)
            } else {
                NaviMapView(
                    position = position,
                    routeLine = route?.line ?: emptyList(),
                    sessionPath = path,
                    bearingUp = bearingUp,
                    darkStyle = darkMap,
                    followCar = followCar,
                    recenterTick = recenterTick,
                    modifier = mapModifier,
                    onUserPan = { followCar = false },
                    onLongPress = { point ->
                        if (!destinationLocked) {
                            onDestination(NaviDestination(point.latitude, point.longitude, defaultDestName))
                        }
                    },
                )
            }
            Text(stringResource(R.string.navi_osm_attribution), style = MaterialTheme.typography.labelSmall)
        }

        destination?.let { dest ->
            Text(
                stringResource(R.string.navi_destination_line, dest.name, "%.5f".format(dest.latitude), "%.5f".format(dest.longitude)),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (destinationLocked) {
            Text(stringResource(R.string.navi_destination_locked), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }

        if (savedDestinations.isNotEmpty()) {
            Text(stringResource(R.string.navi_saved_header), style = MaterialTheme.typography.labelMedium)
            savedDestinations.forEach { entry ->
                OutlinedButton(
                    onClick = { if (!destinationLocked) onPickSaved(entry) },
                    enabled = !destinationLocked,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(entry.name) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    followCar = true
                    recenterTick++
                },
                enabled = consent && online && position != null,
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.navi_center_on_car)) }
            OutlinedButton(onClick = { bearingUp = !bearingUp }, modifier = Modifier.weight(1f)) {
                Text(if (bearingUp) stringResource(R.string.navi_bearing_up) else stringResource(R.string.navi_north_up))
            }
            OutlinedButton(onClick = onClearPath, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.navi_clear_track))
            }
        }

        destination?.let { dest ->
            Button(
                onClick = { scope.launch { onComputeRoute() } },
                enabled = consent && online && !routeLoading && position != null && !destinationLocked,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (routeLoading) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp))
                else Text(stringResource(R.string.navi_compute_route))
            }
            OutlinedButton(
                onClick = { onSaveDestination(dest) },
                enabled = !destinationLocked,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.navi_save_destination)) }
        }

        routeError?.let {
            Text(stringResource(R.string.navi_route_error, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        route?.let { plan ->
            Text(
                stringResource(R.string.navi_route_summary, "%.1f".format(plan.distanceKm), formatDuration(plan.durationSec)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(stringResource(R.string.navi_route_no_traffic), style = MaterialTheme.typography.labelSmall)
            plan.maneuvers.take(12).forEach { m ->
                Text("• ${m.instruction}", style = MaterialTheme.typography.bodySmall)
            }
        }

        Button(
            onClick = { if (gpsTestRunning) onStopGpsTest() else onStartGpsTest() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (gpsTestRunning) stringResource(R.string.navi_gps_test_stop) else stringResource(R.string.navi_gps_test_start)) }
        gpsTestReport?.let { report ->
            Text(stringResource(R.string.navi_gps_test_done), style = MaterialTheme.typography.labelSmall)
            val headingText = report.headingDeltaMedianDeg?.let { "%.1f°".format(it) } ?: "—"
            Text(
                stringResource(
                    R.string.navi_gps_test_summary,
                    report.intervalMedianMs,
                    report.intervalMaxGapMs,
                    report.jumpP95M,
                    headingText,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun formatDuration(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%d:%02d".format(m, s)
}

@Composable
private fun rememberOnline(context: android.content.Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}