package lab.idrive.console.ui

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

internal const val CHART_MAX_POINTS = 150

private val chartJson = Json { ignoreUnknownKeys = true }

/** Pulls the first numeric field from CDS property JSON for sparklines. */
internal fun extractChartSample(raw: String): Float? {
    if (raw.isBlank() || raw == "ident 0") {
        return null
    }
    val trimmed = raw.trim()
    trimmed.toFloatOrNull()?.let { return it }
    return runCatching {
        walkForNumber(chartJson.parseToJsonElement(trimmed))
    }.getOrNull()
}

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

internal fun appendChartPoint(
    history: Map<String, List<Float>>,
    name: String,
    sample: Float,
): Map<String, List<Float>> {
    val prev = history[name].orEmpty()
    val next = (prev + sample).let { list ->
        if (list.size <= CHART_MAX_POINTS) list else list.takeLast(CHART_MAX_POINTS)
    }
    return history + (name to next)
}