package lab.idrive.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Parses the CDS payloads of the iDrive Basic vehicle tab. Only the JSON shape is
 * decoded; what a code means (open, occupied, fastened, distance unit) is not
 * established for the F20 and is left to the caller.
 */
object VehicleCdsValues {
    /** Order of the PDC segments from left to right as the HU names them. */
    val pdcSegmentKeys = listOf("outLeft", "left", "middleLeft", "middleRight", "right", "outRight")

    private val json = Json { ignoreUnknownKeys = true }

    /** `{"temperatureExterior":2.0}` — degrees Celsius. */
    fun temperatureC(raw: String, key: String): Float? =
        (root(raw)?.get(key) as? JsonPrimitive)?.doubleOrNull?.toFloat()

    /** Integer primitive such as `{"trunk":0}` or `{"PDCStatus":2}`. */
    fun code(raw: String, key: String): Int? = (root(raw)?.get(key) as? JsonPrimitive)?.intOrNull

    /** Integer members of a nested object such as `{"doors":{"driver":0,…}}`, keys as reported. */
    fun codes(raw: String, key: String): Map<String, Int>? {
        val block = root(raw)?.get(key) as? JsonObject ?: return null
        val codes = block.mapValues { (_, value) -> (value as? JsonPrimitive)?.intOrNull }
        if (codes.isEmpty() || codes.values.any { it == null }) return null
        return codes.mapValues { (_, value) -> value!! }
    }

    /** Six raw PDC readings in [pdcSegmentKeys] order; null when any segment is missing. */
    fun pdcSegments(raw: String, key: String): List<Int>? {
        val block = codes(raw, key) ?: return null
        return pdcSegmentKeys.map { block[it] ?: return null }
    }

    private fun root(raw: String): JsonObject? {
        if (raw.isBlank()) return null
        return runCatching { json.parseToJsonElement(raw.trim()) as? JsonObject }.getOrNull()
    }
}
