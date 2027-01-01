package lab.idrive.feature.cds.vehicle

import lab.idrive.domain.CdsGroup
import lab.idrive.domain.CounterRate
import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.feature.cds.CdsDashboardReducer
import lab.idrive.domain.BasicCdsValues
import lab.idrive.runtime.CdsEvent

/**
 * Central CDS → normalized vehicle model for Fahrerprofil and diagnostics.
 */
class VehicleDataProvider(
    private val consumptionRate: CounterRate = CounterRate(),
    private val dashboardReducer: CdsDashboardReducer = CdsDashboardReducer(consumptionRate),
) {
    private val observations = mutableMapOf<String, VehiclePropertyObservation>()

    var snapshot: VehicleDataSnapshot = VehicleDataSnapshot()
        private set

    val propertyObservations: Map<String, VehiclePropertyObservation>
        get() = observations.toMap()

    /** Union of drawer Fahrerprofil CDS properties. */
    fun subscriptionProperties(): Set<String> = CdsGroup.propertiesOf(
        listOf(
            CdsGroup.DRIVE,
            CdsGroup.MILEAGE,
            CdsGroup.FUEL,
            CdsGroup.CLIMATE,
            CdsGroup.DRIVER_EXTENDED,
        ),
    )

    fun onEvent(event: CdsEvent, nowMs: Long = System.currentTimeMillis()): VehicleDataSnapshot {
        observations.getOrPut(event.property) {
            VehiclePropertyObservation(property = event.property)
        }.let { obs ->
            observations[event.property] = obs.withEvent(event, nowMs)
        }
        snapshot = snapshot.copy(lastCdsEventMs = nowMs)
        if (event.quality != Quality.VALUE) return snapshot
        val dashboard = dashboardReducer.reduce(
            lab.idrive.feature.cds.CdsDashboard(snapshot.drive, lab.idrive.feature.cds.VehicleState()),
            event,
            nowMs,
        )
        var instant: Float? = snapshot.instantConsumptionL100
        val rate = dashboard.drive.consumptionRatePerS
        if (rate != null) {
            instant = BasicCdsValues.consumptionInstantLitersPer100Km(rate)
        }
        val partial = VehicleDataSnapshot(
            drive = dashboard.drive,
            instantConsumptionL100 = instant,
            lastEventMs = nowMs,
        ).applyProperty(event.property, event.raw, dashboard.drive)
        snapshot = snapshot.retainMissing(partial)
        return snapshot
    }

    fun observation(property: String): VehiclePropertyObservation? = observations[property]

    fun reset() {
        snapshot = VehicleDataSnapshot()
        observations.clear()
        consumptionRate.reset()
    }
}