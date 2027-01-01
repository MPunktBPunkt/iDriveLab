package lab.idrive.domain

/**
 * Named CDS property sets an app screen can declare. Only declared groups are
 * subscribed; a property belongs to exactly one group.
 */
enum class CdsGroup(val properties: List<String>) {
    DRIVE(
        listOf(
            "engine.RPMSpeed",
            "driving.speedActual",
            "driving.gear",
            "engine.torque",
            "driving.acceleration",
        ),
    ),
    MILEAGE(listOf("driving.odometer")),
    FUEL(listOf("sensors.fuel", "driving.averageConsumption", "engine.consumption")),
    POSITION(listOf("navigation.GPSPosition")),
    /** Tab Navi: extended GNSS (position/speed come from [POSITION] / [DRIVE] on other tabs). */
    NAVI(listOf("navigation.GPSExtendedInfo")),
    PARKING(listOf("sensors.PDCStatus", "sensors.PDCRangeFront", "sensors.PDCRangeRear")),
    OPENINGS(listOf("sensors.doors", "sensors.trunk")),
    OCCUPANCY(
        listOf(
            "sensors.seatOccupiedDriver",
            "sensors.seatOccupiedPassenger",
            "sensors.seatOccupiedRearLeft",
            "sensors.seatOccupiedRearRight",
            "sensors.seatbelt",
        ),
    ),
    CLIMATE(listOf("sensors.temperatureInterior", "sensors.temperatureExterior")),
    /** Extra P0 keys for Fahrerprofil beyond [DRIVE]/[FUEL]/[CLIMATE]. */
    DRIVER_EXTENDED(
        listOf(
            "driving.speedDisplayed",
            "driving.averageSpeed",
            "driving.mode",
            "driving.acceleratorPedal",
            "driving.brakeContact",
            "driving.clutchPedal",
            "engine.temperature",
        ),
    ),
    ;

    companion object {
        /** Property names of [groups] in declaration order, without duplicates. */
        fun propertiesOf(groups: Iterable<CdsGroup>): Set<String> =
            groups.flatMapTo(LinkedHashSet()) { it.properties }
    }
}
