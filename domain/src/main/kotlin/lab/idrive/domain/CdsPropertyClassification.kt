package lab.idrive.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
/**
 * Heuristic quality labels aligned with [scripts/sync-cds-catalog-from-kit.py] `classify()`.
 * Used to interpret one-shot lab reads; not a guarantee of vehicle equipment.
 */
object CdsPropertyClassification {
    enum class Quality {
        VALUE,
        ERROR,
        EMPTY,
        SENTINEL,
    }

    fun classify(propertyValue: String?, ident: String? = null): Quality {
        if (ident == "0") {
            return Quality.EMPTY
        }
        if (propertyValue.isNullOrBlank()) {
            return Quality.EMPTY
        }
        val trimmed = propertyValue.trim()
        val element = runCatching { DomainJson.json.parseToJsonElement(trimmed) }.getOrNull()
            ?: return Quality.VALUE
        return classifyElement(element)
    }

    fun outcomeFor(quality: Quality, ident: String?): String = when {
        ident == "0" -> CdsOutcome.PLACEHOLDER
        quality == Quality.ERROR -> CdsOutcome.INVALID
        quality == Quality.EMPTY -> CdsOutcome.RESPONSE
        else -> CdsOutcome.RESPONSE
    }

    private fun classifyElement(value: JsonElement): Quality {
        if (value is JsonNull) {
            return Quality.EMPTY
        }
        if (value is JsonPrimitive) {
            if (value.isString && value.content.isEmpty()) {
                return Quality.EMPTY
            }
            val intVal = value.intOrNull
            if (intVal == -1 || intVal == 255) {
                return Quality.SENTINEL
            }
            val doubleVal = value.doubleOrNull
            if (doubleVal != null && (doubleVal == -1.0 || doubleVal == 255.0)) {
                return Quality.SENTINEL
            }
            if (value.booleanOrNull != null || intVal != null || doubleVal != null || value.isString) {
                return Quality.VALUE
            }
            return Quality.VALUE
        }
        if (value is JsonObject) {
            if ("error" in value) {
                return Quality.ERROR
            }
            if (value.isEmpty()) {
                return Quality.SENTINEL
            }
            val childClasses = value.values.map { classifyElement(it) }.toSet()
            if (Quality.ERROR in childClasses) {
                return Quality.ERROR
            }
            if (Quality.SENTINEL in childClasses || value.values.all { it is JsonObject && it.isEmpty() }) {
                return Quality.SENTINEL
            }
            return Quality.VALUE
        }
        if (value is JsonArray) {
            if (value.isEmpty()) {
                return Quality.SENTINEL
            }
            val childClasses = value.map { classifyElement(it) }.toSet()
            if (Quality.ERROR in childClasses) {
                return Quality.ERROR
            }
            if (Quality.SENTINEL in childClasses) {
                return Quality.SENTINEL
            }
            return Quality.VALUE
        }
        return Quality.VALUE
    }
}