package lab.idrive.basic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/** First numeric leaf in CDS JSON for expert sparkline (heuristic). */
internal object ExpertCdsScalar {
    private val json = Json { ignoreUnknownKeys = true }

    fun firstNumber(raw: String): Double? {
        if (raw.isBlank()) return null
        val root = runCatching { json.parseToJsonElement(raw.trim()) }.getOrNull() ?: return null
        return findFirst(root)
    }

    private fun findFirst(element: JsonElement): Double? = when (element) {
        is JsonPrimitive -> element.doubleOrNull ?: element.longOrNull?.toDouble()
        is JsonObject -> element.values.firstNotNullOfOrNull { findFirst(it) }
        is JsonArray -> element.firstNotNullOfOrNull { findFirst(it) }
    }
}