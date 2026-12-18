package lab.idrive.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parses a small fixed set of CDS JSON payloads for [iDrive Basic] gauges.
 */
object BasicCdsValues {
    private val json = Json { ignoreUnknownKeys = true }

    fun rpm(raw: String): Float? = numberField(raw, "RPMSpeed") ?: firstNumber(raw)

    fun speedKmh(raw: String): Float? = numberField(raw, "speedActual") ?: firstNumber(raw)

    /** CDS `driving.odometer` — total distance in kilometers (integer). */
    fun odometerKm(raw: String): Int? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            root.int("odometer")
                ?: (root["odometer"] as? JsonPrimitive)?.jsonPrimitive?.doubleOrNull?.toInt()
        }.getOrNull()
    }

    /** [tanklevel] is fuel volume (typically liters), not a percent — see AAIdrive `CDSMetrics.fuelLevel`. */
    data class Fuel(val tankLiters: Int, val rangeKm: Int)

    data class GpsPosition(val latitude: Double, val longitude: Double)

    fun gpsPosition(raw: String): GpsPosition? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["GPSPosition"] as? JsonObject ?: root
            val lat = block.double("latitude") ?: return@runCatching null
            val lon = block.double("longitude") ?: return@runCatching null
            GpsPosition(lat, lon)
        }.getOrNull()
    }

    data class AverageConsumption(
        val litersPer100Km: Float,
        val alternateLitersPer100Km: Float?,
    )

    fun averageConsumption(raw: String): AverageConsumption? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["averageConsumption"] as? JsonObject ?: root
            val primary = block.float("averageConsumption1") ?: return@runCatching null
            AverageConsumption(primary, block.float("averageConsumption2"))
        }.getOrNull()
    }

    fun fuel(raw: String): Fuel? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val fuelObj = root["fuel"] as? JsonObject ?: root
            val liters = fuelObj.int("tanklevel") ?: return@runCatching null
            val range = fuelObj.int("range") ?: return@runCatching null
            Fuel(liters, range)
        }.getOrNull()
    }

    private fun numberField(raw: String, key: String): Float? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            root[key]?.let { asFloat(it) }
                ?: root.values.firstNotNullOfOrNull { child ->
                    (child as? JsonObject)?.get(key)?.let { asFloat(it) }
                }
        }.getOrNull()
    }

    private fun JsonObject.int(key: String): Int? = get(key)?.let { el ->
        (el as? JsonPrimitive)?.jsonPrimitive?.intOrNull
    }

    private fun JsonObject.double(key: String): Double? = get(key)?.let { el ->
        (el as? JsonPrimitive)?.jsonPrimitive?.doubleOrNull
    }

    private fun JsonObject.float(key: String): Float? = get(key)?.let { asFloat(it) }

    private fun asFloat(element: JsonElement): Float? =
        (element as? JsonPrimitive)?.jsonPrimitive?.doubleOrNull?.toFloat()

    private fun firstNumber(raw: String): Float? = runCatching {
        walkForNumber(json.parseToJsonElement(raw.trim()))
    }.getOrNull()

    private fun walkForNumber(element: JsonElement): Float? {
        when (element) {
            is JsonPrimitive -> return element.jsonPrimitive.doubleOrNull?.toFloat()
            is JsonObject -> {
                for ((_, v) in element) {
                    walkForNumber(v)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }
}