package lab.idrive.feature.cds.vehicle

import lab.idrive.domain.CdsPropertyCatalog
import lab.idrive.runtime.CdsEvent

data class VehiclePropertyObservation(
    val property: String,
    val lastRaw: String? = null,
    val lastQuality: String? = null,
    val firstSeenMs: Long? = null,
    val lastSeenMs: Long? = null,
    val updateCount: Int = 0,
    val minIntervalMs: Long? = null,
    val maxIntervalMs: Long? = null,
    val evidence: VehicleDataEvidence = defaultEvidence(property),
) {
    fun withEvent(event: CdsEvent, nowMs: Long): VehiclePropertyObservation {
        val prev = lastSeenMs
        val interval = if (prev != null) nowMs - prev else null
        return copy(
            lastRaw = event.raw,
            lastQuality = event.quality.name,
            firstSeenMs = firstSeenMs ?: nowMs,
            lastSeenMs = nowMs,
            updateCount = updateCount + 1,
            minIntervalMs = interval?.let { minIntervalMs?.let { cur -> minOf(cur, it) } ?: it },
            maxIntervalMs = interval?.let { maxIntervalMs?.let { cur -> maxOf(cur, it) } ?: it },
        )
    }

    val averageIntervalMs: Long?
        get() {
            val first = firstSeenMs ?: return null
            val last = lastSeenMs ?: return null
            if (updateCount <= 1) return null
            return (last - first) / (updateCount - 1)
        }

    companion object {
        fun defaultEvidence(property: String): VehicleDataEvidence {
            val catalog = CdsPropertyCatalog.properties.firstOrNull { it.propertyName == property }
            return when {
                catalog == null -> VehicleDataEvidence.UNKNOWN
                catalog.measuredSource?.contains("F20", ignoreCase = true) == true ->
                    VehicleDataEvidence.MEASURED
                catalog.measuredOutcome == "RESPONSE" && catalog.measuredExample != "OPEN" ->
                    VehicleDataEvidence.SOURCE_DOCUMENTATION
                else -> VehicleDataEvidence.SOURCE_DOCUMENTATION
            }
        }
    }
}