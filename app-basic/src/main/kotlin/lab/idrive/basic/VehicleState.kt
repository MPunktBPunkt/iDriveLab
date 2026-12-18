package lab.idrive.basic

import lab.idrive.domain.CdsPropertyClassification.Quality
import lab.idrive.domain.VehicleCdsValues
import lab.idrive.runtime.CdsEvent

/** Seat positions of `sensors.seatOccupied*`; the codes are kept raw. */
enum class Seat(val property: String, val key: String) {
    DRIVER("sensors.seatOccupiedDriver", "seatOccupiedDriver"),
    PASSENGER("sensors.seatOccupiedPassenger", "seatOccupiedPassenger"),
    REAR_LEFT("sensors.seatOccupiedRearLeft", "seatOccupiedRearLeft"),
    REAR_RIGHT("sensors.seatOccupiedRearRight", "seatOccupiedRearRight"),
}

/**
 * Vehicle tab state. Door, trunk, seat, belt and PDC values are raw HU codes: on the
 * F20 only their resting values are measured, not what other codes mean.
 */
data class VehicleState(
    val interiorC: Float? = null,
    val exteriorC: Float? = null,
    val interiorHistory: List<Float> = emptyList(),
    val exteriorHistory: List<Float> = emptyList(),
    /** `sensors.doors` keys as reported: driver, passenger, driverRear, passengerRear. */
    val doorCodes: Map<String, Int> = emptyMap(),
    val trunkCode: Int? = null,
    val seatCodes: Map<Seat, Int> = emptyMap(),
    /** `sensors.seatbelt` keys as reported, including centerRear. */
    val beltCodes: Map<String, Int> = emptyMap(),
    val pdcStatus: Int? = null,
    /** Six raw readings, left to right; [PDC_CLEAR] was reported with nothing nearby. */
    val pdcFront: List<Int>? = null,
    val pdcRear: List<Int>? = null,
) {
    /** Door keys whose code differs from the measured resting value. */
    val doorsDeviating: List<String> get() = doorCodes.filterValues { it != RESTING_CODE }.keys.toList()

    val trunkDeviating: Boolean get() = trunkCode != null && trunkCode != RESTING_CODE

    val pdcNearestFront: Int? get() = pdcFront.nearest()

    val pdcNearestRear: Int? get() = pdcRear.nearest()

    val hasAny: Boolean
        get() = interiorC != null || exteriorC != null || doorCodes.isNotEmpty() || trunkCode != null ||
            seatCodes.isNotEmpty() || beltCodes.isNotEmpty() || pdcStatus != null ||
            pdcFront != null || pdcRear != null

    companion object {
        /** Value of doors and trunk in every F20 run; other codes are not mapped yet. */
        const val RESTING_CODE = 0

        /** Raw PDC reading of the F20 for segments without an obstacle. */
        const val PDC_CLEAR = 254

        const val HISTORY_SIZE = 60
    }
}

private fun List<Int>?.nearest(): Int? = this?.filter { it < VehicleState.PDC_CLEAR }?.minOrNull()

/** Applies one CDS change; only [Quality.VALUE] payloads count and unreadable fields keep their value. */
fun VehicleState.withCdsEvent(event: CdsEvent): VehicleState {
    if (event.quality != Quality.VALUE) return this
    return withClimateValue(event.property, event.raw)
        ?: withOpeningValue(event.property, event.raw)
        ?: withOccupancyValue(event.property, event.raw)
        ?: withParkingValue(event.property, event.raw)
        ?: this
}

private fun VehicleState.withClimateValue(property: String, raw: String): VehicleState? = when (property) {
    "sensors.temperatureInterior" -> VehicleCdsValues.temperatureC(raw, "temperatureInterior")
        ?.let { copy(interiorC = it, interiorHistory = interiorHistory.appendBounded(it)) } ?: this
    "sensors.temperatureExterior" -> VehicleCdsValues.temperatureC(raw, "temperatureExterior")
        ?.let { copy(exteriorC = it, exteriorHistory = exteriorHistory.appendBounded(it)) } ?: this
    else -> null
}

private fun VehicleState.withOpeningValue(property: String, raw: String): VehicleState? = when (property) {
    "sensors.doors" -> copy(doorCodes = VehicleCdsValues.codes(raw, "doors") ?: doorCodes)
    "sensors.trunk" -> copy(trunkCode = VehicleCdsValues.code(raw, "trunk") ?: trunkCode)
    else -> null
}

private fun VehicleState.withOccupancyValue(property: String, raw: String): VehicleState? {
    if (property == "sensors.seatbelt") return copy(beltCodes = VehicleCdsValues.codes(raw, "seatbelt") ?: beltCodes)
    val seat = Seat.entries.firstOrNull { it.property == property } ?: return null
    val code = VehicleCdsValues.code(raw, seat.key) ?: return this
    return copy(seatCodes = seatCodes + (seat to code))
}

private fun VehicleState.withParkingValue(property: String, raw: String): VehicleState? = when (property) {
    "sensors.PDCStatus" -> copy(pdcStatus = VehicleCdsValues.code(raw, "PDCStatus") ?: pdcStatus)
    "sensors.PDCRangeFront" -> copy(pdcFront = VehicleCdsValues.pdcSegments(raw, "PDCRangeFront") ?: pdcFront)
    "sensors.PDCRangeRear" -> copy(pdcRear = VehicleCdsValues.pdcSegments(raw, "PDCRangeRear") ?: pdcRear)
    else -> null
}

private fun List<Float>.appendBounded(value: Float): List<Float> = (this + value).takeLast(VehicleState.HISTORY_SIZE)
