package lab.idrive.domain

/**
 * How aggressively the lab subscribes to CDS properties on the vehicle.
 * Reduces Etch load: static config once, comfort sensors ~1 Hz, speed/RPM faster.
 */
object CdsSubscribeCadence {
    enum class Mode {
        /** Initial `cds_getPropertyAsync` only — no `intervalLimit` handler. */
        ONCE,
        /** `cdsSubscribeIntervalMs` from probe (default 1000). */
        SLOW,
        /** `cdsSubscribeFastIntervalMs` from probe (default 300). */
        FAST,
    }

    private val fastExact = setOf(
        "driving.speedActual",
        "engine.RPMSpeed",
        "driving.acceleration",
        "driving.acceleratorPedal",
        "driving.brakeContact",
        "driving.clutchPedal",
    )

    /** Position updates on a slow cadence; not a one-shot static property. */
    private val slowExact = setOf(
        "navigation.GPSPosition",
        "navigation.GPSExtendedInfo",
    )

    private val onceExact = setOf(
        "vehicle.language",
        "vehicle.country",
        "vehicle.partType",
        "vehicle.dayNightChangeOver",
        "vehicle.systemTime",
        "vehicle.time",
    )

    /** Prefixes that are quasi-static or very chatty when subscribed at lab default rates. */
    private val oncePrefixes = listOf(
        "hmi.",
        "entertainment.",
        "communication.",
        "navigation.",
        "navigation_GPSRawData.",
        "controls.",
        "api.",
        "cds.",
        "specialvehicle.",
        "rhmi.",
        "atm.",
        "mmi.",
    )

    fun modeFor(propertyName: String): Mode {
        if (propertyName in slowExact) {
            return Mode.SLOW
        }
        if (propertyName in onceExact || oncePrefixes.any { propertyName.startsWith(it) }) {
            return Mode.ONCE
        }
        if (propertyName in fastExact) {
            return Mode.FAST
        }
        return Mode.SLOW
    }

    fun subscribe(propertyName: String): Boolean = modeFor(propertyName) != Mode.ONCE

    fun intervalLimitMs(
        propertyName: String,
        slowMs: Int,
        fastMs: Int,
    ): Int = when (modeFor(propertyName)) {
        Mode.ONCE -> slowMs
        Mode.SLOW -> slowMs
        Mode.FAST -> fastMs
    }
}