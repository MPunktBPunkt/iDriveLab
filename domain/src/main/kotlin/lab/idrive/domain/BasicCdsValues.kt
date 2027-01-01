package lab.idrive.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Parses a small fixed set of CDS JSON payloads for [iDrive Basic] gauges.
 */
object BasicCdsValues {
    private val json = Json { ignoreUnknownKeys = true }

    fun rpm(raw: String): Float? = numberField(raw, "RPMSpeed")

    fun speedKmh(raw: String): Float? = numberField(raw, "speedActual")

    fun speedDisplayedKmh(raw: String): Float? = numberField(raw, "speedDisplayed")

    fun averageSpeedKmh(raw: String): Float? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["averageSpeed"] as? JsonObject ?: root
            block.float("averageSpeed1") ?: block.float("averageSpeed")
        }.getOrNull()
    }

    /** Raw HU code; mode labels are not F20-verified in Basic. */
    fun drivingModeCode(raw: String): Int? = numberField(raw, "mode")?.takeIf { it % 1f == 0f }?.toInt()

    fun acceleratorPedalPercent(raw: String): Float? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["acceleratorPedal"] as? JsonObject
            if (block != null) {
                block.float("position")
            } else {
                numberField(raw, "acceleratorPedal")
            }
        }.getOrNull()
    }

    fun brakeContactRaw(raw: String): Int? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            (root["brakeContact"] as? JsonPrimitive)?.intOrNull
                ?: root.int("brakeContact")
        }.getOrNull()
    }

    /** `null` = not delivered; non-zero = pressed (F20 field inference). */
    fun brakeContactPressed(raw: String): Boolean? = brakeContactRaw(raw)?.let { it != 0 }

    fun clutchPedalPosition(raw: String): Int? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["clutchPedal"] as? JsonObject ?: root
            block.int("position")
        }.getOrNull()
    }

    /** `null` = not delivered; `1` = pressed at standstill (F20 field inference). */
    fun clutchPedalPressed(raw: String): Boolean? = clutchPedalPosition(raw)?.let { it == 1 }

    data class EngineTemperature(val engineC: Int?, val oilC: Int?)

    fun engineTemperature(raw: String): EngineTemperature? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["temperature"] as? JsonObject ?: root
            EngineTemperature(
                engineC = block.int("engine"),
                oilC = block.int("oil"),
            )
        }.getOrNull()
    }

    /** CDS `driving.gear` — raw HU code; forward/neutral/park are not separated yet. */
    fun gear(raw: String): Int? = numberField(raw, "gear")?.takeIf { it % 1f == 0f }?.toInt()

    /** F20 field (Dec 2026): reverse reports `2`; other positions were `0` in the same sessions. */
    fun gearIsReverse(code: Int): Boolean = code == 2

    /**
     * CDS `engine.consumption` — raw reading. Field samples rise steadily within a
     * session, so it looks like a counter; unit and meaning are not established.
     */
    fun consumptionCounter(raw: String): Long? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            (root["consumption"] as? JsonPrimitive)?.longOrNull
        }.getOrNull()
    }

    /**
     * Field hypothesis (F20 Dec 2026): the derivative shown under `engine.consumption`
     * tracks the cockpit instant-consuption needle in **ml/100 km**; divide by 1000 for l/100 km.
     * The value is still computed as a counter delta per second in the app until the HU unit is proven.
     */
    fun consumptionInstantLitersPer100Km(rateMlPer100Km: Float): Float = rateMlPer100Km / 1000f

    /** CDS `driving.odometer` — total distance in kilometers (integer). */
    fun odometerKm(raw: String): Int? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            root.int("odometer")
                ?: (root["odometer"] as? JsonPrimitive)?.jsonPrimitive?.doubleOrNull?.toInt()
        }.getOrNull()
    }

    fun torqueNm(raw: String): Float? = numberField(raw, "torque")?.takeIf { it >= 0f }

  /** Plausible lateral/longitudinal components; invalid HU sentinels are omitted. */
    fun accelerationComponents(raw: String): Pair<Float?, Float?> {
        if (raw.isBlank()) return null to null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null to null
            val block = root["acceleration"] as? JsonObject ?: root
            val lateral = block.float("lateral")?.takeIf { plausibleAccel(it) }
            val longitudinal = block.float("longitudinal")?.takeIf { plausibleAccel(it) }
            lateral to longitudinal
        }.getOrDefault(null to null)
    }

    /** Trip fuel from distance and average consumption (L/100 km). */
    fun tripFuelLiters(tripKm: Float, litersPer100Km: Float?): Float? {
        if (tripKm <= 0f || litersPer100Km == null || litersPer100Km <= 0f) return null
        return tripKm * litersPer100Km / 100f
    }

    private fun plausibleAccel(value: Float): Boolean = value < 65_000f

    /** [tanklevel] is fuel volume (typically liters), not a percent — see AAIdrive `CDSMetrics.fuelLevel`. */
    data class Fuel(val tankLiters: Int, val rangeKm: Int)

    data class GpsPosition(val latitude: Double, val longitude: Double)

    data class GpsExtendedInfo(
        val altitude: Float?,
        val heading: Float?,
        val quality: Int?,
        val speedRaw: Long?,
    )

    fun gpsExtendedInfo(raw: String): GpsExtendedInfo? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(raw.trim()) as? JsonObject ?: return@runCatching null
            val block = root["GPSExtendedInfo"] as? JsonObject ?: root
            GpsExtendedInfo(
                altitude = block.float("altitude"),
                heading = block.float("heading"),
                quality = block.int("quality"),
                speedRaw = block.get("speed")?.let { el ->
                    (el as? JsonPrimitive)?.content?.toLongOrNull()
                },
            )
        }.getOrNull()
    }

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
}