package lab.idrive.domain

import kotlinx.serialization.Serializable

/**
 * Full CDS property catalog (propertyName + ident) from IDriveConnectKit / AAIdrive.
 * Bundled resource: cds-property-catalog.json — regenerate via scripts/sync-cds-catalog-from-kit.py
 */
object CdsPropertyCatalog {
    private val catalog: CdsCatalogFile by lazy {
        val stream = CdsPropertyCatalog::class.java.getResourceAsStream("/cds-property-catalog.json")
            ?: error("cds-property-catalog.json missing from domain resources")
        DomainJson.json.decodeFromString<CdsCatalogFile>(stream.reader().readText())
    }

    val properties: List<CdsCatalogProperty> get() = catalog.properties

    val propertyNames: List<String> get() = properties.map { it.propertyName }

    val identsByName: Map<String, String> get() = properties.associate { it.propertyName to it.ident }

    fun identFor(propertyName: String, override: String? = null): String =
        override?.takeIf { it.isNotBlank() } ?: identsByName[propertyName] ?: "0"

    fun probeRegisterIdents(): Map<String, String> = identsByName

    fun probeRegisterNames(): List<String> = propertyNames
}

@Serializable
data class CdsCatalogFile(
    val schema: String,
    val version: Int,
    val label: String? = null,
    val source: String? = null,
    val properties: List<CdsCatalogProperty> = emptyList(),
)

@Serializable
data class CdsCatalogProperty(
    val propertyName: String,
    val ident: String,
    val etchGet: String? = null,
    val etchSubscribe: String? = null,
    val aaidriveCarInfoUi: Boolean = false,
    val measuredExample: String = "OPEN",
    val measuredSource: String? = null,
    val measuredOutcome: String? = null,
)