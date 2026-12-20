package lab.idrive.feature.cds

import lab.idrive.domain.CounterRate
import lab.idrive.runtime.CdsEvent

/**
 * Combined CDS snapshot for drive + vehicle UIs. Apps hold this in a `StateFlow` or Compose
 * state and feed [CdsDashboardReducer.reduce] from `IdriveConnection.cdsEvents`.
 */
data class CdsDashboard(
    val drive: CarTelemetry = CarTelemetry(),
    val vehicle: VehicleState = VehicleState(),
) {
    val telemetryLive: Boolean get() = drive.hasAny
    val vehicleLive: Boolean get() = vehicle.hasAny
}

/**
 * Applies one [CdsEvent] to both reducers. Thread-safe if each connection uses its own reducer
 * instance (default [CounterRate] is not shared across connections).
 */
class CdsDashboardReducer(
    private val consumptionRate: CounterRate = CounterRate(),
) {
    fun reduce(
        state: CdsDashboard,
        event: CdsEvent,
        nowMs: Long = System.currentTimeMillis(),
    ): CdsDashboard = CdsDashboard(
        drive = state.drive.withCdsEvent(event, consumptionRate, nowMs),
        vehicle = state.vehicle.withCdsEvent(event),
    )
}