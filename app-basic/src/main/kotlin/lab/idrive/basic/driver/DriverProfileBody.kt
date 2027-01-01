package lab.idrive.basic.driver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import lab.idrive.basic.BasicPrefs
import lab.idrive.basic.R
import lab.idrive.feature.rhmi.telemetry.DriverGForceRenderer
import lab.idrive.feature.cds.vehicle.ConsumptionSeries
import lab.idrive.feature.cds.vehicle.TripRecord
import lab.idrive.feature.cds.vehicle.TripStatistics
import lab.idrive.feature.cds.vehicle.VehicleDataSnapshot
import lab.idrive.feature.cds.vehicle.VehiclePropertyObservation
import lab.idrive.feature.rhmi.telemetry.DriverGForcePanel
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class DriverTab(val titleRes: Int) {
    LIVE(R.string.driver_tab_live),
    TRIP(R.string.driver_tab_trip),
    CONSUMPTION(R.string.driver_tab_consumption),
    ENGINE(R.string.driver_tab_engine),
    HISTORY(R.string.driver_tab_history),
    TECH(R.string.driver_tab_tech),
}

@Composable
fun DriverProfileBody(
    live: Boolean,
    snapshot: VehicleDataSnapshot,
    exteriorTempC: Float?,
    activeTrip: TripRecord?,
    history: List<TripRecord>,
    observations: Map<String, VehiclePropertyObservation>,
    onStartTrip: () -> Unit,
    onStopTrip: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = DriverTab.entries
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!live) {
            Text(stringResource(R.string.driver_offline_hint), style = MaterialTheme.typography.bodyMedium)
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            tabs.forEachIndexed { index, item ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(stringResource(item.titleRes), maxLines = 1) },
                )
            }
        }
        when (tabs[tab]) {
            DriverTab.LIVE -> LiveTab(snapshot, exteriorTempC)
            DriverTab.TRIP -> TripTab(snapshot, activeTrip, onStartTrip, onStopTrip)
            DriverTab.CONSUMPTION -> ConsumptionTab(snapshot, activeTrip)
            DriverTab.ENGINE -> EngineTab(snapshot)
            DriverTab.HISTORY -> HistoryTab(history)
            DriverTab.TECH -> TechTab(observations, snapshot)
        }
    }
}

@Composable
private fun LiveTab(snapshot: VehicleDataSnapshot, exteriorTempC: Float?) {
    val context = LocalContext.current
    var invertLong by remember { mutableStateOf(BasicPrefs.driverInvertLongitudinal(context)) }
    var invertLat by remember { mutableStateOf(BasicPrefs.driverInvertLateral(context)) }
    val previewRenderer = remember { DriverGForceRenderer() }
    val gBitmap = remember(snapshot, invertLong, invertLat) {
        val state = snapshot.fahrerprofilGForceState(System.currentTimeMillis(), invertLat, invertLong)
        DriverGForcePanel.renderBitmap(previewRenderer, state).asImageBitmap()
    }
    val f = DriverProfileFormats
    val rows = listOf(
        R.string.gauge_speed to f.kmh(snapshot.drive.speedKmh),
        R.string.driver_avg_consumption to f.l100(snapshot.drive.consumption2L100),
        R.string.gauge_rpm to f.rpm(snapshot.drive.rpm),
        R.string.gauge_gear to f.gear(snapshot, stringResource(R.string.gear_reverse_letter)),
        R.string.driver_oil_temp to f.tempC(snapshot.oilTempC),
        R.string.driver_exterior_temp to exteriorTempC?.let { "${it.roundToInt()} °C" },
        R.string.driver_mode to f.modeCode(snapshot.drivingModeCode),
        R.string.menu_vehicle_range to f.rangeKm(snapshot.drive.rangeKm),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.driver_g_panel_title), style = MaterialTheme.typography.titleSmall)
        Image(
            bitmap = gBitmap,
            contentDescription = stringResource(R.string.driver_g_panel_title),
            modifier = Modifier.fillMaxWidth().height(320.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.driver_g_invert_lat))
            Switch(checked = invertLat, onCheckedChange = {
                invertLat = it
                BasicPrefs.setDriverInvertLateral(context, it)
            })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.driver_g_invert_long))
            Switch(checked = invertLong, onCheckedChange = {
                invertLong = it
                BasicPrefs.setDriverInvertLongitudinal(context, it)
            })
        }
        rows.forEach { (label, value) ->
            MetricCard(stringResource(label), f.dash(value))
        }
        Text(stringResource(R.string.driver_table_title), style = MaterialTheme.typography.titleSmall)
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                Text(f.dash(value), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            stringResource(R.string.driver_live_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MetricCard(title: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun TripTab(
    snapshot: VehicleDataSnapshot,
    active: TripRecord?,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.driver_trip_manual_hint), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onStart, enabled = active == null) { Text(stringResource(R.string.driver_trip_start)) }
            OutlinedButton(onClick = onStop, enabled = active != null) { Text(stringResource(R.string.driver_trip_stop)) }
        }
        val trip = active ?: return
        val stats = remember(trip.samples.size, trip.endedMs) { TripStatistics.compute(trip) }
        Text(stringResource(R.string.driver_trip_samples, trip.samples.size))
        Text(stringResource(R.string.driver_trip_duration, formatDuration(stats.durationMs)))
        Text(stringResource(R.string.driver_trip_distance, stats.distanceKm?.let { "%.1f km".format(it) } ?: "—"))
        Text(stringResource(R.string.driver_trip_max_speed, stats.maxSpeedKmh?.let { "${it.roundToInt()} km/h" } ?: "—"))
    }
}

@Composable
private fun ConsumptionTab(snapshot: VehicleDataSnapshot, active: TripRecord?) {
    val f = DriverProfileFormats
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.driver_consumption_now, f.dash(f.l100(snapshot.instantConsumptionL100))))
        Text(stringResource(R.string.driver_consumption_avg, f.dash(f.l100(snapshot.drive.consumption2L100))))
        active?.let { trip ->
            val points = remember(trip.samples.size) { ConsumptionSeries.fromTrip(trip) }
            if (points.size >= 2) {
                ConsumptionChart(points)
            } else {
                Text(stringResource(R.string.driver_chart_waiting), style = MaterialTheme.typography.bodySmall)
            }
        } ?: Text(stringResource(R.string.driver_chart_need_trip), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ConsumptionChart(points: List<lab.idrive.feature.cds.vehicle.ConsumptionPoint>) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(160.dp).padding(8.dp)) {
        val maxX = points.maxOf { it.distanceKm }.coerceAtLeast(1f)
        val maxY = points.maxOf { it.litersPer100Km }.coerceAtLeast(1f)
        val path = Path()
        points.forEachIndexed { index, p ->
            val x = p.distanceKm / maxX * size.width
            val y = size.height - (p.litersPer100Km / maxY * size.height)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)
        drawPath(path, color, style = Stroke(width = 3f))
    }
    Text(
        stringResource(R.string.driver_chart_axis),
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(start = 8.dp),
    )
}

@Composable
private fun EngineTab(snapshot: VehicleDataSnapshot) {
    val f = DriverProfileFormats
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricCard(stringResource(R.string.gauge_rpm), f.dash(f.rpm(snapshot.drive.rpm)))
        MetricCard(stringResource(R.string.gauge_gear), f.dash(f.gear(snapshot, stringResource(R.string.gear_reverse_letter))))
        MetricCard(stringResource(R.string.driver_oil_temp), f.dash(f.tempC(snapshot.oilTempC)))
        MetricCard(stringResource(R.string.driver_engine_temp), f.dash(f.tempC(snapshot.engineTempC)))
        MetricCard(stringResource(R.string.driver_torque), snapshot.drive.torqueNm?.let { "%.0f Nm".format(it) } ?: "—")
        MetricCard(stringResource(R.string.driver_pedal), f.dash(f.percent(snapshot.acceleratorPedalPercent)))
    }
}

@Composable
private fun HistoryTab(history: List<TripRecord>) {
    if (history.isEmpty()) {
        Text(stringResource(R.string.driver_history_empty))
        return
    }
    val fmt = remember { SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        history.take(8).forEach { trip ->
            val stats = TripStatistics.compute(trip)
            val ended = trip.endedMs ?: trip.startedMs
            Text(
                "${fmt.format(Date(ended))} · ${stats.distanceKm?.let { "%.1f km".format(it) } ?: "—"} · " +
                    "${stats.averageConsumptionL100?.let { "%.1f l/100".format(it) } ?: "—"} · " +
                    formatDuration(stats.durationMs),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun TechTab(observations: Map<String, VehiclePropertyObservation>, snapshot: VehicleDataSnapshot) {
    val rows = observations.values.sortedBy { it.property }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { obs ->
            val age = obs.lastSeenMs?.let { System.currentTimeMillis() - it }?.let { "${it} ms" } ?: "—"
            Text(
                "${obs.property}\n  evidence=${obs.evidence.name} updates=${obs.updateCount} last=$age",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (rows.isEmpty()) {
            Text(stringResource(R.string.driver_tech_waiting))
        }
        Text(
            stringResource(R.string.driver_tech_inference_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatDuration(ms: Long): String {
    val m = TimeUnit.MILLISECONDS.toMinutes(ms)
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "%d:%02d min".format(m, s)
}